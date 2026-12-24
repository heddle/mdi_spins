package edu.cnu.mdi.spins.view;

import java.util.List;

import edu.cnu.mdi.spins.model.SpinSystem;

/** The outputs of a device. */
enum Port {
    /** The only output of a gun or magnet. */
    OUT(0),
    UP(1),
    MIDDLE(0),
    DOWN(-1);

    /** Where it is: 1 is near the top of the device and -1 near the bottom. */
    final int side;

    Port(int side) {
        this.side = side;
    }

    /** A device's outputs, in the order the engine numbers them. */
    static List<Port> of(Kind kind, SpinSystem system) {
        return switch (kind) {
            case GUN, MAGNET -> List.of(OUT);
            case ANALYZER -> system == SpinSystem.SPIN_HALF ? List.of(UP, DOWN) : List.of(UP, MIDDLE, DOWN);
            case COUNTER -> List.of();
        };
    }
}
