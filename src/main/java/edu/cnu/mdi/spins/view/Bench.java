package edu.cnu.mdi.spins.view;

import java.awt.Point;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoableEdit;

import edu.cnu.mdi.container.BaseContainer;
import edu.cnu.mdi.item.AItem;
import edu.cnu.mdi.item.ItemChangeType;
import edu.cnu.mdi.item.ItemState;
import edu.cnu.mdi.item.Layer;
import edu.cnu.mdi.spins.model.Engine;
import edu.cnu.mdi.spins.model.Experiment;
import edu.cnu.mdi.spins.model.ExperimentException;
import edu.cnu.mdi.spins.model.Prediction;
import edu.cnu.mdi.spins.model.SpinSystem;
import edu.cnu.mdi.spins.sim.Tally;
import edu.cnu.mdi.undo.ItemEdits;

/**
 * The devices and wires on the bench. The items themselves are the only record
 * of them, and the experiment is worked out from the items, so undo, redo and
 * delete need no bookkeeping. Every change made here can be undone.
 */
final class Bench {

    private final BaseContainer container;
    private final Layer devices;
    private final Layer wires;
    private final List<Runnable> listeners = new ArrayList<>();
    private final Random random = new Random();
    private final Tally tally = new Tally();

    /** What the experiment is and what to do with it. Either may be empty. */
    private String title = "";
    private String notes = "";
    private SpinSystem system = SpinSystem.SPIN_HALF;
    private Prediction prediction;
    private String problem;
    private boolean theoryShown = true;

    Bench(BaseContainer container, Layer devices) {
        this.container = container;
        this.devices = devices;
        this.wires = container.getConnectionLayer();
        devices.addItemChangeListener((layer, item, type) -> update());
        wires.addItemChangeListener((layer, item, type) -> update());
    }

    /** Adds a listener that is told after every change, and after atoms are sent. */
    void addListener(Runnable listener) {
        listeners.add(listener);
    }

    SpinSystem system() {
        return system;
    }

    List<DeviceItem> devices() {
        List<DeviceItem> found = new ArrayList<>();
        for (AItem item : devices.getAllItems()) {
            // An item announces itself before its constructor has given it a position.
            if (item instanceof DeviceItem device && device.getFocus() != null) {
                found.add(device);
            }
        }
        return found;
    }

    /** The device at a place on the screen, or {@code null}. */
    DeviceItem deviceAt(Point p) {
        DeviceItem found = null;
        for (DeviceItem device : devices()) {
            // The body of one device comes before the area round another's output,
            // and later devices are drawn on top.
            if (device.covers(container, p)
                    || device.contains(container, p) && (found == null || !found.covers(container, p))) {
                found = device;
            }
        }
        return found;
    }

    /** Whether an output has a wire. */
    boolean isUsed(DeviceItem device, Port port) {
        return attached().stream().anyMatch(wire -> wire.from() == device && wire.port() == port);
    }

    /** The wires in use, leaving out hidden ones. */
    List<WireItem> wires() {
        return attached().stream().filter(WireItem::isVisible).toList();
    }

    private List<WireItem> attached() {
        List<WireItem> found = new ArrayList<>();
        for (AItem item : wires.getAllItems()) {
            if (item instanceof WireItem wire && wire.isAttached()) {
                found.add(wire);
            }
        }
        return found;
    }

    /** The device or wire that is selected, or {@code null} unless there is exactly one. */
    AItem selected() {
        List<AItem> selected = container.getSelectedItems();
        return selected.size() == 1 ? selected.get(0) : null;
    }

    /** Whether a device or wire is on the bench and in use. */
    boolean has(AItem item) {
        return item instanceof WireItem wire ? wires().contains(wire) : devices().contains(item);
    }

    // ---------------------------------------------------------------- changes

    /** The wire at a place on the screen, or {@code null}. */
    WireItem wireAt(Point p) {
        return wires().stream().filter(wire -> wire.contains(container, p)).reduce((a, b) -> b).orElse(null);
    }

