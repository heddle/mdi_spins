package edu.cnu.mdi.spins.view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.cnu.mdi.spins.model.Generator;

class SetupTest {

    private static final double EPS = 1.0e-9;
    private static final int UNKNOWN = 7;

    private final List<Setup> labs = Labs.load();
    private BenchView view;
    private Bench bench;

    @BeforeEach
    void openView() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view = new BenchView();
            bench = view.bench();
        });
    }

    @Test
    void theLabsGiveTheSharesTheirNotesPromise() throws Exception {
        double[][] expected = {
                { 0.5, 0.5 }, { 0.5, 0 }, { 0.5, 0.5 }, { 0.25, 0.25 }, { 1, 0 }, { 0.75, 0.25 }, { 0, 1 },
                null, { 1 / 3.0, 1 / 3.0, 1 / 3.0 }, { 1, 0, 0 },
                { 1 / 6.0, 0, 1 / 6.0 } };
        assertEquals(expected.length, labs.size());
        SwingUtilities.invokeAndWait(() -> {
            for (int i = 0; i < expected.length; i++) {
                bench.open("Open Lab", labs.get(i));
                assertEquals(labs.get(i).title(), bench.title());
                assertFalse(bench.notes().isEmpty());
                assertEquals(null, bench.problem(), bench.title());
                assertEquals(i != UNKNOWN, bench.theoryShown());
                if (expected[i] != null) {
                    assertArrayEquals(expected[i], shares(), EPS, bench.title());
                }
            }
        });
    }

    @Test
    void theChangesTheNotesSuggestDoWhatTheySay() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            bench.open("Open Lab", labs.get(2));
            for (double theta : new double[] { 30, 60, 120 }) {
                bench.change(device("Analyzer 1"), device("Analyzer 1").settings().along(theta, 0));
                assertEquals(Math.pow(Math.cos(Math.toRadians(theta / 2)), 2), shares()[0], EPS);
            }
            bench.open("Open Lab", labs.get(4));
            bench.change(device("Analyzer 1"), device("Analyzer 1").settings().watching(true));
            assertArrayEquals(new double[] { 0.5, 0.5 }, shares(), EPS);

            bench.open("Open Lab", labs.get(5));
            bench.change(device("Magnet 1"), device("Magnet 1").settings().turning(180));
            assertArrayEquals(new double[] { 0, 1 }, shares(), EPS);
            bench.change(device("Magnet 1"), device("Magnet 1").settings().turning(360));
            assertArrayEquals(new double[] { 1, 0 }, shares(), EPS);
            bench.change(device("Magnet 1"), device("Magnet 1").settings().along("Z").turning(100));
            assertArrayEquals(new double[] { 1, 0 }, shares(), EPS);

            bench.open("Open Lab", labs.get(6));
            bench.change(device("Magnet 1"), device("Magnet 1").settings().turning(720));
            assertArrayEquals(new double[] { 1, 0 }, shares(), EPS);

            bench.open("Open Lab", labs.get(8));
            bench.change(device("Gun"), device("Gun").settings().along("X").from(Source.UP));
            assertArrayEquals(new double[] { 0.25, 0.5, 0.25 }, shares(), EPS);

            bench.open("Open Lab", labs.get(9));
            view.container().selectAllItems(false);
            WireItem middle = bench.wires().stream().filter(w -> w.port() == Port.MIDDLE
                    && w.to().kind() == Kind.ANALYZER).findFirst().orElseThrow();
            view.container().getConnectionLayer().selectItem(middle, true);
            view.container().deleteSelectedItemsUndoably();
            assertArrayEquals(new double[] { 0.25, 0, 0.25 }, shares(), EPS);
            assertEquals(0.5, bench.prediction().lost(), EPS);

            bench.open("Open Lab", labs.get(10));
            DeviceItem second = device("Analyzer 2");
            bench.change(second, second.settings().with(Generator.LAMBDA_4));
            assertArrayEquals(new double[] { 1 / 6.0, 0, 1 / 6.0 }, shares(), EPS);
            bench.change(second, second.settings().with(Generator.LAMBDA_6));
            assertArrayEquals(new double[] { 0, 1 / 3.0, 0 }, shares(), EPS);
            bench.change(second, second.settings().with(Generator.LAMBDA_8));
            assertArrayEquals(new double[] { 1 / 3.0, 0, 0 }, shares(), EPS);
        });
    }

    @Test
    void aGunCannotMakeTheTopStateOfLambdaEight(@TempDir Path folder) throws Exception {
        Path good = folder.resolve("good.json");
        labs.get(10).write(good);
        refuse(folder, change(Files.readString(good), "\"source\": \"RANDOM\"",
                "\"source\": \"UP\", \"generator\": \"LAMBDA_8\""), "top state");
    }

    @Test
    void openingCanBeUndoneInOneStep() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            bench.place(Kind.MAGNET, 10, 2);
            Setup before = bench.setup();
            bench.send(50);

            bench.open("Open Lab", labs.get(9));
            assertEquals(0, bench.tally().sent());
            Setup after = bench.setup();
            assertEquals(labs.get(9), after);

            view.container().undo();
            assertEquals(before, bench.setup());
            view.container().redo();
            assertEquals(after, bench.setup());

            bench.open("Open Lab", labs.get(UNKNOWN));
            view.container().undo();
            assertTrue(bench.theoryShown());
        });
    }

    @Test
    void everyLabSurvivesSavingAndOpening(@TempDir Path folder) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Setup lab : labs) {
                bench.open("Open Lab", lab);
                try {
                    Path file = folder.resolve("saved.json");
                    bench.setup().write(file);
                    bench.clear();
                    assertEquals(1, bench.devices().size());
                    assertEquals("", bench.notes());
                    view.openFile(file);
                } catch (IOException e) {
                    throw new AssertionError(e);
                }
                assertEquals(lab, bench.setup());
            }
        });
    }

    @Test
    void aUserStateIsSavedAsItWasTyped(@TempDir Path folder) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(1, bench.setup().version());
            DeviceItem gun = device("Gun");
            bench.change(gun, gun.settings().from(Source.USER)
                    .with(new UserState("X", List.of("sqrt(3)/2", "i/2", "0"))));
            // Earlier versions must refuse it, not open it as something else.
            assertEquals(2, bench.setup().version());
        });
        Setup before = bench.setup();
        Path file = folder.resolve("user.json");
        before.write(file);
        String json = Files.readString(file);
        SwingUtilities.invokeAndWait(() -> {
            bench.clear();
            try {
                view.openFile(file);
            } catch (IOException e) {
                throw new AssertionError(e);
            }
            assertEquals(before, bench.setup());
            view.container().clearUndoHistory();
        });
        refuse(folder, change(json, "\"i/2\"", "\"what\""), "cannot be read");
        refuse(folder, change(json, "\"i/2\"", "null"), "cannot be read");
        refuse(folder, change(json, "\"basis\": \"X\"", "\"basis\": \"Q\""), "cannot be read");
    }

    @Test
    void badFilesAreRefusedAndLeaveTheBenchAlone(@TempDir Path folder) throws Exception {
        Path good = folder.resolve("good.json");
        labs.get(1).write(good);
        String json = Files.readString(good);
        refuse(folder, "", "not a saved");
        refuse(folder, "not json", "not a saved");
        refuse(folder, "{}", "not a saved");
        refuse(folder, change(json, "\"version\": 1", "\"version\": 3"), "newer");
        refuse(folder, change(json, "SPIN_HALF", "SPIN_TWO"), "kind of atom");
        refuse(folder, change(json, "\"name\": \"Counter 2\"", "\"name\": \"Counter 1\""), "Two devices");
        refuse(folder, change(json, "\"kind\": \"GUN\"", "\"kind\": \"COUNTER\""), "exactly one gun");
        refuse(folder, change(json, "\"theta\": 0.0", "\"theta\": 200"), "out of range");
        refuse(folder, change(json, "\"to\": \"Counter 1\"", "\"to\": \"Counter 7\""), "does not join");
        refuse(folder, change(json, "\"to\": \"Counter 1\"", "\"to\": \"Gun\""), "enters the gun");
        refuse(folder, change(json, "\"to\": \"Counter 1\"", "\"to\": \"Analyzer 1\""), "loop");
        refuse(folder, change(json, "\"output\": \"DOWN\"", "\"output\": \"UP\""), "same output");
        refuse(folder, change(json, "\"output\": \"DOWN\"", "\"output\": \"MIDDLE\""), "does not have the output");
    }

    @Test
    void finalCountersAndBeamStopsAccountForEveryAtom() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Setup lab : labs) {
                bench.open("Open Lab", lab);
                bench.showTheory(true);
                assertEverythingAddsUp(lab.title());
            }
            // The last lab, whose stops are not all alike.
            DeviceItem first = device("Analyzer 1");
            assertEquals(List.of(Port.MIDDLE, Port.DOWN), bench.stops(first));
            assertEquals(1 / 3.0, bench.stopTheory(first, Port.MIDDLE), EPS);
            assertEquals(1 / 3.0, bench.stopTheory(first, Port.DOWN), EPS);
            // Nothing leaves by the middle at lambda 8, and the stop says so.
            bench.change(first, first.settings().with(Generator.LAMBDA_8));
            assertEquals(0, bench.stopTheory(first, Port.MIDDLE), EPS);
            assertEquals("(0.0%)", first.stopText(Port.MIDDLE));

            // A counter on the way counts atoms that end somewhere else.
            bench.open("Open Lab", labs.get(1));
            WireItem wire = bench.wires().stream().filter(w -> w.from() == device("Analyzer 1")).findFirst()
                    .orElseThrow();
            DeviceItem way = bench.insert(Kind.COUNTER, 9, 7, wire);
            assertEquals(List.of(), bench.stops(way));
            assertEquals(0.5, bench.probability(way), EPS);
            assertEverythingAddsUp("a counter on the way");
        });
    }

    private void assertEverythingAddsUp(String what) {
        bench.send(5000);
        double theory = 0;
        double share = 0;
        for (DeviceItem device : bench.devices()) {
            if (device.kind() == Kind.COUNTER && !bench.isUsed(device, Port.OUT)) {
                theory += bench.probability(device);
                share += bench.tally().fraction(device.getDisplayName());
            }
            for (Port port : bench.stops(device)) {
                theory += bench.stopTheory(device, port);
                share += bench.stopShare(device, port);
            }
        }
        assertEquals(1, theory, EPS, what);
        assertEquals(1, share, EPS, what);
    }

    private static String change(String json, String from, String to) {
        assertTrue(json.contains(from), from);
        return json.replaceFirst(java.util.regex.Pattern.quote(from), to);
    }

    private void refuse(Path folder, String json, String why) throws Exception {
        Path file = Files.writeString(folder.resolve("bad.json"), json);
        SwingUtilities.invokeAndWait(() -> {
            Setup before = bench.setup();
            IOException e = assertThrows(IOException.class, () -> view.openFile(file));
            assertTrue(e.getMessage().contains(why), e.getMessage());
            assertEquals(before, bench.setup());
            assertFalse(view.container().canUndo());
        });
    }

    private DeviceItem device(String name) {
        return bench.devices().stream().filter(d -> d.getDisplayName().equals(name)).findFirst().orElseThrow();
    }

    private double[] shares() {
        return bench.devices().stream().filter(d -> d.kind() == Kind.COUNTER)
                .mapToDouble(bench::probability).toArray();
    }
}
