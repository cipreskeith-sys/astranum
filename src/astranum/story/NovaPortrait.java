package astranum.story;

import java.awt.*;
import java.awt.geom.*;

/** NOVA's holographic bust. Shared by the Solo hub and the Story Collection. */
public final class NovaPortrait {
    private NovaPortrait() {}

    /** t is any frame counter that keeps increasing (about 60 per second). */
    public static void draw(Graphics2D base, double cx, double cy, double r, long t) {
        Graphics2D g = (Graphics2D) base.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // soft cyan halo
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) (r * 1.7), new float[]{0f, 1f},
                new Color[]{new Color(90, 220, 255, 120), new Color(90, 220, 255, 0)}));
        g.fill(new Ellipse2D.Double(cx - r * 1.7, cy - r * 1.7, r * 3.4, r * 3.4));

        // dark glass disc
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.3, cy - r * 0.4), (float) (r * 1.2),
                new float[]{0f, 1f}, new Color[]{new Color(14, 36, 84), new Color(4, 10, 30)}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));

        Shape oc = g.getClip();
        g.clip(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));

        // white head shell
        g.setPaint(new GradientPaint((float) (cx - r * 0.6), (float) (cy - r * 0.6), Color.WHITE,
                (float) (cx + r * 0.5), (float) (cy + r * 0.8), new Color(170, 190, 220)));
        g.fill(new Ellipse2D.Double(cx - r * 0.62, cy - r * 0.72, r * 1.24, r * 1.3));

        // visor
        g.setPaint(new GradientPaint((float) cx, (float) (cy - r * 0.4), new Color(140, 235, 255),
                (float) cx, (float) (cy + r * 0.2), new Color(20, 70, 150)));
        g.fill(new RoundRectangle2D.Double(cx - r * 0.46, cy - r * 0.36, r * 0.92, r * 0.46, r * 0.46, r * 0.46));

        // eyes, blinking every few seconds
        boolean blink = t % 200 < 6;
        g.setColor(new Color(10, 30, 70));
        if (blink) {
            g.fill(new Rectangle2D.Double(cx - r * 0.34, cy - r * 0.04, r * 0.2, r * 0.05));
            g.fill(new Rectangle2D.Double(cx + r * 0.14, cy - r * 0.04, r * 0.2, r * 0.05));
        } else {
            g.fill(new Ellipse2D.Double(cx - r * 0.34, cy - r * 0.2, r * 0.2, r * 0.22));
            g.fill(new Ellipse2D.Double(cx + r * 0.14, cy - r * 0.2, r * 0.2, r * 0.22));
        }

        // scanlines
        g.setColor(new Color(90, 220, 255, 50));
        for (double yy = cy - r; yy < cy + r; yy += 4) g.draw(new Line2D.Double(cx - r, yy, cx + r, yy));
        g.setClip(oc);

        // rim
        g.setColor(new Color(90, 220, 255, 230));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));

        // expanding pulse ring
        double pulse = (t % 90) / 90.0;
        double pr = r + pulse * 10;
        g.setColor(new Color(90, 220, 255, (int) (160 * (1 - pulse))));
        g.draw(new Ellipse2D.Double(cx - pr, cy - pr, pr * 2, pr * 2));

        // orbiting data dot
        double a = t * 0.03;
        double ox = cx + Math.cos(a) * r * 1.35, oy = cy + Math.sin(a) * r * 0.42;
        g.setColor(new Color(160, 245, 255, 90));
        g.setStroke(new BasicStroke(1f));
        g.draw(new Ellipse2D.Double(cx - r * 1.35, cy - r * 0.42, r * 2.7, r * 0.84));
        g.setColor(new Color(200, 250, 255));
        g.fill(new Ellipse2D.Double(ox - r * 0.09, oy - r * 0.09, r * 0.18, r * 0.18));

        g.dispose();
    }
}
