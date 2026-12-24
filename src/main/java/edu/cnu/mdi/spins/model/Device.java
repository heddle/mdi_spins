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
     * Separates the atoms by spin along a direction, with one output for each
     * of {@link SpinSystem#outcomes}. If watched, it also records which output
     * each atom took.
     */
    record Analyzer(String id, Direction direction, boolean watched) implements Device {
        public Analyzer {
            Objects.requireNonNull(id);
            Objects.requireNonNull(direction);
        }

        @Override
        public int outputs(SpinSystem system) {
            return system.dimension();
        }
    }

    /** Turns the spin by an angle, in radians, about a direction. */
    record Magnet(String id, Direction direction, double angle) implements Device {
        public Magnet {
            Objects.requireNonNull(id);
            Objects.requireNonNull(direction);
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
