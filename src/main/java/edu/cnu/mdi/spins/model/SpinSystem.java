package edu.cnu.mdi.spins.model;

import java.util.List;

/** The kind of atom: what can be measured and how magnets change its state. */
public enum SpinSystem {

    SPIN_HALF("+1/2", "-1/2"),
    SPIN_ONE("+1", "0", "-1"),
    /** Three states mixed by the {@link Generator}s of SU(3), with no direction in space. */
    SU3("+1", "0", "-1");

    private final List<String> outcomes;

    SpinSystem(String... outcomes) {
        this.outcomes = List.of(outcomes);
    }

    /** The number of outcomes of a spin measurement, and of basis states. */
    public int dimension() {
        return outcomes.size();
    }

    /** Whether atoms of this kind have an observable. */
    public boolean has(Observable observable) {
        return observable instanceof Generator == (this == SU3);
    }

    /** What an analyzer does to the state of the atoms that leave by an output. */
    Matrix projector(Observable observable, int output) {
        return observable instanceof Generator generator ? generator.projector(output)
                : Matrix.projector(eigenstate((Direction) observable, output));
    }

    /** What a magnet does: the turn by an angle (radians) about an observable. */
    Matrix rotation(Observable observable, double angle) {
        return observable instanceof Generator generator ? generator.rotation(angle)
                : rotation((Direction) observable, angle);
    }

    /** The state of atoms that leave the top output of an analyzer. */
    public StateVector topState(Observable observable) {
        return observable instanceof Generator generator ? generator.topState()
                : eigenstate((Direction) observable, 0);
    }

    /** The measured values, highest first: spins in units of h-bar, or those of a generator. */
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
        if (this == SU3) {
            throw new IllegalArgumentException("SU(3) states have no direction");
        }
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
