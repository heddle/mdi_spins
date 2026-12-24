package edu.cnu.mdi.spins.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import edu.cnu.mdi.item.ItemState;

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
    private final JComponent axisRow = row("Along", axis);
    private final JComponent thetaRow = row("Polar \u03b8\u00b0", theta);
    private final JComponent phiRow = row("Azimuth \u03c6\u00b0", phi);
    private final JComponent turnRow = row("Turn\u00b0", turn);

    SettingsPanel(Bench bench) {
        this.bench = bench;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        for (JComponent c : new JComponent[] { title, sourceRow, axisRow, thetaRow, phiRow, turnRow, slider,
                watched }) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            add(c);
        }

        source.addActionListener(e -> change(item == null ? null
                : item.settings().from((Source) source.getSelectedItem())));
        axis.addActionListener(e -> change(item == null ? null
                : item.settings().along((String) axis.getSelectedItem())));
        theta.addChangeListener(e -> changeDirection());
        phi.addChangeListener(e -> changeDirection());
        turn.addChangeListener(e -> change(item == null ? null
                : item.settings().turning((Double) turn.getValue())));
        watched.addActionListener(e -> change(item == null ? null
                : item.settings().watching(watched.isSelected())));
        slider.addChangeListener(e -> slide());
        show(null);
    }

    private static JComponent row(String name, JComponent control) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        JLabel label = new JLabel(name);
        label.setPreferredSize(new Dimension(72, label.getPreferredSize().height));
        row.add(label, BorderLayout.WEST);
        row.add(control, BorderLayout.CENTER);
        row.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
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
            axis.setSelectedItem(s.axis().equals("n") ? "Other" : s.axis());
            theta.setValue(s.theta());
            phi.setValue(s.phi());
            turn.setValue(s.turn());
            slider.setValue((int) Math.round(s.turn()));
            watched.setSelected(s.watched());

            boolean direction = kind != null && (kind.hasAxis() || kind == Kind.GUN && s.source() == Source.UP);
            sourceRow.setVisible(kind == Kind.GUN);
            axisRow.setVisible(direction);
            thetaRow.setVisible(direction);
            phiRow.setVisible(direction);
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
