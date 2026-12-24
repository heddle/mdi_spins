package edu.cnu.mdi.spins.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Devices and the connections between them. Construction fails with an
 * {@link ExperimentException} unless there is one gun, every connection fits,
 * and no path leads back to where it started.
 */
public record Experiment(SpinSystem system, List<Device> devices, List<Connection> connections) {

    /** A path from an output of one device to the input of another. */
    public record Connection(String from, int output, String to) {
    }

    public Experiment {
        devices = List.copyOf(devices);
        connections = List.copyOf(connections);
        Map<String, Device> byId = byId(devices);
        if (devices.stream().filter(Device.Gun.class::isInstance).count() != 1) {
            throw new ExperimentException("There must be exactly one gun");
        }
        Set<List<Object>> used = new HashSet<>();
        for (Connection c : connections) {
            Device from = byId.get(c.from());
            Device to = byId.get(c.to());
            if (from == null || to == null) {
                throw new ExperimentException("Connection to a missing device: " + c);
            }
            if (c.output() < 0 || c.output() >= from.outputs(system)) {
                throw new ExperimentException(from.id() + " has no output " + c.output());
            }
            if (to instanceof Device.Gun) {
                throw new ExperimentException("Nothing can lead into the gun");
            }
            if (!used.add(List.of(c.from(), c.output()))) {
                throw new ExperimentException(
                        "Output " + c.output() + " of " + from.id() + " is connected twice");
            }
        }
        for (Device device : devices) {
            if (device instanceof Device.Gun gun && gun.state().dimension() != system.dimension()) {
                throw new ExperimentException("The gun's state is for a different kind of atom");
            }
            Observable observable = device instanceof Device.Analyzer a ? a.observable()
                    : device instanceof Device.Magnet m ? m.observable() : null;
            if (observable != null && !system.has(observable)) {
                throw new ExperimentException(device.id() + " is set for a different kind of atom");
            }
        }
        inOrder(devices, connections);
    }

    /** This experiment with one magnet set to another angle, in radians. */
    public Experiment withMagnet(String id, double angle) {
        return new Experiment(system, devices.stream()
                .map(d -> d instanceof Device.Magnet m && m.id().equals(id)
                        ? new Device.Magnet(id, m.observable(), angle) : d)
                .toList(), connections);
    }

    private static Map<String, Device> byId(List<Device> devices) {
        Map<String, Device> byId = new LinkedHashMap<>();
        for (Device device : devices) {
            if (byId.put(device.id(), device) != null) {
                throw new ExperimentException("Two devices are called " + device.id());
            }
        }
        return byId;
    }

    /** The devices ordered so that every connection leads forward. */
    List<Device> inOrder() {
        return inOrder(devices, connections);
    }

    private static List<Device> inOrder(List<Device> devices, List<Connection> connections) {
        List<Device> ordered = new ArrayList<>();
        Map<String, Device> waiting = byId(devices);
        while (!waiting.isEmpty()) {
            List<Device> ready = waiting.values().stream()
                    .filter(d -> connections.stream()
                            .noneMatch(c -> c.to().equals(d.id()) && waiting.containsKey(c.from())))
                    .toList();
            if (ready.isEmpty()) {
                throw new ExperimentException("The connections form a loop");
            }
            ready.forEach(d -> waiting.remove(d.id()));
            ordered.addAll(ready);
        }
        return ordered;
    }
}
