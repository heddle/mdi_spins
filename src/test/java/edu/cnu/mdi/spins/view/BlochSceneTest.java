package edu.cnu.mdi.spins.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import edu.cnu.mdi.spins.model.Direction;
import edu.cnu.mdi.spins.view.BlochScene.Point;

class BlochSceneTest {

    private static final double EPS = 1.0e-9;

    private final List<Setup> labs = Labs.load();
    private Bench bench;

    @BeforeEach
    void openView() throws Exception {
        SwingUtilities.invokeAndWait(() -> bench = new BenchView().bench());
    }

    @Test
    void aMagnetsPathRunsFromTheOldSpinToTheNew() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open(6);
            DeviceItem magnet = device("Magnet 1");
            for (double theta : new double[] { 20, 90, 130 }) {
                for (double turn : new double[] { 0, 3, 90, 250, 470 }) {
                    bench.change(magnet, magnet.settings().along(theta, 70).turning(turn));
                    BlochScene scene = scene("Magnet 1");
                    assertPoint(scene.before(), scene.path().get(0));
                    assertPoint(scene.spin(), scene.path().get(scene.path().size() - 1));
                }
            }
            bench.change(magnet, magnet.settings().along("Y").turning(360));
            assertTrue(scene("Magnet 1").caption().contains("changed sign"));
        });
    }

    @Test
    void aFullTurnInOneArmReversesTheJoinedSpin() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open(7);
            assertPoint(new Point(1, 0, 0), scene("Gun").spin());
            assertPoint(new Point(-1, 0, 0), scene("Analyzer 2").spin());
            assertTrue(scene("Magnet 1").caption().contains("does not move"));

            bench.change(device("Analyzer 1"), device("Analyzer 1").settings().watching(true));
            assertPoint(new Point(0, 0, 0), scene("Analyzer 2").spin());
            assertTrue(scene("Analyzer 2").caption().contains("unpolarized"));
        });
    }

    @Test
    void aWireShowsItsOwnBeam() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open(4);
            WireItem up = bench.wires().stream().filter(w -> w.port() == Port.UP).findFirst().orElseThrow();
            assertPoint(Point.of(Direction.X), BlochScene.of(bench, up).spin());
            assertTrue(BlochScene.of(bench, up).caption().contains("50.0%"));
        });
    }

    @Test
    void nothingIsGivenAwayWhileTheTheoryIsHidden() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open(8);
            BlochScene hidden = scene("Gun");
            assertNull(hidden.spin());
            assertTrue(hidden.caption().contains("Show theory"));
            bench.showTheory(true);
            assertNotNull(scene("Gun").spin());

            open(9);
            assertNull(scene("Gun").spin());
            assertTrue(scene("Gun").caption().contains("only for spin 1/2"));
        });
    }

    @Test
    void theViewFollowsTheSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open(7);
            BlochView view = new BlochView(bench);
            assertNull(view.scene().spin());
            device("Gun").getLayer().selectItem(device("Gun"), true);
            assertPoint(new Point(1, 0, 0), view.scene().spin());
            assertFalse(view.scene().caption().isEmpty());
        });
    }

    @Test
    void aKeptDeviceStaysOnShowUntilItLeavesTheBench() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open(7);
            BlochView view = new BlochView(bench);
            DeviceItem analyzer = device("Analyzer 2");
            DeviceItem magnet = device("Magnet 1");
            analyzer.getLayer().selectItem(analyzer, true);
            view.keep.doClick();
            analyzer.getLayer().selectItem(analyzer, false);
            magnet.getLayer().selectItem(magnet, true);
            bench.change(magnet, magnet.settings().turning(720));
            assertPoint(new Point(1, 0, 0), view.scene().spin());
            assertTrue(view.scene().caption().contains("Analyzer 2"));

            open(1);
            assertFalse(view.keep.isSelected());
            assertNull(view.scene().spin());
        });
    }

    private void open(int lab) {
        bench.open("Open Lab", labs.get(lab - 1));
    }

    private BlochScene scene(String name) {
        return BlochScene.of(bench, device(name));
    }

    private DeviceItem device(String name) {
        return bench.devices().stream().filter(d -> d.getDisplayName().equals(name)).findFirst().orElseThrow();
    }

    private static void assertPoint(Point expected, Point actual) {
        assertEquals(expected.x(), actual.x(), EPS);
        assertEquals(expected.y(), actual.y(), EPS);
        assertEquals(expected.z(), actual.z(), EPS);
    }
}
