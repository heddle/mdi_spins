package edu.cnu.mdi.spins.model;

/** A direction in space: polar angle from z and azimuth from x, in radians. */
public record Direction(double theta, double phi) implements Observable {

    public static final Direction X = new Direction(Math.PI / 2, 0);
    public static final Direction Y = new Direction(Math.PI / 2, Math.PI / 2);
    public static final Direction Z = new Direction(0, 0);

    public Direction {
        if (!Double.isFinite(theta) || !Double.isFinite(phi)) {
            throw new IllegalArgumentException("Angles must be finite");
        }
    }

    public static Direction ofDegrees(double theta, double phi) {
        return new Direction(Math.toRadians(theta), Math.toRadians(phi));
    }
}
