package edu.cnu.mdi.spins.view;

/** The kinds of device, with their sizes on the bench in world units. */
enum Kind {
    GUN("Gun", 1.8, 1.0),
    ANALYZER("Analyzer", 2.0, 1.8),
    MAGNET("Magnet", 2.0, 1.2),
    COUNTER("Counter", 2.8, 1.2);

    final String label;
    final double width;
    final double height;

    Kind(String label, double width, double height) {
        this.label = label;
        this.width = width;
        this.height = height;
    }

    /** Whether the device has a direction. */
    boolean hasAxis() {
        return this == ANALYZER || this == MAGNET;
    }
}
