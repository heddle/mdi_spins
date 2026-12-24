package edu.cnu.mdi.spins.view;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import edu.cnu.mdi.spins.model.ComplexText;
import edu.cnu.mdi.spins.model.Generator;
import edu.cnu.mdi.spins.model.SpinSystem;

/**
 * A saved experiment, kept as JSON that is easy to read and to write by hand.
 *
 * @param version    of the file format
 * @param title      shown above the notes, may be left out
 * @param notes      what to do with the experiment, may be left out
 * @param hideTheory whether to open it with the predictions hidden
 */
record Setup(int version, String title, String notes, boolean hideTheory, SpinSystem system,
        List<Placed> devices, List<Wire> wires) {

    static final int VERSION = 1;
    /** Version 2 has the gun's user state, which earlier programs would take for a random one. */
    private static final int NEWEST = 2;

    /** The oldest version that has everything these devices use. */
    static int versionFor(List<DeviceItem> devices) {
        return devices.stream().anyMatch(d -> d.kind() == Kind.GUN && d.settings().source() == Source.USER)
                ? NEWEST : VERSION;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** A device. Settings that its kind does not use, or that have their usual value, may be left out. */
    record Placed(String name, Kind kind, double x, double y, Double theta, Double phi, Double turn,
            Boolean watched, Source source, Generator generator, String basis, List<String> amplitudes) {

        static Placed of(String name, Kind kind, double x, double y, Settings s) {
            boolean directed = kind.hasAxis() || kind == Kind.GUN && s.source() == Source.UP;
            boolean user = kind == Kind.GUN && s.source() == Source.USER;
            return new Placed(name, kind, x, y,
                    directed ? s.theta() : null, directed ? s.phi() : null,
                    kind == Kind.MAGNET ? s.turn() : null,
                    kind == Kind.ANALYZER && s.watched() ? true : null,
                    kind == Kind.GUN ? s.source() : null,
                    directed && s.generator() != Settings.DEFAULT.generator() ? s.generator() : null,
                    user ? s.user().basis() : null, user ? s.user().amplitudes() : null);
        }

        Settings settings() {
            Settings usual = Settings.DEFAULT;
            return new Settings(theta == null ? usual.theta() : theta, phi == null ? usual.phi() : phi,
                    turn == null ? usual.turn() : turn, watched == null ? usual.watched() : watched,
                    source == null ? usual.source() : source,
                    generator == null ? usual.generator() : generator,
                    new UserState(basis == null ? usual.user().basis() : basis,
                            amplitudes == null ? usual.user().amplitudes() : filled(amplitudes)));
        }

        /** Spin 1/2 needs only two amplitudes. */
        private static List<String> filled(List<String> amplitudes) {
            return amplitudes.size() == 2 ? List.of(amplitudes.get(0), amplitudes.get(1), "0") : amplitudes;
        }

        private boolean hasGoodState(SpinSystem system) {
            if (basis != null && !List.of("X", "Y", "Z").contains(basis)) {
                return false;
            }
            if (amplitudes == null) {
                return true;
            }
            try {
                amplitudes.forEach(ComplexText::parse);
            } catch (IllegalArgumentException | NullPointerException e) {
                return false;
            }
            return amplitudes.size() == 3 || amplitudes.size() == system.dimension();
        }
    }

    /** A wire between two named devices. */
    record Wire(String from, Port output, String to) {
    }

    Setup {
        title = title == null ? "" : title;
        notes = notes == null ? "" : notes;
    }

    void write(Path path) throws IOException {
        Files.writeString(path, GSON.toJson(this), StandardCharsets.UTF_8);
    }

    static Setup read(Path path) throws IOException {
        return parse(Files.readString(path, StandardCharsets.UTF_8));
    }

    /** @throws IOException if the text is not an experiment that can be set out */
    static Setup parse(String json) throws IOException {
        Setup setup;
        try {
            setup = GSON.fromJson(json, Setup.class);
        } catch (RuntimeException e) {
            throw new IOException("This is not a saved experiment", e);
        }
        if (setup == null || setup.version == 0) {
            throw new IOException("This is not a saved experiment");
        }
        if (setup.version > NEWEST) {
            throw new IOException("This was saved by a newer version of MDI Spins");
        }
        setup.check();
        return setup;
    }

    private void check() throws IOException {
        require(system != null, "The kind of atom is missing or unknown");
        require(devices != null && wires != null, "The devices or wires are missing");
        Map<String, Placed> named = new HashMap<>();
        for (Placed device : devices) {
            require(device != null && device.name != null && !device.name.isBlank(), "A device has no name");
            require(device.kind != null, device.name + " is of an unknown kind");
            require(named.put(device.name, device) == null, "Two devices are called " + device.name);
            require(device.hasGoodState(system), device.name + " has a state that cannot be read");
            Settings s = device.settings();
            require(Double.isFinite(device.x) && Double.isFinite(device.y)
                    && s.theta() >= 0 && s.theta() <= 180 && s.phi() >= 0 && s.phi() <= 360
                    && s.turn() >= 0 && s.turn() <= 720, device.name + " has a setting that is out of range");
            require(device.kind != Kind.GUN || s.source() != Source.UP || s.generator().hasTopState(),
                    device.name + " cannot make atoms in the top state of " + s.generator().symbol());
        }
        require(devices.stream().filter(d -> d.kind == Kind.GUN).count() == 1, "There must be exactly one gun");

        Set<String> used = new HashSet<>();
        Map<String, Set<String>> next = new HashMap<>();
        for (Wire wire : wires) {
            require(wire != null && named.containsKey(wire.from) && named.containsKey(wire.to),
                    "A wire does not join two devices");
            require(wire.output != null && Port.of(named.get(wire.from).kind, system).contains(wire.output),
                    wire.from + " does not have the output that a wire uses");
            require(used.add(wire.from + "\n" + wire.output), "Two wires leave the same output of " + wire.from);
            require(named.get(wire.to).kind != Kind.GUN, "A wire enters the gun");
            require(!wire.to.equals(wire.from) && !reaches(next, wire.to, wire.from), "The wires form a loop");
            next.computeIfAbsent(wire.from, k -> new HashSet<>()).add(wire.to);
        }
    }

    private static boolean reaches(Map<String, Set<String>> next, String start, String end) {
        return start.equals(end)
                || next.getOrDefault(start, Set.of()).stream().anyMatch(name -> reaches(next, name, end));
    }

    private static void require(boolean condition, String message) throws IOException {
        if (!condition) {
            throw new IOException(message);
        }
    }
}
