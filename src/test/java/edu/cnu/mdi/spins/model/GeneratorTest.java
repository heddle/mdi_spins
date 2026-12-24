package edu.cnu.mdi.spins.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import edu.cnu.mdi.spins.model.Experiment.Connection;

class GeneratorTest {

    private static final double EPS = 1.0e-12;
    private static final Complex O = Complex.ZERO;
    private static final Complex I = Complex.ONE;
    private static final Complex J = new Complex(0, 1);
    private static final Complex M = new Complex(-1, 0);
    private static final Complex K = new Complex(0, -1);

    /** The matrices written out, as in a textbook. */
    private static final Map<Generator, Matrix> MATRICES = Map.of(
            Generator.LAMBDA_1, Matrix.of(3, O, I, O, I, O, O, O, O, O),
            Generator.LAMBDA_2, Matrix.of(3, O, K, O, J, O, O, O, O, O),
            Generator.LAMBDA_3, Matrix.of(3, I, O, O, O, M, O, O, O, O),
            Generator.LAMBDA_4, Matrix.of(3, O, O, I, O, O, O, I, O, O),
            Generator.LAMBDA_5, Matrix.of(3, O, O, K, O, O, O, J, O, O),
            Generator.LAMBDA_6, Matrix.of(3, O, O, O, O, O, I, O, I, O),
            Generator.LAMBDA_7, Matrix.of(3, O, O, O, O, O, K, O, J, O),
            Generator.LAMBDA_8, Matrix.of(3, I, O, O, O, I, O, O, O, new Complex(-2, 0))
                    .times(new Complex(1 / Math.sqrt(3), 0)),
            Generator.SPIN_Z, Matrix.of(3, I, O, O, O, O, O, O, O, M));

    private static void assertSame(Matrix expected, Matrix actual) {
        assertEquals(0, expected.plus(actual.times(M)).maxNormSquared(), EPS * EPS * 100);
    }

    private static double top(Generator g) {
        return g == Generator.LAMBDA_8 ? 1 / Math.sqrt(3) : 1;
    }

    private static double bottom(Generator g) {
        return g == Generator.LAMBDA_8 ? -2 / Math.sqrt(3) : -1;
    }

    @ParameterizedTest
    @EnumSource
    void theOutputsAddUpToTheMatrix(Generator g) {
        assertSame(MATRICES.get(g), g.projector(0).times(new Complex(top(g), 0))
                .plus(g.projector(2).times(new Complex(bottom(g), 0))));
        assertSame(Matrix.identity(3), g.projector(0).plus(g.projector(1)).plus(g.projector(2)));
    }

    /** Checks against the exponential series, which needs no eigenstates. */
    @ParameterizedTest
    @EnumSource
    void aMagnetIsTheExponentialOfTheGenerator(Generator g) {
        double angle = 1.1;
        double half = g == Generator.SPIN_Z ? 1 : 0.5;
        Matrix step = MATRICES.get(g).times(new Complex(0, -angle * half));
        Matrix term = Matrix.identity(3);
        Matrix sum = term;
        for (int n = 1; n < 30; n++) {
            term = term.times(step).times(new Complex(1.0 / n, 0));
            sum = sum.plus(term);
        }
        assertSame(sum, g.rotation(angle));
    }

    /** One step in the original is 10 degrees here, or 5 for Sz, which it calls 8. */
    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = "LAMBDA_8")
    void magnetsMatchTheOriginal(Generator g) {
        int number = 13;
        double phi = 2 * Math.PI * number / 72;
        Matrix h = MATRICES.get(g);
        Matrix original = Matrix.identity(3).plus(h.times(new Complex(0, -Math.sin(phi))))
                .plus(h.times(h).times(new Complex(Math.cos(phi) - 1, 0)));
        assertSame(original, g.rotation(Math.toRadians(number * (g == Generator.SPIN_Z ? 5 : 10))));
    }

    /** Atoms from the top of one analyzer into a second one. */
    private static double[] shares(Generator first, Generator second) {
        Prediction p = Engine.solve(new Experiment(SpinSystem.SU3, List.of(
                new Device.Gun("gun", InitialState.pure(SpinSystem.SU3.topState(first))),
                new Device.Analyzer("a", second, false),
                new Device.Counter("0"), new Device.Counter("1"), new Device.Counter("2")),
                List.of(new Connection("gun", 0, "a"), new Connection("a", 0, "0"),
                        new Connection("a", 1, "1"), new Connection("a", 2, "2"))));
        return new double[] { p.at("0"), p.at("1"), p.at("2") };
    }

    private static void assertShares(Generator first, Generator second, double... expected) {
        double[] actual = shares(first, second);
        for (int i = 0; i < 3; i++) {
            assertEquals(expected[i], actual[i], EPS, first + " then " + second + ", output " + i);
        }
    }

    @Test
    void analyzersInARow() {
        // Lambda 3 up is state 1, which lambda 1 mixes with 2, lambda 4 with 3, and 6 ignores.
        assertShares(Generator.LAMBDA_3, Generator.LAMBDA_1, 0.5, 0, 0.5);
        assertShares(Generator.LAMBDA_3, Generator.LAMBDA_5, 0.5, 0, 0.5);
        assertShares(Generator.LAMBDA_3, Generator.LAMBDA_6, 0, 1, 0);
        assertShares(Generator.LAMBDA_3, Generator.LAMBDA_8, 1, 0, 0);
        assertShares(Generator.LAMBDA_1, Generator.LAMBDA_4, 0.25, 0.5, 0.25);
        assertShares(Generator.LAMBDA_1, Generator.LAMBDA_8, 1, 0, 0);
        assertShares(Generator.LAMBDA_4, Generator.LAMBDA_8, 0.5, 0, 0.5);
    }

    /** The two states that lambda 8 sends up stay together, so their phase survives. */
    @Test
    void lambdaEightDoesNotSeparateStatesOneAndTwo() {
        Prediction p = Engine.solve(new Experiment(SpinSystem.SU3, List.of(
                new Device.Gun("gun", InitialState.pure(Generator.LAMBDA_1.topState())),
                new Device.Analyzer("8", Generator.LAMBDA_8, true),
                new Device.Analyzer("1", Generator.LAMBDA_1, false), new Device.Counter("c")),
                List.of(new Connection("gun", 0, "8"), new Connection("8", 0, "1"), new Connection("1", 0, "c"))));
        assertEquals(1, p.at("c"), EPS);
        assertFalse(Generator.LAMBDA_8.hasTopState());
        assertThrows(IllegalStateException.class, Generator.LAMBDA_8::topState);
    }

    @Test
    void directionsAndGeneratorsAreForDifferentAtoms() {
        for (SpinSystem system : SpinSystem.values()) {
            Observable wrong = system == SpinSystem.SU3 ? Direction.Z : Generator.LAMBDA_3;
            assertThrows(ExperimentException.class, () -> new Experiment(system, List.of(
                    new Device.Gun("gun", InitialState.random(system)), new Device.Analyzer("a", wrong, false)),
                    List.of()));
        }
    }
}