    /**
     * Puts a new device in the middle of a wire. The wire leads into it, and its
     * first output leads on. If there is no room, the devices on either side of
     * the gap move apart.
     */
    DeviceItem insert(Kind kind, double x, double y, WireItem wire) {
        String name = "Insert " + kind.label;
        CompoundEdit edit = new CompoundEdit() {
            private static final long serialVersionUID = 1L;

            @Override
            public String getPresentationName() {
                return name;
            }
        };
        List<DeviceItem> others = devices();
        List<ItemState> before = others.stream().map(DeviceItem::captureState).toList();
        DeviceItem item = new DeviceItem(devices, this, kind, freeName(kind), x, y);
        if (others.stream().anyMatch(other -> other.crowds(item))) {
            makeRoom(item, wire, others);
        }
        addTo(edit, ItemEdits.changedStates(name, container, others, before, ItemChangeType.MOVED));
        edit.addEdit(ItemEdits.created(name, container, item));
        addTo(edit, ItemEdits.delete(container, List.of(wire)));
        edit.addEdit(ItemEdits.created(name, container, new WireItem(wires, wire.from(), wire.port(), item)));
        edit.addEdit(ItemEdits.created(name, container,
                new WireItem(wires, item, item.ports().get(0), wire.to())));
        edit.end();
        container.recordEdit(edit);
        container.selectAllItems(false);
        devices.selectItem(item, true);
        update();
        return item;
    }

    /** Widens the gap that a wire crosses, to the right if possible, and puts a device in it. */
    private static void makeRoom(DeviceItem item, WireItem wire, List<DeviceItem> others) {
        double start = wire.from().getFocus().x;
        double end = wire.to().getFocus().x;
        double gap = end - start - (wire.from().kind().width + wire.to().kind().width) / 2;
        if (end <= start) {
            // The wire runs backward, so there is no gap to widen.
            return;
        }
        // Moving everything on one side together cannot make devices collide.
        double missing = Math.max(0, item.kind().width + 2 * DeviceItem.GRID - gap);
        missing = Math.ceil(missing / DeviceItem.GRID) * DeviceItem.GRID;
        double shift = shift(others.stream().filter(d -> d.getFocus().x >= end).toList(), missing);
        double back = shift(others.stream().filter(d -> d.getFocus().x <= start).toList(), shift - missing);
        missing -= shift - back;
        // Then close up any slack between the devices on each side.
        while (missing > 0 && (push(wire.to(), DeviceItem.GRID, others)
                || push(wire.from(), -DeviceItem.GRID, others))) {
            missing -= DeviceItem.GRID;
        }
        item.place((wire.from().getFocus().x + wire.from().kind().width / 2
                + wire.to().getFocus().x - wire.to().kind().width / 2) / 2, item.getFocus().y);
    }

    /**
     * Moves a device one step sideways, and any that it would then crowd.
     *
     * @return false, having moved nothing, if one of them is at the edge
     */
    private static boolean push(DeviceItem first, double step, List<DeviceItem> others) {
        Set<DeviceItem> moving = new LinkedHashSet<>(List.of(first));
        List<DeviceItem> waiting = new ArrayList<>(moving);
        while (!waiting.isEmpty()) {
            DeviceItem next = waiting.remove(0);
            if (next.room(step) < Math.abs(step)) {
                return false;
            }
            double x = next.getFocus().x;
            double y = next.getFocus().y;
            List<DeviceItem> already = others.stream().filter(next::crowds).toList();
            next.place(x + step, y);
            List<DeviceItem> met = others.stream()
                    .filter(d -> next.crowds(d) && !already.contains(d) && !moving.contains(d)).toList();
            next.place(x, y);
            moving.addAll(met);
            waiting.addAll(met);
        }
        moving.forEach(d -> d.place(d.getFocus().x + step, d.getFocus().y));
        return true;
    }

    /** Moves devices sideways together, as far as the edge of the bench allows. */
    private static double shift(List<DeviceItem> moving, double distance) {
        double room = moving.stream().mapToDouble(d -> d.room(distance)).min().orElse(0);
        double by = Math.signum(distance) * Math.min(Math.abs(distance), room);
        moving.forEach(d -> d.place(d.getFocus().x + by, d.getFocus().y));
        return by;
    }

    DeviceItem place(Kind kind, double x, double y) {
        DeviceItem item = new DeviceItem(devices, this, kind, freeName(kind), x, y);
        container.recordEdit(ItemEdits.created("Place " + kind.label, container, item));
        container.selectAllItems(false);
        devices.selectItem(item, true);
        update();
        return item;
    }

    private String freeName(Kind kind) {
        if (kind == Kind.GUN) {
            return kind.label;
        }
        Set<String> taken = new HashSet<>();
        devices().forEach(d -> taken.add(d.getDisplayName()));
        int number = 1;
        while (taken.contains(kind.label + " " + number)) {
            number++;
        }
        return kind.label + " " + number;
    }

