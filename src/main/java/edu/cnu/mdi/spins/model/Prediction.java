package edu.cnu.mdi.spins.model;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** Where the atoms of an experiment end up, and how likely each fate is. */
public record Prediction(List<Fate> fates) {

    /**
     * What a device recorded as an atom went through it.
     *
     * @param device a watched analyzer, or a counter that passes atoms on
     * @param output the output the atom took, or -1 for a counter
     */
    public record Sighting(String device, int output) {
        public boolean counted() {
            return output < 0;
        }
    }

    /**
     * One distinguishable outcome for an atom.
     *
     * @param device      the counter where the atom stopped, or the device it left
     *                    through an unconnected output
     * @param output      that unconnected output, or -1 for a counter
     * @param sightings   what was recorded on the way, in order
     * @param probability the fraction of atoms with this fate
     */
    public record Fate(String device, int output, List<Sighting> sightings, double probability) {
        public Fate {
            sightings = List.copyOf(sightings);
        }

        /** Whether the atom stopped in a counter. */
        public boolean counted() {
            return output < 0;
        }

        /** Every counter the atom reached, whether or not it stopped there. */
        public List<String> counters() {
            List<String> counters = new ArrayList<>();
            sightings.stream().filter(Sighting::counted).forEach(s -> counters.add(s.device()));
            if (counted()) {
                counters.add(device);
            }
            return counters;
        }
    }

    public Prediction {
        fates = List.copyOf(fates);
    }

    /** The probability that an atom reaches a counter. */
    public double at(String counter) {
        return fates.stream().filter(f -> f.counters().contains(counter))
                .mapToDouble(Fate::probability).sum();
    }

    /** The probability that an atom leaves through an unconnected output. */
    public double lost() {
        return fates.stream().filter(f -> !f.counted()).mapToDouble(Fate::probability).sum();
    }

    /**
     * The probability that an atom leaves through one unconnected output. What was
     * recorded on the way splits an exit into several fates, which are added here.
     */
    public double leaving(String device, int output) {
        return fates.stream().filter(f -> !f.counted() && f.output() == output && f.device().equals(device))
                .mapToDouble(Fate::probability).sum();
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
