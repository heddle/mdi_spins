package edu.cnu.mdi.spins.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import edu.cnu.mdi.spins.model.Experiment.Connection;
import edu.cnu.mdi.spins.model.Prediction.Fate;
import edu.cnu.mdi.spins.model.Prediction.Sighting;

/**
 * Works out where the atoms go by following amplitudes, not atoms, along every
 * path.
 *
 * <p>
 * Each beam carries the matrix that takes the initial spin state to the state in
 * that beam. An analyzer projects it, a magnet rotates it, and beams that meet
 * add. Beams are kept apart by what the watched analyzers have seen, so paths
 * that were told apart never interfere.
 * </p>
 */
public final class Engine {

    /** Squared amplitudes below this are rounding error. */
    private static final double EPS = 1.0e-20;

    /** An atom's sightings so far, and the matrix that takes it here. */
    private record Beam(List<Sighting> sightings, Matrix matrix) {
    }

    private Engine() {
    }

    /**
     * @throws ExperimentException if beams meet that no device could join
     *                             without losing atoms
     */
    public static Prediction solve(Experiment experiment) {
        SpinSystem system = experiment.system();
        InitialState initial = null;
        Map<String, List<Beam>> arriving = new HashMap<>();
        List<Fate> fates = new ArrayList<>();

        for (Device device : experiment.inOrder()) {
            List<Beam> in = arriving.getOrDefault(device.id(), List.of());
            if (device instanceof Device.Gun gun) {
                initial = gun.state();
                in = List.of(new Beam(List.of(), Matrix.identity(system.dimension())));
            } else if (in.isEmpty()) {
                continue;
            }

            if (device instanceof Device.Counter) {
                // The atoms stop here, so there is nothing to join.
                addFates(fates, device.id(), -1, in, initial);
                continue;
            }
            for (int output = 0; output < device.outputs(system); output++) {
                List<Beam> out = pass(system, device, output, join(device, in));
                String to = destination(experiment, device.id(), output);
                if (to == null) {
                    addFates(fates, device.id(), output, out, initial);
                } else {
                    arriving.computeIfAbsent(to, k -> new ArrayList<>()).addAll(out);
                }
            }
        }
        return new Prediction(fates);
    }

    private static String destination(Experiment experiment, String id, int output) {
        return experiment.connections().stream()
                .filter(c -> c.from().equals(id) && c.output() == output)
                .map(Connection::to).findFirst().orElse(null);
    }

    private static List<Beam> pass(SpinSystem system, Device device, int output, List<Beam> in) {
        List<Beam> out = new ArrayList<>();
        for (Beam beam : in) {
            List<Sighting> sightings = beam.sightings();
            Matrix matrix = beam.matrix();
            if (device instanceof Device.Analyzer analyzer) {
                matrix = Matrix.projector(system.eigenstate(analyzer.direction(), output)).times(matrix);
                if (analyzer.watched()) {
                    sightings = new ArrayList<>(sightings);
                    sightings.add(new Sighting(analyzer.id(), output));
                }
            } else if (device instanceof Device.Magnet magnet) {
                matrix = system.rotation(magnet.direction(), magnet.angle()).times(matrix);
            }
            if (matrix.maxNormSquared() > EPS) {
                out.add(new Beam(sightings, matrix));
            }
        }
        return out;
    }

    /**
     * Adds the amplitudes of beams with the same sightings. Joining keeps every
     * atom only if the beams' states are orthogonal for any initial state.
     */
    private static List<Beam> join(Device device, List<Beam> in) {
        Map<List<Sighting>, List<Matrix>> groups = new LinkedHashMap<>();
        for (Beam beam : in) {
            groups.computeIfAbsent(beam.sightings(), k -> new ArrayList<>()).add(beam.matrix());
        }
        List<Beam> joined = new ArrayList<>();
        groups.forEach((sightings, matrices) -> {
            Matrix sum = matrices.get(0);
            for (int i = 1; i < matrices.size(); i++) {
                for (int j = 0; j < i; j++) {
                    if (matrices.get(j).adjoint().times(matrices.get(i)).maxNormSquared() > EPS) {
                        throw new ExperimentException("The beams entering " + device.id()
                                + " cannot be joined: their spin states overlap");
                    }
                }
                sum = sum.plus(matrices.get(i));
            }
            joined.add(new Beam(sightings, sum));
        });
        return joined;
    }

    /** One fate for each different set of sightings. */
    private static void addFates(List<Fate> fates, String device, int output, List<Beam> beams,
            InitialState initial) {
        Map<List<Sighting>, Double> probabilities = new LinkedHashMap<>();
        for (Beam beam : beams) {
            double probability = initial.components().stream()
                    .mapToDouble(c -> c.weight() * beam.matrix().times(c.state()).normSquared())
                    .sum();
            probabilities.merge(beam.sightings(), probability, Double::sum);
        }
        probabilities.forEach((sightings, probability) -> fates
                .add(new Fate(device, output, sightings, probability)));
    }
}
