package edu.cnu.mdi.spins.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.geom.Ellipse2D;
import java.util.List;
import java.util.function.BooleanSupplier;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import edu.cnu.mdi.component.DrawnToggleButton;
import edu.cnu.mdi.container.BaseContainer;
import edu.cnu.mdi.container.IContainer;
import edu.cnu.mdi.graphics.drawable.DrawableAdapter;

/**
 * The palette's Connect button. While it is on, MDI's toolbar sends it the mouse
 * in place of the pointer, so nothing on the bench can move. A wire is made by
 * clicking an output and then a device, or by dragging between them.
 *
 * <p>It also marks the output under the mouse while the pointer is in use, since a
 * wire can be dragged from there, and the wire that a new device would go into.</p>
 */
final class ConnectTool extends DrawnToggleButton implements MouseListener, MouseMotionListener {

    private static final long serialVersionUID = 1L;
    /** A press that moves less than this many pixels is a click. */
    private static final int CLICK = 6;

    private final transient Bench bench;
    private final transient BaseContainer container;
    private final transient BooleanSupplier placing;
    private final transient Runnable changed;

    /** The output a wire is being drawn from. */
    private transient DeviceItem from;
    private transient Port port;
    /** Where the press that chose that output was, or {@code null} once it is over. */
    private transient Point pressed;
    private transient Point mouse;
    /** The device and output under the mouse. */
    private transient DeviceItem over;
    private transient Port overPort;
    /** The wire that a new device would go into. */
    private transient WireItem overWire;
    /** Why the last click did nothing. */
    private String refusal;

