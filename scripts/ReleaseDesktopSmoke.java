import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.swing.JButton;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import edu.cnu.mdi.desktop.Desktop;
import edu.cnu.mdi.mdi3D.panel.Panel3D;
import edu.cnu.mdi.spins.SpinsApp;
import edu.cnu.mdi.spins.view.BenchView;
import edu.cnu.mdi.spins.view.BlochView;
import edu.cnu.mdi.spins.view.FringeView;

/**
 * Desktop check loaded as a Java agent, so the packaged JAR starts normally. It
 * works through the labs and reads only what a student can see.
 */
public final class ReleaseDesktopSmoke {
    private static final String STARTUP = "startup";
    // The macOS release job retries this status once.
    private static final int STARTUP_TIMEOUT = 75;
    private static final int LABS = 11;

    private static String phase = STARTUP;
    private static SpinsApp app;
    private static BenchView bench;

    public static void premain(String args) {
        new Thread(ReleaseDesktopSmoke::verifyDownload, "Packaged app verification").start();
    }

    private static void verifyDownload() {
        try {
            await(() -> {
                app = Arrays.stream(Window.getWindows()).filter(SpinsApp.class::isInstance)
                        .map(SpinsApp.class::cast).findFirst().orElse(null);
                return app != null && app.isShowing();
            });
            await(() -> {
                bench = frame(BenchView.class);
                return bench != null && bench.isShowing() && bench.isMaximum() && says(bench, "Splitting a beam");
            });
            System.out.println("Startup passed: the bench is maximized and shows lab 1.");

            phase = "sending atoms";
            press(bench, "1000");
            await(() -> says(bench, "atoms sent, 0 not counted"));
            press(bench, "Reset counts");
            await(() -> says(bench, "No atoms sent"));
            System.out.println("Sending and resetting atoms passed.");

            phase = "labs";
            for (int lab = 1; lab <= LABS; lab++) {
                String title = openLab(lab);
                await(() -> says(bench, title));
            }
            check(edt(() -> labs().getItemCount()) == LABS, LABS + " labs");
            openLab(7);
            System.out.println("All " + LABS + " labs opened from the packaged app.");

            phase = "fringe plot";
            press(bench, "Fringe plot");
            await(() -> frame(FringeView.class).isShowing());
            press(frame(FringeView.class), "Measure");
            System.out.println("Fringe plot passed.");

            phase = "Bloch sphere";
            press(bench, "Bloch sphere");
            await(() -> frame(BlochView.class) != null && frame(BlochView.class).isShowing());
            BlochView sphere = edt(() -> frame(BlochView.class));
            Panel3D panel = edt(() -> find(sphere.getContentPane(), Panel3D.class).get(0));
            check(panel.isGLAvailable(), "OpenGL starts: " + panel.getGLInitError());
            await(() -> panel.getGLJPanel().isRealized());
            // Let the bench settle at its new size before aiming at the gun.
            Thread.sleep(1000);
            clickGun();
            await(() -> says(sphere, "Leaving the gun: 100.0% of the atoms, spin (1.00, 0.00, 0.00)"));
            Thread.sleep(500);
            check(edt(() -> colors(panel)) > 3, "The Bloch sphere is drawn");
            System.out.println("Bloch sphere passed: it is drawn and follows the selection.");

            phase = "application shutdown";
            edt(() -> {
                app.dispatchEvent(new WindowEvent(app, WindowEvent.WINDOW_CLOSING));
                return null;
            });
        } catch (Throwable e) {
            System.err.println("Desktop smoke test failed during " + phase);
            e.printStackTrace();
            Runtime.getRuntime().halt(STARTUP.equals(phase) && e instanceof TimeoutException ? STARTUP_TIMEOUT : 1);
        }
    }

    private static <T extends JInternalFrame> T frame(Class<T> type) {
        return Arrays.stream(Desktop.getInstance().getAllFrames()).filter(type::isInstance)
                .map(type::cast).findFirst().orElse(null);
    }

    private static JMenu labs() {
        for (int i = 0; i < app.getJMenuBar().getMenuCount(); i++) {
            if ("Labs".equals(app.getJMenuBar().getMenu(i).getText())) {
                return app.getJMenuBar().getMenu(i);
            }
        }
        throw new AssertionError("No Labs menu");
    }

    /** Returns the title, without its number. */
    private static String openLab(int number) throws Exception {
        return edt(() -> {
            labs().getItem(number - 1).doClick(0);
            return labs().getItem(number - 1).getText().replaceFirst("^\\d+\\. ", "");
        });
    }

    private static <T extends Component> List<T> find(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) {
                found.add(type.cast(child));
            } else if (child instanceof Container group) {
                found.addAll(find(group, type));
            }
        }
        return found;
    }

    private static boolean says(JInternalFrame view, String text) {
        return find(view.getContentPane(), JLabel.class).stream()
                .anyMatch(label -> label.isShowing() && label.getText() != null && label.getText().contains(text))
                || find(view.getContentPane(), JTextComponent.class).stream()
                        .anyMatch(area -> area.isShowing() && area.getText().contains(text));
    }

    private static void press(JInternalFrame view, String text) throws Exception {
        edt(() -> {
            JButton button = find(view.getContentPane(), JButton.class).stream()
                    .filter(candidate -> text.equals(candidate.getText())).findFirst().orElseThrow();
            check(button.isShowing() && button.isEnabled(), text + " enabled and visible");
            button.doClick(0);
            return null;
        });
    }

    /** Lab 7 has the gun at (2.5, 7). */
    private static void clickGun() throws Exception {
        edt(() -> {
            Component canvas = bench.getIContainer().getComponent();
            Point at = new Point();
            bench.getIContainer().worldToLocal(at, 2.5, 7);
            for (int id : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED }) {
                canvas.dispatchEvent(new MouseEvent(canvas, id, System.currentTimeMillis(),
                        id == MouseEvent.MOUSE_PRESSED ? InputEvent.BUTTON1_DOWN_MASK : 0, at.x, at.y, 1, false,
                        MouseEvent.BUTTON1));
            }
            return null;
        });
    }

    /** How many different colors a component shows. A blank one has 1. */
    private static long colors(Component component) {
        BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(),
                BufferedImage.TYPE_INT_RGB);
        component.paint(image.createGraphics());
        return Arrays.stream(image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()))
                .distinct().count();
    }

    private static <T> T edt(Callable<T> action) throws Exception {
        return edt(action, TimeUnit.SECONDS.toNanos(10));
    }

    private static <T> T edt(Callable<T> action, long nanos) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeLater(task);
        try {
            return task.get(nanos, TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            // Tells a slow machine from a program that is stuck.
            Thread.getAllStackTraces().forEach((thread, stack) -> {
                if (thread.getName().startsWith("AWT-EventQueue") || thread.getName().equals("main")) {
                    System.err.println(thread.getName() + " is at");
                    Arrays.stream(stack).limit(40).forEach(frame -> System.err.println("    " + frame));
                }
            });
            throw e;
        }
    }

    private static void await(Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
        do {
            // The window may be busy for a while, above all when a slow machine starts the program.
            if (edt(condition, Math.max(1, deadline - System.nanoTime()))) {
                return;
            }
            Thread.sleep(20);
        } while (System.nanoTime() < deadline);
        throw new TimeoutException("Timed out waiting for desktop state");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
