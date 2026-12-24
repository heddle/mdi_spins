package edu.cnu.mdi.spins.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Point;
import java.awt.event.MouseEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import edu.cnu.mdi.container.BaseToolHandler;
import edu.cnu.mdi.graphics.toolbar.BaseToolBar;
import edu.cnu.mdi.graphics.toolbar.GestureContext;
import edu.cnu.mdi.spins.model.Generator;
import edu.cnu.mdi.spins.model.SpinSystem;

class BenchViewTest {

    private static final double EPS = 1.0e-9;

    private BenchView view;
    private Bench bench;

    @BeforeEach
    void openView() throws Exception {
        onEdt(() -> {
            view = new BenchView();
            view.container().setBounds(0, 0, 1000, 650);
            view.container().setDirty(true);
            bench = view.bench();
        });
    }

    @Test
    void itStartsWithTheSimplestExperiment() throws Exception {
        onEdt(() -> {
            assertEquals(4, bench.devices().size());
            assertEquals(3, bench.wires().size());
            assertEquals(0.5, at("Counter 1"), EPS);
            assertEquals(0.5, at("Counter 2"), EPS);
            assertFalse(view.container().canUndo());
        });
    }

    @Test
    void draggingFromAnOutputConnectsAndUndoes() throws Exception {
        onEdt(() -> {
            bench.clear();
            DeviceItem counter = bench.place(Kind.COUNTER, 10, 3);
            Point start = device("Gun").getFocusPoint(view.container());

            drag(device("Gun"), output("Gun", Port.OUT), counter.getFocusPoint(view.container()));

            assertEquals(1, bench.wires().size());
            assertEquals(1, at("Counter 1"), EPS);
            assertEquals(start, device("Gun").getFocusPoint(view.container()), "the gun should not move");

            view.container().undo();
            assertEquals(0, bench.wires().size());
            view.container().redo();
            assertEquals(1, bench.wires().size());
        });
    }

    /** The arrows are in the middle of the white boxes, away from the edge where wires begin. */
    @Test
    void draggingFromAnArrowConnectsInsteadOfMoving() throws Exception {
        onEdt(() -> {
            for (SpinSystem system : SpinSystem.values()) {
                bench.setSystem(system);
                int outputs = device("Analyzer 1").ports().size();
                for (int i = 0; i < outputs; i++) {
                    bench.clear();
                    DeviceItem first = bench.place(Kind.ANALYZER, 6, 7);
                    DeviceItem second = bench.place(Kind.ANALYZER, 12, 7);
                    // An analyzer is 2.0 wide and 1.8 high, and its boxes start 64% across.
                    drag(first, pixel(6.64, 7.9 - 1.8 * (i + 0.5) / outputs), second.getFocusPoint(view.container()));
                    assertEquals(1, bench.wires().size());
                    assertEquals(first.ports().get(i), bench.wires().get(0).port());
                    assertEquals(6, first.getFocus().x, EPS);
                }
                bench.place(Kind.ANALYZER, 6, 3);
            }
        });
    }

    @Test
    void theConnectToolWiresByClickingAndMovesNothing() throws Exception {
        onEdt(() -> {
            bench.clear();
            DeviceItem first = bench.place(Kind.ANALYZER, 6, 7);
            DeviceItem second = bench.place(Kind.ANALYZER, 11, 7);
            DeviceItem counter = bench.place(Kind.COUNTER, 16, 7);
            view.connectTool().setSelected(true);

            // The bodies will do: the gun has one output and an analyzer's first is free.
            click(device("Gun"));
            click(first);
            click(first);
            click(second);
            // Then the next one that is free.
            click(first);
            click(second);
            assertEquals(3, bench.wires().size());
            assertEquals(Port.OUT, bench.wires().get(0).port());
            assertEquals(Port.UP, bench.wires().get(1).port());
            assertEquals(Port.DOWN, bench.wires().get(2).port());

            // A drag does it too.
            press(second.output(view.container(), Port.DOWN));
            mouse(MouseEvent.MOUSE_DRAGGED, pixel(14, 7));
            release(counter.getFocusPoint(view.container()));
            assertEquals(4, bench.wires().size());
            assertEquals(Port.DOWN, bench.wires().get(3).port());

            assertPosition(first, 6, 7);
            assertPosition(second, 11, 7);
            view.container().undo();
            assertEquals(3, bench.wires().size());
        });
    }

