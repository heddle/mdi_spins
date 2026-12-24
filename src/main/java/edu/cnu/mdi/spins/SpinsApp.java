package edu.cnu.mdi.spins;

import java.awt.Cursor;
import java.beans.PropertyVetoException;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import com.jogamp.opengl.GLProfile;

import edu.cnu.mdi.app.BaseMDIApplication;
import edu.cnu.mdi.desktop.Desktop;
import edu.cnu.mdi.spins.view.BenchView;
import edu.cnu.mdi.spins.view.BlochView;
import edu.cnu.mdi.spins.view.FringeView;
import edu.cnu.mdi.ui.menu.MenuManager;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.BaseView;

/** MDI Spins: Stern-Gerlach experiments built from devices on a bench. */
public final class SpinsApp extends BaseMDIApplication {

    private BenchView bench;
    private FringeView fringes;
    private BlochView sphere;
    private boolean startingOpenGL;

    public SpinsApp(Object... keyVals) {
        super(keyVals);
    }

    @Override
    protected void addInitialViews() {
        bench = new BenchView();
        fringes = bench.createFringeView();
        bench.setPlotOpener(() -> showBeside(fringes, 0));
        bench.setSphereOpener(this::showSphere);
        JMenu file = MenuManager.getInstance().getFileMenu();
        int place = 0;
        for (JMenuItem item : bench.fileItems()) {
            file.insert(item, place++);
        }
        file.insertSeparator(place);
        MenuManager.getInstance().addMenu(bench.labsMenu());
        // The bench fills the window until the plot is wanted.
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> maximizeBench(true)));
    }

    /**
     * Shows the Bloch sphere, starting OpenGL the first time. That must not happen
     * on the Swing thread: on macOS it needs the system's main thread, which may
     * itself be waiting for Swing, and then both would wait forever.
     */
    private void showSphere() {
        if (sphere != null) {
            showBeside(sphere, 1);
        } else if (!startingOpenGL) {
            startingOpenGL = true;
            setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            Thread starter = new Thread(() -> {
                try {
                    GLProfile.initSingleton();
                } catch (RuntimeException | LinkageError e) {
                    // The view says that OpenGL is missing.
                } finally {
                    SwingUtilities.invokeLater(this::openSphere);
                }
            }, "OpenGL start");
            starter.setDaemon(true);
            starter.start();
        }
    }

    private void openSphere() {
        startingOpenGL = false;
        setCursor(null);
        sphere = bench.createBlochView();
        showBeside(sphere, 1);
    }

    /** Shows a view in the top (0) or bottom (1) half of the space beside the bench. */
    private void showBeside(BaseView view, int half) {
        if (!view.isVisible()) {
            int width = Desktop.getInstance().getWidth();
            int height = Desktop.getInstance().getHeight();
            int split = (int) (width * 0.6);
            if (bench.isMaximum()) {
                maximizeBench(false);
                bench.setBounds(0, 0, split, height);
            }
            view.setBounds(split, half * height / 2, width - split, height / 2);
        }
        view.setVisible(true);
        view.toFront();
    }

    private void maximizeBench(boolean maximum) {
        try {
            bench.setMaximum(maximum);
        } catch (PropertyVetoException e) {
            // It stays at its own size, which still works.
        }
    }

    @Override
    protected boolean exitOnClose() {
        return true;
    }

    public static void main(String[] args) {
        BaseMDIApplication.launch(() -> new SpinsApp(
                PropertyUtils.TITLE, "MDI Spins",
                PropertyUtils.FRACTION, 0.9));
    }
}
