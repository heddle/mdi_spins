package edu.cnu.mdi.spins.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** Draws devices, on the bench and on the palette. */
final class DeviceArt {

    static final Color SELECTED = new Color(0xe08a00);
    static final Color WIRE = new Color(0x4a5568);
    static final Color ALLOWED = new Color(0x1f8a4c);
    static final Color REFUSED = new Color(0xc53030);

    private static final Color GUN = new Color(0x4a5568);
    private static final Color ANALYZER = new Color(0x2b5fb0);
    private static final Color MAGNET = new Color(0xb23a48);
    private static final Color COUNTER = new Color(0x1f2933);
    private static final Color BAR = new Color(0x9ad0b1);

    private DeviceArt() {
    }

    /** @param probability shown on a counter, unless it is NaN */
    static void draw(Graphics2D g, Rectangle r, Kind kind, Settings settings, List<Port> ports,
            double probability) {
        switch (kind) {
            case GUN -> drawGun(g, r, settings);
            case ANALYZER -> drawAnalyzer(g, r, settings, ports);
            case MAGNET -> drawMagnet(g, r, settings);
            case COUNTER -> drawCounter(g, r, probability);
        }
    }

    static void drawName(Graphics2D g, Rectangle r, String name) {
        g.setFont(font(Math.max(10, r.width / 9f), Font.PLAIN));
        g.setColor(Color.DARK_GRAY);
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(name, r.x + (r.width - metrics.stringWidth(name)) / 2, r.y + r.height + metrics.getAscent() + 6);
    }

    private static void drawGun(Graphics2D g, Rectangle r, Settings settings) {
        body(g, r, GUN);
        String text = switch (settings.source()) {
            case RANDOM -> "Random";
            case UP -> "+" + settings.axis();
            default -> "? " + (settings.source().ordinal() - Source.UNKNOWN_1.ordinal() + 1);
        };
        g.setColor(Color.WHITE);
        center(g, text, r.getCenterX(), r.getCenterY(), r.height * 0.34f);
    }

    private static void drawAnalyzer(Graphics2D g, Rectangle r, Settings settings, List<Port> ports) {
        body(g, r, ANALYZER);
        double split = r.x + r.width * 0.64;
        g.setColor(Color.WHITE);
        center(g, settings.axis(), r.x + r.width * 0.32, r.getCenterY(), r.height * 0.42f);

        double each = (double) r.height / ports.size();
        for (int i = 0; i < ports.size(); i++) {
            double top = r.y + i * each;
            double x = (split + r.getMaxX()) / 2;
            double y = top + each / 2;
            double size = each * 0.3;
            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Double(split, top + 2, r.getMaxX() - split - 2, each - 4, 6, 6));
            g.setColor(ANALYZER.darker());
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int side = ports.get(i).side;
            if (side == 0) {
                center(g, "0", x, y, (float) (each * 0.6));
            } else {
                double tip = y - side * size;
                g.draw(new Line2D.Double(x, y + side * size, x, tip));
                g.draw(new Line2D.Double(x, tip, x - size * 0.6, tip + side * size * 0.7));
                g.draw(new Line2D.Double(x, tip, x + size * 0.6, tip + side * size * 0.7));
            }
        }
        if (settings.watched()) {
            drawEye(g, r.x + r.width * 0.32, r.y + r.height * 0.17, r.width * 0.13);
        }
    }

    /** An eye, for an analyzer that is watched. */
    private static void drawEye(Graphics2D g, double x, double y, double half) {
        Path2D.Double eye = new Path2D.Double();
        eye.moveTo(x - half, y);
        eye.quadTo(x, y - half * 1.3, x + half, y);
        eye.quadTo(x, y + half * 1.3, x - half, y);
        g.setColor(new Color(0xffd24d));
        g.fill(eye);
        g.setColor(Color.BLACK);
        double pupil = half * 0.4;
        g.fill(new java.awt.geom.Ellipse2D.Double(x - pupil, y - pupil, 2 * pupil, 2 * pupil));
    }

    private static void drawMagnet(Graphics2D g, Rectangle r, Settings settings) {
        body(g, r, MAGNET);
        g.setColor(Color.WHITE);
        center(g, settings.axis(), r.x + r.width * 0.24, r.getCenterY(), r.height * 0.5f);
        center(g, number(settings.turn()) + "\u00b0", r.x + r.width * 0.68, r.getCenterY(), r.height * 0.36f);
    }

    private static void drawCounter(Graphics2D g, Rectangle r, double probability) {
        g.setColor(Color.WHITE);
        g.fill(r);
        boolean known = !Double.isNaN(probability);
        if (known) {
            g.setColor(BAR);
            g.fillRect(r.x, r.y, (int) Math.round(r.width * Math.min(1, probability)), r.height);
        }
        g.setColor(COUNTER);
        g.setStroke(new BasicStroke(2f));
        g.draw(r);
        center(g, known ? percent(probability) : "\u2013", r.getCenterX(), r.getCenterY(), r.height * 0.5f);
    }

    static String percent(double probability) {
        // Adding zero turns a rounded -0.0 into 0.0.
        return String.format("%.1f%%", Math.round(probability * 1000) / 10.0 + 0.0);
    }

    static String number(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }

    private static void body(Graphics2D g, Rectangle r, Color color) {
        g.setColor(color);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12);
    }

    private static void center(Graphics2D g, String text, double x, double y, float size) {
        g.setFont(font(size, Font.BOLD));
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(text, (float) (x - metrics.stringWidth(text) / 2.0),
                (float) (y + (metrics.getAscent() - metrics.getDescent()) / 2.0));
    }

    private static Font font(float size, int style) {
        return new Font(Font.SANS_SERIF, style, 12).deriveFont(size);
    }
}
