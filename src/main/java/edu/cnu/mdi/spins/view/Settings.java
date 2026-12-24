package edu.cnu.mdi.spins.view;

import edu.cnu.mdi.spins.model.Direction;

/**
 * What can be set on a device. Each kind uses only some of it. Angles are in
 * degrees.
 *
 * @param theta   polar angle of the direction
 * @param phi     azimuth of the direction
 * @param turn    how far a magnet turns the spin
 * @param watched whether an analyzer records the output each atom takes
 * @param source  the state of the atoms from a gun
 */
record Settings(double theta, double phi, double turn, boolean watched, Source source) {

    static final Settings DEFAULT = new Settings(0, 0, 90, false, Source.RANDOM);

    Settings along(double newTheta, double newPhi) {
        return new Settings(newTheta, newPhi, turn, watched, source);
    }

    /** Along X, Y or Z, or along 90, 45 degrees for any other name. */
    Settings along(String axis) {
        return switch (axis) {
            case "X" -> along(90, 0);
            case "Y" -> along(90, 90);
            case "Z" -> along(0, 0);
            default -> along(90, 45);
        };
    }

    Settings turning(double newTurn) {
        return new Settings(theta, phi, newTurn, watched, source);
    }

    Settings watching(boolean newWatched) {
        return new Settings(theta, phi, turn, newWatched, source);
    }

    Settings from(Source newSource) {
        return new Settings(theta, phi, turn, watched, newSource);
    }

    /** X, Y, Z, or n for any other direction. */
    String axis() {
        if (theta == 0) {
            return "Z";
        }
        if (theta == 90 && phi == 0) {
            return "X";
        }
        return theta == 90 && phi == 90 ? "Y" : "n";
    }

    Direction direction() {
        return Direction.ofDegrees(theta, phi);
    }
}
