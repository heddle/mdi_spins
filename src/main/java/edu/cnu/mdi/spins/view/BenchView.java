package edu.cnu.mdi.spins.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.filechooser.FileNameExtensionFilter;

import edu.cnu.mdi.component.DrawnToggleButton;
import edu.cnu.mdi.container.BaseContainer;
import edu.cnu.mdi.graphics.toolbar.ToolBits;
import edu.cnu.mdi.spins.model.SpinSystem;
import edu.cnu.mdi.spins.sim.Tally;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.AbstractViewInfo;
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
    private ConnectTool connect;
    private final JLabel hint = new JLabel();
    private final JRadioButton half = new JRadioButton("Spin 1/2");
    private final JRadioButton one = new JRadioButton("Spin 1");
    private final JRadioButton su3 = new JRadioButton("SU(3)");
    private final JLabel status = new JLabel();
    private final JButton undo = button("Undo");
    private final JButton redo = button("Redo");
    private final JLabel results = new JLabel();
    private final JCheckBox theory = new JCheckBox("Show theory", true);
    private final JButton go = button("Go");
    private final JComboBox<Rate> rate = new JComboBox<>(Rate.values());
    private final Timer timer = new Timer(1000 / BURSTS, e -> bench.send(((Rate) rate.getSelectedItem()).burst));
    private final List<Setup> labs = Labs.load();
    private final JPanel guide = new JPanel(new BorderLayout(0, 4));
    private final JLabel title = new JLabel();
    private final JTextArea notes = new JTextArea(2, 40);
    private JFileChooser chooser;
    private Runnable plotOpener = () -> { };
    private Runnable sphereOpener = () -> { };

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
                PropertyUtils.TOOLBARBITS, ToolBits.POINTER | ToolBits.DELETE | ToolBits.INFO,
                PropertyUtils.VISIBLE, true);

        bench = new Bench(container(), getDefaultLayer());
        settings = new SettingsPanel(bench);
        connect = new ConnectTool(bench, container(), () -> armed() != null, this::updateHint);
        connect.addItemListener(e -> {
            if (connect.isSelected()) {
                palette.values().forEach(button -> button.setSelected(false));
            }
        });
        JComponent canvas = (JComponent) canvas();
        canvas.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "pointer");
        canvas.getActionMap().put("pointer", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent event) {
                usePointer();
            }
        });
        getContentPane().add(buildPanel(), BorderLayout.WEST);
        getContentPane().add(buildGuide(), BorderLayout.SOUTH);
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
        bench.open("Open Lab", labs.get(0));
        container().clearUndoHistory();
        update();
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

    // --------------------------------------------------------- files and labs

    private void open(String editName, Setup setup) {
        run(false);
        bench.open(editName, setup);
    }

    /** A menu of the experiments that come with the program. */
    public JMenu labsMenu() {
        JMenu menu = new JMenu("Labs");
        int number = 1;
        for (Setup lab : labs) {
            JMenuItem item = new JMenuItem(number++ + ". " + lab.title());
            item.addActionListener(e -> open("Open Lab", lab));
            menu.add(item);
        }
        return menu;
    }

    /** Menu items to open and save experiments. */
    public List<JMenuItem> fileItems() {
        JMenuItem open = new JMenuItem("Open Experiment...");
        open.addActionListener(e -> chooseAndOpen());
        JMenuItem save = new JMenuItem("Save Experiment...");
        save.addActionListener(e -> chooseAndSave());
        if (!GraphicsEnvironment.isHeadless()) {
            // MDI already uses the shortcut with S alone to save the layout.
            int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
            open.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, mask));
            save.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, mask | InputEvent.SHIFT_DOWN_MASK));
        }
        return List.of(open, save);
    }

    private JFileChooser chooser() {
        if (chooser == null) {
            chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter("Experiments (*.json)", "json"));
        }
        return chooser;
    }

    private void chooseAndOpen() {
        if (chooser().showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                openFile(chooser().getSelectedFile().toPath());
            } catch (IOException e) {
                complain("The experiment could not be opened", e);
            }
        }
    }

    /** Opens an experiment, leaving the bench alone if the file is no good. */
    void openFile(Path path) throws IOException {
        open("Open Experiment", Setup.read(path));
    }

    private void chooseAndSave() {
        if (chooser().showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser().getSelectedFile();
        if (!file.getName().contains(".")) {
            file = new File(file.getPath() + ".json");
        }
        if (file.exists() && JOptionPane.showConfirmDialog(this, "Replace " + file.getName() + "?",
                "Save Experiment", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            bench.setup().write(file.toPath());
        } catch (IOException e) {
            complain("The experiment could not be saved", e);
        }
    }

    private void complain(String what, IOException why) {
        JOptionPane.showMessageDialog(this, what + ".\n" + why.getMessage(), "MDI Spins",
                JOptionPane.ERROR_MESSAGE);
    }

    /** The title and notes of the experiment, under the bench. */
    private JComponent buildGuide() {
        notes.setEditable(false);
        notes.setFocusable(false);
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);
        notes.setOpaque(false);
        notes.setMargin(new Insets(0, 0, 0, 0));
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        JScrollPane scroll = new JScrollPane(notes);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        guide.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        guide.add(title, BorderLayout.NORTH);
        guide.add(scroll, BorderLayout.CENTER);
        return guide;
    }

    private void updateGuide() {
        if (!notes.getText().equals(bench.notes()) || !title.getText().equals(bench.title())) {
            title.setText(bench.title());
            notes.setText(bench.notes());
            notes.setCaretPosition(0);
        }
        boolean wanted = !bench.title().isEmpty() || !bench.notes().isEmpty();
        if (guide.isVisible() != wanted) {
            guide.setVisible(wanted);
            revalidate();
        }
    }

    // ---------------------------------------------------------------- palette

    private void updateHint() {
        hint.setText(html(connect.hint()));
    }

    /** Puts down whatever was picked from the palette. */
    private void usePointer() {
        connect.turnOff();
        palette.values().forEach(button -> button.setSelected(false));
        updateHint();
    }

    ConnectTool connectTool() {
        return connect;
    }

    private Kind armed() {
        return palette.entrySet().stream().filter(e -> e.getValue().isSelected())
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    private void placeAt(Point screen) {
        Kind kind = armed();
        DeviceItem there = bench.deviceAt(screen);
        if (kind == null || there != null && there.covers(container(), screen)) {
            return;
        }
        Point2D.Double world = new Point2D.Double();
        getIContainer().localToWorld(screen, world);
        WireItem wire = bench.wireAt(screen);
        if (wire == null) {
            bench.place(kind, world.x, world.y);
        } else {
            bench.insert(kind, world.x, world.y, wire);
        }
        palette.get(kind).setSelected(false);
        updateHint();
        container().setToolBarState();
    }

    // ------------------------------------------------------------------ panel

    /** Brings the panel up to date with the bench. */
    private void update() {
        settings.show(bench.selected() instanceof DeviceItem device ? device : null);
        half.setSelected(bench.system() == SpinSystem.SPIN_HALF);
        one.setSelected(bench.system() == SpinSystem.SPIN_ONE);
        su3.setSelected(bench.system() == SpinSystem.SU3);
        palette.values().forEach(Component::repaint);
        theory.setSelected(bench.theoryShown());
        updateGuide();
        updateHint();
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
                tally.sent() == 1 ? "" : "s", tally.uncounted());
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

    /** Sets what the Bloch sphere button does. */
    public void setSphereOpener(Runnable opener) {
        sphereOpener = opener;
    }

    /** A view of the spin at the device or wire selected on this bench. */
    public BlochView createBlochView() {
        return new BlochView(bench);
    }

    /** A view of counts against the angle of a magnet on this bench. */
    public FringeView createFringeView() {
        return new FringeView(bench);
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new BenchViewInfo();
    }

    @Override
    public void viewInfo() {
        SpinsInfo.show(this);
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
        JPanel panel = new Column();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 4, 10));

        ButtonGroup group = new ButtonGroup();
        group.add(half);
        group.add(one);
        group.add(su3);
        half.addActionListener(e -> bench.setSystem(SpinSystem.SPIN_HALF));
        one.addActionListener(e -> bench.setSystem(SpinSystem.SPIN_ONE));
        su3.addActionListener(e -> bench.setSystem(SpinSystem.SU3));
        su3.setToolTipText("Three states mixed by the Gell-Mann matrices");
        JPanel systems = new JPanel(new BorderLayout());
        systems.add(half, BorderLayout.WEST);
        systems.add(one, BorderLayout.CENTER);
        systems.add(su3, BorderLayout.EAST);
        systems.setMaximumSize(new Dimension(PANEL_WIDTH, systems.getPreferredSize().height));
        add(panel, systems);
        panel.add(Box.createVerticalStrut(8));

        for (Kind kind : new Kind[] { Kind.ANALYZER, Kind.MAGNET, Kind.COUNTER }) {
            DrawnToggleButton button = new DrawnToggleButton(new PalettePainter(kind, bench));
            button.setToolTipText("Click here, then click the bench or a wire");
            button.setRolloverEnabled(true);
            button.setMaximumSize(button.getPreferredSize());
            button.addActionListener(e -> {
                connect.turnOff();
                palette.forEach((other, otherButton) -> {
                    if (other != kind) {
                        otherButton.setSelected(false);
                    }
                });
                updateHint();
            });
            palette.put(kind, button);
            add(panel, button);
            panel.add(Box.createVerticalStrut(4));
        }
        connect.setRolloverEnabled(true);
        connect.setMaximumSize(connect.getPreferredSize());
        add(panel, connect);
        panel.add(Box.createVerticalStrut(4));
        // Room for the longest hint, so that nothing below moves.
        hint.setText(html("One<br>Two<br>Three"));
        Dimension room = new Dimension(PANEL_WIDTH, hint.getPreferredSize().height);
        hint.setPreferredSize(room);
        hint.setMaximumSize(room);
        hint.setVerticalAlignment(JLabel.TOP);
        add(panel, hint);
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
        buttons.setBorder(BorderFactory.createEmptyBorder(4, 10, 10, 10));

        // The settings of some devices need more height than a small screen has.
        JScrollPane scroll = new JScrollPane(panel, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        JPanel side = new JPanel(new BorderLayout());
        side.add(scroll, BorderLayout.CENTER);
        side.add(buttons, BorderLayout.SOUTH);
        // Leave room for the scroll bar, so that it never cuts anything off.
        side.setPreferredSize(new Dimension(
                PANEL_WIDTH + 20 + scroll.getVerticalScrollBar().getPreferredSize().width, 600));
        return side;
    }

    /** A panel that is as wide as its scroll pane, and at least as high. */
    private static final class Column extends JPanel implements Scrollable {

        private static final long serialVersionUID = 1L;

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return visible.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent().getHeight() > getPreferredSize().height;
        }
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
        JButton sphere = button("Bloch sphere");
        sphere.setToolTipText("Show the spin at the selected device or wire");
        sphere.addActionListener(e -> sphereOpener.run());
        JPanel views = new JPanel(new GridLayout(1, 2, 4, 0));
        views.add(plot);
        views.add(sphere);
        JPanel counts = new JPanel(new GridLayout(1, 2, 4, 0));
        counts.add(theory);
        counts.add(reset);
        theory.setFocusable(false);
        theory.addActionListener(e -> bench.showTheory(theory.isSelected()));

        add(controls, new JLabel("Send atoms"));
        for (JComponent row : new JComponent[] { send, gun, counts, views }) {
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