    /**
     * @param placing whether a click on the bench will put a new device there
     * @param changed told when {@link #hint} may have changed
     */
    ConnectTool(Bench bench, BaseContainer container, BooleanSupplier placing, Runnable changed) {
        super(new PalettePainter("Connect", ConnectTool::drawIcon));
        this.bench = bench;
        this.container = container;
        this.placing = placing;
        this.changed = changed;
        setToolTipText("Click here, then click an output and the device it feeds");
        container.getToolBar().registerExternalToggle("connect", this);
        addItemListener(e -> {
            forget();
            refusal = null;
            over = null;
            refresh();
        });
        container.setAfterDraw(new DrawableAdapter() {
            @Override
            public void draw(Graphics2D g, IContainer ignored) {
                drawMarks(g);
            }
        });
        MouseAdapter watcher = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent event) {
                look(event.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent event) {
                look(null);
            }
        };
        container.getComponent().addMouseListener(watcher);
        container.getComponent().addMouseMotionListener(watcher);
    }

    /** Goes back to the pointer. */
    void turnOff() {
        if (isSelected()) {
            container.getToolBar().resetDefaultToggleButton();
        }
    }

    /** What to do next. */
    String hint() {
        if (placing.getAsBoolean()) {
            return "Click the bench to put it there, or click a wire to insert it.";
        }
        if (!isSelected()) {
            return "To wire devices, click Connect or drag from an output.";
        }
        if (refusal != null) {
            return refusal;
        }
        return drawing() ? "Now click the device it feeds."
                : "Click an output, then the device it feeds. Press Esc when done.";
    }

    /** Whether an output has been chosen. Undo, or opening a lab, can take it away. */
    private boolean drawing() {
        if (from != null && !(bench.has(from) && from.ports().contains(port))) {
            forget();
        }
        return from != null;
    }

    private void forget() {
        from = null;
        port = null;
        pressed = null;
    }

    // ------------------------------------------------------------------ mouse

    @Override
    public void mousePressed(MouseEvent event) {
        if (!SwingUtilities.isLeftMouseButton(event)) {
            return;
        }
        Point p = event.getPoint();
        DeviceItem device = bench.deviceAt(p);
        refusal = null;
        if (drawing() && device != from) {
            finish(device);
        } else {
            choose(device, p);
        }
        look(p);
        refresh();
    }

    @Override
    public void mouseReleased(MouseEvent event) {
        if (pressed != null && SwingUtilities.isLeftMouseButton(event)) {
            Point p = event.getPoint();
            boolean dragged = pressed.distance(p) >= CLICK;
            pressed = null;
            DeviceItem device = bench.deviceAt(p);
            if (dragged && drawing() && device != from) {
                finish(device);
            }
            look(p);
            refresh();
        }
    }

    @Override
    public void mouseDragged(MouseEvent event) {
        look(event.getPoint());
    }

    @Override
    public void mouseMoved(MouseEvent event) {
        // The watcher sees this whichever tool is on.
    }

    @Override
    public void mouseClicked(MouseEvent event) {
        // Pressing and releasing do the work.
    }

    @Override
    public void mouseEntered(MouseEvent event) {
    }

    @Override
    public void mouseExited(MouseEvent event) {
    }

    private void choose(DeviceItem device, Point p) {
        forget();
        if (device == null) {
            return;
        }
        Port chosen = source(device, p);
        if (chosen != null) {
            from = device;
            port = chosen;
            pressed = p;
        } else {
            refusal = "Its outputs are all in use. Click one of them to move its wire.";
        }
    }

    /** The output a click means: the one there, the only one, or the first that is free. */
    private Port source(DeviceItem device, Point p) {
        Port there = device.portAt(container, p);
        List<Port> ports = device.ports();
        if (there != null || ports.size() == 1) {
            return there != null ? there : ports.get(0);
        }
        return ports.stream().filter(output -> !bench.isUsed(device, output)).findFirst().orElse(null);
    }

    private void finish(DeviceItem to) {
        if (to != null && bench.connect(from, port, to) == null) {
            refusal = to.kind() == Kind.GUN ? "Nothing can feed the gun." : "That would make a loop.";
        }
        forget();
    }

    /** Takes note of what is under the mouse. */
    private void look(Point p) {
        mouse = p;
        DeviceItem device = p == null ? null : bench.deviceAt(p);
        boolean putting = placing.getAsBoolean();
        WireItem wire = putting && p != null && (device == null || !device.covers(container, p))
                ? bench.wireAt(p) : null;
        Port output = device == null || putting ? null : isSelected() ? source(device, p) : device.portAt(container, p);
        ((JComponent) container.getComponent()).setToolTipText(stopTip(device, p));
        boolean moved = device != over || output != overPort || wire != overWire;
        overWire = wire;
        over = device;
        overPort = output;
        container.getComponent().setCursor(Cursor.getPredefinedCursor(
                isSelected() || output != null ? Cursor.CROSSHAIR_CURSOR : Cursor.DEFAULT_CURSOR));
        if (moved || drawing()) {
            container.refresh();
        }
    }

    /** Reads out the beam stop at an output, whose numbers may have had no room, or {@code null}. */
    private String stopTip(DeviceItem device, Point p) {
        if (p == null || placing.getAsBoolean()) {
            return null;
        }
        Port port = device == null ? null : device.portAt(container, p);
        if (port == null && (device == null || !device.covers(container, p))) {
            // The bar and its numbers will do as well.
            StopLabels.Label label = StopLabels.layout(bench, container).stream().filter(l -> l.covers(p)).findFirst()
                    .orElse(null);
            if (label != null) {
                device = label.device();
                port = label.port();
            }
        }
        if (port == null || !bench.stops(device).contains(port) || device.stopText(port).isEmpty()) {
            return null;
        }
        double share = bench.stopShare(device, port);
        double theory = bench.stopTheory(device, port);
        return "Atoms that end here: " + (Double.isNaN(share) ? "" : DeviceArt.percent(share))
                + (Double.isNaN(share) || Double.isNaN(theory) ? "" : ", ")
                + (Double.isNaN(theory) ? "" : "theory " + DeviceArt.percent(theory));
    }

    private void refresh() {
        container.getComponent().setCursor(Cursor.getPredefinedCursor(
                isSelected() ? Cursor.CROSSHAIR_CURSOR : Cursor.DEFAULT_CURSOR));
        container.refresh();
        changed.run();
    }

    // ---------------------------------------------------------------- drawing

    private void drawMarks(Graphics2D original) {
        Graphics2D g = (Graphics2D) original.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (placing.getAsBoolean()) {
                if (overWire != null && bench.has(overWire)) {
                    g.setColor(DeviceArt.ALLOWED);
                    g.setStroke(new BasicStroke(6f));
                    g.draw(overWire.curve(container));
                }
            } else if (!isSelected()) {
                if (over != null && overPort != null && bench.has(over)) {
                    mark(g, over, overPort, true);
                }
            } else if (drawing()) {
                drawTargets(g);
            } else {
                for (DeviceItem device : bench.devices()) {
                    device.ports().forEach(output -> mark(g, device, output, device == over && output == overPort));
                }
            }
        } finally {
            g.dispose();
        }
    }

    /** Marks an output: solid if it is free and hollow if it has a wire. */
    private void mark(Graphics2D g, DeviceItem device, Port output, boolean large) {
        Point p = device.output(container, output);
        int radius = large ? 9 : 6;
        Ellipse2D dot = new Ellipse2D.Double(p.x - radius, p.y - radius, 2 * radius, 2 * radius);
        g.setColor(bench.isUsed(device, output) ? Color.WHITE : DeviceArt.ALLOWED);
        g.fill(dot);
        g.setColor(DeviceArt.ALLOWED);
        g.setStroke(new BasicStroke(2.5f));
        g.draw(dot);
    }

    private void drawTargets(Graphics2D g) {
        g.setColor(DeviceArt.ALLOWED);
        for (DeviceItem device : bench.devices()) {
            if (bench.canConnect(from, device)) {
                Rectangle r = device.getBounds(container);
                g.setStroke(new BasicStroke(device == over ? 5f : 2.5f));
                g.drawRoundRect(r.x - 5, r.y - 5, r.width + 10, r.height + 10, 12, 12);
            }
        }
        mark(g, from, port, true);
        if (mouse != null) {
            boolean refused = over != null && over != from && !bench.canConnect(from, over);
            g.setColor(refused ? DeviceArt.REFUSED : DeviceArt.ALLOWED);
            g.setStroke(new BasicStroke(3f));
            g.draw(WireItem.curve(from.output(container, port), mouse));
        }
    }

    private static void drawIcon(Graphics2D g, Rectangle r) {
        Point a = new Point(r.x + 5, r.y + r.height - 6);
        Point b = new Point(r.x + r.width - 5, r.y + 6);
        g.setColor(DeviceArt.WIRE);
        g.setStroke(new BasicStroke(2.5f));
        g.draw(WireItem.curve(a, b));
        g.setColor(DeviceArt.ALLOWED);
        g.fillOval(a.x - 5, a.y - 5, 10, 10);
        g.fillOval(b.x - 5, b.y - 5, 10, 10);
    }
}
