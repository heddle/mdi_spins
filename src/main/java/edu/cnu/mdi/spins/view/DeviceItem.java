package edu.cnu.mdi.spins.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

import edu.cnu.mdi.container.IContainer;
import edu.cnu.mdi.item.ItemModification;
import edu.cnu.mdi.item.Layer;
import edu.cnu.mdi.item.PathBasedItem;
import edu.cnu.mdi.spins.model.Device;

/**
 * A device on the bench. With the pointer, dragging its body moves it and dragging
 * from one of its outputs draws a wire. See also {@link ConnectTool}.
 */
final class DeviceItem extends PathBasedItem {

    /** Devices sit on a grid this fine. */
    static final double GRID = 0.5;
    private static final double PORT_RADIUS = 0.3;

    private final Bench bench;
    private final Kind kind;
    private Settings settings = Settings.DEFAULT;
    /** The output a wire is being drawn from, or {@code null}. */
    private Port wiring;

    DeviceItem(Layer layer, Bench bench, Kind kind, String name, double x, double y) {
        super(layer);
        this.bench = bench;
        this.kind = kind;
        setDisplayName(name);
        setLocked(false);
        setDraggable(true);
        setRotatable(false);
        setResizable(false);
        // There is always exactly one gun.
        setDeletable(kind != Kind.GUN);
        setConnectable(false);
        setRightClickable(false);
        setDoubleClickable(kind.hasAxis());
        setStyleEditable(false);
        setFillFocus(false);
        place(x, y);
    }

    Kind kind() {
        return kind;
    }

    Settings settings() {
        return settings;
    }

    /** Changes the settings without recording an edit; see {@link Bench#change}. */
    void setSettings(Settings settings) {
        this.settings = settings;
        setDirty(true);
    }

    List<Port> ports() {
        return Port.of(kind, bench.system());
    }

    /** This device as the engine sees it. */
    Device device() {
        String id = getDisplayName();
        return switch (kind) {
            case GUN -> new Device.Gun(id, settings.state(bench.system()));
            case ANALYZER -> new Device.Analyzer(id, settings.observable(bench.system()), settings.watched());
            case MAGNET -> new Device.Magnet(id, settings.observable(bench.system()),
                    Math.toRadians(settings.turn()));
            case COUNTER -> new Device.Counter(id);
        };
    }

    void place(double x, double y) {
        x = snap(x, BenchView.WORLD.getMinX() + kind.width / 2, BenchView.WORLD.getMaxX() - kind.width / 2);
        y = snap(y, BenchView.WORLD.getMinY() + 1, BenchView.WORLD.getMaxY() - 1);
        _path = new Path2D.Double(
                new Rectangle2D.Double(x - kind.width / 2, y - kind.height / 2, kind.width, kind.height));
        _focus = new Point2D.Double(x, y);
        setDirty(true);
    }

    /** How far it can move toward the edge of the bench on one side. */
    double room(double direction) {
        double x = _focus.x;
        double y = _focus.y;
        place(direction < 0 ? BenchView.WORLD.getMinX() : BenchView.WORLD.getMaxX(), y);
        double room = Math.abs(_focus.x - x);
        place(x, y);
        return room;
    }

    /** Whether another device overlaps this one or nearly touches it. */
    boolean crowds(DeviceItem other) {
        return Math.abs(_focus.x - other._focus.x) < (kind.width + other.kind.width) / 2 + GRID / 2
                && Math.abs(_focus.y - other._focus.y) < (kind.height + other.kind.height) / 2 + GRID / 2;
    }

    private static double snap(double value, double min, double max) {
        double low = Math.ceil(min / GRID);
        double high = Math.floor(max / GRID);
        return GRID * Math.max(low, Math.min(high, Math.round(value / GRID)));
    }

    // ------------------------------------------------------------------ ports

    Point input(IContainer container) {
        return pixel(container, _focus.x - kind.width / 2, _focus.y);
    }

    Point output(IContainer container, Port port) {
        Point2D.Double p = outputPoint(port);
        return pixel(container, p.x, p.y);
    }

    private Point2D.Double outputPoint(Port port) {
        // Three outputs divide the side in three and two divide it in two.
        double offset = port.side * kind.height / (ports().size() == 3 ? 3 : 4);
        return new Point2D.Double(_focus.x + kind.width / 2, _focus.y + offset);
    }

    private static Point pixel(IContainer container, double x, double y) {
        Point p = new Point();
        container.worldToLocal(p, x, y);
        return p;
    }

    /** The output at a place on the screen, or {@code null}. */
    Port portAt(IContainer container, Point screen) {
        Point2D.Double world = new Point2D.Double();
        container.localToWorld(screen, world);
        Port nearest = null;
        double distance = PORT_RADIUS;
        for (Port port : ports()) {
            double d = world.distance(outputPoint(port));
            if (d <= distance) {
                distance = d;
                nearest = port;
            }
        }
        Rectangle2D box = _path.getBounds2D();
        if (nearest == null && kind == Kind.ANALYZER && box.contains(world)
                && world.x >= box.getX() + DeviceArt.PORTS_START * box.getWidth()) {
            // Anywhere on an output's white box will do. The first is at the top.
            int index = (int) ((box.getMaxY() - world.y) / box.getHeight() * ports().size());
            nearest = ports().get(Math.min(index, ports().size() - 1));
        }
        return nearest;
    }

    // --------------------------------------------------------------- gestures

