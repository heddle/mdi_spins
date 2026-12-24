package edu.cnu.mdi.spins.model;

import java.util.List;

/**
 * Amplitudes in the basis of spin along z, highest first: (+1/2, -1/2) for
 * spin 1/2 and (+1, 0, -1) for spin 1. Not necessarily normalized.
 */
public record StateVector(List<Complex> amplitudes) {

    public StateVector {
        amplitudes = List.copyOf(amplitudes);
    }

    public static StateVector of(Complex... amplitudes) {
        return new StateVector(List.of(amplitudes));
    }

    public int size() {
        return amplitudes.size();
    }

    public Complex get(int index) {
        return amplitudes.get(index);
    }

    public double normSquared() {
        return amplitudes.stream().mapToDouble(Complex::normSquared).sum();
    }

    /** This state scaled to unit length. */
    public StateVector normalized() {
        double norm = Math.sqrt(normSquared());
        if (!(norm > 0) || Double.isInfinite(norm)) {
            throw new IllegalArgumentException("The state cannot be normalized");
        }
        return new StateVector(amplitudes.stream().map(a -> a.times(1 / norm)).toList());
    }
}