    @Test
    void theConnectToolExplainsWhatCannotBeWired() throws Exception {
        onEdt(() -> {
            ConnectTool tool = view.connectTool();
            tool.setSelected(true);
            Setup before = bench.setup();

            click(device("Counter 1"));
            click(device("Analyzer 1"));
            assertTrue(tool.hint().contains("loop"), tool.hint());
            click(device("Analyzer 1"));
            assertTrue(tool.hint().contains("all in use"), tool.hint());
            Point up = output("Analyzer 1", Port.UP);
            press(up);
            release(up);
            click(device("Gun"));
            assertTrue(tool.hint().contains("feed the gun"), tool.hint());
            // Clicking empty bench drops the wire.
            press(up);
            release(up);
            press(pixel(10, 1.5));
            release(pixel(10, 1.5));
            click(device("Analyzer 1"));
            assertEquals(before, bench.setup());

            // What was chosen can disappear before the wire is finished.
            DeviceItem spare = bench.place(Kind.MAGNET, 10, 11);
            click(spare);
            view.container().undo();
            click(device("Analyzer 1"));
            assertEquals(before, bench.setup());
        });
    }

    @Test
    void aCounterCanBeWiredOnwardLikeAnyDevice() throws Exception {
        onEdt(() -> {
            DeviceItem next = bench.place(Kind.ANALYZER, 18, 9);
            DeviceItem last = bench.place(Kind.COUNTER, 18, 3);
            view.connectTool().setSelected(true);
            click(device("Counter 1"));
            click(next);
            click(next);
            click(last);
            bench.change(next, next.settings().along("X"));

            assertEquals(0.5, at("Counter 1"), EPS);
            assertEquals(0.25, at("Counter 3"), EPS);
            bench.send(1000);
            assertEquals(1000, bench.tally().count("Counter 1") + bench.tally().count("Counter 2"));
            assertEquals(0, bench.tally().uncounted());
        });
    }

    @Test
    void aDeviceDroppedOnAWireIsInsertedInOneStep() throws Exception {
        onEdt(() -> {
            // The gaps between the analyzers are narrower than a counter.
            bench.clear();
            DeviceItem x1 = bench.place(Kind.ANALYZER, 13, 7);
            DeviceItem x2 = bench.place(Kind.ANALYZER, 16, 7);
            DeviceItem z = bench.place(Kind.ANALYZER, 19, 7);
            bench.connect(device("Gun"), Port.OUT, x1);
            bench.connect(x1, Port.UP, x2);
            WireItem wire = bench.connect(x2, Port.UP, z);
            bench.change(x1, x1.settings().along("X"));
            bench.change(x2, x2.settings().along("X"));
            Setup before = bench.setup();

            DeviceItem counter = bench.insert(Kind.COUNTER, 17.5, 7, wire);

            assertEquals(0.5, bench.probability(counter), EPS);
            assertEquals(List.of("Analyzer 2>Counter 1", "Counter 1>Analyzer 3"),
                    bench.wires().stream().filter(w -> w.from() == counter || w.to() == counter)
                            .map(w -> w.from().getDisplayName() + ">" + w.to().getDisplayName()).toList());
            for (DeviceItem other : bench.devices()) {
                assertFalse(other != counter && other.crowds(counter), other.getDisplayName());
            }
            Setup after = bench.setup();
            view.container().undo();
            assertEquals(before, bench.setup());
            view.container().redo();
            assertEquals(after, bench.setup());
        });
    }

