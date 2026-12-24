package edu.cnu.mdi.spins.model;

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

    /** Unpolarized atoms. */
    public static InitialState random(SpinSystem system) {
        int n = system.dimension();
        return new InitialState(IntStream.range(0, n)
                .mapToObj(i -> new Component(1.0 / n, system.eigenstate(Direction.Z, i)))
                .toList());
    }

    /** The four unknown states of the original SPINS, for students to identify. */
    public static List<InitialState> unknowns(SpinSystem system) {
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
