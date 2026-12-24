package edu.cnu.mdi.spins.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;

import javax.swing.AbstractButton;

import edu.cnu.mdi.component.ButtonPainter;

/** A palette button: a picture, such as the device itself, and a name. */
final class PalettePainter implements ButtonPainter {

    private static final Dimension SIZE = new Dimension(210, 42);

    /** Draws the picture on a button, in the middle of the space given. */
    interface Art {
        void draw(Graphics2D g, Rectangle space);
    }

    private final String label;
    private final Art art;

    PalettePainter(String label, Art art) {
        this.label = label;
        this.art = art;
    }

    PalettePainter(Kind kind, Bench bench) {
        this(kind.label, (g, space) -> {
            double scale = 30 / 1.8;
            int width = (int) (kind.width * scale);
            int height = (int) (kind.height * scale);
            DeviceArt.draw(g, new Rectangle(space.x + (space.width - width) / 2,
                    space.y + (space.height - height) / 2, width, height), kind, Settings.DEFAULT,
                    Port.of(kind, bench.system()), null);
        });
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

        art.draw(g, new Rectangle(bounds.x + 12, bounds.y + (bounds.height - 30) / 2, 48, 30));

        g.setColor(Color.BLACK);
        g.setFont(button.getFont().deriveFont(Font.BOLD, 14f));
        g.drawString(label, bounds.x + 78, bounds.y + bounds.height / 2 + 5);
    }
}