    @Test
    void anythingFitsIntoAnyWireOfTheLabs() throws Exception {
        onEdt(() -> {
            for (Setup lab : Labs.load()) {
                for (Kind kind : List.of(Kind.ANALYZER, Kind.MAGNET, Kind.COUNTER)) {
                    for (int i = 0; i < lab.wires().size(); i++) {
                        bench.open("Open", lab);
                        Setup before = bench.setup();
                        WireItem wire = bench.wires().get(i);
                        DeviceItem a = wire.from();
                        DeviceItem b = wire.to();
                        DeviceItem item = bench.insert(kind, (a.getFocus().x + b.getFocus().x) / 2,
                                (a.getFocus().y + b.getFocus().y) / 2, wire);
                        String where = kind + " in wire " + i + " of " + lab.title();
                        for (DeviceItem other : bench.devices()) {
                            assertFalse(other != item && other.crowds(item), where + " by " + other.getDisplayName());
                        }
                        assertEquals(lab.wires().size() + 1, bench.wires().size(), where);
                        view.container().undo();
                        assertEquals(before, bench.setup(), where);
                    }
                }
            }
        });
    }

    @Test
    void thePointerComesBackWhenTheConnectToolIsTurnedOff() throws Exception {
        onEdt(() -> {
            view.connectTool().setSelected(true);
            view.connectTool().turnOff();
            assertFalse(view.connectTool().isSelected());

            press(pixel(8, 7));
            mouse(MouseEvent.MOUSE_DRAGGED, pixel(8.5, 8));
            mouse(MouseEvent.MOUSE_DRAGGED, pixel(8, 9));
            release(pixel(8, 9));
            assertPosition(device("Analyzer 1"), 8, 9);
        });
    }

    @Test
    void changingToSu3AndBackKeepsBothKindsOfSetting() throws Exception {
        onEdt(() -> {
            DeviceItem analyzer = device("Analyzer 1");
            bench.change(analyzer, analyzer.settings().along("X"));
            bench.setSystem(SpinSystem.SU3);
            assertEquals("\u03bb3", analyzer.settings().symbol(bench.system()));
            analyzer.doubleClicked(null);
            assertEquals("\u03bb4", analyzer.settings().symbol(bench.system()));
            assertNull(bench.problem());

            select(device("Gun"));
            view.settings().source.setSelectedItem(Source.UP);
            assertEquals(Generator.values().length - 1, view.settings().generator.getItemCount());
            view.settings().generator.setSelectedItem(Generator.LAMBDA_1);
            // Lambda 1 up into lambda 4: a quarter up, a quarter down, and half in the middle.
            assertEquals(0.25, at("Counter 1"), EPS);
            assertEquals(0.5, bench.prediction().lost(), EPS);

            bench.setSystem(SpinSystem.SPIN_HALF);
            assertEquals("X", analyzer.settings().symbol(bench.system()));
        });
    }

    @Test
    void typingAStateChangesTheGunAtOnce() throws Exception {
        onEdt(() -> {
            select(device("Gun"));
            SettingsPanel panel = view.settings();
            panel.source.setSelectedItem(Source.USER);
            assertEquals(1, at("Counter 1"), EPS);

            panel.amplitudes.get(0).setText("sqrt(3)");
            panel.amplitudes.get(1).setText("i");
            assertEquals(0.75, at("Counter 1"), EPS);
            // Half-typed, the last state that could be read stays.
            panel.amplitudes.get(1).setText("i/");
            assertEquals(0.75, at("Counter 1"), EPS);
            bench.send(10);
            assertEquals("i/", panel.amplitudes.get(1).getText());

            // In the x basis, equal amplitudes make spin up along z.
            panel.amplitudes.get(0).setText("1");
            panel.amplitudes.get(1).setText("1");
            panel.basis.setSelectedItem("X");
            assertEquals(1, at("Counter 1"), EPS);

            panel.amplitudes.get(0).setText("0");
            panel.amplitudes.get(1).setText("0");
            assertTrue(bench.problem().contains("all zero"), bench.problem());
            bench.setSystem(SpinSystem.SU3);
            panel.amplitudes.get(2).setText("1");
            assertNull(bench.problem());
        });
    }

