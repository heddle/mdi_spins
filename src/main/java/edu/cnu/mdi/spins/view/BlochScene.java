package edu.cnu.mdi.spins.view;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import edu.cnu.mdi.item.AItem;
import edu.cnu.mdi.spins.model.BeamSpins;
import edu.cnu.mdi.spins.model.Direction;
import edu.cnu.mdi.spins.model.Engine;
import edu.cnu.mdi.spins.model.Polarization;
import edu.cnu.mdi.spins.model.SpinSystem;

/**
 * What the Bloch sphere shows for one device or wire.
 *
 * @param before the spin on entering a magnet, or {@code null}
 * @param spin   the spin to show, or {@code null}
 * @param axis   the end of a device's axis, or {@code null}
 * @param path   the way a magnet turns the spin, from before to after
 */
record BlochScene(Point before, Point spin, Point axis, List<Point> path, String caption) {

    /** Vectors shorter than this have no direction worth drawing. */
    static final double SHORT = 1.0e-3;

    private static final int PATH_STEP = 5;

    record Point(double x, double y, double z) {

        static Point of(Polarization p) {
            return new Point(p.x(), p.y(), p.z());
        }

        static Point of(Direction n) {
            return new Point(Math.sin(n.theta()) * Math.cos(n.phi()), Math.sin(n.theta()) * Math.sin(n.phi()),
                    Math.cos(n.theta()));
        }

        double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        /** Turned about a unit vector, counterclockwise when it points at you. */
        Point turned(Point n, double angle) {
            double c = Math.cos(angle);
            double s = Math.sin(angle);
            double d = (1 - c) * (n.x * x + n.y * y + n.z * z);
            return new Point(c * x + s * (n.y * z - n.z * y) + d * n.x,
                    c * y + s * (n.z * x - n.x * z) + d * n.y,
                    c * z + s * (n.x * y - n.y * x) + d * n.z);
        }
    }

    private static BlochScene message(String text) {
        return new BlochScene(null, null, null, List.of(), text);
    }

    /** @param item a device or wire on the bench, or {@code null} */
    static BlochScene of(Bench bench, AItem item) {
        if (bench.system() != SpinSystem.SPIN_HALF) {
            return message("The Bloch sphere is only for spin 1/2.");
        }
        if (!bench.theoryShown()) {
            // It would give an unknown state away.
            return message("Turn on Show theory to see the spin.");
        }
        if (bench.prediction() == null) {
            return message("The experiment has a problem. The bench says what it is.");
        }
        if (!(item instanceof DeviceItem) && !(item instanceof WireItem)) {
            return message("Select a device or a wire on the bench to see the spin of its atoms.");
        }

        BeamSpins spins = Engine.spins(bench.experiment());
        if (item instanceof WireItem wire) {
            return beam("In this beam", spins.leaving(wire.from().getDisplayName(),
                    wire.from().ports().indexOf(wire.port())), null, "");
        }
        DeviceItem device = (DeviceItem) item;
        String name = device.getDisplayName();
        Direction direction = device.settings().direction();
        Polarization entering = spins.entering(name);
        return switch (device.kind()) {
            case GUN -> beam("Leaving the gun", spins.leaving(name, 0), null, "");
            case COUNTER -> beam("Entering " + name, entering, null, "");
            case ANALYZER -> {
                double up = entering == null ? 0 : (1 + entering.along(direction)) / 2;
                yield beam("Entering " + name, entering, Point.of(direction),
                        " It sends " + DeviceArt.percent(up) + " of these up along its axis (red) and "
                                + DeviceArt.percent(1 - up) + " down.");
            }
            case MAGNET -> magnet(name, device.settings(), entering, spins.leaving(name, 0));
        };
    }

    private static BlochScene beam(String where, Polarization spin, Point axis, String more) {
        if (spin == null) {
            return new BlochScene(null, null, axis, List.of(), where + ": no atoms.");
        }
        return new BlochScene(null, Point.of(spin), axis, List.of(), where + ": " + describe(spin) + more);
    }

    private static BlochScene magnet(String name, Settings settings, Polarization in, Polarization out) {
        Point axis = Point.of(settings.direction());
        if (in == null || out == null) {
            return new BlochScene(null, null, axis, List.of(), "Entering " + name + ": no atoms.");
        }
        Point start = Point.of(in);
        List<Point> path = new ArrayList<>();
        int steps = Math.max(1, (int) Math.ceil(settings.turn() / PATH_STEP));
        for (int i = 0; i <= steps; i++) {
            path.add(start.turned(axis, Math.toRadians(settings.turn() * i / steps)));
        }
        String more = "";
        if (in.length() > SHORT && Math.abs(in.along(settings.direction())) > in.length() - SHORT) {
            more = " The spin lies along the magnet's axis (red), so the arrow does not move.";
        } else if (in.length() > SHORT && settings.turn() == 360) {
            more = " The arrow is back where it began, but the state has changed sign.";
        }
        return new BlochScene(start, Point.of(out), axis, path, "Leaving " + name + ": " + describe(out) + more);
    }

    private static String describe(Polarization p) {
        String share = DeviceArt.percent(p.share()) + " of the atoms, ";
        if (p.length() < SHORT) {
            return share + "unpolarized.";
        }
        return share + String.format(Locale.ROOT, "spin (%s, %s, %s)", number(p.x()), number(p.y()), number(p.z()))
                + (p.length() < 1 - SHORT ? ". The arrow is short because their states are mixed." : ".");
    }

    private static String number(double value) {
        // Adding zero turns -0.00 into 0.00.
        return String.format(Locale.ROOT, "%.2f", Math.round(value * 100) / 100.0 + 0.0);
    }
}
