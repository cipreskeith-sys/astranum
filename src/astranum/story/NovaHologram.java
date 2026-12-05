package astranum.story;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.Random;

/**
 * NOVA, the ship's AI: a floating holographic core with a glowing "N" emblem, two tilted orbit rings,
 * a rotating tick ring, a voice-reactive bar ring and orbiting particles. It is drawn centred on the
 * box passed to draw(), so DialogueBox can place it on the left of the screen.
 */
public final class NovaHologram {
    public static final int W = 320, H = 320;

    private static final int MOTES = 28, BARS = 60;
    private static final Color CORE_HI = new Color(240, 255, 255);
    private static final Color EMBLEM = new Color(8, 34, 92);

    private Color tint = new Color(80, 225, 255);
    private boolean speaking, appearing;
    private float fade = 1f;
    private double appearT, dimTarget, dimNow, level;
    private int frame;
    private final double[][] motes = new double[MOTES][4];   // angle, orbit radius, speed, size

    public NovaHologram() {
        Random r = new Random(5);
        for (double[] m : motes) {
            m[0] = r.nextDouble() * Math.PI * 2;
            m[1] = 66 + r.nextDouble() * 58;
            m[2] = (0.003 + r.nextDouble() * 0.006) * (r.nextBoolean() ? 1 : -1);
            m[3] = 1 + r.nextDouble() * 1.8;
        }
    }

    // ---------------- API used by DialogueBox ----------------
    public void appear() { appearing = true; appearT = 0; }
    public void hide() { appearing = false; appearT = 0; }
    public void setTint(Color c) { tint = c; }
    public void setDim(boolean on) { dimTarget = on ? 1 : 0; }
    public void setSpeaking(boolean on) { speaking = on; }
    public void setFade(float a) { fade = (float) Math.max(0, Math.min(1, a)); }

    public void tick() {
        frame++;
        if (appearing && appearT < 1) appearT = Math.min(1, appearT + 0.02);
        dimNow += (dimTarget - dimNow) * 0.15;
        double target = speaking
                ? 0.5 + 0.5 * Math.abs(Math.sin(frame * 0.31) * Math.cos(frame * 0.17))
                : 0.12 + 0.05 * Math.sin(frame * 0.04);
        level += (target - level) * 0.25;
        for (double[] m : motes) m[0] += m[2];
    }

