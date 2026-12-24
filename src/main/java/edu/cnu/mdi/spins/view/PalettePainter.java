package edu.cnu.mdi.spins.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;

import javax.swing.AbstractButton;

import edu.cnu.mdi.component.ButtonPainter;
import edu.cnu.mdi.spins.model.SpinSystem;

/** A palette button: the device itself and its name. */
final class PalettePainter implements ButtonPainter {

    private static final Dimension SIZE = new Dimension(210, 52);

    private final Kind kind;
    private final Bench bench;

    PalettePainter(Kind kind, Bench bench) {
        this.kind = kind;
        this.bench = bench;
    }

    @Override
    public Dimension getPreferredSize() {
        return SIZE;
    }

    @Override
    public void draw(Graphics2D g, AbstractButton button, Rectangle bounds, long frameCount) {
        boolean selected = button.getModel().isSelected();
        g.setColor(button.getModel().isRollover() ? new Color(0xe8edf5) : Color.WHITE);
        g.fillRoundRect(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4, 12, 12);
        g.setColor(selected ? DeviceArt.SELECTED : new Color(0xb8c2d0));
        g.setStroke(new BasicStroke(selected ? 3f : 1f));
        g.drawRoundRect(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4, 12, 12);

        double scale = 34 / 1.8;
        int width = (int) (kind.width * scale);
        int height = (int) (kind.height * scale);
        SpinSystem system = bench.system();
        DeviceArt.draw(g, new Rectangle(bounds.x + 36 - width / 2, bounds.y + (bounds.height - height) / 2, width,
                height), kind, Settings.DEFAULT, Port.of(kind, system), Double.NaN);

        g.setColor(Color.BLACK);
        g.setFont(button.getFont().deriveFont(Font.BOLD, 14f));
        g.drawString(kind.label, bounds.x + 78, bounds.y + bounds.height / 2 + 5);
    }
}
