package edu.cnu.mdi.spins.model;

import java.util.List;

/** The kind of atom: its possible spin outcomes and how its spin rotates. */
public enum SpinSystem {

    SPIN_HALF("+1/2", "-1/2"),
    SPIN_ONE("+1", "0", "-1");

    private final List<String> outcomes;

    SpinSystem(String... outcomes) {
        this.outcomes = List.of(outcomes);
    }

    /** The number of outcomes of a spin measurement, and of basis states. */
    public int dimension() {
        return outcomes.size();
    }

    /** The measured values in units of h-bar, highest first. */
    public List<String> outcomes() {
        return outcomes;
    }

    /** The state with the given outcome (an index into {@link #outcomes}) along a direction. */
    public StateVector eigenstate(Direction direction, int outcome) {
        Complex[] basis = new Complex[dimension()];
        for (int i = 0; i < basis.length; i++) {
            basis[i] = i == outcome ? Complex.ONE : Complex.ZERO;
        }
        // Turn the state along z to point along the direction.
        return rotation(Direction.Z, direction.phi())
                .times(rotation(Direction.Y, direction.theta()))
                .times(StateVector.of(basis));
    }

    /** exp(-i angle S.n), which turns the spin by the angle (radians) about n. */
    Matrix rotation(Direction n, double angle) {
        Matrix spin = spin(n);
        Matrix identity = Matrix.identity(dimension());
        if (this == SPIN_HALF) {
            return identity.times(new Complex(Math.cos(angle / 2), 0))
                    .plus(spin.times(new Complex(0, -2 * Math.sin(angle / 2))));
        }
        // Exact for spin 1, since the cube of S.n is S.n.
        return identity.plus(spin.times(new Complex(0, -Math.sin(angle))))
                .plus(spin.times(spin).times(new Complex(Math.cos(angle) - 1, 0)));
    }

    /** S.n in units of h-bar. */
    Matrix spin(Direction n) {
        double z = Math.cos(n.theta());
        double x = Math.sin(n.theta()) * Math.cos(n.phi());
        double y = Math.sin(n.theta()) * Math.sin(n.phi());
        double scale = this == SPIN_HALF ? 0.5 : Math.sqrt(0.5);
        Complex up = new Complex(x * scale, -y * scale);
        Complex down = up.conjugate();
        Complex o = Complex.ZERO;
        if (this == SPIN_HALF) {
            return Matrix.of(2, new Complex(z / 2, 0), up, down, new Complex(-z / 2, 0));
        }
        return Matrix.of(3,
                new Complex(z, 0), up, o,
                down, o, up,
                o, down, new Complex(-z, 0));
    }
}
