package edu.cnu.mdi.spins.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class SpinSystemTest {

    private static final double EPS = 1.0e-12;
    private static final Direction TILTED = Direction.ofDegrees(70, 200);

    private static double distance(StateVector a, StateVector b) {
        double sum = 0;
        for (int i = 0; i < a.size(); i++) {
            sum += a.get(i).plus(b.get(i).times(-1)).normSquared();
        }
        return Math.sqrt(sum);
    }

    @ParameterizedTest
    @EnumSource(names = { "SPIN_HALF", "SPIN_ONE" })
    void eigenstatesHaveTheRightSpinAlongAnyDirection(SpinSystem system) {
        double highest = (system.dimension() - 1) / 2.0;
        for (Direction n : new Direction[] { Direction.X, Direction.Y, Direction.Z, TILTED }) {
            for (int i = 0; i < system.dimension(); i++) {
                StateVector state = system.eigenstate(n, i);
                double value = highest - i;
                StateVector expected = new StateVector(
                        state.amplitudes().stream().map(a -> a.times(value)).toList());

                assertEquals(1, state.normSquared(), EPS);
                assertEquals(0, distance(expected, system.spin(n).times(state)), EPS);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(names = { "SPIN_HALF", "SPIN_ONE" })
    void rotationsKeepTheNormAndAdd(SpinSystem system) {
        StateVector state = system.eigenstate(Direction.X, 0);
        StateVector twice = system.rotation(TILTED, 0.4).times(system.rotation(TILTED, 0.9).times(state));

        assertEquals(1, twice.normSquared(), EPS);
        assertEquals(0, distance(system.rotation(TILTED, 1.3).times(state), twice), EPS);
    }

    @ParameterizedTest
    @EnumSource(names = { "SPIN_HALF", "SPIN_ONE" })
    void aQuarterTurnAboutZTakesXToY(SpinSystem system) {
        StateVector turned = system.rotation(Direction.Z, Math.PI / 2)
                .times(system.eigenstate(Direction.X, 0));
        StateVector y = system.eigenstate(Direction.Y, 0);

        assertEquals(1, Matrix.projector(y).times(turned).normSquared(), EPS);
    }
}
