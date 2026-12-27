package edu.cnu.mdi.spins.sim;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

import org.apache.commons.math3.special.Gamma;

import edu.cnu.mdi.spins.model.Prediction;
import edu.cnu.mdi.spins.model.Prediction.Fate;

/** Atoms sent through an experiment one at a time, and where they were counted. */
public final class Tally {

    /** Below this many expected atoms the chi-squared distribution is a poor guide. */
    private static final double MIN_EXPECTED = 5;
    /** Smaller probabilities are rounding error. */
    private static final double MIN_PROBABILITY = 1.0e-12;

    private final Map<String, Long> counts = new HashMap<>();
    private long sent;
    private final Map<Exit, Long> exits = new HashMap<>();
    private long uncounted;
    private Fate last;

    /** An unconnected output of a device. */
    private record Exit(String device, int output) {
    }

    /**
     * How well counts agree with theory.
     *
     * @param chance how often counts would differ from a correct theory by at
     *               least this much
     */
    public record Agreement(double chiSquared, int degreesOfFreedom, double chance) {
    }

    public void send(Prediction prediction, int atoms, RandomGenerator random) {
        for (int i = 0; i < atoms; i++) {
            last = prediction.sample(random);
            sent++;
            List<String> counters = last.counters();
            counters.forEach(counter -> counts.merge(counter, 1L, Long::sum));
            if (!last.counted()) {
                exits.merge(new Exit(last.device(), last.output()), 1L, Long::sum);
            }
            uncounted += counters.isEmpty() ? 1 : 0;
        }
    }

    public void clear() {
        counts.clear();
        sent = 0;
        exits.clear();
        uncounted = 0;
        last = null;
    }

    public long sent() {
        return sent;
    }

    public long count(String counter) {
        return counts.getOrDefault(counter, 0L);
    }

    /** The atoms that left through unconnected outputs. */
    public long lost() {
        return exits.values().stream().mapToLong(Long::longValue).sum();
    }

    /** The atoms that left through one unconnected output. */
    public long lost(String device, int output) {
        return exits.getOrDefault(new Exit(device, output), 0L);
    }

    /** The atoms that no counter recorded. */
    public long uncounted() {
        return uncounted;
    }

    /** The fate of the latest atom, or {@code null}. */
    public Fate last() {
        return last;
    }

    /** The fraction of atoms at a counter, or NaN before any are sent. */
    public double fraction(String counter) {
        return (double) count(counter) / sent;
    }

    /**
     * The standard error of {@link #fraction}, or NaN before any atoms are sent.
     * One extra atom each way keeps it above zero when all or none are counted.
     */
    public double error(String counter) {
        double f = (count(counter) + 1.0) / (sent + 2.0);
        return Math.sqrt(f * (1 - f) / sent);
    }

    /**
     * Compares where the atoms ended with the prediction they came from. Counts
     * made on the way are left out, so that no atom is used twice. Each counter and
     * each unconnected output is a result of its own.
     *
     * @return {@code null} if there are too few atoms, or only one possible result
     */
    public Agreement compare(Prediction prediction) {
        Set<String> counters = new HashSet<>();
        prediction.fates().stream().filter(Fate::counted).forEach(f -> counters.add(f.device()));
        Set<Exit> outputs = new HashSet<>();
        prediction.fates().stream().filter(f -> !f.counted())
                .forEach(f -> outputs.add(new Exit(f.device(), f.output())));
        double chiSquared = 0;
        int results = 0;
        for (String counter : counters) {
            double p = prediction.at(counter);
            if (p > MIN_PROBABILITY) {
                if (p * sent < MIN_EXPECTED) {
                    return null;
                }
                chiSquared += term(count(counter), p * sent);
                results++;
            }
        }
        for (Exit exit : outputs) {
            double p = prediction.leaving(exit.device(), exit.output());
            if (p > MIN_PROBABILITY) {
                if (p * sent < MIN_EXPECTED) {
                    return null;
                }
                chiSquared += term(lost(exit.device(), exit.output()), p * sent);
                results++;
            }
        }
        int freedom = results - 1;
        return freedom < 1 ? null
                : new Agreement(chiSquared, freedom, Gamma.regularizedGammaQ(freedom / 2.0, chiSquared / 2));
    }

    private static double term(double observed, double expected) {
        return (observed - expected) * (observed - expected) / expected;
    }
}
