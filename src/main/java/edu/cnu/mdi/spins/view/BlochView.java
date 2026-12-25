package edu.cnu.mdi.spins.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import com.jogamp.opengl.GLAutoDrawable;

import edu.cnu.mdi.item.AItem;
import edu.cnu.mdi.mdi3D.item3D.Item3D;
import edu.cnu.mdi.mdi3D.item3D.LabelSet3D;
import edu.cnu.mdi.mdi3D.item3D.Sphere;
import edu.cnu.mdi.mdi3D.panel.Panel3D;
import edu.cnu.mdi.mdi3D.panel.Support3D;
import edu.cnu.mdi.spins.view.BlochScene.Point;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.AbstractViewInfo;
import edu.cnu.mdi.view.BaseView;

/**
 * The spin of the atoms at the selected device or wire, as an arrow in the Bloch
 * sphere. {@link BlochScene} decides what to show; this only draws it.
 */
public final class BlochView extends BaseView {

    private static final long serialVersionUID = 1L;

    private static final Color SPIN = new Color(0x2b5fb0);
    private static final Color BEFORE = new Color(0x8fa9d3);
    private static final Color DEVICE = new Color(0xb83a4b);
    private static final Color GRID = new Color(0x9aa5b1);
    private static final Color GLASS = new Color(0x9f, 0xb8, 0xd8, 45);

    private final transient Bench bench;
    private final Panel3D panel;
    private final transient Arrows arrows;
    private final JTextArea caption = new JTextArea(3, 30);
    final JCheckBox keep = new JCheckBox("Keep showing this");

    /** What is shown whatever is selected, or {@code null} to follow the selection. */
    private transient AItem kept;
    private transient AItem shown;

    BlochView(Bench bench) {
        super(PropertyUtils.TITLE, "Bloch Sphere",
                PropertyUtils.WIDTH, 460,
                PropertyUtils.HEIGHT, 460,
                PropertyUtils.USECONTAINER, false,
                PropertyUtils.VISIBLE, false);
        this.bench = bench;
        // Z points up, with X toward the viewer's left and Y toward the right.
        panel = new Panel3D(0, 0, 0, 0, 0, -3.7f, 1, 1, 1, false);
        panel.rotateZ(-120);
        panel.rotateX(-75);
        arrows = new Arrows(panel);
        panel.addItem(arrows);
        Sphere sphere = new Sphere(panel, 0, 0, 0, 1, GLASS);
        sphere.setResolution(64, 64);
        sphere.setGridlines(new float[] { (float) (Math.PI / 2) },
                new float[] { 0, (float) (Math.PI / 2), (float) Math.PI, (float) (-Math.PI / 2) });
        sphere.setGridColor(GRID);
        panel.addItem(sphere);
        LabelSet3D labels = new LabelSet3D(panel, new float[] { 1.2f, 0, 0, 0, 1.2f, 0, 0, 0, 1.2f },
                new String[] { "X", "Y", "Z" });
        labels.setTextColor(Color.DARK_GRAY);
        labels.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        panel.addItem(labels);
        add(panel, BorderLayout.CENTER);
        if (panel.isGLAvailable()) {
            addViewPopupTrigger(panel.getGLJPanel());
        }

        caption.setEditable(false);
        caption.setFocusable(false);
        caption.setLineWrap(true);
        caption.setWrapStyleWord(true);
        caption.setOpaque(false);
        caption.setFont(keep.getFont());
        keep.setFocusable(false);
        keep.setToolTipText("Leave this on show while you change other devices");
        keep.addActionListener(e -> {
            kept = keep.isSelected() ? shown : null;
            update();
        });
        JPanel south = new JPanel(new BorderLayout(0, 2));
        south.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        south.add(caption, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(keep, BorderLayout.CENTER);
        bottom.add(getInfoButton(), BorderLayout.EAST);
        south.add(bottom, BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);

        bench.addListener(this::update);
        update();
    }

    private void update() {
        if (kept != null && !bench.has(kept)) {
            kept = null;
            keep.setSelected(false);
        }
        shown = kept != null ? kept : bench.selected();
        keep.setEnabled(shown != null);
        BlochScene scene = BlochScene.of(bench, shown);
        if (!scene.equals(arrows.scene)) {
            arrows.scene = scene;
            caption.setText(scene.caption());
            panel.softRefresh();
        }
    }

    BlochScene scene() {
        return arrows.scene;
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new BlochViewInfo();
    }

    @Override
    public Component getImageComponent() {
        return panel.isGLAvailable() ? panel.getGLJPanel() : this;
    }

    /** Draws a scene. It is replaced whole, so a repaint never sees half of one. */
    private static final class Arrows extends Item3D {

        private volatile BlochScene scene;

        Arrows(Panel3D panel) {
            super(panel);
        }

        @Override
        public void draw(GLAutoDrawable drawable) {
            for (float[] end : new float[][] { { 1.15f, 0, 0 }, { 0, 1.15f, 0 }, { 0, 0, 1.15f } }) {
                Support3D.drawLine(drawable, -end[0], -end[1], -end[2], end[0], end[1], end[2], GRID, 1);
            }
            BlochScene now = scene;
            if (now == null) {
                return;
            }
            if (now.axis() != null) {
                Point n = now.axis();
                Support3D.drawLine(drawable, -1.15 * n.x(), -1.15 * n.y(), -1.15 * n.z(),
                        1.15 * n.x(), 1.15 * n.y(), 1.15 * n.z(), DEVICE, 3);
            }
            if (now.path().size() > 1) {
                float[] coords = new float[3 * now.path().size()];
                int i = 0;
                for (Point p : now.path()) {
                    coords[i++] = (float) p.x();
                    coords[i++] = (float) p.y();
                    coords[i++] = (float) p.z();
                }
                Support3D.drawPolyLine(drawable, coords, DEVICE, 3);
            }
            arrow(drawable, now.before(), BEFORE);
            arrow(drawable, now.spin(), SPIN);
        }

        private static void arrow(GLAutoDrawable drawable, Point tip, Color color) {
            if (tip == null) {
                return;
            }
            if (tip.length() < BlochScene.SHORT) {
                Support3D.solidSphere(drawable, 0, 0, 0, 0.05f, 20, 20, color);
                return;
            }
            // The head never takes up more than half of a short arrow.
            float neck = (float) (1 - Math.min(0.5, 0.2 / tip.length()));
            float x = (float) tip.x();
            float y = (float) tip.y();
            float z = (float) tip.z();
            Support3D.drawTube(drawable, 0, 0, 0, neck * x, neck * y, neck * z, 0.025f, color);
            Support3D.drawCone(drawable, neck * x, neck * y, neck * z, x, y, z, 0.07f, color);
        }
    }
}