    public void draw(Graphics2D base, int x, int y) {
        if (!appearing || fade <= 0f) return;
        double e = 1 - Math.pow(1 - appearT, 3);
        if (e <= 0.001) return;

        Graphics2D g = (Graphics2D) base.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1f, fade)));
        g.translate(x + W / 2.0, y + H / 2.0 + (1 - e) * 16);
        double s = 0.8 + 0.2 * e;
        g.scale(s, s);
        double pulse = 0.5 + 0.5 * Math.sin(frame * 0.05);

        // 1. ambient light that breathes with the voice
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), 165f, new float[]{0f, 0.55f, 1f},
                new Color[]{alpha(tint, (int) (46 + 34 * level)), alpha(tint, 14), alpha(tint, 0)}));
        g.fill(new Ellipse2D.Double(-165, -165, 330, 330));

        // 2. pulse rings while NOVA speaks
        if (speaking) {
            g.setStroke(new BasicStroke(1.2f));
            for (int k = 0; k < 2; k++) {
                double rr = 56 + ((frame * 0.9 + k * 46) % 96);
                g.setColor(alpha(tint, (int) (120 * (1 - (rr - 56) / 96))));
                g.draw(new Ellipse2D.Double(-rr, -rr, rr * 2, rr * 2));
            }
        }

        // 3. slow tick ring
        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 72; i++) {
            double a = i * Math.PI * 2 / 72 + frame * 0.004;
            double r0 = 118, r1 = (i % 6 == 0) ? 128 : 123;
            g.setColor(alpha(tint, i % 6 == 0 ? 150 : 60));
            g.draw(new Line2D.Double(Math.cos(a) * r0, Math.sin(a) * r0, Math.cos(a) * r1, Math.sin(a) * r1));
        }

        // 4. two tilted orbit rings turning in opposite directions
        AffineTransform base0 = g.getTransform();
        g.rotate(0.35 + frame * 0.0030);
        orbit(g, 100, 0.34, alpha(tint, 180), frame * 0.025);
        g.setTransform(base0);
        g.rotate(-0.95 - frame * 0.0022);
        orbit(g, 88, 0.30, alpha(new Color(190, 245, 255), 150), -frame * 0.032);
        g.setTransform(base0);

        // 5. voice-reactive bar ring around the core
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < BARS; i++) {
            double a = i * Math.PI * 2 / BARS;
            double wob = speaking
                    ? 0.5 + 0.5 * Math.sin(frame * 0.45 + i * 0.7) * Math.cos(frame * 0.21 + i * 0.31)
                    : 0.12 + 0.05 * Math.sin(frame * 0.06 + i * 0.5);
            double len = 2 + 14 * Math.abs(wob) * (0.3 + 0.7 * level);
            g.setColor(alpha(tint, 190));
            g.draw(new Line2D.Double(Math.cos(a) * 58, Math.sin(a) * 58,
                    Math.cos(a) * (58 + len), Math.sin(a) * (58 + len)));
        }
        g.setStroke(new BasicStroke(1f));

        // 6. orbiting particles
        for (double[] m : motes) {
            double px = Math.cos(m[0]) * m[1], py = Math.sin(m[0]) * m[1] * 0.55;
            double tw = 0.5 + 0.5 * Math.sin(frame * 0.1 + m[3] * 3);
            g.setColor(alpha(new Color(230, 250, 255), (int) (60 + 170 * tw)));
            g.fill(new Ellipse2D.Double(px - m[3] / 2, py - m[3] / 2, m[3], m[3]));
        }

        // 7. glass core, pulsing gently
        double cr = 38 * (1 + 0.04 * pulse * level);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(-8, -10), (float) (cr * 1.1), new float[]{0f, 0.4f, 1f},
                new Color[]{CORE_HI, alpha(tint, 230), alpha(tint, 0)}));
        g.fill(new Ellipse2D.Double(-cr, -cr, 2 * cr, 2 * cr));

        // 8. slowly turning hexagon frame
        Path2D hex = new Path2D.Double();
        for (int i = 0; i < 6; i++) {
            double a = frame * 0.005 + i * Math.PI / 3;
            double px = Math.cos(a) * 27, py = Math.sin(a) * 27;
            if (i == 0) hex.moveTo(px, py); else hex.lineTo(px, py);
        }
        hex.closePath();
        g.setColor(alpha(tint, 170));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(hex);
        g.setStroke(new BasicStroke(1f));

        // 9. NOVA emblem: a bold "N" with a soft glow
        Path2D n = new Path2D.Double();
        n.moveTo(-9, 10); n.lineTo(-9, -10); n.lineTo(9, 10); n.lineTo(9, -10);
        g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(alpha(tint, 90));
        g.draw(n);
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(EMBLEM);
        g.draw(n);
        g.setStroke(new BasicStroke(1f));
        double twinkle = 0.5 + 0.5 * Math.sin(frame * 0.15);
        g.setColor(alpha(EMBLEM, (int) (150 + 100 * twinkle)));
        g.fill(new Ellipse2D.Double(12, -17, 4, 4));

        // 10. projector base glow
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 140), 75f, new float[]{0f, 1f},
                new Color[]{alpha(tint, 120), alpha(tint, 0)}));
        g.fill(new Ellipse2D.Double(-75, 128, 150, 22));

        // 11. dim veil while Eli speaks: darkens NOVA, never makes it see-through
        if (dimNow > 0.01) {
            g.setColor(alpha(new Color(6, 12, 40), (int) (140 * dimNow)));
            g.fill(new Ellipse2D.Double(-150, -150, 300, 300));
        }
        g.dispose();
    }

    /** A tilted orbit ring with a bright node travelling around it. Drawn in the current transform. */
    private static void orbit(Graphics2D g, double r, double flat, Color c, double nodeAngle) {
        g.setColor(c);
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new Ellipse2D.Double(-r, -r * flat, 2 * r, 2 * r * flat));
        double nx = Math.cos(nodeAngle) * r, ny = Math.sin(nodeAngle) * r * flat;
        g.setColor(alpha(c, 50));
        g.fill(new Ellipse2D.Double(nx - 7, ny - 7, 14, 14));
        g.setColor(alpha(new Color(240, 255, 255), 230));
        g.fill(new Ellipse2D.Double(nx - 3, ny - 3, 6, 6));
    }

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }
}