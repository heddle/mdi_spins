package edu.cnu.mdi.spins.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.TreeMap;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import edu.cnu.mdi.graphics.style.SymbolType;
import edu.cnu.mdi.spins.model.Experiment;
import edu.cnu.mdi.spins.model.ExperimentException;
import edu.cnu.mdi.spins.model.Prediction;
import edu.cnu.mdi.spins.sim.Scan;
import edu.cnu.mdi.spins.sim.Tally;
import edu.cnu.mdi.splot.fit.CurveDrawingMethod;
import edu.cnu.mdi.splot.pdata.Curve;
import edu.cnu.mdi.splot.pdata.PlotData;
import edu.cnu.mdi.splot.pdata.PlotDataException;
import edu.cnu.mdi.splot.pdata.PlotDataType;
import edu.cnu.mdi.splot.plot.PlotCanvas;
import edu.cnu.mdi.splot.plot.PlotPanel;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.AbstractViewInfo;
import edu.cnu.mdi.view.BaseView;

/**
 * The share of atoms at one counter against the angle of one magnet: theory as
 * a line, and measurements made by sending atoms at a series of angles. The
 * measurements are kept until something other than that magnet's angle changes.
 */
public final class FringeView extends BaseView {

    private static final long serialVersionUID = 1L;

    private static final int THEORY_STEP = 5;
    private static final int MEASURE_STEP = 20;

    private final transient Bench bench;
    private final transient Random random = new Random();
    private final transient PlotCanvas canvas;
    private final PlotPanel plot;
    private final transient Curve theory;
    private final transient Curve measured;

    final JComboBox<String> magnet = new JComboBox<>();
    final JComboBox<String> counter = new JComboBox<>();
    private final JSpinner atoms = new JSpinner(new SpinnerNumberModel(100, 10, 10_000, 100));
    final JButton measure = new JButton("Measure");
    final JLabel note = new JLabel(" ");

    /** What was scanned, with the magnet at zero, to tell when it has changed. */
    private transient Experiment scanned;
    private transient String scannedMagnet;
    private transient String shownCounter;
    private boolean shownTheory;
    private transient Map<Integer, Prediction> predictions = Map.of();
    private transient Map<Integer, Tally> tallies = Map.of();
    private boolean loading;

    FringeView(Bench bench) {
        super(PropertyUtils.TITLE, "Fringe Plot",
                PropertyUtils.WIDTH, 560,
                PropertyUtils.HEIGHT, 420,
                PropertyUtils.USECONTAINER, false,
                PropertyUtils.VISIBLE, false);
        this.bench = bench;
        try {
            PlotData data = new PlotData(PlotDataType.XYEXYE, new String[] { "Theory", "Measured" }, null);
            theory = (Curve) data.getCurve("Theory");
            measured = (Curve) data.getCurve("Measured");
            canvas = new PlotCanvas(data, "Interference fringes", "Magnet angle (degrees)", "Share of atoms");
        } catch (PlotDataException e) {
            throw new IllegalStateException("The plot could not be set up", e);
        }
        theory.getStyle().setLineColor(new Color(0xc05621));
        theory.getStyle().setBorderColor(new Color(0xc05621));
        theory.getStyle().setFillColor(new Color(0xc05621));
        theory.getStyle().setLineWidth(2f);
        measured.setCurveDrawingMethod(CurveDrawingMethod.NONE);
        measured.getStyle().setSymbolType(SymbolType.CIRCLE);
        measured.getStyle().setFillColor(new Color(0x2b5fb0));
        measured.getStyle().setBorderColor(new Color(0x2b5fb0));
        canvas.getParameters().setXRange(0, Scan.RANGE).setYRange(0, 1).setNumDecimalX(0)
                .setMinExponentX(4).setNumDecimalY(1).setLegendDrawing(false);
        // Ticks divide the axes equally: every 180 degrees and every 0.2.
        canvas.getPlotTicks().setNumMajorTickX(3);
        canvas.getPlotTicks().setNumMajorTickY(4);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        controls.add(magnet);
        controls.add(counter);
        controls.add(atoms);
        controls.add(new JLabel("atoms per angle"));
        controls.add(measure);
        JPanel north = new JPanel(new BorderLayout());
        north.add(controls, BorderLayout.CENTER);
        north.add(getInfoButton(), BorderLayout.EAST);
        add(north, BorderLayout.NORTH);
        plot = new PlotPanel(canvas, PlotPanel.BARE);
        // Outside the plot, so that it is not in pictures of it.
        north.add(plot.getToolBar(), BorderLayout.SOUTH);
        add(plot, BorderLayout.CENTER);
        addViewPopupTrigger(plot);
        addViewPopupTrigger(canvas);
        add(note, BorderLayout.SOUTH);
        canvas.standUp();

        magnet.addActionListener(e -> update());
        counter.addActionListener(e -> update());
        measure.addActionListener(e -> measure());
        bench.addListener(this::update);
        update();
    }

