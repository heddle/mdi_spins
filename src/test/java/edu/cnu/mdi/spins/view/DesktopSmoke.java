package edu.cnu.mdi.spins.view;

import edu.cnu.mdi.view.BaseView;
import javax.swing.JEditorPane;
import javax.swing.JDialog;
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
import javax.swing.JFileChooser;
import javax.swing.JInternalFrame;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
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

        // Wire the gun again with the Connect tool, clicking on the bodies.
        click(between(device("Gun").output(view.container(), Port.OUT),
                device("Analyzer 1").input(view.container()), 0.5), 1);
        key(KeyEvent.VK_DELETE, 0);
        check(bench.wires().size() == 5, "the gun's wire was not deleted");
        edt(() -> view.connectTool().doClick());
        edt(() -> mouse(MouseEvent.MOUSE_MOVED, device("Analyzer 1").output(view.container(), Port.UP), 0));
        screenshot("1a-connect-tool");
        click(device("Gun").getFocusPoint(view.container()), 1);
        edt(() -> mouse(MouseEvent.MOUSE_MOVED, device("Analyzer 1").getFocusPoint(view.container()), 0));
        screenshot("1b-connect-target");
        click(device("Analyzer 1").getFocusPoint(view.container()), 1);
        check(bench.wires().size() == 6, "the Connect tool made no wire");
        check(view.connectTool().isSelected(), "the Connect tool did not stay on");
        key(KeyEvent.VK_ESCAPE, 0);
        check(!view.connectTool().isSelected(), "Esc did not turn the Connect tool off");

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

        // Drop a counter on the wire between two analyzers.
        edt(() -> menuItem("Labs", 1).doClick());
        // The notes can change the size of the bench.
        pause();
        WireItem between = bench.wires().stream().filter(w -> w.to().kind() == Kind.ANALYZER
                && w.from().kind() == Kind.ANALYZER).findFirst().orElseThrow();
        Point middle = between(between.from().output(view.container(), between.port()),
                between.to().input(view.container()), 0.5);
        List<DrawnToggleButton> tools = new ArrayList<>();
        collect(view.getContentPane(), tools);
        edt(() -> tools.get(Kind.COUNTER.ordinal() - 1).doClick());
        edt(() -> mouse(MouseEvent.MOUSE_MOVED, middle, 0));
        screenshot("7a-over-a-wire");
        click(middle, 1);
        check(bench.wires().size() == 5, "the counter did not go into the wire");
        check(Math.abs(at("Counter 3") - 0.5) < 1e-9, "the inserted counter is wrong");
        edt(() -> button("1000").doClick());
        screenshot("7b-inserted");

        // Labs from the menu, with the plot open and with the bench filling the window.
        edt(() -> menuItem("Labs", 6).doClick());
        edt(() -> button("Measure").doClick());
        screenshot("8-lab-turning");
        edt(() -> {
            try {
                view.setMaximum(true);
            } catch (java.beans.PropertyVetoException e) {
                throw new AssertionError(e);
            }
        });
        edt(() -> menuItem("Labs", 7).doClick());
        screenshot("9-lab-unknown");
        check(!bench.theoryShown(), "the unknown state lab shows its theory");
        edt(() -> menuItem("Labs", 9).doClick());
        screenshot("10-lab-spin-1");

        // Beam stops: a gap in the middle of joined beams, two in a lab, and three on one analyzer.
        edt(() -> menuItem("Labs", 9).doClick());
        pause();
        edt(() -> {
            WireItem gone = bench.wires().stream().filter(w -> w.port() == Port.MIDDLE).findFirst().orElseThrow();
            view.container().selectAllItems(false);
            gone.getLayer().selectItem(gone, true);
            view.container().deleteSelectedItemsUndoably();
        });
        edt(() -> button("1000").doClick());
        screenshot("10e-stop-between-wires");
        edt(() -> menuItem("Labs", 10).doClick());
        pause();
        edt(() -> button("1000").doClick());
        screenshot("10f-lab-stops");
        edt(() -> {
            view.container().selectAllItems(false);
            WireItem up = bench.wires().stream().filter(w -> w.from() == device("Analyzer 1")).findFirst().orElseThrow();
            up.getLayer().selectItem(up, true);
            view.container().deleteSelectedItemsUndoably();
        });
        edt(() -> button("1000").doClick());
        check(bench.stops(device("Analyzer 1")).size() == 3, "expected three beam stops");
        screenshot("10g-three-stops");
        java.awt.Dimension big = app.getSize();
        edt(() -> app.setSize(1024, 640));
        screenshot("10h-three-stops-small");
        edt(() -> app.setSize(big));

        edt(() -> menuItem("Labs", 10).doClick());
        pause();
        click(device("Analyzer 2").getFocusPoint(view.container()), 1);
        screenshot("10a-su3");
        edt(() -> view.settings().generator.setSelectedItem(edu.cnu.mdi.spins.model.Generator.LAMBDA_8));
        edt(() -> button("1000").doClick());
        screenshot("10b-su3-lambda-8");

        // Type a state for the gun, with a pause after it that makes it one edit.
        edt(() -> menuItem("Labs", 0).doClick());
        pause();
        click(device("Gun").getFocusPoint(view.container()), 1);
        edt(() -> view.settings().source.setSelectedItem(Source.USER));
        edt(() -> view.settings().amplitudes.get(0).setText("sqrt(3)/2"));
        edt(() -> view.settings().amplitudes.get(1).setText("exp(i pi/3)/2"));
        edt(() -> button("1000").doClick());
        pause();
        pause();
        pause();
        screenshot("10c-user-state");
        check(Math.abs(at("Counter 1") - 0.75) < 1e-9, "the typed state is wrong");
        // The tallest panel, on a small screen.
        java.awt.Dimension full = app.getSize();
        edt(() -> app.setSize(1024, 640));
        edt(() -> bench.setSystem(SpinSystem.SPIN_ONE));
        screenshot("10d-small-window");
        key(KeyEvent.VK_Z, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        edt(() -> app.setSize(full));
        pause();
        key(KeyEvent.VK_Z, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        check(Math.abs(at("Counter 1") - 1) < 1e-9, "one undo did not take back the typing");
        check(view.settings().amplitudes.get(0).getText().equals("1"), "undo did not reach the panel");

        // The Bloch sphere, with a magnet turning the spin.
        edt(() -> menuItem("Labs", 5).doClick());
        edt(() -> button("Bloch sphere").doClick());
        for (int i = 0; i < 50 && !sphereShown(); i++) {
            pause();
        }
        check(sphereShown(), "the Bloch sphere did not open");
        edt(() -> bench.change(device("Magnet 1"), device("Magnet 1").settings().turning(120)));
        click(device("Magnet 1").getFocusPoint(view.container()), 1);
        pause();
        screenshot("11-bloch-magnet");
        edt(() -> menuItem("Labs", 6).doClick());
        pause();
        click(device("Analyzer 2").getFocusPoint(view.container()), 1);
        edt(() -> bench.change(device("Magnet 1"), device("Magnet 1").settings().turning(60)));
        screenshot("12-bloch-joined");
        edt(() -> {
            view.container().selectAllItems(false);
            WireItem down = bench.wires().stream().filter(w -> w.port() == Port.DOWN).findFirst().orElseThrow();
            down.getLayer().selectItem(down, true);
        });
        screenshot("13-bloch-down");

        // The information pages share one dialog. Going back to a view must bring its own page back.
        BaseView fringes = shown(FringeView.class);
        BaseView sphere = shown(BlochView.class);
        info(view, "The Bench", "14-info-bench");
        info(fringes, "The Fringe Plot", "15-info-fringes");
        info(sphere, "The Bloch Sphere", "16-info-sphere");
        info(view, "The Bench", null);
        screenshot("17-info-buttons");

        // Every view offers a picture of itself.
        // The bench is last, because clicking an empty place there clears the selection.
        picture(sphere, sphere.getImageComponent(), new Point(20, 20), "18-image-sphere");
        edt(() -> ((FringeView) fringes).measure());
        picture(fringes, fringes.getImageComponent(), new Point(5, 5), "19-image-fringes");
        screenshot("19a-fringe-toolbar");
        picture(view, view.container().getComponent(), new Point(5, 5), "20-image-bench");

        // Save and open through the menu and the file dialogs.
        Setup saved = bench.setup();
        File file = new File("target/smoke-experiment.json").getAbsoluteFile();
        file.delete();
        fileDialog(1, file);
        check(file.exists(), "the experiment was not saved");
        edt(bench::clear);
        fileDialog(0, file);
        check(saved.equals(bench.setup()), "the experiment came back different");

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

    private static boolean sphereShown() throws Exception {
        boolean[] shown = new boolean[1];
        edt(() -> {
            for (JInternalFrame frame : Desktop.getInstance().getAllFrames()) {
                shown[0] |= frame instanceof BlochView && frame.isShowing();
            }
        });
        return shown[0];
    }

    private static <T extends BaseView> T shown(Class<T> type) throws Exception {
        List<T> found = new ArrayList<>();
        edt(() -> {
            for (JInternalFrame frame : Desktop.getInstance().getAllFrames()) {
                if (type.isInstance(frame)) {
                    frame.setVisible(true);
                    found.add(type.cast(frame));
                }
            }
        });
        check(found.size() == 1, "expected one " + type.getSimpleName());
        return found.get(0);
    }

    /** Clicks a view's information button and checks the page. */
    private static void info(BaseView from, String title, String picture) throws Exception {
        edt(() -> infoButton(from).doClick());
        pause();
        edt(() -> {
            List<JDialog> dialogs = new ArrayList<>();
            for (Window window : Window.getWindows()) {
                if (window instanceof JDialog dialog && dialog.isShowing()) {
                    dialogs.add(dialog);
                }
            }
            check(dialogs.size() == 1, "expected one dialog, found " + dialogs.size());
            JEditorPane page = page(dialogs.get(0).getContentPane());
            check(page.getText().contains(title), "the information is not about " + title);
            if (picture != null) {
                BufferedImage image = new BufferedImage(page.getWidth(), page.getHeight(), BufferedImage.TYPE_INT_RGB);
                page.paint(image.getGraphics());
                try {
                    ImageIO.write(image, "png", new File("target/" + picture + ".png"));
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }
        });
    }

    /** Right-clicks a view, looks for Save Image in the menu, and draws what it would save. */
    private static void picture(BaseView from, Component target, Point p, String name) throws Exception {
        edt(() -> {
            target.dispatchEvent(new MouseEvent(target, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    InputEvent.BUTTON3_DOWN_MASK, p.x, p.y, 1, true, MouseEvent.BUTTON3));
            javax.swing.JPopupMenu menu = from.getViewPopupMenu();
            check(menu.isVisible(), "no menu for " + name);
            check(java.util.Arrays.stream(menu.getComponents()).anyMatch(c -> c instanceof JMenuItem item
                    && item.getText().startsWith("Save Image")), "no Save Image for " + name);
            menu.setVisible(false);
            try {
                ImageIO.write(edu.cnu.mdi.graphics.GraphicsUtils.getComponentImage(from.getImageComponent(), 2),
                        "png", new File("target/" + name + ".png"));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        pause();
    }

    private static javax.swing.AbstractButton infoButton(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof javax.swing.AbstractButton button && button.getToolTipText() != null
                    && button.getToolTipText().toLowerCase().contains("info")) {
                return button;
            }
            javax.swing.AbstractButton found = child instanceof Container inside ? infoButton(inside) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static JEditorPane page(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof JEditorPane found) {
                return found;
            }
            JEditorPane found = child instanceof Container inside ? page(inside) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static JMenuItem menuItem(String menu, int index) {
        JMenuBar bar = app.getJMenuBar();
        for (int i = 0; i < bar.getMenuCount(); i++) {
            if (menu.equals(bar.getMenu(i).getText())) {
                return bar.getMenu(i).getItem(index);
            }
        }
        throw new AssertionError("no menu " + menu);
    }

    /** Picks an item of the File menu and answers its dialog with a file. */
    private static void fileDialog(int index, File file) throws Exception {
        SwingUtilities.invokeLater(() -> menuItem("File", index).doClick());
        pause();
        pause();
        edt(() -> {
            for (Window window : Window.getWindows()) {
                JFileChooser chooser = window.isShowing() ? chooser(window) : null;
                if (chooser != null) {
                    chooser.setSelectedFile(file);
                    chooser.approveSelection();
                    return;
                }
            }
            throw new AssertionError("no file dialog");
        });
        pause();
    }

    private static JFileChooser chooser(Container root) {
        for (Component child : root.getComponents()) {
            JFileChooser found = child instanceof JFileChooser chooser ? chooser
                    : child instanceof Container container ? chooser(container) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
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
            check(app.isShowing() && image.getRGB(app.getWidth() / 2, app.getHeight() / 2) != 0xff000000,
                    "nothing was drawn for " + name);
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
