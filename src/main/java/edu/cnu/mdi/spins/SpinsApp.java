package edu.cnu.mdi.spins;

import java.beans.PropertyVetoException;

import javax.swing.SwingUtilities;

import edu.cnu.mdi.app.BaseMDIApplication;
import edu.cnu.mdi.spins.view.BenchView;
import edu.cnu.mdi.util.PropertyUtils;

/** MDI Spins: Stern-Gerlach experiments built from devices on a bench. */
public final class SpinsApp extends BaseMDIApplication {

    public SpinsApp(Object... keyVals) {
        super(keyVals);
    }

    @Override
    protected void addInitialViews() {
        BenchView bench = new BenchView();
        // There is one view so far, so let it fill the window once both are laid out.
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> {
            try {
                bench.setMaximum(true);
            } catch (PropertyVetoException e) {
                // It stays at its own size, which still works.
            }
        }));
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