    @Test
    void draggingTheBodySnapsToTheGridAndUndoes() throws Exception {
        onEdt(() -> {
            DeviceItem analyzer = device("Analyzer 1");

            drag(analyzer, pixel(8, 7), pixel(9.1, 3.8));
            assertPosition(analyzer, 9, 4);
            drag(analyzer, pixel(9, 4), pixel(-50, 90));
            assertPosition(analyzer, 1, 12);

            view.container().undo();
            view.container().undo();
            assertPosition(analyzer, 8, 7);
            assertEquals(3, bench.wires().size());
        });
    }

    @Test
    void anotherWireFromAnOutputReplacesTheFirstInOneStep() throws Exception {
        onEdt(() -> {
            bench.connect(device("Analyzer 1"), Port.UP, device("Counter 2"));
            assertEquals(3, bench.wires().size());
            assertEquals(1, at("Counter 2"), EPS);

            view.container().undo();
            assertEquals(3, bench.wires().size());
            assertEquals(0.5, at("Counter 1"), EPS);
        });
    }

    @Test
    void wiresCannotCloseALoopOrFeedTheGun() throws Exception {
        onEdt(() -> {
            DeviceItem a = bench.place(Kind.MAGNET, 5, 3);
            DeviceItem b = bench.place(Kind.MAGNET, 10, 3);

            assertNotNull(bench.connect(a, Port.OUT, b));
            assertNull(bench.connect(b, Port.OUT, a));
            assertNull(bench.connect(a, Port.OUT, a));
            assertNull(bench.connect(b, Port.OUT, device("Gun")));
        });
    }

    @Test
    void deletingADeviceTakesItsWiresAndUndoBringsThemBack() throws Exception {
        onEdt(() -> {
            select(device("Analyzer 1"));
            view.container().deleteSelectedItemsUndoably();
            assertEquals(0, bench.wires().size());
            assertEquals(1, bench.prediction().lost(), EPS);

            view.container().undo();
            assertEquals(3, bench.wires().size());
            assertEquals(0.5, at("Counter 1"), EPS);
        });
    }

    @Test
    void aWireCanBeSelectedAndDeleted() throws Exception {
        onEdt(() -> {
            WireItem wire = bench.wires().get(0);
            Point middle = pixel(5.45, 7);
            assertEquals(wire, view.container().getItemAtPoint(middle));

            view.container().getConnectionLayer().selectItem(wire, true);
            view.container().deleteSelectedItemsUndoably();
            assertEquals(2, bench.wires().size());

            view.container().undo();
            assertEquals(3, bench.wires().size());
        });
    }

    @Test
    void theGunCannotBeDeletedAndClearCanBeUndone() throws Exception {
        onEdt(() -> {
            bench.clear();
            assertEquals(1, bench.devices().size());
            assertEquals(Kind.GUN, bench.devices().get(0).kind());

            view.container().undo();
            assertEquals(4, bench.devices().size());
            assertEquals(3, bench.wires().size());
        });
    }

    @Test
    void changingTheAtomKeepsTheMiddleWireForLater() throws Exception {
        onEdt(() -> {
            bench.setSystem(SpinSystem.SPIN_ONE);
            assertEquals(1 / 3.0, at("Counter 1"), EPS);
            assertEquals(1 / 3.0, at("Counter 2"), EPS);
            bench.connect(device("Analyzer 1"), Port.MIDDLE, bench.place(Kind.COUNTER, 13.5, 7));
            assertEquals(1 / 3.0, at("Counter 3"), EPS);

            bench.setSystem(SpinSystem.SPIN_HALF);
            assertEquals(3, bench.wires().size());
            assertEquals(0.5, at("Counter 2"), EPS);

            view.container().undo();
            assertEquals(SpinSystem.SPIN_ONE, bench.system());
            assertEquals(4, bench.wires().size());
        });
    }

