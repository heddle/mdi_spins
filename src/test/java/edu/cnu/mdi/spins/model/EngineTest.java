package edu.cnu.mdi.spins.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import edu.cnu.mdi.spins.model.Prediction.Fate;
import edu.cnu.mdi.spins.model.Prediction.Sighting;

class EngineTest {

    private static final double EPS = 1.0e-12;

    /** Builds an experiment one device or wire at a time. The gun is "gun". */
    private static final class Bench {
        private final SpinSystem system;
        private final List<Device> devices = new ArrayList<>();
        private final List<Experiment.Connection> wires = new ArrayList<>();

        Bench(SpinSystem system, InitialState state) {
            this.system = system;
            devices.add(new Device.Gun("gun", state));
        }

        Bench(SpinSystem system, Direction n, int outcome) {
            this(system, InitialState.pure(system.eigenstate(n, outcome)));
        }

        Bench analyzer(String id, Direction n) {
            devices.add(new Device.Analyzer(id, n, false));
            return this;
        }

        Bench watched(String id, Direction n) {
            devices.add(new Device.Analyzer(id, n, true));
            return this;
        }

        Bench magnet(String id, Direction n, double angle) {
            devices.add(new Device.Magnet(id, n, angle));
            return this;
        }

        /** An analyzer with a counter on every output: id0, id1, ... */
        Bench measure(String id, Direction n) {
            analyzer(id, n);
            for (int i = 0; i < system.dimension(); i++) {
                counter(id + i).wire(id, i, id + i);
            }
            return this;
        }

        Bench counter(String id) {
            devices.add(new Device.Counter(id));
            return this;
        }

        Bench wire(String from, int output, String to) {
            wires.add(new Experiment.Connection(from, output, to));
            return this;
        }

        Experiment build() {
            return new Experiment(system, devices, wires);
        }

        Prediction solve() {
            return Engine.solve(build());
        }
    }

    private static Prediction checked(Prediction p) {
        assertEquals(1, p.fates().stream().mapToDouble(Fate::probability).sum(), EPS);
        return p;
    }

