package edu.cnu.mdi.spins.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

import edu.cnu.mdi.spins.model.SpinSystem;
import edu.cnu.mdi.spins.sim.Tally;

/** Draws devices, on the bench and on the palette. */
final class DeviceArt {

    static final Color SELECTED = new Color(0xe08a00);
    static final Color WIRE = new Color(0x4a5568);
    static final Color ALLOWED = new Color(0x1f8a4c);
    static final Color REFUSED = new Color(0xc53030);

    /** How far across an analyzer the boxes for its outputs begin. */
    static final double PORTS_START = 0.64;

    /** How far a beam stop is from its output, in units of the bench. */
    private static final double STUB = 0.36;

    private static final Color GUN = new Color(0x4a5568);
    private static final Color ANALYZER = new Color(0x2b5fb0);
    private static final Color MAGNET = new Color(0xb23a48);
    private static final Color COUNTER = new Color(0x1f2933);
    private static final Color BAR = new Color(0x9ad0b1);
    private static final Color LIGHT = new Color(0xffd24d);
    private static final Color THEORY = new Color(0xc05621);

    private DeviceArt() {
    }

    /** @param lit an analyzer's output to light up, or {@code null} */
    static void draw(Graphics2D g, Rectangle r, Kind kind, Settings settings, SpinSystem system,
            Port lit) {
        switch (kind) {
            case GUN -> drawGun(g, r, settings, system);
            case ANALYZER -> drawAnalyzer(g, r, settings, system, lit);
            case MAGNET -> drawMagnet(g, r, settings, system);
            case COUNTER -> drawCounter(g, r);
        }
    }

    static void drawName(Graphics2D g, Rectangle r, String name) {
        g.setFont(font(Math.max(10, r.width / 9f), Font.PLAIN));
        g.setColor(Color.DARK_GRAY);
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(name, r.x + (r.width - metrics.stringWidth(name)) / 2, r.y + r.height + metrics.getAscent() + 6);
    }

    private static void drawGun(Graphics2D g, Rectangle r, Settings settings, SpinSystem system) {
        body(g, r, GUN);
        String text = switch (settings.source()) {
            case RANDOM -> "Random";
            case UP -> "+" + settings.symbol(system);
            case USER -> "\u03c8";
            default -> "? " + (settings.source().ordinal() - Source.UNKNOWN_1.ordinal() + 1);
        };
        g.setColor(Color.WHITE);
        center(g, text, r.getCenterX(), r.getCenterY(), r.height * 0.34f);
    }

    private static void drawAnalyzer(Graphics2D g, Rectangle r, Settings settings, SpinSystem system,
            Port lit) {
        List<Port> ports = Port.of(Kind.ANALYZER, system);
        body(g, r, ANALYZER);
        double split = r.x + r.width * PORTS_START;
        g.setColor(Color.WHITE);
        center(g, settings.symbol(system), r.x + r.width * 0.32, r.getCenterY(), r.height * 0.42f);

        double each = (double) r.height / ports.size();
        for (int i = 0; i < ports.size(); i++) {
            double top = r.y + i * each;
            double x = (split + r.getMaxX()) / 2;
            double y = top + each / 2;
            double size = each * 0.3;
            g.setColor(ports.get(i) == lit ? LIGHT : Color.WHITE);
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
        g.setColor(LIGHT);
        g.fill(eye);
        g.setColor(Color.BLACK);
        double pupil = half * 0.4;
        g.fill(new java.awt.geom.Ellipse2D.Double(x - pupil, y - pupil, 2 * pupil, 2 * pupil));
    }

    private static void drawMagnet(Graphics2D g, Rectangle r, Settings settings, SpinSystem system) {
        body(g, r, MAGNET);
        g.setColor(Color.WHITE);
        center(g, settings.symbol(system), r.x + r.width * 0.24, r.getCenterY(), r.height * 0.5f);
        center(g, number(settings.turn()) + "\u00b0", r.x + r.width * 0.68, r.getCenterY(), r.height * 0.36f);
    }

    private static void drawCounter(Graphics2D g, Rectangle r) {
        g.setColor(Color.WHITE);
        g.fill(r);
        g.setColor(COUNTER);
        g.setStroke(new BasicStroke(2f));
        g.draw(r);
    }

    /**
     * Fills in a counter: the number of atoms, a bar for their share with its
     * standard error, and a line where theory puts it.
     *
     * @param theory the predicted share, or NaN to leave it out
     */
    static void drawReading(Graphics2D g, Rectangle r, Tally tally, String counter, double theory) {
        boolean any = tally.sent() > 0;
        double left = r.x + 1;
        double width = r.width - 2;
        double fraction = tally.fraction(counter);
        // The bar has the bottom of the box to itself, clear of the text.
        double top = r.y + r.height * 0.7;
        double bottom = r.getMaxY() - 1;
        if (any) {
            g.setColor(BAR);
            g.fill(new Rectangle2D.Double(left, top, width * fraction, bottom - top));
            double error = tally.error(counter);
            double low = left + width * Math.max(0, fraction - error);
            double high = left + width * Math.min(1, fraction + error);
            double y = (top + bottom) / 2;
            g.setColor(COUNTER);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new Line2D.Double(low, y, high, y));
            g.draw(new Line2D.Double(low, y - 3, low, y + 3));
            g.draw(new Line2D.Double(high, y - 3, high, y + 3));
        }
        if (!Double.isNaN(theory)) {
            double x = left + width * Math.max(0, Math.min(1, theory));
            g.setColor(THEORY);
            g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
            g.draw(new Line2D.Double(x, top - 1, x, bottom + 4));
        }
        g.setColor(COUNTER);
        center(g, String.format("%,d", tally.count(counter)), r.getCenterX(), r.y + r.height * 0.24,
                r.height * 0.34f);
        String share = any ? percent(fraction) : "";
        String predicted = Double.isNaN(theory) ? "" : "theory " + percent(theory);
        String both = share + (share.isEmpty() || predicted.isEmpty() ? "" : ", ") + predicted;
        float size = r.height * 0.2f;
        if (g.getFontMetrics(font(Math.max(8, size), Font.BOLD)).stringWidth(both) > r.width - 4) {
            // Small text cannot shrink with the counter, so say it in fewer words, as at a beam stop.
            both = stopText(any ? fraction : Double.NaN, theory);
        }
        center(g, both, r.getCenterX(), r.y + r.height * 0.54, size);
    }

