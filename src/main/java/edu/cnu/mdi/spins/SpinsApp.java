package edu.cnu.mdi.spins;

import java.beans.PropertyVetoException;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import edu.cnu.mdi.app.BaseMDIApplication;
import edu.cnu.mdi.desktop.Desktop;
import edu.cnu.mdi.spins.view.BenchView;
import edu.cnu.mdi.spins.view.FringeView;
import edu.cnu.mdi.ui.menu.MenuManager;
import edu.cnu.mdi.util.PropertyUtils;

/** MDI Spins: Stern-Gerlach experiments built from devices on a bench. */
public final class SpinsApp extends BaseMDIApplication {

    private BenchView bench;
    private FringeView fringes;

    public SpinsApp(Object... keyVals) {
        super(keyVals);
    }

    @Override
    protected void addInitialViews() {
        bench = new BenchView();
        fringes = bench.createFringeView();
        bench.setPlotOpener(this::showFringes);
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

    /** Puts the plot beside the bench. */
    private void showFringes() {
        if (!fringes.isVisible()) {
            maximizeBench(false);
            int width = Desktop.getInstance().getWidth();
            int height = Desktop.getInstance().getHeight();
            int split = (int) (width * 0.6);
            bench.setBounds(0, 0, split, height);
            fringes.setBounds(split, 0, width - split, height * 2 / 3);
        }
        fringes.setVisible(true);
        fringes.toFront();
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