    @Test
    void thePanelChangesTheSelectedDevice() throws Exception {
        onEdt(() -> {
            SettingsPanel panel = view.settings();
            select(device("Gun"));
            panel.source.setSelectedItem(Source.UP);
            assertEquals(1, at("Counter 1"), EPS);

            select(device("Analyzer 1"));
            panel.axis.setSelectedItem("X");
            assertEquals(0.5, at("Counter 1"), EPS);
            panel.theta.setValue(60.0);
            assertEquals(0.75, at("Counter 1"), EPS);
            assertEquals("Other", panel.axis.getSelectedItem());

            view.container().undo();
            assertEquals("X", device("Analyzer 1").settings().axis());
            assertEquals("X", panel.axis.getSelectedItem());
        });
    }

    @Test
    void aSweepOfTheSliderIsOneEdit() throws Exception {
        onEdt(() -> {
            DeviceItem magnet = bench.place(Kind.MAGNET, 5, 3);
            SettingsPanel panel = view.settings();

            panel.slider.setValueIsAdjusting(true);
            panel.slider.setValue(200);
            panel.slider.setValue(300);
            assertEquals(300, magnet.settings().turn(), EPS);
            panel.slider.setValueIsAdjusting(false);

            view.container().undo();
            assertEquals(90, magnet.settings().turn(), EPS);
            assertEquals(5, bench.devices().size());
        });
    }

    /** An interferometer with a magnet in one arm, and then one that cannot work. */
    @Test
    void anInterferometerWorksUntilItsBeamsOverlap() throws Exception {
        onEdt(() -> {
            bench.clear();
            DeviceItem gun = device("Gun");
            bench.change(gun, gun.settings().from(Source.UP).along("X"));
            DeviceItem split = bench.place(Kind.ANALYZER, 6, 7);
            DeviceItem magnet = bench.place(Kind.MAGNET, 9, 9);
            DeviceItem end = bench.place(Kind.ANALYZER, 12, 7);
            DeviceItem plus = bench.place(Kind.COUNTER, 16, 9);
            bench.change(end, end.settings().along("X"));
            bench.change(magnet, magnet.settings().turning(360));
            bench.connect(gun, Port.OUT, split);
            bench.connect(split, Port.UP, magnet);
            bench.connect(magnet, Port.OUT, end);
            bench.connect(split, Port.DOWN, end);
            bench.connect(end, Port.UP, plus);
            assertEquals(0, at("Counter 1"), EPS);
            bench.change(magnet, magnet.settings().turning(720));
            assertEquals(1, at("Counter 1"), EPS);
            bench.change(split, split.settings().watching(true));
            assertEquals(0.5, at("Counter 1"), EPS);
            bench.change(split, split.settings().watching(false));

            bench.change(magnet, magnet.settings().along("X").turning(90));
            assertNull(bench.prediction());
            assertTrue(bench.problem().contains("Analyzer 2"));
            assertTrue(Double.isNaN(bench.probability(plus)));
        });
    }

    @Test
    void atomsAreCountedUntilTheExperimentChanges() throws Exception {
        onEdt(() -> {
            bench.send(1000);
            assertEquals(1000, bench.tally().sent());
            assertEquals(1000, bench.tally().count("Counter 1") + bench.tally().count("Counter 2"));

            // Moving a device changes nothing that matters.
            drag(device("Analyzer 1"), pixel(8, 7), pixel(8, 5));
            assertEquals(1000, bench.tally().sent());

            select(device("Gun"));
            view.settings().source.setSelectedItem(Source.UNKNOWN_1);
            assertEquals(0, bench.tally().sent());
        });
    }

    @Test
    void aWatchedAnalyzerShowsWhereTheLastAtomWent() throws Exception {
        onEdt(() -> {
            DeviceItem analyzer = device("Analyzer 1");
            bench.send(1);
            assertNull(bench.lastSeen(analyzer));

            bench.change(analyzer, analyzer.settings().watching(true));
            bench.send(1);
            Port seen = bench.lastSeen(analyzer);
            assertEquals(1, bench.tally().count(seen == Port.UP ? "Counter 1" : "Counter 2"));
        });
    }