    /** Sends atoms at each angle, in place of any earlier measurements. */
    void measure() {
        tallies = Scan.measure(measuredAngles(), (Integer) atoms.getValue(), random);
        draw();
    }

    private Map<Integer, Prediction> measuredAngles() {
        Map<Integer, Prediction> some = new TreeMap<>(predictions);
        some.keySet().removeIf(angle -> angle % MEASURE_STEP != 0);
        return some;
    }

    Map<Integer, Tally> tallies() {
        return tallies;
    }

    /** Catches up with the bench, doing nothing if the plot is not affected. */
    private void update() {
        if (loading) {
            return;
        }
        loading = true;
        try {
            offer(magnet, Kind.MAGNET);
            offer(counter, Kind.COUNTER);
        } finally {
            loading = false;
        }
        String chosen = (String) magnet.getSelectedItem();
        Experiment experiment = null;
        try {
            experiment = chosen == null ? null : bench.experiment().withMagnet(chosen, 0);
        } catch (ExperimentException e) {
            // The bench says what is wrong.
        }
        boolean same = experiment != null && experiment.equals(scanned) && chosen.equals(scannedMagnet);
        if (!same) {
            scanned = experiment;
            scannedMagnet = chosen;
            predictions = experiment == null ? Map.of() : Scan.predict(experiment, chosen, THEORY_STEP);
            tallies = Map.of();
        }
        if (!same || !Objects.equals(shownCounter, counter.getSelectedItem())
                || shownTheory != bench.theoryShown()) {
            draw();
        }
    }

    /** Lists the devices of a kind, keeping the choice if it is still there. */
    private void offer(JComboBox<String> box, Kind kind) {
        List<String> names = bench.devices().stream().filter(d -> d.kind() == kind)
                .map(DeviceItem::getDisplayName).sorted().toList();
        DefaultComboBoxModel<String> model = (DefaultComboBoxModel<String>) box.getModel();
        boolean same = model.getSize() == names.size();
        for (int i = 0; same && i < names.size(); i++) {
            same = names.get(i).equals(model.getElementAt(i));
        }
        if (!same) {
            Object chosen = box.getSelectedItem();
            box.setModel(new DefaultComboBoxModel<>(names.toArray(new String[0])));
            if (names.contains(chosen)) {
                box.setSelectedItem(chosen);
            }
        }
    }

    private void draw() {
        shownCounter = (String) counter.getSelectedItem();
        shownTheory = bench.theoryShown();
        boolean ready = shownCounter != null && !predictions.isEmpty();
        boolean gaps = predictions.size() <= Scan.RANGE / THEORY_STEP;
        measure.setEnabled(ready);
        note.setText(magnet.getItemCount() == 0 ? " Put a magnet on the bench to see fringes."
                : shownCounter == null ? " Put a counter on the bench to see fringes."
                : (shownTheory ? " Orange: theory. " : " ") + "Blue: measured, with standard errors."
                        + (gaps ? " At some angles the beams cannot be joined." : ""));

        theory.clearData();
        measured.clearData();
        if (!ready) {
            return;
        }
        // A line across angles that do not work would be misleading.
        theory.setCurveDrawingMethod(gaps ? CurveDrawingMethod.NONE : CurveDrawingMethod.CONNECT);
        theory.getStyle().setSymbolType(gaps ? SymbolType.SQUARE : SymbolType.NOSYMBOL);
        if (shownTheory) {
            theory.addAll(predictions.keySet().stream().mapToDouble(Integer::doubleValue).toArray(),
                    predictions.values().stream().mapToDouble(p -> p.at(shownCounter)).toArray());
        }
        if (!tallies.isEmpty()) {
            measured.addAll(tallies.keySet().stream().mapToDouble(Integer::doubleValue).toArray(),
                    tallies.values().stream().mapToDouble(t -> t.fraction(shownCounter)).toArray(),
                    tallies.values().stream().mapToDouble(t -> t.error(shownCounter)).toArray());
        }
    }

    /** The numbers of points drawn: theory, then measured. */
    int[] points() {
        return new int[] { theory.length(), measured.length() };
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new FringeViewInfo();
    }

    @Override
    public Component getImageComponent() {
        return plot;
    }

    @Override
    public void prepareForExit() {
        canvas.shutDown();
        super.prepareForExit();
    }
}
