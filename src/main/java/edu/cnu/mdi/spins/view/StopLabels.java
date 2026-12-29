package edu.cnu.mdi.spins.view;

import java.awt.FontMetrics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.FlatteningPathIterator;
import java.awt.geom.Line2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import edu.cnu.mdi.container.IContainer;

/**
 * Finds places for the numbers at the beam stops. They go on one line to the
 * right of the bar if there is room, and otherwise one above the other, under or
 * over the bar, or under or over the device. They never cover a device, a stop or
 * other numbers, and cross a wire only if that keeps them close.
 */
final class StopLabels {

    /** What it costs to cross a wire, compared with the costs of the places below. */
    private static final double CROSSING = 3;

    /**
     * The numbers at one beam stop.
     *
     * @param box     where the numbers go, or a small mark if there is no room for them
     * @param stacked whether the theory goes under the measured share
     * @param hidden  whether there is only a mark
     */
    record Label(DeviceItem device, Port port, Rectangle bar, Rectangle box, boolean stacked, boolean hidden) {

        /** Whether a place on the screen belongs to the stop. */
        boolean covers(Point p) {
            Rectangle near = new Rectangle(bar);
            near.grow(4, 4);
            Rectangle around = new Rectangle(box);
            around.grow(3, 3);
            return near.contains(p) || around.contains(p);
        }
    }

    private record Place(Rectangle box, boolean stacked, double cost) {
    }

    private final IContainer container;
    private final List<Rectangle> taken = new ArrayList<>();
    private final List<Line2D.Double> wires = new ArrayList<>();
    private final Rectangle bench;

    private StopLabels(IContainer container) {
        this.container = container;
        bench = new Rectangle(container.getComponent().getSize());
    }

    /** The numbers at every stop that has any, in an order that does not change as atoms arrive. */
    static List<Label> layout(Bench bench, IContainer container) {
        StopLabels places = new StopLabels(container);
        for (DeviceItem device : bench.devices()) {
            places.taken.add(device.space(container));
            for (Port port : bench.stops(device)) {
                places.taken.add(bar(device, port, container));
            }
        }
        for (WireItem wire : bench.wires()) {
            places.addWire(wire);
        }
        List<Label> labels = new ArrayList<>();
        for (DeviceItem device : bench.devices()) {
            for (Port port : bench.stops(device)) {
                if (!device.stopText(port).isEmpty()) {
                    Label label = places.label(bench, device, port);
                    labels.add(label);
                    places.taken.add(label.box());
                }
            }
        }
        return labels;
    }

    private static Rectangle bar(DeviceItem device, Port port, IContainer container) {
        return DeviceArt.stopBar(device.output(container, port), device.unit(container));
    }

    private void addWire(WireItem wire) {
        double[] p = new double[6];
        double x = 0;
        double y = 0;
        for (PathIterator i = new FlatteningPathIterator(wire.curve(container).getPathIterator(null), 1); !i.isDone();
                i.next()) {
            if (i.currentSegment(p) == PathIterator.SEG_LINETO) {
                wires.add(new Line2D.Double(x, y, p[0], p[1]));
            }
            x = p[0];
            y = p[1];
        }
    }

    private Label label(Bench bench, DeviceItem device, Port port) {
        double unit = device.unit(container);
        Rectangle bar = bar(device, port, container);
        FontMetrics metrics = container.getComponent().getFontMetrics(DeviceArt.stopFont(unit));
        boolean share = !Double.isNaN(bench.stopShare(device, port));
        boolean theory = !Double.isNaN(bench.stopTheory(device, port));
        // Room for two digits, so that nothing jumps when 9.9% becomes 10.0%.
        int first = share ? metrics.stringWidth(DeviceArt.longer(bench.stopShare(device, port), "%s")) : 0;
        int second = theory ? metrics.stringWidth(DeviceArt.longer(bench.stopTheory(device, port), "(%s)")) : 0;
        int line = metrics.getAscent() + metrics.getDescent();

        List<Place> places = new ArrayList<>();
        addPlaces(places, device, port, bar, first + second + (share && theory ? metrics.stringWidth(" ") : 0), line,
                false);
        if (share && theory) {
            addPlaces(places, device, port, bar, Math.max(first, second), 2 * line, true);
        }
        Place best = null;
        for (Place place : places) {
            if (isFree(place.box)) {
                double cost = place.cost + (crossesWire(place.box) ? CROSSING : 0);
                if (best == null || cost < best.cost) {
                    best = new Place(place.box, place.stacked, cost);
                }
            }
        }
        return best == null ? new Label(device, port, bar, mark(device, port, bar), false, true)
                : new Label(device, port, bar, best.box, best.stacked, false);
    }

    private void addPlaces(List<Place> places, DeviceItem device, Port port, Rectangle bar, int width, int height,
            boolean stacked) {
        double unit = device.unit(container);
        int gap = (int) Math.ceil(0.08 * unit);
        double more = stacked ? 0.5 : 0;
        places.add(new Place(new Rectangle(bar.x + bar.width + gap, (int) bar.getCenterY() - height / 2, width, height),
                stacked, 2 * more));
        // The middle one of three outputs has others on both sides, so its numbers would seem to be theirs.
        boolean only = device.ports().size() == 1;
        int left = device.output(container, port).x + 3;
        int right = bar.x + bar.width - width;
        Rectangle space = device.space(container);
        // The outline of a selected device needs a little room too.
        int away = Math.max(7, (int) (0.12 * unit));
        if (only || port.side < 0) {
            places.add(new Place(new Rectangle(left, bar.y + bar.height + 1, width, height), stacked, 2 + more));
            places.add(new Place(new Rectangle(right, space.y + space.height + 1, width, height), stacked, 4 + more));
        }
        if (only || port.side > 0) {
            places.add(new Place(new Rectangle(left, bar.y - 1 - height, width, height), stacked, 2.1 + more));
            places.add(new Place(new Rectangle(right, space.y - away - height, width, height), stacked, 4.1 + more));
        }
    }

    /**
     * Where to say that there are numbers without room: by the bar if possible, and
     * otherwise on the output itself, which nothing hides.
     */
    private Rectangle mark(DeviceItem device, Port port, Rectangle bar) {
        double unit = device.unit(container);
        Point output = device.output(container, port);
        int width = (int) Math.max(12, 0.4 * unit);
        int height = (int) Math.max(6, 0.16 * unit);
        int x = (int) bar.getCenterX() - width / 2;
        List<Rectangle> places = List.of(
                new Rectangle(bar.x + bar.width + 2, (int) bar.getCenterY() - height / 2, width, height),
                new Rectangle(x, bar.y + bar.height + 2, width, height),
                new Rectangle(x, bar.y - 2 - height, width, height));
        return places.stream().filter(this::isFree).findFirst()
                // Upright at the edge, clear of the arrow.
                .orElse(new Rectangle(output.x - height - 1, output.y - width / 2, height, width));
    }

    private boolean isFree(Rectangle box) {
        return bench.contains(box) && taken.stream().noneMatch(box::intersects);
    }

    private boolean crossesWire(Rectangle box) {
        Rectangle2D wide = new Rectangle2D.Double(box.x - 1, box.y, box.width + 2, box.height);
        return wires.stream().anyMatch(wide::intersectsLine);
    }
}
