package edu.cnu.mdi.spins.view;

import java.util.List;

/** Information about the {@link BlochView}. */
final class BlochViewInfo extends SpinsInfo {

    @Override
    public String getTitle() {
        return "The Bloch Sphere";
    }

    @Override
    public String getPurpose() {
        return "Shows the spin of the atoms at the device or wire selected on the bench, as an arrow in a sphere. "
                + "It is only for spin 1/2.";
    }

    @Override
    List<Section> usage() {
        return List.of(
                Section.of("Choose what to show",
                        "Select a wire, the gun or a counter to see the spin of the atoms there.",
                        "Select an analyzer to see the spin of the atoms entering it, its axis in red, and how it "
                                + "will split them.",
                        "Select a magnet to see the spin before (pale) and after (blue), with the magnet's axis and "
                                + "the path of the turn in red.",
                        "Tick \"Keep showing this\" to watch one device while you change another.",
                        "Drag the sphere to look from another side."),
                Section.of("Read it",
                        "An arrow that reaches the surface means every atom is in the same state.",
                        "A shorter arrow means the atoms are in a mixture of states. Unpolarized atoms have only a "
                                + "dot at the center.",
                        "The text below gives the share of the atoms that are here and the arrow's x, y and z.",
                        "It is part of the theory, so it is empty while \"Show theory\" is off on the bench."));
    }

    @Override
    Section physics() {
        return Section.of("The physics",
                "Each component of the arrow is the average result of measuring along that axis, counting up as +1 "
                        + "and down as -1. An analyzer along the arrow sends the most atoms up.",
                "Opposite points on the sphere are orthogonal states: up and down along Z are the two poles, not at "
                        + "right angles.",
                "The arrow does not show the overall phase of a state. After a turn of 360\u00b0 it is back where it "
                        + "began, though the state has changed sign.");
    }

    @Override
    public String getTechnicalNotes() {
        return "The sphere is drawn with OpenGL, which takes a few seconds to start the first time.";
    }
}
