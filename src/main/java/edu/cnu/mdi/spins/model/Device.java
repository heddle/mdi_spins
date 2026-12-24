package edu.cnu.mdi.spins.model;

import java.util.Objects;

/** Something on the bench. Its id is unique within an experiment. */
public sealed interface Device {

    String id();

    /** The number of outputs, numbered from 0. */
    int outputs(SpinSystem system);

    /** The source of the atoms. */
    record Gun(String id, InitialState state) implements Device {
        public Gun {
            Objects.requireNonNull(id);
            Objects.requireNonNull(state);
        }

        @Override
        public int outputs(SpinSystem system) {
            return 1;
        }
    }

    /**
     * Separates the atoms by the value of an observable, such as the spin along a
     * direction, with one output for each of {@link SpinSystem#outcomes}. If watched, it also records which output
     * each atom took.
     */
    record Analyzer(String id, Observable observable, boolean watched) implements Device {
        public Analyzer {
            Objects.requireNonNull(id);
            Objects.requireNonNull(observable);
        }

        @Override
        public int outputs(SpinSystem system) {
            return system.dimension();
        }
    }

    /** Turns the state by an angle, in radians, about an observable such as a direction. */
    record Magnet(String id, Observable observable, double angle) implements Device {
        public Magnet {
            Objects.requireNonNull(id);
            Objects.requireNonNull(observable);
            if (!Double.isFinite(angle)) {
                throw new IllegalArgumentException("The angle must be finite");
            }
        }

        @Override
        public int outputs(SpinSystem system) {
            return 1;
        }
    }

    /**
     * Counts the atoms that reach it. If its output is connected it passes them on
     * with their spin untouched; otherwise they stop here.
     */
    record Counter(String id) implements Device {
        public Counter {
            Objects.requireNonNull(id);
        }

        @Override
        public int outputs(SpinSystem system) {
            return 1;
        }
    }
}
