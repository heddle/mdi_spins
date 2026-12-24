package edu.cnu.mdi.spins.sim;

import java.util.Map;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

import edu.cnu.mdi.spins.model.Engine;
import edu.cnu.mdi.spins.model.Experiment;
import edu.cnu.mdi.spins.model.ExperimentException;
import edu.cnu.mdi.spins.model.Prediction;

/** Repeats an experiment with one magnet set to a range of angles, in degrees. */
public final class Scan {

    /** Two whole turns, after which spin 1/2 is back where it started. */
    public static final int RANGE = 720;

    private Scan() {
    }

    /**
     * The prediction at each angle from zero to {@link #RANGE}. Angles at which
     * the beams cannot be joined are left out.
     */
    public static Map<Integer, Prediction> predict(Experiment experiment, String magnet, int step) {
        Map<Integer, Prediction> predictions = new TreeMap<>();
        for (int angle = 0; angle <= RANGE; angle += step) {
            try {
                predictions.put(angle, Engine.solve(experiment.withMagnet(magnet, Math.toRadians(angle))));
            } catch (ExperimentException e) {
                // There is nothing to see at this angle.
            }
        }
        return predictions;
    }

    /** Sends atoms through the experiment at each angle. */
    public static Map<Integer, Tally> measure(Map<Integer, Prediction> predictions, int atoms,
            RandomGenerator random) {
        Map<Integer, Tally> tallies = new TreeMap<>();
        predictions.forEach((angle, prediction) -> {
            Tally tally = new Tally();
            tally.send(prediction, atoms, random);
            tallies.put(angle, tally);
        });
        return tallies;
    }
}
