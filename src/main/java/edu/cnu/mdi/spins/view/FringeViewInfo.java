package edu.cnu.mdi.spins.view;

import java.util.List;

/** Information about the {@link FringeView}. */
final class FringeViewInfo extends SpinsInfo {

    @Override
    public String getTitle() {
        return "The Fringe Plot";
    }

    @Override
    public String getPurpose() {
        return "Shows how the share of atoms at one counter depends on the angle of one magnet. "
                + "When beams interfere, the share rises and falls with the angle. These are the fringes.";
    }

    @Override
    List<Section> usage() {
        return List.of(
                Section.of("Make a plot",
                        "Put at least one magnet and one counter on the bench, and choose them at the top.",
                        "Press Measure to send atoms at every 20\u00b0 from 0\u00b0 to 720\u00b0. The number beside "
                                + "it is how many are sent at each angle.",
                        "The magnet on the bench keeps its own angle, and the counters there do not change.",
                        "Measuring again replaces the earlier points."),
                Section.of("Read it",
                        "The orange line is the theory. It is hidden while \"Show theory\" is off on the bench.",
                        "The blue points are measured, with bars of one standard error. About a third of them should "
                                + "miss the line by more than their bar.",
                        "The points are cleared when anything but this magnet's angle changes on the bench.",
                        "If the theory is squares with gaps, the beams cannot be joined at the missing angles."));
    }

    @Override
    Section physics() {
        return Section.of("The physics",
                "The angle runs to 720\u00b0, two whole turns, because one turn changes the sign of a spin-1/2 "
                        + "state. With a magnet in one arm of an interferometer, that sign shows and the fringes "
                        + "repeat only every 720\u00b0. With no second beam to compare with, they repeat every "
                        + "360\u00b0.",
                "Watch the analyzer that splits the beams, or put a counter in one arm, and the interference is "
                        + "gone.",
                "Four times as many atoms make the error bars half as long.");
    }
}
