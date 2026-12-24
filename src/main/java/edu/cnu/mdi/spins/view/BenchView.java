package edu.cnu.mdi.spins.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import edu.cnu.mdi.component.DrawnToggleButton;
import edu.cnu.mdi.container.BaseContainer;
import edu.cnu.mdi.graphics.toolbar.ToolBits;
import edu.cnu.mdi.item.AItem;
import edu.cnu.mdi.spins.model.SpinSystem;
import edu.cnu.mdi.spins.sim.Tally;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.BaseView;

/** The bench on which experiments are built, with a palette and settings beside it. */
public final class BenchView extends BaseView {

    private static final long serialVersionUID = 1L;

    static final Rectangle2D.Double WORLD = new Rectangle2D.Double(0, 0, 20, 13);
    private static final int PANEL_WIDTH = 230;
    /** Atoms are sent this many times a second while the gun runs. */
    private static final int BURSTS = 25;

    private transient Bench bench;
    private SettingsPanel settings;
    private final Map<Kind, DrawnToggleButton> palette = new EnumMap<>(Kind.class);
    private final JRadioButton half = new JRadioButton("Spin 1/2");
    private final JRadioButton one = new JRadioButton("Spin 1");
    private final JLabel status = new JLabel();
    private final JButton undo = button("Undo");
    private final JButton redo = button("Redo");
    private final JLabel results = new JLabel();
    private final JCheckBox theory = new JCheckBox("Show theory", true);
    private final JButton go = button("Go");
    private final JComboBox<Rate> rate = new JComboBox<>(Rate.values());
    private final Timer timer = new Timer(1000 / BURSTS, e -> bench.send(((Rate) rate.getSelectedItem()).burst));
    private Runnable plotOpener = () -> { };

    /** How fast the gun runs. */
    private enum Rate {
        SLOW(1), MEDIUM(10), FAST(100), FASTEST(1000);

        final int burst;

        Rate(int burst) {
            this.burst = burst;
        }

        @Override
        public String toString() {
            return String.format("%,d per second", burst * BURSTS);
        }
    }

