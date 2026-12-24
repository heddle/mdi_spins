package edu.cnu.mdi.spins.view;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Rectangle2D;

import edu.cnu.mdi.container.IContainer;
import edu.cnu.mdi.item.AItem;
import edu.cnu.mdi.item.Layer;

/**
 * A connection from an output of one device to the input of another. It has no
 * position of its own.
 *
 * <p>A wire is hidden, not deleted, while one of its devices is off the bench or
 * lacks the output it uses. Undoing the change to the device is then enough to
 * bring the wire back.</p>
 */
final class WireItem extends AItem {

    private static final int GRAB_PIXELS = 12;

    private final DeviceItem from;
    private final Port port;
    private final DeviceItem to;

    WireItem(Layer layer, DeviceItem from, Port port, DeviceItem to) {
        super(layer);
        this.from = from;
        this.port = port;
        this.to = to;
        setDisplayName("Wire");
        setLocked(false);
        setDraggable(false);
        setRotatable(false);
        setResizable(false);
        setDeletable(true);
        setConnectable(false);
        setRightClickable(false);
        setStyleEditable(false);
    }

    DeviceItem from() {
        return from;
    }

    Port port() {
        return port;
    }

    DeviceItem to() {
        return to;
    }

    /** Whether both ends are on the bench. */
    boolean isAttached() {
        // An item announces itself before its constructor has set its ends.
        return from != null && to != null && onBench(from) && onBench(to);
    }

    private static boolean onBench(DeviceItem device) {
        return device.getLayer() != null && device.getLayer().contains(device);
    }

    @Override
    public boolean isVisible() {
        return super.isVisible() && isAttached() && from.ports().contains(port);
    }

    static CubicCurve2D curve(Point a, Point b) {
        int across = b.x - a.x;
        // Bend less when the ends are close together, or a short wire has a kink.
        int least = across > 0 ? Math.min(25, Math.max(across, Math.abs(b.y - a.y) / 2)) : 25;
        double reach = Math.max(least, Math.abs(across) / 2.0);
        return new CubicCurve2D.Double(a.x, a.y, a.x + reach, a.y, b.x - reach, b.y, b.x, b.y);
    }

    CubicCurve2D curve(IContainer container) {
        return curve(from.output(container, port), to.input(container));
    }

    @Override
    public void draw(Graphics2D g, IContainer container) {
        // The inherited method looks at the field, not at isVisible().
        if (isVisible()) {
            super.draw(g, container);
        }
    }

    @Override
    public boolean shouldDraw(Graphics2D g, IContainer container) {
        return true;
    }

    @Override
    public void drawItem(Graphics2D original, IContainer container) {
        Graphics2D g = (Graphics2D) original.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(isSelected() ? DeviceArt.SELECTED : DeviceArt.WIRE);
            g.setStroke(new BasicStroke(isSelected() ? 5f : 2.5f));
            g.draw(curve(container));
        } finally {
            g.dispose();
        }
    }

    /** Selection is shown by color. */
    @Override
    public void drawSelections(Graphics2D g, IContainer container) {
    }

    @Override
    public boolean contains(IContainer container, Point point) {
        return isVisible() && new BasicStroke(GRAB_PIXELS).createStrokedShape(curve(container)).contains(point);
    }

    @Override
    public Rectangle getBounds(IContainer container) {
        return isVisible() ? curve(container).getBounds() : null;
    }

    @Override
    public Rectangle2D.Double getWorldBounds() {
        Rectangle2D.Double world = new Rectangle2D.Double();
        Rectangle bounds = getBounds(getContainer());
        if (bounds != null) {
            getContainer().localToWorld(bounds, world);
        }
        return world;
    }

    @Override
    public void translateWorld(double dx, double dy) {
        // It follows its devices.
    }

    @Override
    public void modify() {
        // It follows its devices.
    }
}
