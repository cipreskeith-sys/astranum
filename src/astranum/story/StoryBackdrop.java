package astranum.story;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Deep-space backdrop for the story scene. Static layers (gradients, nebulae, dust lanes, galaxies,
 * distant worlds, dust speckle) are painted once per window size and cached. Each frame only draws
 * the moving layers: three star depths, glints, planets with a moon, drifting dust, a breathing haze,
 * and an occasional shooting star. Nothing is large enough to compete with Eli or NOVA.
 */
final class StoryBackdrop {
    private static final int FAR = 220, MID = 110, NEAR = 48, GLINTS = 8, DUST = 60, SHOOT_PERIOD = 480;
    private static final Color[] STAR_TINTS = {
            new Color(225, 238, 255), new Color(200, 225, 255), new Color(255, 232, 248), new Color(180, 240, 255)};

    private final double[][] far = new double[FAR][3];     // x, y, twinkle phase
    private final double[][] mid = new double[MID][3];
    private final double[][] near = new double[NEAR][3];
    private final double[][] glints = new double[GLINTS][3];
    private final double[][] dust = new double[DUST][4];   // x, y, drift speed, phase
    private final Random rnd = new Random(11);

    private BufferedImage sky;
    private int skyW = -1, skyH = -1;

    StoryBackdrop() {
        for (double[] s : far) fill(s);
        for (double[] s : mid) fill(s);
        for (double[] s : near) fill(s);
        for (double[] s : glints) fill(s);
        for (double[] d : dust) {
            d[0] = rnd.nextDouble();
            d[1] = rnd.nextDouble();
            d[2] = 0.02 + rnd.nextDouble() * 0.05;
            d[3] = rnd.nextDouble() * Math.PI * 2;
        }
    }

    private void fill(double[] s) {
        s[0] = rnd.nextDouble();
        s[1] = rnd.nextDouble();
        s[2] = rnd.nextDouble() * Math.PI * 2;
    }

    void draw(Graphics2D base, int w, int h, int frame) {
        Graphics2D g = (Graphics2D) base.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(sky(w, h), 0, 0, null);

        rimLight(g, w, h, frame);
        haze(g, w, h, frame);
        stars(g, far, w, h, frame, 0.008, 1.0, 0.45);
        stars(g, mid, w, h, frame, 0.020, 1.4, 0.70);
        stars(g, near, w, h, frame, 0.045, 2.0, 0.95);
        glints(g, w, h, frame);

        planet(g, w * 0.88, h * 0.16, 20, frame, 0.0, true, 1.0);
        planet(g, w * 0.17, h * 0.16, 10, frame, 1.3, false, 1.6);
        planet(g, w * 0.96, h * 0.60, 14, frame, 2.1, false, 0.7);

        dust(g, w, h, frame);
        shootingStar(g, w, h, frame);
        vignette(g, w, h);
        g.dispose();
    }

    // ------------------------------------------------------------------ cached sky

