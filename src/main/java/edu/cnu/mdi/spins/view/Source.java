package edu.cnu.mdi.spins.view;

import edu.cnu.mdi.spins.model.InitialState;
import edu.cnu.mdi.spins.model.Observable;
import edu.cnu.mdi.spins.model.SpinSystem;

/** The choices for the state of the atoms leaving the gun. */
enum Source {
    RANDOM("Random"),
    UP("Spin up along a direction"),
    UNKNOWN_1("Unknown 1"),
    UNKNOWN_2("Unknown 2"),
    UNKNOWN_3("Unknown 3"),
    UNKNOWN_4("Unknown 4"),
    USER("User state");

    private final String label;

    Source(String label) {
        this.label = label;
    }

    /** @param observable used only by {@link #UP} */
    InitialState state(SpinSystem system, Observable observable) {
        return switch (this) {
            case RANDOM -> InitialState.random(system);
            case UP -> InitialState.pure(system.topState(observable));
            case USER -> throw new IllegalArgumentException("The user state is kept in Settings");
            default -> InitialState.unknowns(system).get(ordinal() - UNKNOWN_1.ordinal());
        };
    }

    @Override
    public String toString() {
        return label;
    }
}
