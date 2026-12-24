package edu.cnu.mdi.spins.view;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import edu.cnu.mdi.component.DrawnToggleButton;
import edu.cnu.mdi.desktop.Desktop;
import edu.cnu.mdi.spins.SpinsApp;
import edu.cnu.mdi.spins.model.SpinSystem;
import edu.cnu.mdi.util.PropertyUtils;

/**
 * Explicit desktop smoke check; needs a display. Builds an interferometer with
 * real mouse events and saves screenshots in target/.
 */
public final class DesktopSmoke {

    private static SpinsApp app;
    private static BenchView view;
    private static Bench bench;

    public static void main(String[] args) {
        // The window toolkit can keep the process alive, so always exit explicitly.
        try {
            run();
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    private static void run() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            app = new SpinsApp(PropertyUtils.TITLE, "MDI Spins smoke test", PropertyUtils.FRACTION, 0.8);
            app.setVisible(true);
            for (JInternalFrame frame : Desktop.getInstance().getAllFrames()) {
                if (frame instanceof BenchView found) {
                    view = found;
                }
            }
            bench = view.bench();
        });
        pause();
        screenshot("1-start");

        // Clear, then place devices through the palette and wire them with the mouse.
        edt(bench::clear);
        put(Kind.ANALYZER, 7, 7);
        put(Kind.MAGNET, 10.5, 9.5);
        put(Kind.ANALYZER, 14, 7);
        put(Kind.COUNTER, 18, 9);
        put(Kind.COUNTER, 18, 5);
        check(bench.devices().size() == 6, "expected 6 devices, found " + bench.devices().size());
        wire("Gun", Port.OUT, "Analyzer 1");
        wire("Analyzer 1", Port.UP, "Magnet 1");
        wire("Magnet 1", Port.OUT, "Analyzer 2");
        wire("Analyzer 1", Port.DOWN, "Analyzer 2");
        wire("Analyzer 2", Port.UP, "Counter 1");
        wire("Analyzer 2", Port.DOWN, "Counter 2");
        check(bench.wires().size() == 6, "expected 6 wires, found " + bench.wires().size());

        // Settings through the panel, after clicking each device.
        click(device("Gun").getFocusPoint(view.container()), 1);
        edt(() -> view.settings().source.setSelectedItem(Source.UP));
        edt(() -> view.settings().axis.setSelectedItem("X"));
        screenshot("2-gun-selected");
        click(device("Analyzer 2").getFocusPoint(view.container()), 2);
        check(device("Analyzer 2").settings().axis().equals("X"), "double click did not turn the analyzer");
        check(Math.abs(at("Counter 1") - (1 + Math.cos(Math.PI / 4)) / 2) < 1e-9, "fringe is wrong");
        click(device("Magnet 1").getFocusPoint(view.container()), 1);
        screenshot("3-interferometer");

        // Atoms by the button and by the running gun, then the fringe plot.
        edt(() -> button("1000").doClick());
        check(bench.tally().sent() == 1000, "1000 atoms were not sent");
        edt(() -> button("Go").doClick());
        pause();
        edt(() -> button("Stop").doClick());
        check(bench.tally().sent() > 1000, "the gun did not run");
        screenshot("3a-counts");
        edt(() -> button("Fringe plot").doClick());
        pause();
        edt(() -> button("Measure").doClick());
        screenshot("3b-fringes");

        // One atom through a watched analyzer lights the output it took.
        edt(() -> bench.change(device("Analyzer 1"), device("Analyzer 1").settings().watching(true)));
        edt(() -> button("1").doClick());
        screenshot("3c-watched-atom");
        key(KeyEvent.VK_Z, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());

