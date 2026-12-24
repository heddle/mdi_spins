package edu.cnu.mdi.spins.model;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The state of the atoms as they leave the gun: a mixture of pure states, each
 * with its share of the atoms.
 */
public record InitialState(List<Component> components) {

    private static final double EPS = 1.0e-9;

    /** A normalized state and the fraction of atoms that are in it. */
    public record Component(double weight, StateVector state) {
        public Component {
            if (!(weight >= 0)) {
                throw new IllegalArgumentException("Weights cannot be negative");
            }
            state = state.normalized();
        }
    }

    public InitialState {
        components = List.copyOf(components);
        if (Math.abs(components.stream().mapToDouble(Component::weight).sum() - 1) > EPS) {
            throw new IllegalArgumentException("Weights must add up to 1");
        }
        if (components.stream().mapToInt(c -> c.state().size()).distinct().count() != 1) {
            throw new IllegalArgumentException("States must have the same size");
        }
    }

    /** Every atom in the same state, which is normalized here. */
    public static InitialState pure(StateVector state) {
        return new InitialState(List.of(new Component(1, state)));
    }

    /**
     * Every atom in one state, given by its amplitudes along a direction. The basis
     * states have the usual textbook phases: their first component along z that is
     * not zero is positive. For SU(3) the direction is ignored.
     *
     * @throws IllegalArgumentException if the state cannot be normalized
     */
    public static InitialState superposition(SpinSystem system, Direction direction, List<Complex> amplitudes) {
        int n = system.dimension();
        Complex[] sum = new Complex[n];
        Arrays.fill(sum, Complex.ZERO);
        for (int k = 0; k < n; k++) {
            StateVector state = system == SpinSystem.SU3 ? basis(n, k) : textbook(system.eigenstate(direction, k));
            for (int i = 0; i < n; i++) {
                sum[i] = sum[i].plus(state.get(i).times(amplitudes.get(k)));
            }
        }
        return pure(StateVector.of(sum));
    }

    private static StateVector textbook(StateVector state) {
        Complex first = state.amplitudes().stream().filter(a -> a.normSquared() > EPS).findFirst().orElseThrow();
        Complex phase = first.conjugate().times(1 / Math.sqrt(first.normSquared()));
        return new StateVector(state.amplitudes().stream().map(a -> a.times(phase)).toList());
    }

    /** Unpolarized atoms. */
    public static InitialState random(SpinSystem system) {
        int n = system.dimension();
        return new InitialState(IntStream.range(0, n)
                .mapToObj(i -> new Component(1.0 / n, basis(n, i)))
                .toList());
    }

    private static StateVector basis(int size, int state) {
        Complex[] amplitudes = new Complex[size];
        Arrays.setAll(amplitudes, i -> i == state ? Complex.ONE : Complex.ZERO);
        return StateVector.of(amplitudes);
    }

    /**
     * The four unknown states of the original SPINS, for students to identify. Those
     * of SU(3) have the same amplitudes as those of spin 1.
     */
    public static List<InitialState> unknowns(SpinSystem system) {
        if (system == SpinSystem.SU3) {
            return unknowns(SpinSystem.SPIN_ONE);
        }
        List<StateVector> states = system == SpinSystem.SPIN_HALF
                ? List.of(
                        system.eigenstate(Direction.Z, 0),
                        system.eigenstate(Direction.Y, 1),
                        system.eigenstate(Direction.ofDegrees(90, 240), 0),
                        system.eigenstate(Direction.ofDegrees(120, 330), 0))
                : List.of(
                        system.eigenstate(Direction.Y, 0),
                        system.eigenstate(Direction.ofDegrees(90, 60), 0),
                        // Not a state of definite spin along any direction.
                        StateVector.of(Complex.ONE, new Complex(0, -1), new Complex(-1, 0)),
                        system.eigenstate(Direction.ofDegrees(90, 45), 1));
        return states.stream().map(InitialState::pure).toList();
    }

    int dimension() {
        return components.get(0).state().size();
    }
}