    /** Everything that does not move. Painted once per window size. */
    private BufferedImage sky(int w, int h) {
        if (sky != null && skyW == w && skyH == h) return sky;
        sky = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        skyW = w;
        skyH = h;
        Graphics2D g = sky.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // base gradient: deep navy at the top, violet lift towards the bottom
        g.setPaint(new GradientPaint(0, 0, new Color(4, 7, 28), 0, h * 0.6f, new Color(12, 14, 56)));
        g.fillRect(0, 0, w, h);
        g.setPaint(new GradientPaint(0, (float) (h * 0.6), new Color(12, 14, 56), 0, h, new Color(28, 16, 84)));
        g.fillRect(0, (int) (h * 0.6), w, h);

        milkyWay(g, w, h);

        // nebula layers, each built from overlapping soft clouds
        cloudField(g, w * 0.10, h * 0.30, w * 0.24, h * 0.28, new Color(150, 90, 255), 9, 60);
        cloudField(g, w * 0.04, h * 0.62, w * 0.16, h * 0.20, new Color(60, 220, 255), 6, 34);   // cyan wisp, behind Eli
        cloudField(g, w * 0.42, h * 0.22, w * 0.14, h * 0.12, new Color(110, 140, 255), 5, 30);  // blue glow, behind NOVA
        cloudField(g, w * 0.86, h * 0.80, w * 0.28, h * 0.28, new Color(40, 190, 255), 8, 50);
        cloudField(g, w * 0.94, h * 0.06, w * 0.18, h * 0.16, new Color(200, 100, 255), 6, 42);
        cloudField(g, w * 0.52, h * 0.98, w * 0.30, h * 0.22, new Color(60, 120, 255), 6, 40);
        cloudField(g, w * 0.66, h * 0.40, w * 0.16, h * 0.12, new Color(120, 110, 255), 5, 26);

        // dust lanes: dark streaks that cut through the nebulae for depth
        dustLane(g, w * 0.04, h * 0.50, w * 0.28, -0.25, new Color(3, 5, 18), 70);
        dustLane(g, w * 0.70, h * 0.22, w * 0.22, 0.35, new Color(3, 5, 18), 55);
        dustLane(g, w * 0.36, h * 0.86, w * 0.20, -0.10, new Color(3, 5, 18), 50);

        // distant galaxies, kept clear of the dialogue panel
        galaxy(g, w * 0.13, h * 0.10, 96, -0.35, 0.34);
        galaxy(g, w * 0.66, h * 0.90, 58, 0.45, 0.42);
        galaxy(g, w * 0.40, h * 0.08, 30, 0.20, 0.40);

        // cosmic dust speckle
        Random s = new Random(41);
        for (int i = 0; i < 170; i++) {
            double x = s.nextDouble() * w, y = s.nextDouble() * h;
            double size = 1.0 + s.nextDouble() * 1.6;
            g.setColor(alpha(new Color(190, 230, 255), 10 + s.nextInt(26)));
            g.fill(new Ellipse2D.Double(x, y, size, size));
        }

        // a distant star system and a few far, faint worlds
        distantSystem(g, w * 0.36, h * 0.74);
        distantWorld(g, w * 0.55, h * 0.32, 3.0, new Color(150, 200, 255));
        distantWorld(g, w * 0.08, h * 0.90, 4.0, new Color(200, 150, 255));
        distantWorld(g, w * 0.78, h * 0.36, 2.5, new Color(120, 230, 255));

        g.dispose();
        return sky;
    }

    private static void milkyWay(Graphics2D g, int w, int h) {
        double ang = -0.42, dx = Math.cos(ang), dy = Math.sin(ang);
        double cx = w * 0.5, cy = h * 0.45, len = w * 0.5, wid = h * 0.3;

        AffineTransform t = g.getTransform();
        g.translate(cx, cy);
        g.rotate(ang);
        g.scale(1, 0.14);
        glow(g, 0, 0, w * 0.7, new Color(120, 140, 255), 32);
        g.setTransform(t);

        // clusters of stars strung along the band
        Random r = new Random(29);
        Color[] tints = {new Color(200, 220, 255), new Color(255, 210, 240), new Color(170, 240, 255)};
        for (int i = 0; i < 18; i++) {
            double u = r.nextDouble() * 2 - 1;
            double v = (r.nextDouble() - 0.5) * 0.6;
            double px = cx + u * len * dx + v * wid * -dy;
            double py = cy + u * len * dy + v * wid * dx;
            glow(g, px, py, 2 + r.nextDouble() * 5, tints[i % tints.length], 20 + r.nextInt(30));
        }
    }

