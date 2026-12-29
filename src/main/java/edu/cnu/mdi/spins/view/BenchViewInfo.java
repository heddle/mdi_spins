package edu.cnu.mdi.spins.view;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Information about the {@link BenchView}. */
final class BenchViewInfo extends SpinsInfo {

    @Override
    public String getTitle() {
        return "The Bench";
    }

    @Override
    public String getPurpose() {
        return "Build Stern-Gerlach experiments from analyzers, magnets and counters, send atoms through them "
                + "one at a time or by the thousand, and compare the counts with quantum theory. "
                + "To begin, pick a lab from the Labs menu and follow the notes under the bench.";
    }

    @Override
    List<Section> usage() {
        return List.of(
                Section.of("The devices",
                        "The gun sends out the atoms. There is always exactly one.",
                        "An analyzer separates atoms by their spin along its direction, one output for each "
                                + "result: two for spin 1/2, three for spin 1 and SU(3).",
                        "A magnet turns the spin about its direction by the angle you set.",
                        "A counter counts the atoms that reach it. Connect its output and it passes them on, "
                                + "so it can go anywhere."),
                Section.of("Build an experiment",
                        "Click a device in the palette, then click the bench to put it there. Drag it to move it.",
                        "To wire devices, click Connect, click an output, then click the device it feeds. Press Esc "
                                + "when done. With the pointer, you can also drag from an output.",
                        "An output with no wire ends in a beam stop, a small dark bar. Wire the output and the stop "
                                + "is gone.",
                        "To insert a device into a wire, pick it from the palette and click the wire.",
                        "An output holds one wire, and a new one replaces it. Several wires may enter one device.",
                        "To remove a device or wire, select it and press Delete."),
                Section.of("Change a device",
                        "Select a device to see its settings in the panel.",
                        "Double-click an analyzer or magnet to step through X, Y and Z, or through the matrices "
                                + "of SU(3).",
                        "Tick \"Watch which way atoms go\" on an analyzer to record the output each atom takes.",
                        "The gun can send random atoms, atoms with spin up along a direction, or one of four unknown "
                                + "states to work out from the counts.",
                        "Set the gun to \"User state\" to type the state vector yourself, with amplitudes such as "
                                + "-i, 0.5+0.5i, sqrt(3)/2 or exp(i pi/3). They are normalized for you."),
                Section.of("Send atoms",
                        "Send from 1 to 10,000 atoms at a time, or press Go to keep them coming.",
                        "The green bar in a counter is its share of the atoms, with the standard error. The orange "
                                + "line is the theory. Turn off \"Show theory\" to hide every prediction.",
                        "The numbers at a beam stop are the share of the atoms that end there, with the theory in "
                                + "brackets. The final counters and the stops add up to 100%. They go where there is "
                                + "room. If there is none, three dots take their place: point at them to read the "
                                + "numbers.",
                        "\"Not counted\" is the number of atoms that no counter recorded. An atom can pass through a "
                                + "counter and then end at a stop, so the stops can hold more than that.",
                        "Counts start again from zero when the experiment changes, but not when a device is only "
                                + "moved.",
                        "\u03c7\u00b2 compares all the counts with theory at once, those at the stops too. It appears when "
                                + "every possible result expects at least 5 atoms. The p-value is how often a "
                                + "correct theory would do at least this badly.",
                        "To save a picture of any view, right-click it and choose Save Image. On the bench, right-click "
                                + "an empty place.",
                        "\"Fringe plot\" and \"Bloch sphere\" open views with information pages of their own."));
    }

    @Override
    Section physics() {
        return Section.of("The physics",
                "Beams that are joined again interfere if nothing recorded which way the atoms went. A watched "
                        + "analyzer, or a counter in one arm, makes that record, and the interference is gone.",
                "Beams can be joined at an analyzer or magnet only if their spin states are orthogonal whatever the "
                        + "gun sends. Otherwise the panel says where the problem is and the predictions go blank.",
                "A magnet turns spin 1/2 and spin 1 by the same angle. A whole turn of 360\u00b0 changes the sign of "
                        + "a spin-1/2 state, which only interference can show.",
                "SU(3) atoms have three states and no direction in space. Analyzers and magnets are set to one of "
                        + "the Gell-Mann matrices \u03bb1 to \u03bb8, or to Sz. A magnet turns the state by its "
                        + "angle about half of \u03bb, or about the whole of Sz.",
                "The basis states of a user state have the usual textbook phases: their first component along Z "
                        + "that is not zero is positive.");
    }

    @Override
    public Map<String, String> getKeyboardShortcuts() {
        Map<String, String> keys = new LinkedHashMap<>();
        keys.put("Esc", "Put down the Connect tool or a device from the palette");
        keys.put("Delete", "Remove what is selected");
        keys.put(MENU_KEY + "+Z", "Undo");
        keys.put(MENU_KEY + "+Shift+Z", "Redo");
        keys.put(MENU_KEY + "+O", "Open an experiment");
        keys.put(MENU_KEY + "+Shift+S", "Save the experiment");
        return keys;
    }

    @Override
    public String getTechnicalNotes() {
        return "The theory is worked out exactly from the state vectors, not estimated from simulated atoms. The "
                + "atoms are then sent at random with those probabilities.";
    }
}