    /** Whether a wire may run between two devices without feeding a gun or closing a loop. */
    boolean canConnect(DeviceItem from, DeviceItem to) {
        return to.kind() != Kind.GUN && !reaches(to, from);
    }

    private boolean reaches(DeviceItem start, DeviceItem end) {
        return start == end || attached().stream()
                .anyMatch(wire -> wire.from() == start && reaches(wire.to(), end));
    }

    /**
     * Connects an output to a device, in place of any wire already on that output.
     *
     * @return the wire, or {@code null} if it is not allowed
     */
    WireItem connect(DeviceItem from, Port port, DeviceItem to) {
        if (!canConnect(from, to)) {
            return null;
        }
        List<WireItem> old = attached().stream()
                .filter(wire -> wire.from() == from && wire.port() == port).toList();
        if (old.stream().anyMatch(wire -> wire.to() == to)) {
            return old.get(0);
        }
        CompoundEdit edit = new CompoundEdit();
        if (!old.isEmpty()) {
            edit.addEdit(ItemEdits.delete(container, old));
        }
        WireItem wire = new WireItem(wires, from, port, to);
        edit.addEdit(ItemEdits.created("Connect", container, wire));
        edit.end();
        container.recordEdit(edit);
        update();
        return wire;
    }

    /** Changes a device's settings. */
    void change(DeviceItem item, Settings settings) {
        ItemState before = item.captureState();
        item.setSettings(settings);
        recordChange(item, before);
    }

    /** Records a change of settings that has already been made. */
    void recordChange(DeviceItem item, ItemState before) {
        container.recordEdit(ItemEdits.changedStates("Change " + item.getDisplayName(), container,
                List.of(item), Collections.singletonList(before), ItemChangeType.MODIFIED));
        update();
    }

    /** Changes the kind of atom. Wires from the middle output are hidden for spin 1/2. */
    void setSystem(SpinSystem next) {
        SpinSystem previous = system;
        if (next == previous) {
            return;
        }
        system = next;
        container.recordEdit(restoring("Change Atom", () -> system = previous, () -> system = next));
        update();
    }

    private UndoableEdit restoring(String name, Runnable before, Runnable after) {
        return new AbstractUndoableEdit() {
            private static final long serialVersionUID = 1L;

            @Override
            public void undo() {
                super.undo();
                before.run();
                update();
            }

            @Override
            public void redo() {
                super.redo();
                after.run();
                update();
            }

            @Override
            public String getPresentationName() {
                return name;
            }
        };
    }

    /** Takes everything off the bench except the gun. */
    void clear() {
        Setup now = setup();
        open("Clear", new Setup(Setup.VERSION, "", "", !theoryShown, system,
                now.devices().stream().filter(d -> d.kind() == Kind.GUN).toList(), List.of()));
    }

    // ------------------------------------------------------------------ saving

    /** The experiment as it can be saved. */
    Setup setup() {
        return new Setup(Setup.versionFor(devices()), title, notes, !theoryShown, system,
                devices().stream().map(d -> Setup.Placed.of(d.getDisplayName(), d.kind(),
                        d.getFocus().x, d.getFocus().y, d.settings())).toList(),
                wires().stream().map(wire -> new Setup.Wire(wire.from().getDisplayName(), wire.port(),
                        wire.to().getDisplayName())).toList());
    }

    /**
     * Sets out an experiment in place of the one on the bench. One undo brings
     * the old one back.
     *
     * @param setup one that has been checked, as those from {@link Setup#parse} are
     */
    void open(String editName, Setup setup) {
        container.selectAllItems(false);
        CompoundEdit edit = new CompoundEdit() {
            private static final long serialVersionUID = 1L;

            @Override
            public String getPresentationName() {
                return editName;
            }
        };
        Setup old = setup();
        Runnable after = () -> describe(setup);
        after.run();
        edit.addEdit(restoring(editName, () -> describe(old), after));

        List<AItem> going = new ArrayList<>(attached());
        devices().stream().filter(d -> d.kind() != Kind.GUN).forEach(going::add);
        addTo(edit, ItemEdits.delete(container, going));

        Map<String, DeviceItem> placed = new HashMap<>();
        for (Setup.Placed device : setup.devices()) {
            DeviceItem item = devices().stream().filter(d -> d.kind() == Kind.GUN && device.kind() == Kind.GUN)
                    .findFirst().orElse(null);
            if (item == null) {
                item = new DeviceItem(devices, this, device.kind(), device.name(), device.x(), device.y());
                item.setSettings(device.settings());
                edit.addEdit(ItemEdits.created(editName, container, item));
            } else {
                // The gun stays on the bench and only moves.
                ItemState before = item.captureState();
                item.setDisplayName(device.name());
                item.place(device.x(), device.y());
                item.setSettings(device.settings());
                addTo(edit, ItemEdits.changedStates(editName, container, List.of(item),
                        Collections.singletonList(before), ItemChangeType.MODIFIED));
            }
            placed.put(device.name(), item);
        }
        for (Setup.Wire wire : setup.wires()) {
            edit.addEdit(ItemEdits.created(editName, container,
                    new WireItem(wires, placed.get(wire.from()), wire.output(), placed.get(wire.to()))));
        }
        edit.end();
        container.recordEdit(edit);
        tally.clear();
        update();
    }

