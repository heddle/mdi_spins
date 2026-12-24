package edu.cnu.mdi.spins.model;

import java.util.List;

/** An immutable square complex matrix. */
final class Matrix {

    private final Complex[][] entries;

    private Matrix(Complex[][] entries) {
        this.entries = entries;
    }

    private interface Entry {
        Complex at(int row, int column);
    }

    private static Matrix build(int size, Entry entry) {
        Complex[][] entries = new Complex[size][size];
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                entries[r][c] = entry.at(r, c);
            }
        }
        return new Matrix(entries);
    }

    /** A matrix from its entries, row by row. */
    static Matrix of(int size, Complex... rows) {
        if (rows.length != size * size) {
            throw new IllegalArgumentException("Expected " + size * size + " entries");
        }
        return build(size, (r, c) -> rows[r * size + c]);
    }

    static Matrix identity(int size) {
        return build(size, (r, c) -> r == c ? Complex.ONE : Complex.ZERO);
    }

    /** |v><v| */
    static Matrix projector(StateVector v) {
        return build(v.size(), (r, c) -> v.get(r).times(v.get(c).conjugate()));
    }

    int size() {
        return entries.length;
    }

    Matrix plus(Matrix other) {
        return build(size(), (r, c) -> entries[r][c].plus(other.entries[r][c]));
    }

    Matrix times(Complex factor) {
        return build(size(), (r, c) -> entries[r][c].times(factor));
    }

    Matrix times(Matrix other) {
        return build(size(), (r, c) -> {
            Complex sum = Complex.ZERO;
            for (int k = 0; k < size(); k++) {
                sum = sum.plus(entries[r][k].times(other.entries[k][c]));
            }
            return sum;
        });
    }

    StateVector times(StateVector v) {
        Complex[] result = new Complex[size()];
        for (int r = 0; r < size(); r++) {
            result[r] = Complex.ZERO;
            for (int c = 0; c < size(); c++) {
                result[r] = result[r].plus(entries[r][c].times(v.get(c)));
            }
        }
        return new StateVector(List.of(result));
    }

    /** The conjugate transpose. */
    Matrix adjoint() {
        return build(size(), (r, c) -> entries[c][r].conjugate());
    }

    /** The largest squared magnitude of any entry. */
    double maxNormSquared() {
        double max = 0;
        for (Complex[] row : entries) {
            for (Complex entry : row) {
                max = Math.max(max, entry.normSquared());
            }
        }
        return max;
    }
}