    /**
     * Draws a beam stop: a short stub that ends in a bar.
     *
     * @param unit the pixels in one unit of the bench
     */
    static void drawStop(Graphics2D g, Point output, double unit) {
        double x = output.x + STUB * unit;
        g.setColor(WIRE);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.draw(new Line2D.Double(output.x, output.y, x, output.y));
        g.setColor(COUNTER);
        g.setStroke(new BasicStroke((float) Math.max(3, 0.1 * unit), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.draw(new Line2D.Double(x, output.y - 0.2 * unit, x, output.y + 0.2 * unit));
    }

    /** What a beam stop says: the measured share, then the theory in brackets. Either may be NaN. */
    static String stopText(double share, double theory) {
        return measured(share, theory) + predicted(theory);
    }

    private static String measured(double share, double theory) {
        return Double.isNaN(share) ? "" : percent(share) + (Double.isNaN(theory) ? "" : " ");
    }

    private static String predicted(double theory) {
        return Double.isNaN(theory) ? "" : "(" + percent(theory) + ")";
    }

    /** The place that the bar of a beam stop takes up. */
    static Rectangle stopBar(Point output, double unit) {
        double width = Math.max(3, 0.1 * unit);
        return new Rectangle2D.Double(output.x + STUB * unit - width / 2, output.y - 0.2 * unit, width, 0.4 * unit)
                .getBounds();
    }

    /** A share written out, or a longer one if it has fewer than two digits before the point. */
    static String longer(double share, String form) {
        return String.format(form, share < 0.0995 ? "00.0%" : percent(share));
    }

    /**
     * Writes the numbers of a beam stop.
     *
     * @param stacked whether the theory goes under the share instead of after it
     */
    static void drawStopText(Graphics2D g, Rectangle r, double unit, double share, double theory, boolean stacked,
            Color bench) {
        // Lets the numbers be read where a wire runs behind them.
        g.setColor(new Color(bench.getRed(), bench.getGreen(), bench.getBlue(), 215));
        g.fillRoundRect(r.x - 2, r.y, r.width + 4, r.height, 6, 6);
        g.setFont(stopFont(unit));
        FontMetrics metrics = g.getFontMetrics();
        int y = r.y + metrics.getAscent();
        String measured = measured(share, theory);
        String predicted = predicted(theory);
        g.setColor(COUNTER);
        if (stacked) {
            measured = measured.trim();
            g.drawString(measured, r.x + (r.width - metrics.stringWidth(measured)) / 2, y);
            g.setColor(THEORY);
            g.drawString(predicted, r.x + (r.width - metrics.stringWidth(predicted)) / 2, y + r.height / 2);
        } else {
            g.drawString(measured, r.x, y);
            g.setColor(THEORY);
            g.drawString(predicted, r.x + metrics.stringWidth(measured), y);
        }
    }

    /** Three dots in a row or a column, which say that there is more to read here than there is room for. */
    static void drawMore(Graphics2D g, Rectangle r) {
        int length = Math.max(r.width, r.height);
        double size = Math.max(2.5, Math.min(Math.min(r.width, r.height) * 0.7, length / 5.0));
        double across = r.width > r.height ? length / 3.0 : 0;
        double down = r.width > r.height ? 0 : length / 3.0;
        g.setColor(THEORY);
        for (int i = -1; i <= 1; i++) {
            g.fill(new java.awt.geom.Ellipse2D.Double(r.getCenterX() + i * across - size / 2,
                    r.getCenterY() + i * down - size / 2, size, size));
        }
    }

    static Font stopFont(double unit) {
        return font((float) Math.max(8, 0.28 * unit), Font.PLAIN);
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