    @Override
    public void startModification() {
        super.startModification();
        wiring = portAt(_modification.getContainer(), _modification.getStartMousePoint());
        if (wiring != null) {
            // Not a drag, so that other selected devices stay where they are.
            _modification.setType(ItemModification.ModificationType.ROTATE);
        }
    }

    @Override
    public void modify() {
        if (wiring == null) {
            Point2D.Double start = _modification.getStartFocus();
            Point2D.Double from = _modification.getStartWorldPoint();
            Point2D.Double to = _modification.getCurrentWorldPoint();
            place(start.x + to.x - from.x, start.y + to.y - from.y);
        }
        _modification.getContainer().refresh();
    }

    @Override
    public void stopModification() {
        if (wiring == null) {
            super.stopModification();
            return;
        }
        Port port = wiring;
        DeviceItem target = target();
        wiring = null;
        _modification = null;
        if (target != null) {
            bench.connect(this, port, target);
        }
    }

    private DeviceItem target() {
        return _modification.getContainer().getItemAtPoint(_modification.getCurrentMousePoint())
                instanceof DeviceItem device ? device : null;
    }

    /** Steps through X, Y and Z, or the generators of SU(3). */
    @Override
    public void doubleClicked(MouseEvent event) {
        bench.change(this, settings.next(bench.system()));
    }

    // ------------------------------------------------------------------- undo

    @Override
    protected Object captureExtra() {
        return settings;
    }

    @Override
    protected void restoreExtra(Object extra) {
        settings = (Settings) extra;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void drawItem(Graphics2D original, IContainer container) {
        Graphics2D g = (Graphics2D) original.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Rectangle r = getBounds(container);
            DeviceArt.draw(g, r, kind, settings, bench.system(), bench.lastSeen(this));
            if (kind == Kind.COUNTER) {
                DeviceArt.drawReading(g, r, bench.tally(), getDisplayName(),
                        bench.theoryShown() ? bench.probability(this) : Double.NaN);
            }
            if (kind != Kind.GUN) {
                DeviceArt.drawName(g, r, getDisplayName());
            }
            drawStops(g, container);
            if (isSelected()) {
                g.setColor(DeviceArt.SELECTED);
                g.setStroke(new BasicStroke(2.5f));
                g.drawRoundRect(r.x - 5, r.y - 5, r.width + 10, r.height + 10, 12, 12);
            }
            if (wiring != null) {
                DeviceItem target = target();
                g.setColor(target == null ? Color.GRAY
                        : bench.canConnect(this, target) ? DeviceArt.ALLOWED : DeviceArt.REFUSED);
                g.setStroke(new BasicStroke(3f));
                g.draw(WireItem.curve(output(container, wiring), _modification.getCurrentMousePoint()));
            }
        } finally {
            g.dispose();
        }
    }

    private void drawStops(Graphics2D g, IContainer container) {
        for (Port port : bench.stops(this)) {
            if (port == wiring) {
                continue;
            }
            Point output = output(container, port);
            DeviceArt.drawStop(g, output, unit(container));
            Rectangle label = stopLabel(g, container, port);
            if (label != null) {
                DeviceArt.drawStopText(g, label, unit(container), bench.stopShare(this, port),
                        bench.stopTheory(this, port), container.getComponent().getBackground());
            }
        }
    }

    /** The pixels in one unit of the bench. */
    private double unit(IContainer container) {
        return getBounds(container).height / kind.height;
    }

    /** What a beam stop says, which is empty if there is nothing to tell. */
    String stopText(Port port) {
        return DeviceArt.stopText(bench.stopShare(this, port), bench.stopTheory(this, port));
    }

    /**
     * Where the numbers of a beam stop go, or {@code null} if there are none or
     * another device or the edge of the bench is in the way.
     */
    Rectangle stopLabel(Graphics2D g, IContainer container, Port port) {
        String text = stopText(port);
        if (text.isEmpty()) {
            return null;
        }
        Rectangle label = DeviceArt.stopLabel(g, output(container, port), unit(container), text);
        if (label.getMaxX() > container.getComponent().getWidth()
                || ports().size() > 1 && label.height > unit(container) * kind.height / ports().size()) {
            return null;
        }
        for (DeviceItem other : bench.devices()) {
            if (other != this && other.space(container).intersects(label)) {
                return null;
            }
        }
        return label;
    }

    /** The place a device takes up, with the name under it. */
    private Rectangle space(IContainer container) {
        Rectangle r = getBounds(container);
        int name = kind == Kind.GUN ? 0 : (int) (0.7 * unit(container));
        return new Rectangle(r.x, r.y, r.width, r.height + name);
    }

    /** Selection is shown by an outline, and there is nothing to resize. */
    @Override
    public Point[] getSelectionPoints(IContainer container) {
        return new Point[0];
    }

    /** Whether a place is on the device itself, leaving out the area round an output. */
    boolean covers(IContainer container, Point point) {
        return super.contains(container, point);
    }

    @Override
    public boolean contains(IContainer container, Point point) {
        return super.contains(container, point) || portAt(container, point) != null;
    }

    @Override
    public void getFeedbackStrings(IContainer container, Point screen, Point2D.Double world, List<String> feedback) {
        if (contains(container, screen)) {
            feedback.add(getDisplayName());
            if (portAt(container, screen) != null) {
                feedback.add("Drag from here to another device to connect them");
            }
        }
    }
}