        // A magnet across the splitting axis makes the beams overlap.
        edt(() -> view.settings().axis.setSelectedItem("X"));
        check(bench.problem() != null, "overlapping beams were accepted");
        screenshot("4-overlap");
        key(KeyEvent.VK_Z, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        check(bench.problem() == null, "undo key did nothing");

        click(device("Analyzer 1").getFocusPoint(view.container()), 1);
        edt(() -> view.settings().watched.doClick());
        check(Math.abs(at("Counter 1") - 0.5) < 1e-9, "watching did not remove the fringe");
        edt(() -> bench.setSystem(SpinSystem.SPIN_ONE));
        screenshot("5-watched-spin-1");

        // Delete a wire that has been clicked.
        Point a = device("Gun").output(view.container(), Port.OUT);
        Point b = device("Analyzer 1").input(view.container());
        click(new Point((a.x + b.x) / 2, (a.y + b.y) / 2), 1);
        screenshot("6-wire-selected");
        key(KeyEvent.VK_DELETE, 0);
        check(bench.wires().size() == 5, "Delete did not remove the wire");

        // Stop halfway through drawing a wire.
        edt(() -> {
            mouse(MouseEvent.MOUSE_PRESSED, a, 1);
            for (int step = 1; step <= 10; step++) {
                mouse(MouseEvent.MOUSE_DRAGGED, between(a, b, step / 12.0), 1);
            }
        });
        screenshot("7-drawing-a-wire");
        edt(() -> mouse(MouseEvent.MOUSE_RELEASED, between(a, b, 10 / 12.0), 1));
        System.out.println("Desktop smoke passed; screenshots are in target/.");
        edt(() -> {
            view.prepareForExit();
            for (Window window : Window.getWindows()) {
                window.dispose();
            }
        });
    }

    private static DeviceItem device(String name) {
        return bench.devices().stream().filter(d -> d.getDisplayName().equals(name)).findFirst().orElseThrow();
    }

    private static double at(String counter) {
        return bench.probability(device(counter));
    }

    private static JButton button(String text) {
        return find(app.getContentPane(), text);
    }

    private static JButton find(Container root, String text) {
        for (Component child : root.getComponents()) {
            if (child instanceof JButton button && text.equals(button.getText())) {
                return button;
            }
            JButton found = child instanceof Container container ? find(container, text) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static void put(Kind kind, double x, double y) throws Exception {
        List<DrawnToggleButton> buttons = new ArrayList<>();
        collect(view.getContentPane(), buttons);
        edt(() -> buttons.get(kind.ordinal() - 1).doClick());
        Point p = new Point();
        view.container().worldToLocal(p, x, y);
        click(p, 1);
    }

    private static void collect(Container root, List<DrawnToggleButton> found) {
        for (Component child : root.getComponents()) {
            if (child instanceof DrawnToggleButton button) {
                found.add(button);
            } else if (child instanceof Container container) {
                collect(container, found);
            }
        }
    }

    private static void wire(String from, Port port, String to) throws Exception {
        Point a = device(from).output(view.container(), port);
        Point b = device(to).getFocusPoint(view.container());
        edt(() -> {
            mouse(MouseEvent.MOUSE_PRESSED, a, 1);
            for (int step = 1; step <= 10; step++) {
                mouse(MouseEvent.MOUSE_DRAGGED, between(a, b, step / 10.0), 1);
            }
            mouse(MouseEvent.MOUSE_RELEASED, b, 1);
        });
    }

    private static Point between(Point a, Point b, double fraction) {
        return new Point((int) (a.x + (b.x - a.x) * fraction), (int) (a.y + (b.y - a.y) * fraction));
    }

    private static void click(Point p, int clicks) throws Exception {
        edt(() -> {
            for (int count = 1; count <= clicks; count++) {
                mouse(MouseEvent.MOUSE_PRESSED, p, count);
                mouse(MouseEvent.MOUSE_RELEASED, p, count);
                mouse(MouseEvent.MOUSE_CLICKED, p, count);
            }
        });
        pause();
    }

    private static void mouse(int id, Point p, int clicks) {
        Component canvas = view.container().getComponent();
        int down = id == MouseEvent.MOUSE_RELEASED || id == MouseEvent.MOUSE_CLICKED ? 0
                : InputEvent.BUTTON1_DOWN_MASK;
        canvas.dispatchEvent(new MouseEvent(canvas, id, System.currentTimeMillis(), down, p.x, p.y, clicks,
                false, MouseEvent.BUTTON1));
    }

    private static void key(int code, int modifiers) throws Exception {
        edt(() -> SwingUtilities.processKeyBindings(new KeyEvent(view.container().getComponent(),
                KeyEvent.KEY_PRESSED, System.currentTimeMillis(), modifiers, code, KeyEvent.CHAR_UNDEFINED)));
        pause();
    }

    private static void screenshot(String name) throws Exception {
        pause();
        edt(() -> {
            BufferedImage image = new BufferedImage(app.getWidth(), app.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            app.paint(g);
            g.dispose();
            try {
                ImageIO.write(image, "png", new File("target/" + name + ".png"));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    private static void edt(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private static void pause() throws InterruptedException {
        Thread.sleep(400);
    }

    private static void check(boolean condition, String failure) {
        if (!condition) {
            throw new AssertionError(failure);
        }
    }
}
