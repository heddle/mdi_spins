package edu.cnu.mdi.spins.model;

import java.util.List;

/**
 * The observables of a three-state SU(3) atom: the eight Gell-Mann matrices, and
 * the spin-1 z matrix that the original SPINS used in place of the eighth.
 *
 * <p>All but {@link #LAMBDA_8} have the values +1, 0 and -1. Lambda 8 has only two
 * values, because states 1 and 2 share one. An analyzer sends those two up
 * together, and nothing leaves its middle output.</p>
 */
public enum Generator implements Observable {
    LAMBDA_1("\u03bb1", 0, 1, Complex.ONE),
    LAMBDA_2("\u03bb2", 0, 1, new Complex(0, 1)),
    LAMBDA_3("\u03bb3", 0, 1, null),
    LAMBDA_4("\u03bb4", 0, 2, Complex.ONE),
    LAMBDA_5("\u03bb5", 0, 2, new Complex(0, 1)),
    LAMBDA_6("\u03bb6", 1, 2, Complex.ONE),
    LAMBDA_7("\u03bb7", 1, 2, new Complex(0, 1)),
    LAMBDA_8("\u03bb8"),
    SPIN_Z("Sz", 0, 2, null);

    private final String symbol;
    /** The eigenstates for each output, highest value first. */
    private final List<List<StateVector>> eigenstates;
    /** How fast a magnet turns the phase of each output's states. */
    private final double[] rates;

    /**
     * A matrix that acts on two of the states, numbered from 0, and not the third.
     *
     * @param phase the second state's amplitude relative to the first in the upper
     *              eigenstate, or {@code null} if the matrix is diagonal
     */
    Generator(String symbol, int first, int second, Complex phase) {
        this.symbol = symbol;
        StateVector up = phase == null ? basis(first) : pair(first, second, phase);
        StateVector down = phase == null ? basis(second) : pair(first, second, phase.times(-1));
        eigenstates = List.of(List.of(up), List.of(basis(3 - first - second)), List.of(down));
        // The usual generators are half the Gell-Mann matrices, but the whole of Sz.
        double half = symbol.equals("Sz") ? 1 : 0.5;
        rates = new double[] { half, 0, -half };
    }

    /** Lambda 8: diagonal, with entries 1, 1 and -2 over the root of 3. */
    Generator(String symbol) {
        this.symbol = symbol;
        eigenstates = List.of(List.of(basis(0), basis(1)), List.of(), List.of(basis(2)));
        rates = new double[] { 0.5 / Math.sqrt(3), 0, -1 / Math.sqrt(3) };
    }

    private static StateVector basis(int state) {
        Complex[] amplitudes = { Complex.ZERO, Complex.ZERO, Complex.ZERO };
        amplitudes[state] = Complex.ONE;
        return StateVector.of(amplitudes);
    }

    private static StateVector pair(int first, int second, Complex phase) {
        Complex[] amplitudes = { Complex.ZERO, Complex.ZERO, Complex.ZERO };
        amplitudes[first] = Complex.ONE;
        amplitudes[second] = phase;
        return StateVector.of(amplitudes).normalized();
    }

    /** A short name, such as \u03bb3. */
    public String symbol() {
        return symbol;
    }

    /** Whether one state alone leaves an analyzer's top output, so that a gun can make it. */
    public boolean hasTopState() {
        return eigenstates.get(0).size() == 1;
    }

    /** The state that leaves an analyzer's top output. */
    public StateVector topState() {
        if (!hasTopState()) {
            throw new IllegalStateException("More than one state leaves the top output of " + symbol);
        }
        return eigenstates.get(0).get(0);
    }

    /** What an analyzer does to the state of the atoms that leave by an output. */
    Matrix projector(int output) {
        return eigenstates.get(output).stream().map(Matrix::projector).reduce(Matrix::plus)
                .orElse(Matrix.identity(3).times(Complex.ZERO));
    }

    /** exp(-i angle G), where G is half the matrix, or all of Sz. */
    Matrix rotation(double angle) {
        Matrix sum = Matrix.identity(3).times(Complex.ZERO);
        for (int output = 0; output < rates.length; output++) {
            double phase = -angle * rates[output];
            sum = sum.plus(projector(output).times(new Complex(Math.cos(phase), Math.sin(phase))));
        }
        return sum;
    }
}
