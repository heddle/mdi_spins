package edu.cnu.mdi.spins.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.Arrays;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import edu.cnu.mdi.item.ItemState;
import edu.cnu.mdi.spins.model.ComplexText;
import edu.cnu.mdi.spins.model.Generator;
import edu.cnu.mdi.spins.model.SpinSystem;

/** Shows and changes the settings of the selected device. */
final class SettingsPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient Bench bench;
    private transient DeviceItem item;
    /** The item before the slider started moving. */
    private transient ItemState beforeSlide;
    /** Set while the controls are being filled in, so that they do not report changes. */
    private boolean loading;

    private final JLabel title = new JLabel();
    final JComboBox<Source> source = new JComboBox<>(Source.values());
    final JComboBox<String> axis = new JComboBox<>(new String[] { "X", "Y", "Z", "Other" });
    final JSpinner theta = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 180.0, 5.0));
    final JSpinner phi = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 360.0, 5.0));
    /** Two whole turns, because spin 1/2 needs both to come back to where it started. */
    final JSpinner turn = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 720.0, 10.0));
    final JSlider slider = new JSlider(0, 720);
    final JCheckBox watched = new JCheckBox("Watch which way atoms go");

    private final JComponent sourceRow = row("Atoms", source);
    final JComboBox<Generator> generator = new JComboBox<>(Generator.values());
    private final JLabel meaning = new JLabel();
    private final JComponent axisRow = row("Along", axis);
    private final JComponent generatorRow = row("Matrix", generator);
    final JComboBox<String> basis = new JComboBox<>(new String[] { "X", "Y", "Z" });
    final List<JTextField> amplitudes = List.of(new JTextField(), new JTextField(), new JTextField());
    private final List<JLabel> amplitudeNames = List.of(new JLabel(), new JLabel(), new JLabel());
    private final JLabel stateHint = new JLabel();
    private final JComponent basisRow = row("Basis", basis);
    private final JPanel stateRows = new JPanel();
    /** What the amplitudes show, so that they are left alone while someone types. */
    private transient UserState shownState;
    /** Typing changes the bench at once, but is one edit until it pauses. */
    private transient DeviceItem typedIn;
    private transient ItemState beforeTyping;
    private final Timer typingPause = new Timer(700, e -> finishTyping());
    private final JComponent thetaRow = row("Polar \u03b8\u00b0", theta);
    private final JComponent phiRow = row("Azimuth \u03c6\u00b0", phi);
    private final JComponent turnRow = row("Turn\u00b0", turn);

    SettingsPanel(Bench bench) {
        this.bench = bench;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        buildStateRows();
        setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        for (JComponent c : new JComponent[] { title, sourceRow, basisRow, stateRows, generatorRow,
                meaning, axisRow, thetaRow, phiRow, turnRow, slider, watched }) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            add(c);
        }

        source.addActionListener(e -> change(item == null ? null
                : item.settings().from((Source) source.getSelectedItem())));
        axis.addActionListener(e -> change(item == null ? null
                : item.settings().along((String) axis.getSelectedItem())));
        generator.addActionListener(e -> change(item == null ? null
                : item.settings().with((Generator) generator.getSelectedItem())));
        generator.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                    boolean focused) {
                return super.getListCellRendererComponent(list,
                        value instanceof Generator g ? g.symbol() : value, index, selected, focused);
            }
        });
        source.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                    boolean focused) {
                return super.getListCellRendererComponent(list,
                        value == Source.UP && bench.system() == SpinSystem.SU3 ? "Top state of a matrix" : value,
                        index, selected, focused);
            }
        });
        theta.addChangeListener(e -> changeDirection());
        phi.addChangeListener(e -> changeDirection());
        turn.addChangeListener(e -> change(item == null ? null
                : item.settings().turning((Double) turn.getValue())));
        watched.addActionListener(e -> change(item == null ? null
                : item.settings().watching(watched.isSelected())));
        slider.addChangeListener(e -> slide());
        show(null);
    }

    private void buildStateRows() {
        typingPause.setRepeats(false);
        stateRows.setLayout(new BoxLayout(stateRows, BoxLayout.Y_AXIS));
        for (int i = 0; i < amplitudes.size(); i++) {
            JComponent row = row(amplitudeNames.get(i), amplitudes.get(i));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            stateRows.add(row);
            amplitudes.get(i).getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    type();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    type();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    type();
                }
            });
        }
        stateHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        stateRows.add(stateHint);
        basis.addActionListener(e -> change(item == null ? null : item.settings()
                .with(new UserState((String) basis.getSelectedItem(), item.settings().user().amplitudes()))));
    }

    /** Uses the amplitudes as soon as they can all be read. */
    private void type() {
        if (loading || item == null) {
            return;
        }
        boolean good = markAmplitudes();
        if (!good) {
            return;
        }
        if (typedIn == null) {
            typedIn = item;
            beforeTyping = item.captureState();
        }
        shownState = new UserState(item.settings().user().basis(),
                amplitudes.stream().map(field -> field.getText().trim()).toList());
        item.setSettings(item.settings().with(shownState));
        typingPause.restart();
        bench.update();
    }

    /** Turns any amplitude that cannot be read red. */
    private boolean markAmplitudes() {
        boolean good = true;
        for (JTextField field : amplitudes) {
            boolean read = true;
            try {
                ComplexText.parse(field.getText());
            } catch (IllegalArgumentException e) {
                read = false;
            }
            field.setForeground(read ? UIManager.getColor("TextField.foreground") : DeviceArt.REFUSED);
            good &= read;
        }
        stateHint.setText("<html><div style='width:170px'>" + (good
                ? "Such as 1/2, -i or sqrt(3)/2 + i/2. They need not be normalized."
                : "<font color='#c53030'>The red one cannot be read yet, so it is not in use.</font>")
                + "</div></html>");
        return good;
    }

    private void finishTyping() {
        typingPause.stop();
        if (typedIn != null) {
            DeviceItem device = typedIn;
            typedIn = null;
            bench.recordChange(device, beforeTyping);
        }
    }

    private void showState(UserState state) {
        SpinSystem system = bench.system();
        for (int i = 0; i < amplitudes.size(); i++) {
            amplitudeNames.get(i).setText(system == SpinSystem.SU3 ? "State " + (i + 1)
                    : i < system.dimension() ? system.outcomes().get(i) : "");
            amplitudes.get(i).getParent().setVisible(i < system.dimension());
        }
        basis.setSelectedItem(state.basis());
        if (!state.equals(shownState)) {
            // Changed by something other than typing, such as undo or opening a lab.
            typingPause.stop();
            typedIn = null;
            shownState = state;
            for (int i = 0; i < amplitudes.size(); i++) {
                amplitudes.get(i).setText(state.amplitudes().get(i));
            }
            markAmplitudes();
        }
    }

    private static JComponent row(String name, JComponent control) {
        return row(new JLabel(name), control);
    }

    private static JComponent row(JLabel label, JComponent control) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        label.setPreferredSize(new Dimension(72, control.getPreferredSize().height));
        row.add(label, BorderLayout.WEST);
        row.add(control, BorderLayout.CENTER);
        row.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private static String meaning(Generator generator) {
        return switch (generator) {
            case LAMBDA_1, LAMBDA_2 -> "Mixes states 1 and 2.";
            case LAMBDA_3 -> "Separates states 1 and 2.";
            case LAMBDA_4, LAMBDA_5 -> "Mixes states 1 and 3.";
            case LAMBDA_6, LAMBDA_7 -> "Mixes states 2 and 3.";
            case LAMBDA_8 -> "Separates state 3 from 1 and 2. Nothing leaves by the middle.";
            case SPIN_Z -> "Separates states 1 and 3, like spin 1 along Z.";
        };
    }

    private void changeDirection() {
        change(item == null ? null
                : item.settings().along((Double) theta.getValue(), (Double) phi.getValue()));
    }

    private void change(Settings settings) {
        if (!loading && settings != null) {
            bench.change(item, settings);
        }
    }

    /** One sweep of the slider is one edit, however many positions it passes. */
    private void slide() {
        if (loading || item == null) {
            return;
        }
        if (beforeSlide == null) {
            beforeSlide = item.captureState();
        }
        item.setSettings(item.settings().turning(slider.getValue()));
        if (slider.getValueIsAdjusting()) {
            bench.update();
        } else {
            ItemState before = beforeSlide;
            beforeSlide = null;
            bench.recordChange(item, before);
        }
    }

    /** Shows a device's settings, or a hint if there is none. */
    void show(DeviceItem device) {
        loading = true;
        try {
            if (device != item) {
                beforeSlide = null;
            }
            item = device;
            Kind kind = device == null ? null : device.kind();
            Settings s = device == null ? Settings.DEFAULT : device.settings();
            title.setText(device == null ? "Select a device to change it." : "<html><b>" + device.getDisplayName()
                    + "</b></html>");
            source.setSelectedItem(s.source());
            boolean user = kind == Kind.GUN && s.source() == Source.USER;
            if (user) {
                showState(s.user());
            }
            basisRow.setVisible(user && bench.system() != SpinSystem.SU3);
            stateRows.setVisible(user);
            // Lambda 8 has no single top state for a gun to make.
            boolean all = kind != Kind.GUN;
            if (all != (generator.getItemCount() == Generator.values().length)) {
                generator.setModel(new DefaultComboBoxModel<>(Arrays.stream(Generator.values())
                        .filter(g -> all || g.hasTopState()).toArray(Generator[]::new)));
            }
            generator.setSelectedItem(s.generator());
            axis.setSelectedItem(s.axis().equals("n") ? "Other" : s.axis());
            theta.setValue(s.theta());
            phi.setValue(s.phi());
            turn.setValue(s.turn());
            slider.setValue((int) Math.round(s.turn()));
            watched.setSelected(s.watched());

            boolean direction = kind != null && (kind.hasAxis() || kind == Kind.GUN && s.source() == Source.UP);
            sourceRow.setVisible(kind == Kind.GUN);
            boolean su3 = bench.system() == SpinSystem.SU3;
            generatorRow.setVisible(direction && su3);
            meaning.setVisible(direction && su3);
            meaning.setText("<html><div style='width:170px'>" + meaning(s.generator()) + "</div></html>");
            axisRow.setVisible(direction && !su3);
            thetaRow.setVisible(direction && !su3);
            phiRow.setVisible(direction && !su3);
            turnRow.setVisible(kind == Kind.MAGNET);
            slider.setVisible(kind == Kind.MAGNET);
            watched.setVisible(kind == Kind.ANALYZER);
        } finally {
            loading = false;
        }
        revalidate();
        repaint();
    }
}
