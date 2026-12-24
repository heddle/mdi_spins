package edu.cnu.mdi.spins.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import edu.cnu.mdi.spins.model.Experiment.Connection;

class BeamSpinsTest {

    private static final double EPS = 1.0e-9;
    private static final SpinSystem HALF = SpinSystem.SPIN_HALF;

    private final Random random = new Random(7);

    @Test
    void theArrowPointsAlongThePreparedSpin() {
        for (int i = 0; i < 50; i++) {
            Direction n = direction();
            Polarization spin = Engine.spins(experiment(InitialState.pure(HALF.eigenstate(n, 0)),
                    direction(), 1, direction())).leaving("gun", 0);
            assertEquals(1, spin.length(), EPS);
            assertEquals(1, spin.along(n), EPS);
            assertEquals(1, spin.share(), EPS);
        }
    }

    @Test
    void randomAtomsHaveNoDirection() {
        BeamSpins spins = Engine.spins(experiment(InitialState.random(HALF), Direction.X, 2, Direction.Y));
        assertEquals(0, spins.leaving("gun", 0).length(), EPS);
        assertEquals(0, spins.entering("analyzer").length(), EPS);
        assertEquals(-1, spins.leaving("analyzer", 1).y(), EPS);
        assertNull(spins.entering("elsewhere"));
    }

    /** A magnet about Y turns Z toward X. */
    @Test
    void magnetsTurnTheRightWay() {
        Polarization spin = Engine.spins(experiment(InitialState.pure(HALF.eigenstate(Direction.Z, 0)),
                Direction.Y, Math.PI / 2, Direction.Z)).leaving("magnet", 0);
        assertEquals(1, spin.x(), EPS);
    }

    @Test
    void theArrowGivesTheEnginesProbabilities() {
        for (int i = 0; i < 200; i++) {
            Direction axis = direction();
            Experiment experiment = experiment(InitialState.pure(HALF.eigenstate(direction(), 0)),
                    direction(), 7 * random.nextDouble(), axis);
            Polarization in = Engine.spins(experiment).entering("analyzer");
            assertEquals(Engine.solve(experiment).at("up"), in.share() * (1 + in.along(axis)) / 2, EPS);
        }
    }

    private Direction direction() {
        return new Direction(Math.PI * random.nextDouble(), 2 * Math.PI * random.nextDouble());
    }

    private static Experiment experiment(InitialState state, Direction axis, double angle, Direction analyzer) {
        return new Experiment(HALF,
                List.of(new Device.Gun("gun", state), new Device.Magnet("magnet", axis, angle),
                        new Device.Analyzer("analyzer", analyzer, false), new Device.Counter("up")),
                List.of(new Connection("gun", 0, "magnet"), new Connection("magnet", 0, "analyzer"),
                        new Connection("analyzer", 0, "up")));
    }
}
