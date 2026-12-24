package edu.cnu.mdi.spins.model;

import java.util.List;
import java.util.random.RandomGenerator;

/** Where the atoms of an experiment end up, and how likely each fate is. */
public record Prediction(List<Fate> fates) {

    /** What a watched analyzer saw: the output an atom took. */
    public record Sighting(String analyzer, int output) {
    }

    /**
     * One distinguishable outcome for an atom.
     *
     * @param device      the counter that caught the atom, or the device it left
     *                    through an unconnected output
     * @param output      that unconnected output, or -1 for a counter
     * @param sightings   what the watched analyzers saw on the way, in order
     * @param probability the fraction of atoms with this fate
     */
    public record Fate(String device, int output, List<Sighting> sightings, double probability) {
        public Fate {
            sightings = List.copyOf(sightings);
        }

        public boolean counted() {
            return output < 0;
        }
    }

    public Prediction {
        fates = List.copyOf(fates);
    }

    /** The probability that an atom reaches a counter. */
    public double at(String counter) {
        return fates.stream().filter(f -> f.counted() && f.device().equals(counter))
                .mapToDouble(Fate::probability).sum();
    }

    /** The probability that an atom leaves through an unconnected output. */
    public double lost() {
        return fates.stream().filter(f -> !f.counted()).mapToDouble(Fate::probability).sum();
    }

    /** Sends one atom through the experiment. */
    public Fate sample(RandomGenerator random) {
        double left = random.nextDouble() * fates.stream().mapToDouble(Fate::probability).sum();
        Fate last = null;
        for (Fate fate : fates) {
            if (fate.probability() > 0) {
                last = fate;
                left -= fate.probability();
                if (left < 0) {
                    break;
                }
            }
        }
        return last;
    }
}