    private static void addTo(CompoundEdit edit, UndoableEdit part) {
        // MDI gives no edit when nothing changed.
        if (part != null) {
            edit.addEdit(part);
        }
    }

    private void describe(Setup setup) {
        title = setup.title();
        notes = setup.notes();
        system = setup.system();
        theoryShown = !setup.hideTheory();
    }

    String title() {
        return title;
    }

    String notes() {
        return notes;
    }

    // ------------------------------------------------------------- experiment

    Experiment experiment() {
        return new Experiment(system,
                devices().stream().map(DeviceItem::device).toList(),
                wires().stream().map(wire -> new Experiment.Connection(wire.from().getDisplayName(),
                        wire.from().ports().indexOf(wire.port()), wire.to().getDisplayName())).toList());
    }

    /** Works out the probabilities again and passes the news on. */
    void update() {
        Prediction previous = prediction;
        prediction = null;
        problem = null;
        // There is no gun yet while the first devices are being set out.
        if (devices().stream().anyMatch(d -> d.kind() == Kind.GUN)) {
            try {
                prediction = Engine.solve(experiment());
            } catch (ExperimentException e) {
                problem = e.getMessage();
            }
        }
        if (!Objects.equals(prediction, previous)) {
            // Atoms counted before belong to a different experiment.
            tally.clear();
        }
        tellListeners();
    }

    private void tellListeners() {
        listeners.forEach(Runnable::run);
        container.refresh();
    }

    /** The current probabilities, or {@code null} if the experiment has a problem. */
    Prediction prediction() {
        return prediction;
    }

    /** Why there are no probabilities, or {@code null}. */
    String problem() {
        return problem;
    }

    /** A counter's predicted share of the atoms, or NaN if there is no prediction. */
    double probability(DeviceItem item) {
        return prediction == null || item.kind() != Kind.COUNTER ? Double.NaN
                : prediction.at(item.getDisplayName());
    }

    /**
     * The outputs of a device that end in a beam stop, because they have no wire. A
     * counter is an end in itself. These are drawn but are not things on the bench.
     */
    List<Port> stops(DeviceItem item) {
        return item.kind() == Kind.COUNTER ? List.of()
                : item.ports().stream().filter(port -> !isUsed(item, port)).toList();
    }

    /** The predicted share of the atoms at a beam stop, or NaN if there is none to show. */
    double stopTheory(DeviceItem item, Port port) {
        return prediction == null || !theoryShown ? Double.NaN
                : prediction.leaving(item.getDisplayName(), item.ports().indexOf(port));
    }

    /** The share of the atoms sent that ended at a beam stop, or NaN before any are sent. */
    double stopShare(DeviceItem item, Port port) {
        return prediction == null || tally.sent() == 0 ? Double.NaN
                : (double) tally.lost(item.getDisplayName(), item.ports().indexOf(port)) / tally.sent();
    }

    // ------------------------------------------------------------------ atoms

    /** Sends atoms from the gun, unless the experiment has a problem. */
    void send(int atoms) {
        if (prediction != null) {
            tally.send(prediction, atoms, random);
            tellListeners();
        }
    }

    void clearCounts() {
        tally.clear();
        tellListeners();
    }

    Tally tally() {
        return tally;
    }

    /** Whether the predictions are shown. Hiding them leaves something to discover. */
    boolean theoryShown() {
        return theoryShown;
    }

    void showTheory(boolean show) {
        theoryShown = show;
        tellListeners();
    }

    /** The output a watched analyzer saw the latest atom take, or {@code null}. */
    Port lastSeen(DeviceItem item) {
        return tally.last() == null ? null : tally.last().sightings().stream()
                .filter(s -> !s.counted() && s.device().equals(item.getDisplayName()))
                .map(s -> item.ports().get(s.output())).findFirst().orElse(null);
    }
}