    /** Overlapping soft blobs that read as one volumetric cloud, with brighter cores inside. */
    private static void cloudField(Graphics2D g, double cx, double cy, double rx, double ry,
                                   Color c, int blobs, int alpha) {
        Random r = new Random((long) (cx * 31 + cy * 17) * 7919L);
        for (int i = 0; i < blobs; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            double dist = r.nextDouble() * 0.6;
            double bx = cx + Math.cos(ang) * rx * dist;
            double by = cy + Math.sin(ang) * ry * dist;
            double br = Math.min(rx, ry) * (0.55 + r.nextDouble() * 0.6);
            glow(g, bx, by, br, c, (int) (alpha / (1 + blobs / 4.0)));
            glow(g, bx, by, br * 0.4, brighten(c), (int) (alpha * 0.35));
        }
        glow(g, cx, cy, Math.min(rx, ry) * 0.6, c, (int) (alpha * 0.5));
    }

    private static void dustLane(Graphics2D g, double cx, double cy, double len, double rot, Color c, int a) {
        AffineTransform t = g.getTransform();
        g.translate(cx, cy);
        g.rotate(rot);
        g.scale(1, 0.12);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) len, new float[]{0f, 0.6f, 1f},
                new Color[]{alpha(c, a), alpha(c, a / 2), alpha(c, 0)}));
        g.fill(new Ellipse2D.Double(-len, -len, 2 * len, 2 * len));
        g.setTransform(t);
    }

    private static void galaxy(Graphics2D g, double cx, double cy, double rx, double rot, double flat) {
        AffineTransform t = g.getTransform();
        g.translate(cx, cy);
        g.rotate(rot);
        g.scale(1, flat);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) rx, new float[]{0f, 0.35f, 1f},
                new Color[]{alpha(new Color(255, 225, 255), 80), alpha(new Color(160, 130, 255), 40),
                            alpha(new Color(120, 100, 255), 0)}));
        g.fill(new Ellipse2D.Double(-rx, -rx, 2 * rx, 2 * rx));
        g.setStroke(new BasicStroke((float) (rx * 0.06), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(alpha(new Color(200, 180, 255), 36));
        g.draw(new Arc2D.Double(-rx * 0.8, -rx * 0.8, rx * 1.6, rx * 1.6, 20, 140, Arc2D.OPEN));
        g.draw(new Arc2D.Double(-rx * 0.8, -rx * 0.8, rx * 1.6, rx * 1.6, 200, 140, Arc2D.OPEN));
        g.setStroke(new BasicStroke(1f));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) (rx * 0.14), new float[]{0f, 1f},
                new Color[]{alpha(Color.WHITE, 120), alpha(Color.WHITE, 0)}));
        g.fill(new Ellipse2D.Double(-rx * 0.14, -rx * 0.14, rx * 0.28, rx * 0.28));
        g.setTransform(t);
    }

    /** A distant star with two tiny worlds, painted into the cached sky. */
    private static void distantSystem(Graphics2D g, double cx, double cy) {
        glow(g, cx, cy, 26, new Color(255, 230, 200), 60);
        g.setColor(alpha(Color.WHITE, 230));
        g.fill(new Ellipse2D.Double(cx - 2, cy - 2, 4, 4));
        distantWorld(g, cx + 38, cy - 6, 2.4, new Color(160, 210, 255));
        distantWorld(g, cx - 52, cy + 14, 1.8, new Color(200, 170, 255));
    }

    private static void distantWorld(Graphics2D g, double x, double y, double r, Color c) {
        glow(g, x, y, r * 3.2, c, 40);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x - r * 0.4, y - r * 0.4), (float) (r * 1.6),
                new float[]{0f, 1f}, new Color[]{alpha(c, 255), alpha(c.darker().darker(), 255)}));
        g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
    }

    // ------------------------------------------------------------------ animated layers

    /** A cool cyan light that breathes slowly on the left, so Eli's side is gently lit. */
    private static void rimLight(Graphics2D g, int w, int h, int frame) {
        double a = 16 + 6 * Math.sin(frame * 0.02);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.02, h * 0.62), (float) (w * 0.35),
                new float[]{0f, 1f}, new Color[]{alpha(new Color(90, 220, 255), (int) a), alpha(new Color(90, 220, 255), 0)}));
        g.fillRect(0, 0, w, h);
    }

    /** A slow violet and blue haze that breathes in and out. */
    private static void haze(Graphics2D g, int w, int h, int frame) {
        double a = 22 + 12 * Math.sin(frame * 0.012);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.3, h * 0.7), (float) (w * 0.5),
                new float[]{0f, 1f}, new Color[]{alpha(new Color(120, 90, 255), (int) a), alpha(new Color(120, 90, 255), 0)}));
        g.fillRect(0, 0, w, h);
        double b = 18 + 10 * Math.sin(frame * 0.009 + 2);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.85, h * 0.3), (float) (w * 0.4),
                new float[]{0f, 1f}, new Color[]{alpha(new Color(60, 200, 255), (int) b), alpha(new Color(60, 200, 255), 0)}));
        g.fillRect(0, 0, w, h);
    }

    /** Stars drift sideways at their own speed. Near stars get a soft glow when they flare. */
    private static void stars(Graphics2D g, double[][] arr, int w, int h, int frame,
                              double speed, double size, double bright) {
        for (int i = 0; i < arr.length; i++) {
            double[] s = arr[i];
            double x = ((s[0] * w - frame * speed) % w + w) % w;
            double y = s[1] * h;
            double tw = 0.6 + 0.4 * Math.sin(frame * 0.04 + s[2]);
            Color tint = STAR_TINTS[i % STAR_TINTS.length];
            g.setColor(alpha(tint, (int) (255 * bright * tw * 0.85)));
            g.fill(new Ellipse2D.Double(x, y, size, size));
            if (size >= 1.8 && tw > 0.92) glow(g, x, y, 6, tint, 60);
        }
    }

    /** A few brighter stars with a soft glow and a faint cross flare. */
    private void glints(Graphics2D g, int w, int h, int frame) {
        for (double[] s : glints) {
            double x = s[0] * w, y = s[1] * h;
            double tw = 0.5 + 0.5 * Math.sin(frame * 0.05 + s[2]);
            glow(g, x, y, 10, new Color(180, 230, 255), (int) (110 * tw));
            g.setColor(alpha(Color.WHITE, (int) (200 * tw)));
            g.fill(new Ellipse2D.Double(x - 1.2, y - 1.2, 2.4, 2.4));
            g.setStroke(new BasicStroke(0.8f));
            g.setColor(alpha(new Color(190, 235, 255), (int) (70 * tw)));
            g.draw(new Line2D.Double(x - 7, y, x + 7, y));
            g.draw(new Line2D.Double(x, y - 7, x, y + 7));
            g.setStroke(new BasicStroke(1f));
        }
    }

    /** A small planet with an atmosphere glow, cloud bands, a shadowed side, an optional ring and a moon. */
    private static void planet(Graphics2D g, double cx, double cy, double R, int frame,
                               double seed, boolean ringed, double moonSpeed) {
        glow(g, cx, cy, R * 2.3, new Color(90, 200, 255), 50);

        double moonA = frame * 0.012 * moonSpeed + seed;
        double mx = cx + Math.cos(moonA) * R * 2.1;
        double my = cy + Math.sin(moonA) * R * 0.6;
        boolean moonFront = Math.sin(moonA) > 0;
        if (!moonFront) moon(g, mx, my, Math.max(1.6, R * 0.16));

        if (ringed) ring(g, cx, cy, R, true);

        Ellipse2D body = new Ellipse2D.Double(cx - R, cy - R, 2 * R, 2 * R);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - R * 0.4, cy - R * 0.45), (float) (R * 1.8),
                new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(200, 232, 255), new Color(90, 130, 230), new Color(24, 34, 104)}));
        g.fill(body);

        Shape clip = g.getClip();
        g.clip(body);
        for (int i = 0; i < 3; i++) {
            double y = cy - R + (i + 1) * (2 * R / 4.0) + Math.sin(frame * 0.01 + seed + i) * 1.5;
            g.setColor(alpha(new Color(40, 70, 190), 110));
            g.fill(new Rectangle2D.Double(cx - R, y, 2 * R, R * 0.12));
        }
        g.setPaint(new GradientPaint((float) (cx - R * 0.2), (float) cy, alpha(new Color(4, 8, 30), 0),
                (float) (cx + R), (float) cy, alpha(new Color(4, 8, 30), 210)));
        g.fill(body);
        g.setClip(clip);

        g.setStroke(new BasicStroke(1.1f));
        g.setColor(alpha(new Color(200, 240, 255), 150));
        g.draw(body);
        g.setStroke(new BasicStroke(1f));

        if (ringed) ring(g, cx, cy, R, false);
        if (moonFront) moon(g, mx, my, Math.max(1.6, R * 0.16));
    }

    private static void moon(Graphics2D g, double x, double y, double r) {
        glow(g, x, y, r * 2.5, new Color(200, 215, 255), 40);
        g.setColor(alpha(new Color(190, 200, 230), 230));
        g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
    }

    /** Thin ring for a small planet. back = true draws the half behind the planet, false the half in front. */
    private static void ring(Graphics2D g, double cx, double cy, double R, boolean back) {
        AffineTransform t = g.getTransform();
        g.translate(cx, cy);
        g.rotate(-0.22);
        double rx = R * 1.7, ry = R * 0.34;
        Arc2D arc = new Arc2D.Double(-rx, -ry, 2 * rx, 2 * ry, back ? 0 : 180, 180, Arc2D.OPEN);
        g.setStroke(new BasicStroke(6f));
        g.setColor(alpha(new Color(190, 170, 255), 40));
        g.draw(arc);
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(alpha(new Color(255, 228, 180), 170));
        g.draw(arc);
        g.setStroke(new BasicStroke(1f));
        g.setTransform(t);
    }

    private void dust(Graphics2D g, int w, int h, int frame) {
        for (double[] d : dust) {
            double y = ((d[1] - frame * d[2] * 0.001) % 1 + 1) % 1 * h;
            double x = d[0] * w + Math.sin(frame * 0.01 + d[3]) * 10;
            int a = (int) Math.max(0, Math.min(110, 34 + 34 * Math.sin(frame * 0.03 + d[3])));
            g.setColor(alpha(new Color(170, 230, 255), a));
            g.fill(new Ellipse2D.Double(x, y, 2, 2));
        }
    }

    /** One streak crosses the upper sky every few seconds, then rests. */
    private static void shootingStar(Graphics2D g, int w, int h, int frame) {
        int phase = frame % SHOOT_PERIOD;
        if (phase > 60) return;
        double t = phase / 60.0;
        double x0 = w * 0.25, y0 = h * 0.06;
        double x = x0 + t * w * 0.35, y = y0 + t * h * 0.12;
        double fade = Math.sin(Math.PI * t);
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new GradientPaint((float) (x - 60), (float) (y - 20), alpha(Color.WHITE, 0),
                (float) x, (float) y, alpha(new Color(200, 240, 255), (int) (200 * fade))));
        g.draw(new Line2D.Double(x - 60, y - 20, x, y));
        g.setStroke(new BasicStroke(1f));
    }

    private static void vignette(Graphics2D g, int w, int h) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.5, h * 0.45), (float) (Math.max(w, h) * 0.85),
                new float[]{0.6f, 1f},
                new Color[]{alpha(new Color(4, 8, 30), 0), alpha(new Color(4, 8, 30), 130)}));
        g.fillRect(0, 0, w, h);
    }

    // ------------------------------------------------------------------ helpers

    private static void glow(Graphics2D g, double cx, double cy, double r, Color c, int a) {
        if (r <= 0.5 || a <= 0) return;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) r, new float[]{0f, 0.5f, 1f},
                new Color[]{alpha(c, a), alpha(c, a / 3), alpha(c, 0)}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
    }

    private static Color brighten(Color c) {
        return new Color(Math.min(255, c.getRed() + 60), Math.min(255, c.getGreen() + 60),
                Math.min(255, c.getBlue() + 60));
    }

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }
}