    public BenchView() {
        super(PropertyUtils.TITLE, "Bench",
                PropertyUtils.WIDTH, 1000,
                PropertyUtils.HEIGHT, 700,
                PropertyUtils.WORLDSYSTEM, WORLD,
                PropertyUtils.TOOLBARBITS, ToolBits.POINTER | ToolBits.DELETE,
                PropertyUtils.VISIBLE, true);

        bench = new Bench(container(), getDefaultLayer());
        settings = new SettingsPanel(bench);
        getContentPane().add(buildPanel(), BorderLayout.WEST);
        bench.addListener(this::update);
        pack();

        canvas().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                keepProportions();
            }
        });
        canvas().addMouseListener(new MouseAdapter() {
            private Point pressed;

            @Override
            public void mousePressed(MouseEvent event) {
                pressed = event.getPoint();
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                Point released = event.getPoint();
                if (SwingUtilities.isLeftMouseButton(event) && pressed != null && pressed.distance(released) < 6
                        && armed() != null) {
                    // After the pointer tool has finished with this click.
                    SwingUtilities.invokeLater(() -> placeAt(released));
                }
            }
        });
        setOutFirstExperiment();
    }

    Bench bench() {
        return bench;
    }

    SettingsPanel settings() {
        return settings;
    }

    BaseContainer container() {
        return (BaseContainer) getIContainer();
    }

    private Component canvas() {
        return getIContainer().getComponent();
    }

    /** A gun, an analyzer along z and a counter on each of its outputs. */
    private void setOutFirstExperiment() {
        DeviceItem gun = bench.place(Kind.GUN, 3, 7);
        DeviceItem analyzer = bench.place(Kind.ANALYZER, 8, 7);
        DeviceItem up = bench.place(Kind.COUNTER, 13.5, 9);
        DeviceItem down = bench.place(Kind.COUNTER, 13.5, 5);
        bench.connect(gun, Port.OUT, analyzer);
        bench.connect(analyzer, Port.UP, up);
        bench.connect(analyzer, Port.DOWN, down);
        container().selectAllItems(false);
        container().clearUndoHistory();
        update();
    }

    // ---------------------------------------------------------------- palette

    private Kind armed() {
        return palette.entrySet().stream().filter(e -> e.getValue().isSelected())
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    private void placeAt(Point screen) {
        Kind kind = armed();
        if (kind == null || getIContainer().getItemAtPoint(screen) instanceof DeviceItem) {
            return;
        }
        Point2D.Double world = new Point2D.Double();
        getIContainer().localToWorld(screen, world);
        bench.place(kind, world.x, world.y);
        palette.get(kind).setSelected(false);
        container().setToolBarState();
    }

    // ------------------------------------------------------------------ panel

    /** Brings the panel up to date with the bench. */
    private void update() {
        List<AItem> selected = container().getSelectedItems();
        settings.show(selected.size() == 1 && selected.get(0) instanceof DeviceItem device ? device : null);
        half.setSelected(bench.system() == SpinSystem.SPIN_HALF);
        one.setSelected(bench.system() == SpinSystem.SPIN_ONE);
        palette.values().forEach(Component::repaint);
        if (bench.problem() != null) {
            status.setText(html("<font color='#c53030'>" + bench.problem() + ".</font>"));
        } else if (bench.prediction() != null) {
            // This is part of the theory, so it goes when the theory is hidden.
            double lost = bench.prediction().lost();
            status.setText(html(!bench.theoryShown() ? "" : lost > 5e-4
                    ? DeviceArt.percent(lost) + " of the atoms leave through outputs that are not connected."
                    : "Every atom reaches a counter."));
        }
        results.setText(html(results()));
        updateHistoryButtons();
        // Edits are recorded after listeners hear about a gesture, so look again once it is over.
        SwingUtilities.invokeLater(this::updateHistoryButtons);
    }

    private String results() {
        Tally tally = bench.tally();
        if (tally.sent() == 0) {
            return "No atoms sent.";
        }
        String text = String.format("%,d atom%s sent, %,d not counted.", tally.sent(),
                tally.sent() == 1 ? "" : "s", tally.lost());
        if (bench.theoryShown()) {
            Tally.Agreement agreement = tally.compare(bench.prediction());
            if (agreement != null) {
                text += String.format("<br>\u03c7\u00b2 = %.1f, %d d.o.f., p = %.2g",
                        agreement.chiSquared(), agreement.degreesOfFreedom(), agreement.chance());
            }
        }
        return text;
    }

    private void run(boolean run) {
        if (run) {
            timer.start();
        } else {
            timer.stop();
        }
        go.setText(run ? "Stop" : "Go");
    }

    /** Sets what the plot button does. */
    public void setPlotOpener(Runnable opener) {
        plotOpener = opener;
    }

    /** A view of counts against the angle of a magnet on this bench. */
    public FringeView createFringeView() {
        return new FringeView(bench);
    }

    @Override
    public void prepareForExit() {
        run(false);
        super.prepareForExit();
    }

    private void updateHistoryButtons() {
        undo.setEnabled(container().canUndo());
        redo.setEnabled(container().canRedo());
    }

    private JComponent buildPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        ButtonGroup group = new ButtonGroup();
        group.add(half);
        group.add(one);
        half.addActionListener(e -> bench.setSystem(SpinSystem.SPIN_HALF));
        one.addActionListener(e -> bench.setSystem(SpinSystem.SPIN_ONE));
        JPanel systems = new JPanel(new GridLayout(1, 2));
        systems.add(half);
        systems.add(one);
        systems.setMaximumSize(new Dimension(PANEL_WIDTH, systems.getPreferredSize().height));
        add(panel, systems);
        panel.add(Box.createVerticalStrut(8));

        for (Kind kind : new Kind[] { Kind.ANALYZER, Kind.MAGNET, Kind.COUNTER }) {
            DrawnToggleButton button = new DrawnToggleButton(new PalettePainter(kind, bench));
            button.setToolTipText("Click here, then click the bench");
            button.setRolloverEnabled(true);
            button.setMaximumSize(button.getPreferredSize());
            button.addActionListener(e -> palette.forEach((other, otherButton) -> {
                if (other != kind) {
                    otherButton.setSelected(false);
                }
            }));
            palette.put(kind, button);
            add(panel, button);
            panel.add(Box.createVerticalStrut(4));
        }
        add(panel, new JLabel(html("Drag from an output to another device to connect them.")));
        panel.add(Box.createVerticalStrut(8));
        add(panel, settings);
        panel.add(Box.createVerticalStrut(8));
        add(panel, runControls());
        panel.add(Box.createVerticalStrut(6));
        add(panel, results);
        panel.add(Box.createVerticalStrut(6));
        add(panel, status);
        panel.add(Box.createVerticalGlue());

        JPanel buttons = new JPanel(new GridLayout(1, 3, 6, 6));
        JButton clear = button("Clear");
        undo.addActionListener(e -> container().undo());
        redo.addActionListener(e -> container().redo());
        clear.addActionListener(e -> bench.clear());
        buttons.add(undo);
        buttons.add(redo);
        buttons.add(clear);
        buttons.setMaximumSize(new Dimension(PANEL_WIDTH, buttons.getPreferredSize().height));
        add(panel, buttons);

        panel.setPreferredSize(new Dimension(PANEL_WIDTH + 20, 600));
        return panel;
    }

    private JComponent runControls() {
        JPanel controls = new JPanel();
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        JPanel send = new JPanel(new GridLayout(1, 4, 4, 0));
        for (int atoms : new int[] { 1, 100, 1000, 10_000 }) {
            JButton button = button(atoms == 10_000 ? "10k" : Integer.toString(atoms));
            button.setMargin(new Insets(2, 2, 2, 2));
            button.setToolTipText(String.format("Send %,d", atoms));
            button.addActionListener(e -> bench.send(atoms));
            send.add(button);
        }
        JPanel gun = new JPanel(new BorderLayout(4, 0));
        gun.add(go, BorderLayout.WEST);
        gun.add(rate, BorderLayout.CENTER);
        go.addActionListener(e -> run(!timer.isRunning()));
        rate.setSelectedItem(Rate.MEDIUM);
        rate.setFocusable(false);
        JButton reset = button("Reset counts");
        reset.addActionListener(e -> bench.clearCounts());
        JButton plot = button("Fringe plot");
        plot.setToolTipText("Plot counts against the angle of a magnet");
        plot.addActionListener(e -> plotOpener.run());
        JPanel more = new JPanel(new GridLayout(1, 2, 4, 0));
        more.add(reset);
        more.add(plot);
        theory.setFocusable(false);
        theory.addActionListener(e -> bench.showTheory(theory.isSelected()));

        add(controls, new JLabel("Send atoms"));
        for (JComponent row : new JComponent[] { send, gun, more, theory }) {
            controls.add(Box.createVerticalStrut(4));
            row.setMaximumSize(new Dimension(PANEL_WIDTH, row.getPreferredSize().height));
            add(controls, row);
        }
        return controls;
    }

    private static void add(JPanel panel, JComponent child) {
        child.setAlignmentX(LEFT_ALIGNMENT);
        panel.add(child);
    }

    private static JButton button(String text) {
        JButton button = new JButton(text);
        button.setFocusable(false);
        return button;
    }

    private static String html(String text) {
        return "<html><div style='width:" + (PANEL_WIDTH - 60) + "px'>" + text + "</div></html>";
    }

    /** Widens or heightens the visible world so that devices keep their shape. */
    private void keepProportions() {
        Dimension size = canvas().getSize();
        if (size.width <= 0 || size.height <= 0) {
            return;
        }
        double pixels = Math.min(size.width / WORLD.width, size.height / WORLD.height);
        double width = size.width / pixels;
        double height = size.height / pixels;
        getIContainer().setWorldSystem(new Rectangle2D.Double(WORLD.getCenterX() - width / 2,
                WORLD.getCenterY() - height / 2, width, height));
        container().refresh();
    }
}
