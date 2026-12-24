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
 * add. Beams are kept apart by what watched analyzers and counters have recorded,
 * so paths that were told apart never interfere.
 * </p>
 */
public final class Engine {

    /** Squared amplitudes below this are rounding error. */
    private static final double EPS = 1.0e-20;

    /** An atom's sightings so far, and the matrix that takes it here. */
    private record Beam(List<Sighting> sightings, Matrix matrix) {
    }

    /** Told about the beams at each output of a device, and at its input as output -1. */
    private interface Observer {
        void see(String device, int output, List<Beam> beams, InitialState initial);
    }

    private Engine() {
    }

    /**
     * @throws ExperimentException if beams meet that no device could join
     *                             without losing atoms
     */
    public static Prediction solve(Experiment experiment) {
        return follow(experiment, (device, output, beams, initial) -> { });
    }

    /**
     * Works out the spin of the atoms in every beam.
     *
     * @throws ExperimentException as {@link #solve} does
     */
    public static BeamSpins spins(Experiment experiment) {
        if (experiment.system() != SpinSystem.SPIN_HALF) {
            throw new IllegalArgumentException("Only spin 1/2 has a Bloch sphere");
        }
        Map<BeamSpins.Place, Polarization> spins = new HashMap<>();
        follow(experiment, (device, output, beams, initial) -> {
            Polarization spin = polarization(beams, initial);
            if (spin != null) {
                spins.put(new BeamSpins.Place(device, output), spin);
            }
        });
        return new BeamSpins(spins);
    }

    /** Beams with different sightings, and the parts of a mixture, add without interfering. */
    private static Polarization polarization(List<Beam> beams, InitialState initial) {
        double share = 0;
        double x = 0;
        double y = 0;
        double z = 0;
        for (Beam beam : beams) {
            for (InitialState.Component component : initial.components()) {
                StateVector state = beam.matrix().times(component.state());
                Complex up = state.get(0);
                Complex down = state.get(1);
                Complex cross = up.conjugate().times(down);
                share += component.weight() * state.normSquared();
                x += component.weight() * 2 * cross.re();
                y += component.weight() * 2 * cross.im();
                z += component.weight() * (up.normSquared() - down.normSquared());
            }
        }
        return share < EPS ? null : new Polarization(share, x / share, y / share, z / share);
    }

    private static Prediction follow(Experiment experiment, Observer observer) {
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

            if (device instanceof Device.Counter && destination(experiment, device.id(), 0) == null) {
                // The atoms stop here, so there is nothing to join.
                observer.see(device.id(), -1, in, initial);
                addFates(fates, device.id(), -1, in, initial);
                continue;
            }
            in = join(device, in);
            observer.see(device.id(), -1, in, initial);
            for (int output = 0; output < device.outputs(system); output++) {
                List<Beam> out = pass(system, device, output, in);
                observer.see(device.id(), output, out, initial);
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
            } else if (device instanceof Device.Counter counter) {
                sightings = new ArrayList<>(sightings);
                sightings.add(new Sighting(counter.id(), -1));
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
