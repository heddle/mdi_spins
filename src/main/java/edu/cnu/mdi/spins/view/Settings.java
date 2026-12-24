package edu.cnu.mdi.spins.view;

import edu.cnu.mdi.spins.model.Direction;
import edu.cnu.mdi.spins.model.Generator;
import edu.cnu.mdi.spins.model.InitialState;
import edu.cnu.mdi.spins.model.Observable;
import edu.cnu.mdi.spins.model.SpinSystem;

/**
 * What can be set on a device. Each kind uses only some of it. Angles are in
 * degrees.
 *
 * @param theta   polar angle of the direction
 * @param phi     azimuth of the direction
 * @param turn    how far a magnet turns the spin
 * @param watched whether an analyzer records the output each atom takes
 * @param source  the state of the atoms from a gun
 * @param generator what SU(3) atoms have in place of a direction
 * @param user    the state of the atoms if it is typed in
 */
record Settings(double theta, double phi, double turn, boolean watched, Source source, Generator generator,
        UserState user) {

    static final Settings DEFAULT = new Settings(0, 0, 90, false, Source.RANDOM,
            Generator.LAMBDA_3, UserState.DEFAULT);

    Settings along(double newTheta, double newPhi) {
        return new Settings(newTheta, newPhi, turn, watched, source, generator, user);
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
        return new Settings(theta, phi, newTurn, watched, source, generator, user);
    }

    Settings watching(boolean newWatched) {
        return new Settings(theta, phi, turn, newWatched, source, generator, user);
    }

    Settings from(Source newSource) {
        return new Settings(theta, phi, turn, watched, newSource, generator, user);
    }

    Settings with(Generator newGenerator) {
        return new Settings(theta, phi, turn, watched, source, newGenerator, user);
    }

    Settings with(UserState newUser) {
        return new Settings(theta, phi, turn, watched, source, generator, newUser);
    }

    /** Along the next of X, Y and Z, or the next generator of SU(3). */
    Settings next(SpinSystem system) {
        if (system == SpinSystem.SU3) {
            Generator[] all = Generator.values();
            return with(all[(generator.ordinal() + 1) % all.length]);
        }
        return along(switch (axis()) {
            case "X" -> "Y";
            case "Y" -> "Z";
            default -> "X";
        });
    }

    /** The state of the atoms from a gun. */
    InitialState state(SpinSystem system) {
        return source == Source.USER ? user.state(system) : source.state(system, observable(system));
    }

    /** What an analyzer measures or a magnet turns about. */
    Observable observable(SpinSystem system) {
        return system == SpinSystem.SU3 ? generator : direction();
    }

    /** A short name for {@link #observable}. */
    String symbol(SpinSystem system) {
        return system == SpinSystem.SU3 ? generator.symbol() : axis();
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
