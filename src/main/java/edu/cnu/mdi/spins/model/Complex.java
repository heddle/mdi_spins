package edu.cnu.mdi.spins.model;

/** A complex number. */
public record Complex(double re, double im) {

    public static final Complex ZERO = new Complex(0, 0);
    public static final Complex ONE = new Complex(1, 0);

    public Complex plus(Complex other) {
        return new Complex(re + other.re, im + other.im);
    }

    public Complex times(Complex other) {
        return new Complex(re * other.re - im * other.im, re * other.im + im * other.re);
    }

    public Complex times(double factor) {
        return new Complex(re * factor, im * factor);
    }

    public Complex conjugate() {
        return new Complex(re, -im);
    }

    /** The squared magnitude. */
    public double normSquared() {
        return re * re + im * im;
    }
}