    @ParameterizedTest
    @EnumSource(names = { "SPIN_HALF", "SPIN_ONE" })
    void randomAtomsDivideEquallyAlongAnyDirection(SpinSystem system) {
        Prediction p = checked(new Bench(system, InitialState.random(system))
                .measure("n", Direction.ofDegrees(50, 110)).wire("gun", 0, "n").solve());

        for (int i = 0; i < system.dimension(); i++) {
            assertEquals(1.0 / system.dimension(), p.at("n" + i), EPS);
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = { 0, 30, 90, 137, 180 })
    void spinHalfFollowsTheHalfAngleLaw(double degrees) {
        Prediction p = checked(new Bench(SpinSystem.SPIN_HALF, Direction.Z, 0)
                .measure("n", Direction.ofDegrees(degrees, 25)).wire("gun", 0, "n").solve());

        assertEquals(Math.pow(Math.cos(Math.toRadians(degrees) / 2), 2), p.at("n0"), EPS);
    }

    @Test
    void spinOneAlongXFromZ() {
        Prediction p = checked(new Bench(SpinSystem.SPIN_ONE, Direction.Z, 0)
                .measure("x", Direction.X).wire("gun", 0, "x").solve());

        assertEquals(0.25, p.at("x0"), EPS);
        assertEquals(0.5, p.at("x1"), EPS);
        assertEquals(0.25, p.at("x2"), EPS);
    }

    @ParameterizedTest
    @EnumSource(names = { "SPIN_HALF", "SPIN_ONE" })
    void aMagnetPrecessesTheSpinByItsAngle(SpinSystem system) {
        Prediction p = checked(new Bench(system, Direction.X, 0)
                .magnet("m", Direction.Z, Math.PI / 2).measure("y", Direction.Y)
                .wire("gun", 0, "m").wire("m", 0, "y").solve());

        assertEquals(1, p.at("y0"), EPS);
    }

    @Test
    void anUnconnectedOutputIsReportedAsLost() {
        Prediction p = checked(new Bench(SpinSystem.SPIN_HALF, Direction.X, 0)
                .analyzer("z", Direction.Z).counter("up")
                .wire("gun", 0, "z").wire("z", 0, "up").solve());

        assertEquals(0.5, p.at("up"), EPS);
        assertEquals(0.5, p.lost(), EPS);
    }

    /** The original SPINS lost half of these atoms, or counted them as +1. */
    @Test
    void twoOfThreeSpinOneBeamsRecombine() {
        Prediction p = checked(new Bench(SpinSystem.SPIN_ONE, Direction.Y, 0)
                .analyzer("z", Direction.Z).measure("x", Direction.X)
                .wire("gun", 0, "z").wire("z", 0, "x").wire("z", 2, "x").solve());

        assertEquals(0, p.at("x0"), EPS);
        assertEquals(0.5, p.at("x1"), EPS);
        assertEquals(0, p.at("x2"), EPS);
        assertEquals(0.5, p.lost(), EPS);
    }

    private static Bench interferometer(SpinSystem system, boolean watched, double angle) {
        Bench bench = new Bench(system, Direction.X, 0);
        bench.devices.add(new Device.Analyzer("z", Direction.Z, watched));
        bench.magnet("m", Direction.Z, angle).measure("x", Direction.X)
                .wire("gun", 0, "z").wire("z", 0, "m").wire("m", 0, "x");
        for (int i = 1; i < system.dimension(); i++) {
            bench.wire("z", i, "x");
        }
        return bench;
    }

    @ParameterizedTest
    @EnumSource(names = { "SPIN_HALF", "SPIN_ONE" })
    void rejoiningEveryBeamUndoesTheMeasurement(SpinSystem system) {
        assertEquals(1, checked(interferometer(system, false, 0).solve()).at("x0"), EPS);
    }

    @ParameterizedTest
    @ValueSource(doubles = { 0, 0.5, 2, Math.PI, 5 })
    void aMagnetInOneArmShiftsTheFringes(double angle) {
        Prediction p = checked(interferometer(SpinSystem.SPIN_HALF, false, angle).solve());

        // The arm gains a phase of half the angle.
        assertEquals((1 + Math.cos(angle / 2)) / 2, p.at("x0"), EPS);
    }

    @Test
    void aCounterOnTheWayCountsAtomsWithoutChangingThem() {
        // Atoms that left an x analyzer up all leave the next one up, then divide along z.
        Prediction p = checked(new Bench(SpinSystem.SPIN_HALF, InitialState.random(SpinSystem.SPIN_HALF))
                .analyzer("a", Direction.X).analyzer("b", Direction.X).counter("between").measure("z", Direction.Z)
                .wire("gun", 0, "a").wire("a", 0, "b").wire("b", 0, "between").wire("between", 0, "z").solve());

        assertEquals(0.5, p.at("between"), EPS);
        assertEquals(0.25, p.at("z0"), EPS);
        assertEquals(0.25, p.at("z1"), EPS);
        assertEquals(0.5, p.lost(), EPS);
    }

    @ParameterizedTest
    @ValueSource(doubles = { 0, 0.5, 2 })
    void aCounterInOneArmRemovesTheFringesButOneAfterTheyJoinDoesNot(double angle) {
        Bench arm = interferometer(SpinSystem.SPIN_HALF, false, angle).counter("c");
        arm.wires.remove(new Experiment.Connection("z", 1, "x"));
        Prediction p = checked(arm.wire("z", 1, "c").wire("c", 0, "x").solve());
        assertEquals(0.5, p.at("c"), EPS);
        assertEquals(0.5, p.at("x0"), EPS);

        Bench joined = interferometer(SpinSystem.SPIN_HALF, false, angle).counter("c");
        joined.wires.removeIf(w -> w.to().equals("x"));
        p = checked(joined.wire("z", 1, "c").wire("m", 0, "c").wire("c", 0, "x").solve());
        assertEquals(1, p.at("c"), EPS);
        assertEquals((1 + Math.cos(angle / 2)) / 2, p.at("x0"), EPS);
    }

    @ParameterizedTest
    @ValueSource(doubles = { 0, 0.5, 2 })
    void watchingRemovesTheFringes(double angle) {
        Prediction p = checked(interferometer(SpinSystem.SPIN_HALF, true, angle).solve());

        assertEquals(0.5, p.at("x0"), EPS);
        assertEquals(Set.of(List.of(new Sighting("z", 0)), List.of(new Sighting("z", 1))),
                p.fates().stream().filter(f -> f.device().equals("x0")).map(Fate::sightings)
                        .collect(Collectors.toSet()));
    }

    @Test
    void beamsWithOverlappingSpinsCannotBeJoinedExceptInACounter() {
        // Half a turn about x makes both arms spin down.
        Bench arms = new Bench(SpinSystem.SPIN_HALF, Direction.X, 0)
                .analyzer("z", Direction.Z).magnet("flip", Direction.X, Math.PI)
                .wire("gun", 0, "z").wire("z", 0, "flip")
                .counter("all").wire("flip", 0, "all").wire("z", 1, "all");
        assertEquals(1, checked(arms.solve()).at("all"), EPS);

        Bench joined = new Bench(SpinSystem.SPIN_HALF, Direction.X, 0)
                .analyzer("z", Direction.Z).magnet("flip", Direction.X, Math.PI)
                .measure("x", Direction.X)
                .wire("gun", 0, "z").wire("z", 0, "flip").wire("flip", 0, "x").wire("z", 1, "x");
        Experiment experiment = joined.build();
        assertThrows(ExperimentException.class, () -> Engine.solve(experiment));
    }

    /** A watched beam can always be joined to another: they cannot interfere. */
    @Test
    void watchedBeamsMayOverlap() {
        Prediction p = checked(new Bench(SpinSystem.SPIN_HALF, Direction.X, 0)
                .watched("z", Direction.Z).magnet("flip", Direction.X, Math.PI)
                .measure("end", Direction.Z)
                .wire("gun", 0, "z").wire("z", 0, "flip").wire("flip", 0, "end").wire("z", 1, "end")
                .solve());

        assertEquals(1, p.at("end1"), EPS);
    }

    @Test
    void devicesTheAtomsNeverReachAreIgnored() {
        Prediction p = checked(new Bench(SpinSystem.SPIN_HALF, Direction.Z, 0)
                .measure("x", Direction.X).counter("c").wire("gun", 0, "c").solve());

        assertEquals(1, p.at("c"), EPS);
        assertEquals(0, p.at("x0"), EPS);
    }

    @Test
    void experimentsThatCannotBeWiredAreRejected() {
        Bench loop = new Bench(SpinSystem.SPIN_HALF, Direction.Z, 0)
                .magnet("a", Direction.X, 1).magnet("b", Direction.X, 1)
                .wire("a", 0, "b").wire("b", 0, "a");
        Bench twice = new Bench(SpinSystem.SPIN_HALF, Direction.Z, 0)
                .counter("a").counter("b").wire("gun", 0, "a").wire("gun", 0, "b");
        Bench noSuchOutput = new Bench(SpinSystem.SPIN_HALF, Direction.Z, 0)
                .analyzer("z", Direction.Z).counter("a").wire("z", 2, "a");
        Bench missing = new Bench(SpinSystem.SPIN_HALF, Direction.Z, 0).wire("gun", 0, "a");
        Bench wrongAtom = new Bench(SpinSystem.SPIN_HALF,
                InitialState.random(SpinSystem.SPIN_ONE));
        Bench sameName = new Bench(SpinSystem.SPIN_HALF, Direction.Z, 0).counter("a").counter("a");

        for (Bench bench : List.of(loop, twice, noSuchOutput, missing, wrongAtom, sameName)) {
            assertThrows(ExperimentException.class, bench::build);
        }
        assertThrows(ExperimentException.class,
                () -> new Experiment(SpinSystem.SPIN_HALF, List.of(), List.of()));
    }

    @Test
    void sampledAtomsFollowTheProbabilities() {
        Prediction p = interferometer(SpinSystem.SPIN_ONE, true, 1).solve();
        Random random = new Random(42);
        int atoms = 100_000;
        Map<Fate, Integer> counts = new HashMap<>();
        for (int i = 0; i < atoms; i++) {
            counts.merge(p.sample(random), 1, Integer::sum);
        }

        for (Fate fate : p.fates()) {
            double sigma = Math.sqrt(atoms * fate.probability() * (1 - fate.probability()));
            assertTrue(Math.abs(counts.getOrDefault(fate, 0) - atoms * fate.probability()) <= 5 * sigma);
        }
    }

    /** Checks the unknowns against the amplitudes in the original's source. */
    @Test
    void theUnknownsMatchTheOriginal() {
        double r = Math.sqrt(0.5);
        double s = Math.sqrt(3);
        List<StateVector> half = List.of(
                StateVector.of(new Complex(1, 0), new Complex(0, 0)),
                StateVector.of(new Complex(r, 0), new Complex(0, -r)),
                StateVector.of(new Complex(r, 0), new Complex(-r / 2, -r / 2 * s)),
                StateVector.of(new Complex(0.5, 0), new Complex(0.75, -s / 4)));
        List<StateVector> one = List.of(
                StateVector.of(new Complex(0.5, 0), new Complex(0, r), new Complex(-0.5, 0)),
                StateVector.of(new Complex(0.5, 0), new Complex(r / 2, r / 2 * s), new Complex(-0.25, s / 4)),
                StateVector.of(new Complex(1 / s, 0), new Complex(0, -1 / s), new Complex(-1 / s, 0)),
                StateVector.of(new Complex(r, 0), new Complex(0, 0), new Complex(0, -r)));

        for (int i = 0; i < 4; i++) {
            assertSameState(half.get(i), InitialState.unknowns(SpinSystem.SPIN_HALF).get(i));
            assertSameState(one.get(i), InitialState.unknowns(SpinSystem.SPIN_ONE).get(i));
        }
    }

    private static void assertSameState(StateVector expected, InitialState actual) {
        assertEquals(1, Matrix.projector(expected)
                .times(actual.components().get(0).state()).normSquared(), EPS);
    }

    @Test
    void whatWasRecordedOnTheWayIsAddedUpAtAnExit() {
        // The watched analyzer splits the exit at "end" in two.
        Prediction p = checked(new Bench(SpinSystem.SPIN_HALF, Direction.Z, 0)
                .watched("x", Direction.X).analyzer("end", Direction.Z)
                .wire("gun", 0, "x").wire("x", 0, "end").wire("x", 1, "end").solve());
        assertEquals(2, p.fates().stream().filter(f -> f.device().equals("end") && f.output() == 1).count());
        assertEquals(0.5, p.leaving("end", 0), EPS);
        assertEquals(0.5, p.leaving("end", 1), EPS);
        assertEquals(p.lost(), p.leaving("end", 0) + p.leaving("end", 1), EPS);

        // So does a counter in one arm.
        p = checked(new Bench(SpinSystem.SPIN_HALF, Direction.Z, 0)
                .analyzer("x", Direction.X).counter("way").analyzer("end", Direction.Z)
                .wire("gun", 0, "x").wire("x", 0, "way").wire("way", 0, "end").wire("x", 1, "end").solve());
        assertEquals(0.5, p.at("way"), EPS);
        assertEquals(0.5, p.leaving("end", 0), EPS);
        assertEquals(0.5, p.leaving("end", 1), EPS);
        assertEquals(0, p.leaving("way", -1), EPS);
        assertEquals(0, p.leaving("x", 0), EPS);
        assertEquals(0, p.leaving("nowhere", 0), EPS);
    }
}
