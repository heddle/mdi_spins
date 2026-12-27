package edu.cnu.mdi.spins.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import edu.cnu.mdi.spins.model.Device;
import edu.cnu.mdi.spins.model.Direction;
import edu.cnu.mdi.spins.model.Experiment;
import edu.cnu.mdi.spins.model.Experiment.Connection;
import edu.cnu.mdi.spins.model.InitialState;
import edu.cnu.mdi.spins.model.Prediction;
import edu.cnu.mdi.spins.model.Prediction.Fate;
import edu.cnu.mdi.spins.model.Prediction.Sighting;
import edu.cnu.mdi.spins.model.SpinSystem;

class TallyTest {

    private static final Prediction THREE_WAYS = new Prediction(List.of(
            new Fate("a", -1, List.of(), 0.5), new Fate("b", -1, List.of(), 0.2),
            new Fate("z", 1, List.of(), 0.3), new Fate("never", -1, List.of(), 0)));

    @Test
    void everyAtomIsCountedOrLost() {
        Tally tally = new Tally();
        tally.send(THREE_WAYS, 10_000, new Random(1));

        assertEquals(10_000, tally.sent());
        assertEquals(10_000, tally.count("a") + tally.count("b") + tally.lost());
        assertEquals(0, tally.count("never"));
        assertEquals(0.5, tally.fraction("a"), 5 * tally.error("a"));
        assertEquals(0.005, tally.error("a"), 1e-4);

        tally.clear();
        assertEquals(0, tally.sent());
        assertEquals(0, tally.lost());
        assertNull(tally.last());
    }

    @Test
    void anAtomCanBeCountedMoreThanOnce() {
        List<Sighting> passed = List.of(new Sighting("way", -1), new Sighting("watched", 1));
        Prediction p = new Prediction(List.of(new Fate("a", -1, passed, 0.5),
                new Fate("z", 1, passed, 0.3), new Fate("z", 0, List.of(), 0.2)));
        Tally tally = new Tally();
        tally.send(p, 10_000, new Random(1));

        assertEquals(0.8, p.at("way"), 1e-12);
        assertEquals(0, tally.count("watched"));
        assertEquals(10_000, tally.count("a") + tally.lost());
        assertEquals(10_000, tally.count("way") + tally.uncounted());
        assertEquals(0.8, tally.fraction("way"), 5 * tally.error("way"));
        // Three places to end: counter a, and two outputs of z.
        assertEquals(2, tally.compare(p).degreesOfFreedom());
    }

    @Test
    void chiSquaredNeedsEnoughAtomsAndMoreThanOneResult() {
        Tally tally = new Tally();
        tally.send(THREE_WAYS, 20, new Random(1));
        assertNull(tally.compare(THREE_WAYS));

        Prediction certain = new Prediction(List.of(new Fate("a", -1, List.of(), 1)));
        Tally sure = new Tally();
        sure.send(certain, 1000, new Random(1));
        assertNull(sure.compare(certain));
    }

    @Test
    void chiSquaredTellsARightTheoryFromAWrongOne() {
        // On average chi-squared equals the degrees of freedom, here 2.
        double sum = 0;
        int low = 0;
        for (int seed = 0; seed < 400; seed++) {
            Tally tally = new Tally();
            tally.send(THREE_WAYS, 500, new Random(seed));
            Tally.Agreement agreement = tally.compare(THREE_WAYS);
            assertEquals(2, agreement.degreesOfFreedom());
            sum += agreement.chiSquared();
            low += agreement.chance() < 0.1 ? 1 : 0;
        }
        assertEquals(2, sum / 400, 0.5);
        assertEquals(40, low, 30);

        Prediction wrong = new Prediction(List.of(new Fate("a", -1, List.of(), 0.4),
                new Fate("b", -1, List.of(), 0.3), new Fate("z", 1, List.of(), 0.3)));
        Tally tally = new Tally();
        tally.send(THREE_WAYS, 5000, new Random(3));
        assertTrue(tally.compare(wrong).chance() < 1e-6);
    }

    /** Split along z, a magnet in the upper arm, rejoined and measured along x. */
    private static Experiment interferometer(Direction magnet) {
        SpinSystem half = SpinSystem.SPIN_HALF;
        return new Experiment(half, List.of(
                new Device.Gun("gun", InitialState.pure(half.eigenstate(Direction.X, 0))),
                new Device.Analyzer("z", Direction.Z, false), new Device.Magnet("m", magnet, 1),
                new Device.Analyzer("x", Direction.X, false), new Device.Counter("c")),
                List.of(new Connection("gun", 0, "z"), new Connection("z", 0, "m"),
                        new Connection("z", 1, "x"), new Connection("m", 0, "x"),
                        new Connection("x", 0, "c")));
    }

    @Test
    void aScanTracesTheFringes() {
        Map<Integer, Prediction> scan = Scan.predict(interferometer(Direction.Z), "m", 20);

        assertEquals(37, scan.size());
        scan.forEach((angle, p) ->
                assertEquals((1 + Math.cos(Math.toRadians(angle) / 2)) / 2, p.at("c"), 1e-12));
        Scan.measure(scan, 400, new Random(5)).forEach((angle, tally) -> {
            assertEquals(400, tally.sent());
            assertEquals(scan.get(angle).at("c"), tally.fraction("c"), 0.13);
        });
    }

    @Test
    void aScanLeavesOutAnglesWhereBeamsCannotBeJoined() {
        assertEquals(Set.of(0, 360, 720), Scan.predict(interferometer(Direction.X), "m", 20).keySet());
    }

    @Test
    void lostAtomsAreCountedByOutput() {
        List<Sighting> passed = List.of(new Sighting("way", -1));
        Prediction p = new Prediction(List.of(new Fate("a", -1, List.of(), 0.4),
                new Fate("z", 1, passed, 0.1), new Fate("z", 1, List.of(), 0.1),
                new Fate("z", 2, List.of(), 0.1), new Fate("y", 1, List.of(), 0.3)));
        Tally tally = new Tally();
        tally.send(p, 10_000, new Random(1));

        assertEquals(tally.lost(), tally.lost("z", 1) + tally.lost("z", 2) + tally.lost("y", 1));
        assertEquals(10_000, tally.lost() + tally.count("a"));
        assertEquals(2000, tally.lost("z", 1), 200);
        assertEquals(1000, tally.lost("z", 2), 150);
        assertEquals(0, tally.lost("z", 0));

        // Counter a and three outputs, though one of them has two fates.
        Tally.Agreement agreement = tally.compare(p);
        assertEquals(3, agreement.degreesOfFreedom());
        double expected = 0;
        for (double[] result : new double[][] { { tally.count("a"), 4000 }, { tally.lost("z", 1), 2000 },
                { tally.lost("z", 2), 1000 }, { tally.lost("y", 1), 3000 } }) {
            expected += Math.pow(result[0] - result[1], 2) / result[1];
        }
        assertEquals(expected, agreement.chiSquared(), 1e-9);

        tally.clear();
        assertEquals(0, tally.lost());
        assertEquals(0, tally.lost("z", 1));
    }

    @Test
    void chiSquaredWaitsForEveryOutputToExpectEnoughAtoms() {
        Prediction p = new Prediction(List.of(new Fate("a", -1, List.of(), 0.5),
                new Fate("z", 0, List.of(), 0.49), new Fate("z", 1, List.of(), 0.01)));
        Tally tally = new Tally();
        tally.send(p, 499, new Random(1));
        assertNull(tally.compare(p));
        tally.send(p, 1, new Random(2));
        assertEquals(2, tally.compare(p).degreesOfFreedom());
    }
}