    @Test
    void theFringePlotKeepsMeasurementsWhileOnlyItsMagnetTurns() throws Exception {
        onEdt(() -> {
            FringeView plot = view.createFringeView();
            assertFalse(plot.measure.isEnabled());
            assertTrue(plot.note.getText().contains("magnet"));

            DeviceItem magnet = bench.place(Kind.MAGNET, 5, 5);
            bench.connect(device("Gun"), Port.OUT, magnet);
            bench.connect(magnet, Port.OUT, device("Analyzer 1"));
            assertEquals(145, plot.points()[0]);
            plot.measure();
            assertEquals(37, plot.points()[1]);

            bench.change(magnet, magnet.settings().turning(200));
            assertEquals(37, plot.points()[1]);
            plot.counter.setSelectedItem("Counter 2");
            assertEquals(37, plot.points()[1]);
            bench.showTheory(false);
            assertEquals(0, plot.points()[0]);
            assertEquals(37, plot.points()[1]);

            bench.change(magnet, magnet.settings().along("X"));
            assertEquals(0, plot.points()[1]);
            select(magnet);
            view.container().deleteSelectedItemsUndoably();
            assertFalse(plot.measure.isEnabled());
        });
    }

    // ----------------------------------------------------------------- helpers

    private DeviceItem device(String name) {
        return bench.devices().stream().filter(d -> d.getDisplayName().equals(name)).findFirst().orElseThrow();
    }

    private void click(DeviceItem device) {
        press(device.getFocusPoint(view.container()));
        release(device.getFocusPoint(view.container()));
    }

    private void press(Point p) {
        mouse(MouseEvent.MOUSE_PRESSED, p);
    }

    private void release(Point p) {
        mouse(MouseEvent.MOUSE_RELEASED, p);
    }

    /** Sends the canvas a real event, so it goes to whichever tool is on. */
    private void mouse(int id, Point p) {
        java.awt.Component canvas = view.container().getComponent();
        canvas.dispatchEvent(new MouseEvent(canvas, id, System.currentTimeMillis(),
                id == MouseEvent.MOUSE_RELEASED ? 0 : MouseEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false,
                MouseEvent.BUTTON1));
    }

    private double at(String counter) {
        return bench.probability(device(counter));
    }

    private void select(DeviceItem item) {
        view.container().selectAllItems(false);
        item.getLayer().selectItem(item, true);
    }

    private Point pixel(double x, double y) {
        Point point = new Point();
        view.container().worldToLocal(point, x, y);
        return point;
    }

    private Point output(String device, Port port) {
        return device(device).output(view.container(), port);
    }

    private static void assertPosition(DeviceItem item, double x, double y) {
        assertEquals(x, item.getFocus().x, EPS, "x");
        assertEquals(y, item.getFocus().y, EPS, "y");
    }

    private void drag(DeviceItem item, Point from, Point to) {
        BaseToolHandler handler = new BaseToolHandler(view.container());
        BaseToolBar bar = new BaseToolBar(view.container().getComponent(), handler, 0L);
        handler.beginDragObject(context(bar, item, from, MouseEvent.MOUSE_PRESSED));
        handler.dragObjectBy(context(bar, item, to, MouseEvent.MOUSE_DRAGGED), to.x - from.x, to.y - from.y);
        handler.endDragObject(context(bar, item, to, MouseEvent.MOUSE_RELEASED));
    }

    private GestureContext context(BaseToolBar bar, DeviceItem item, Point at, int id) {
        MouseEvent event = new MouseEvent(view.container().getComponent(), id, 0, MouseEvent.BUTTON1_DOWN_MASK,
                at.x, at.y, 1, false, MouseEvent.BUTTON1);
        return new GestureContext(bar, view.container().getComponent(), item, at, event);
    }

    private static void onEdt(Runnable action) throws InterruptedException, InvocationTargetException {
        SwingUtilities.invokeAndWait(action);
    }
}
