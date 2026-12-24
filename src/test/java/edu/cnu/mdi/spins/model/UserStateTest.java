package edu.cnu.mdi.spins.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** States given by their amplitudes, and reading the amplitudes. */
class UserStateTest {

    private static final double EPS = 1.0e-12;
    private static final double R = Math.sqrt(0.5);

    @ParameterizedTest
    @CsvSource({ "1, 1, 0", "-i, 0, -1", "0.5+0.5i, 0.5, 0.5", "1/2, 0.5, 0", "1/sqrt(2), 0.7071067811865476, 0",
            "sqrt3/2 - i/2, 0.8660254037844386, -0.5", "2i, 0, 2", "1/2i, 0, 0.5", "-(1+i)(1-i), -2, 0",
            "1/(1+i), 0.5, -0.5", "exp(i pi/3), 0.5, 0.8660254037844386", "i sqrt(3)/2, 0, 0.8660254037844386",
            "\u22121 * .5, -0.5, 0", "\u221a(4), 2, 0", "i*i, -1, 0" })
    void amplitudesAreReadAsPeopleWriteThem(String text, double re, double im) {
        Complex value = ComplexText.parse(text);
        assertEquals(re, value.re(), EPS, text);
        assertEquals(im, value.im(), EPS, text);
    }

    @ParameterizedTest
    @ValueSource(strings = { "", " ", "x", "1+", "1/", "(1", "1)", "1..2", "1/0", "sqrt(-1)", "sqrt", "exp 2", "--1",
            "1,5" })
    void anythingElseIsRefused(String text) {
        assertThrows(IllegalArgumentException.class, () -> ComplexText.parse(text));
    }

    /** The basis states written out in the original's source, in the order of its input. */
    @Test
    void theBasisStatesHaveTheOriginalsPhases() {
        Complex o = Complex.ZERO;
        Complex r = new Complex(R, 0);
        Complex h = new Complex(0.5, 0);
        Complex ir = new Complex(0, R);
        check(SpinSystem.SPIN_HALF, Direction.X, new Complex[][] { { r, r }, { r, r.times(-1) } });
        check(SpinSystem.SPIN_HALF, Direction.Y, new Complex[][] { { r, ir }, { r, ir.times(-1) } });
        check(SpinSystem.SPIN_ONE, Direction.X,
                new Complex[][] { { h, r, h }, { r, o, r.times(-1) }, { h, r.times(-1), h } });
        check(SpinSystem.SPIN_ONE, Direction.Y,
                new Complex[][] { { h, ir, h.times(-1) }, { r, o, r }, { h, ir.times(-1), h.times(-1) } });
    }

    private static void check(SpinSystem system, Direction direction, Complex[][] states) {
        // Unequal amplitudes with phases, so that any wrong phase or order would show.
        List<Complex> amplitudes = List.of(new Complex(0.6, 0), new Complex(0, 0.3), new Complex(-0.2, 0.5))
                .subList(0, system.dimension());
        Complex[] sum = new Complex[system.dimension()];
        for (int i = 0; i < sum.length; i++) {
            sum[i] = Complex.ZERO;
            for (int k = 0; k < sum.length; k++) {
                sum[i] = sum[i].plus(states[k][i].times(amplitudes.get(k)));
            }
        }
        StateVector expected = StateVector.of(sum).normalized();
        StateVector actual = InitialState.superposition(system, direction, amplitudes).components().get(0).state();
        for (int i = 0; i < sum.length; i++) {
            assertEquals(expected.get(i).re(), actual.get(i).re(), EPS);
            assertEquals(expected.get(i).im(), actual.get(i).im(), EPS);
        }
    }

    @Test
    void aStateOfNothingIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> InitialState.superposition(SpinSystem.SU3, Direction.Z,
                List.of(Complex.ZERO, Complex.ZERO, Complex.ZERO)));
    }
}
