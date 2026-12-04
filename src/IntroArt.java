import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Opening cinematic for ASTRANUM: cosmic backdrop, vertical rocket launch, title reveal, loading bar. */
public final class IntroArt {
    private IntroArt() {}

    static final int W = 1100, H = 650;
    static final double TX = W / 2.0, TY = 330;
    static final double HOVER = 400, TOP = 70;
    static final Font SKIP_FONT = new Font("Arial", Font.BOLD, 15);
    static final Font MSG_FONT = new Font("Arial", Font.BOLD, 18);
    static BufferedImage BG, GAL, LB;
    static Shape TITLE;

    // ------------------------------------------------------------ helpers
    static double clamp01(double t) { return Math.max(0, Math.min(1, t)); }
    static double span(int f, int a, int b) { return clamp01((f - a) / (double) (b - a)); }
    static double ease(double t) { t = clamp01(t); return 1 - Math.pow(1 - t, 3); }
    static double easeIn(double t) { t = clamp01(t); return t * t * t; }
    static double smooth(double t) { t = clamp01(t); return t * t * (3 - 2 * t); }
    static double easeOutBack(double t) {
        t = clamp01(t); double c1 = 1.2, c3 = c1 + 1;
        return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
    }
    static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    static int a8(double v) { return (int) Math.max(0, Math.min(255, v)); }
    static Color c(int r, int g, int b, int a) { return new Color(r, g, b, a8(a)); }

    /** Stable pseudo-random value in [0,1) so effects don't flicker randomly. */
    static double hash(int a, int b) {
        long h = a * 73856093L ^ b * 19349663L;
        h = (h ^ (h >>> 13)) * 0x5bd1e995L;
        h = h ^ (h >>> 15);
        return (h & 0xFFFFL) / 65535.0;
    }

    /** Small camera shake during the ignition and the title hit. Apply with g.translate(dx, dy). */
    public static double[] shake(int f) {
        double amp = 0;
        if (f >= 74 && f <= 92)   amp = 4 * (1 - span(f, 74, 92));
        if (f >= 128 && f <= 146) amp = 5 * (1 - span(f, 128, 146));
        return new double[]{amp * Math.sin(f * 2.7), amp * Math.cos(f * 3.1)};
    }

    static void blob(Graphics2D g, double x, double y, double rad, double sq, double rot, Color col, int alpha) {
        if (rad <= 0 || alpha <= 0) return;
        AffineTransform o = g.getTransform();
        g.translate(x, y); g.rotate(rot); g.scale(1, sq);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) rad, new float[]{0f, 1f},
                new Color[]{c(col.getRed(), col.getGreen(), col.getBlue(), alpha),
                            c(col.getRed(), col.getGreen(), col.getBlue(), 0)}));
        g.fill(new Ellipse2D.Double(-rad, -rad, rad * 2, rad * 2));
        g.setTransform(o);
    }

    static void sparkle(Graphics2D g, double x, double y, double r, int alpha) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(x, y - r); p.quadTo(x, y, x + r * .22, y); p.quadTo(x, y, x, y + r);
        p.quadTo(x, y, x - r * .22, y); p.quadTo(x, y, x, y - r);
        Path2D.Double q = new Path2D.Double();
        q.moveTo(x - r * .75, y); q.quadTo(x, y, x, y - r * .22); q.quadTo(x, y, x + r * .75, y);
        q.quadTo(x, y, x, y + r * .22); q.quadTo(x, y, x - r * .75, y);
        g.setColor(c(255, 255, 255, alpha)); g.fill(p); g.fill(q);
        blob(g, x, y, r * .9, 1, 0, new Color(180, 220, 255), alpha / 3);
    }

    static Path2D.Double pathOf(double... p) {
        Path2D.Double path = new Path2D.Double();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i + 1 < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.closePath();
        return path;
    }

    static void rock(Graphics2D g, double cx, double cy, double r, long seed) {
        Random rn = new Random(seed); int n = 9;
        double[] xs = new double[n], ys = new double[n];
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, rr = r * (.72 + rn.nextDouble() * .4);
            xs[i] = cx + Math.cos(a) * rr; ys[i] = cy + Math.sin(a) * rr;
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double ang = Math.atan2((ys[i] + ys[j]) / 2 - cy, (xs[i] + xs[j]) / 2 - cx);
            double lit = .5 + .5 * Math.cos(ang - Math.toRadians(225)), k = .25 + lit * .75;
            Path2D t = new Path2D.Double();
            t.moveTo(cx, cy); t.lineTo(xs[i], ys[i]); t.lineTo(xs[j], ys[j]); t.closePath();
            g.setColor(new Color((int) (70 + 90 * k), (int) (60 + 80 * k), (int) (120 + 100 * k)));
            g.fill(t);
        }
        Path2D o = new Path2D.Double();
        o.moveTo(xs[0], ys[0]);
        for (int i = 1; i < n; i++) o.lineTo(xs[i], ys[i]);
        o.closePath();
        g.setColor(c(30, 18, 80, 255)); g.setStroke(new BasicStroke(3f, 1, 1)); g.draw(o);
        g.setStroke(new BasicStroke(1));
    }

    static void sphere(Graphics2D g, double x, double y, double r, Color hi, Color lo) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x - r * .35, y - r * .35), (float) (r * 1.4),
                new float[]{0f, 1f}, new Color[]{hi, lo}));
        g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        g.setColor(c(30, 20, 80, 200)); g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        g.setStroke(new BasicStroke(1));
    }

    static void ringedPlanet(Graphics2D g, double px, double py, double pr) {
        AffineTransform o = g.getTransform();
        g.rotate(-.35, px, py);
        Shape back = new Arc2D.Double(px - pr * 2, py - pr * .5, pr * 4, pr, 0, 180, Arc2D.OPEN);
        Shape front = new Arc2D.Double(px - pr * 2, py - pr * .5, pr * 4, pr, 180, 180, Arc2D.OPEN);
        g.setColor(c(235, 205, 255, 170)); g.setStroke(new BasicStroke(8f)); g.draw(back);
        sphere(g, px, py, pr, c(255, 220, 240, 255), c(150, 90, 200, 255));
        g.setColor(c(255, 170, 220, 90)); g.setStroke(new BasicStroke(5f));
        g.draw(new Arc2D.Double(px - pr * .95, py - pr * .3, pr * 1.9, pr * .6, 0, 180, Arc2D.OPEN));
        g.setColor(c(235, 205, 255, 235)); g.setStroke(new BasicStroke(8f)); g.draw(front);
        g.setStroke(new BasicStroke(1));
        g.setTransform(o);
    }

    // ------------------------------------------------------------ cached backdrop
    static synchronized BufferedImage bg() {
        if (BG != null) return BG;
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Random r = new Random(5);
        g.setPaint(new LinearGradientPaint(0, 0, 0, H, new float[]{0f, .5f, 1f},
                new Color[]{new Color(40, 90, 240), new Color(92, 62, 226), new Color(140, 60, 214)}));
        g.fillRect(0, 0, W, H);
        Color[] neb = {new Color(70, 230, 255), new Color(150, 80, 255), new Color(255, 100, 220), new Color(80, 150, 255)};
        for (int i = 0; i < 26; i++)
            blob(g, r.nextDouble() * W, r.nextDouble() * H, 110 + r.nextInt(150), .5 + r.nextDouble() * .4,
                    r.nextDouble() * 3, neb[r.nextInt(neb.length)], 55 + r.nextInt(45));
        for (int i = 0; i < 260; i++) {
            g.setColor(c(255, 255, 255, 60 + r.nextInt(160)));
            int s = r.nextInt(6) == 0 ? 2 : 1;
            g.fillRect(r.nextInt(W), r.nextInt(H), s, s);
        }

        // Decorative objects are placed in free zones so none overlap the bosses, title, or loading bar.
        sphere(g, 300, 120, 14, c(230, 200, 255, 255), c(120, 80, 190, 255));        // small violet moon, top-left
        ringedPlanet(g, 1010, 385, 36);                                              // ringed planet, right-middle
        sphere(g, 1078, 318, 8, c(255, 240, 200, 255), c(200, 140, 90, 255));        // tiny moon of the ringed planet
        sphere(g, 800, 560, 20, c(255, 170, 210, 220), c(150, 70, 170, 220));        // pink planet, bottom-right

        // big blue planet, bottom-left
        double ex = 120, ey = 830, R = 380;
        Ellipse2D earth = new Ellipse2D.Double(ex - R, ey - R, 2 * R, 2 * R);
        g.setPaint(new GradientPaint((float) (ex - R * .5), (float) (ey - R), c(170, 235, 255, 255),
                (float) (ex + R * .3), (float) (ey - R + 300), c(40, 110, 240, 255)));
        g.fill(earth);
        Shape oc = g.getClip();
        g.clip(earth);
        for (int i = 0; i < 30; i++)
            blob(g, ex - R * .8 + r.nextDouble() * R * 1.6, ey - R + r.nextDouble() * 260,
                    30 + r.nextInt(55), .45, r.nextDouble() * 3,
                    i % 3 == 0 ? new Color(255, 255, 255) : new Color(200, 240, 255), 120);
        g.setPaint(new GradientPaint((float) (ex + R * .2), (float) (ey - R * .5), c(0, 0, 40, 0),
                (float) (ex + R * .9), (float) (ey + R * .2), c(10, 20, 110, 170)));
        g.fill(earth);
        for (int i = 0; i < 5; i++) {
            g.setStroke(new BasicStroke(16 - i * 3f));
            g.setColor(c(140, 230, 255, 14 + i * 14));
            g.draw(earth);
        }
        g.setClip(oc);
        g.setStroke(new BasicStroke(2f)); g.setColor(c(210, 245, 255, 190)); g.draw(earth);
        g.setStroke(new BasicStroke(1));

        // asteroids, spread apart so none touch each other
        rock(g, 1030, 615, 78, 1);   // bottom-right, large
        rock(g, 870, 648, 38, 2);    // bottom, right of centre
        rock(g, 1060, 500, 34, 4);   // right edge
        rock(g, 690, 118, 16, 5);    // top centre, clear of bosses
        rock(g, 60, 400, 22, 6);     // left edge, above the planet
        rock(g, 390, 640, 30, 7);    // in front of the planet
        g.dispose();
        return BG = im;
    }

    static synchronized BufferedImage galaxy() {
        if (GAL != null) return GAL;
        int S = 640;
        BufferedImage im = new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(S / 2.0, S / 2.0);
        Random r = new Random(11);
        blob(g, 0, 0, 300, 1, 0, new Color(150, 90, 255), 80);
        blob(g, 0, 0, 170, 1, 0, new Color(255, 140, 220), 90);
        for (int arm = 0; arm < 2; arm++)
            for (int k = 0; k < 1800; k++) {
                double t = k / 1800.0, ang = t * 5.2 + arm * Math.PI, rr = 14 + t * 270, jit = 6 + t * 28;
                double x = Math.cos(ang) * rr + r.nextGaussian() * jit;
                double y = Math.sin(ang) * rr + r.nextGaussian() * jit;
                double sz = 1.2 + r.nextDouble() * 2.6 * (1 - t * .5);
                Color base = t < .35 ? new Color(255, 215, 160) : t < .7 ? new Color(255, 140, 220) : new Color(120, 190, 255);
                g.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), (int) (200 * (1 - t * .5))));
                g.fill(new Ellipse2D.Double(x - sz / 2, y - sz / 2, sz, sz));
            }
        blob(g, 0, 0, 64, 1, 0, new Color(255, 250, 235), 250);
        g.dispose();
        return GAL = im;
    }

    // ------------------------------------------------------------ scene layers
    /** Galaxy, twinkling sparkles, and dust at three depths. Dust streaks downward as the rocket climbs. */
    public static void scene(Graphics2D g, int f) {
        double lp = easeIn(span(f, 80, 130));
        g.drawImage(bg(), 0, 0, null);

        AffineTransform o = g.getTransform();
        g.translate(TX, 170); g.rotate(-.3 + f * .0009); g.scale(.85, .5);
        Composite oc = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, .85f));
        g.drawImage(galaxy(), -320, -320, null);
        g.setComposite(oc);
        g.setTransform(o);

        for (int i = 0; i < 7; i++) {
            double x = 90 + i * 150 + Math.sin(i * 7) * 30, y = 50 + (i * 83) % 260;
            sparkle(g, x, y, 6 + 3 * Math.sin(f * .08 + i), (int) (150 + 90 * Math.sin(f * .06 + i * 2)));
        }

        for (int i = 0; i < 60; i++) {
            int layer = i % 3;
            double depth = layer == 0 ? .35 : layer == 1 ? .7 : 1.1;
            double x = hash(i, 1) * W;
            double speed = (0.6 + 7 * lp) * depth;
            double y = ((hash(i, 2) * H) + f * speed) % H;
            double len = lp * depth * 46;
            int alpha = 80 + layer * 50;
            if (len > 2) {
                g.setPaint(new GradientPaint((float) x, (float) (y - len), c(255, 255, 255, 0),
                        (float) x, (float) y, c(200, 240, 255, alpha)));
                g.setStroke(new BasicStroke(layer == 2 ? 2f : 1.2f));
                g.draw(new Line2D.Double(x, y - len, x, y));
                g.setStroke(new BasicStroke(1));
            } else {
                g.setColor(c(220, 240, 255, alpha));
                int s = layer == 2 ? 3 : 2;
                g.fillOval((int) x, (int) y, s, s);
            }
        }
    }

    // ------------------------------------------------------------ rocket path
    /**
     * One continuous path: ease up into position, accelerate into the launch (zero speed at the start),
     * then decelerate toward the top so there is no velocity jolt at any joint.
     */
    static double rocketY(int f) {
        if (f < 80) return lerp(H + 120, HOVER, 1 - Math.pow(1 - span(f, 40, 80), 3));
        double D = HOVER - 180;                                   // distance flown during the launch
        if (f < 130) return HOVER - D * span(f, 80, 130) * span(f, 80, 130);
        double v = 2 * D / 50.0, k = 0.08;                        // speed at liftoff end, decay rate
        double y = (HOVER - D) - (v / k) * (1 - Math.exp(-k * (f - 130)));
        return y + Math.sin(f * .05) * 3 * span(f, 140, 200);     // gentle bob once settled
    }
    static double rocketScale(int f) { return lerp(0.9, 0.5, ease(span(f, 80, 190))); }
    static double nozzleY(int f) { return rocketY(f) + 102 * rocketScale(f); }

    /** Cartoon rocket, nose up, origin at the hull centre. Nozzle sits near local y = 100. */
    static void drawRocket(Graphics2D g) {
        Color navy = c(24, 14, 70, 255);
        Stroke line = new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

        Path2D.Double finL = pathOf(-30, 26, -70, 88, -68, 106, -26, 88);
        Path2D.Double finR = pathOf(30, 26, 70, 88, 68, 106, 26, 88);
        g.setPaint(new LinearGradientPaint(-70, 0, -26, 0, new float[]{0f, 1f},
                new Color[]{c(190, 110, 255, 255), c(120, 60, 220, 255)}));
        g.fill(finL);
        g.setPaint(new LinearGradientPaint(26, 0, 70, 0, new float[]{0f, 1f},
                new Color[]{c(120, 60, 220, 255), c(190, 110, 255, 255)}));
        g.fill(finR);
        g.setColor(navy); g.setStroke(line); g.draw(finL); g.draw(finR);

        Path2D.Double noz = pathOf(-18, 88, 18, 88, 27, 106, -27, 106);
        g.setPaint(new LinearGradientPaint(-27, 0, 27, 0, new float[]{0f, .5f, 1f},
                new Color[]{c(60, 62, 100, 255), c(150, 155, 200, 255), c(60, 62, 100, 255)}));
        g.fill(noz);
        g.setColor(navy); g.draw(noz);
        g.setColor(c(255, 200, 80, 255)); g.setStroke(new BasicStroke(3f)); g.drawLine(-24, 98, 24, 98);

        Path2D.Double body = new Path2D.Double();
        body.moveTo(0, -112);
        body.curveTo(26, -84, 34, -40, 34, 10);
        body.lineTo(34, 68); body.lineTo(26, 92); body.lineTo(-26, 92); body.lineTo(-34, 68);
        body.lineTo(-34, 10);
        body.curveTo(-34, -40, -26, -84, 0, -112);
        body.closePath();
        g.setPaint(new LinearGradientPaint(-34, 0, 34, 0, new float[]{0f, .3f, .7f, 1f},
                new Color[]{c(110, 125, 190, 255), c(255, 255, 255, 255), c(225, 232, 250, 255), c(140, 150, 205, 255)}));
        g.fill(body);

        Shape oc = g.getClip();
        g.clip(body);
        g.setColor(c(60, 190, 255, 255)); g.fillRect(-40, 22, 80, 12);
        g.setColor(c(255, 220, 90, 255)); g.fillRect(-40, 36, 80, 3);
        g.setColor(c(150, 165, 215, 200)); g.setStroke(new BasicStroke(1.5f));
        for (int x = -24; x <= 24; x += 16) g.drawLine(x, 52, x, 84);
        g.setClip(oc);

        Path2D.Double nose = new Path2D.Double();
        nose.moveTo(0, -112);
        nose.curveTo(26, -84, 34, -60, 34, -44);
        nose.lineTo(-34, -44);
        nose.curveTo(-34, -60, -26, -84, 0, -112);
        nose.closePath();
        g.setPaint(new LinearGradientPaint(-34, 0, 34, 0, new float[]{0f, .5f, 1f},
                new Color[]{c(200, 40, 110, 255), c(255, 120, 170, 255), c(180, 30, 100, 255)}));
        g.fill(nose);
        g.setColor(c(255, 255, 255, 160)); g.setStroke(new BasicStroke(2f));
        g.drawArc(-22, -100, 22, 34, 110, 60);

        g.setColor(navy); g.setStroke(line); g.draw(body); g.draw(nose);

        Ellipse2D win = new Ellipse2D.Double(-15, -36, 30, 30);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(-4, -28), 17f, new float[]{0f, 1f},
                new Color[]{c(235, 255, 255, 255), c(40, 150, 240, 255)}));
        g.fill(win);
        g.setColor(c(150, 70, 255, 255)); g.setStroke(new BasicStroke(4f)); g.draw(win);
        g.setColor(navy); g.setStroke(new BasicStroke(2f)); g.draw(win);
        g.setColor(c(255, 255, 255, 230)); g.fillOval(-10, -31, 9, 5);
        g.setStroke(new BasicStroke(1));
    }

    static void drawFlame(Graphics2D g, double w, double L, double flick, Color col) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(-w, 92);
        p.quadTo(-w * 1.25, 92 + L * .5, flick, 92 + L);
        p.quadTo(w * 1.25, 92 + L * .5, w, 92);
        p.closePath();
        g.setColor(col); g.fill(p);
    }

    /** Layered blue, cyan, and white engine flame that grows during ignition and launch. */
    static void flame(Graphics2D g, int f, double ig, double lp) {
        if (ig <= 0) return;
        double L = 24 + 60 * ig + 150 * lp;
        double flick = (hash(f, 3) - .5) * 8;
        double pulse = .88 + .12 * hash(f, 4);
        blob(g, 0, 98, 46 + 40 * lp, 1, 0, new Color(90, 220, 255), a8(150 * ig * pulse));
        drawFlame(g, 26 * pulse, L, flick, c(60, 170, 255, a8(190 * ig)));
        drawFlame(g, 17, L * .85, flick * .7 + 2, c(120, 235, 255, a8(230 * ig)));
        drawFlame(g, 13, L * .65, -flick * .5, c(120, 235, 255, a8(120 * ig)));
        drawFlame(g, 8, L * .6, flick * .4, c(255, 255, 255, a8(250 * ig)));
    }

    /** Ignition shockwave ring expanding from the nozzle. */
    static void shockRing(Graphics2D g, double x, double y, double t) {
        if (t <= 0 || t >= 1) return;
        double r = 10 + 120 * ease(t);
        g.setStroke(new BasicStroke((float) (6 * (1 - t) + 1)));
        g.setColor(c(140, 235, 255, a8(220 * (1 - t))));
        g.draw(new Ellipse2D.Double(x - r, y - r * .35, r * 2, r * .7));
        g.setStroke(new BasicStroke(1));
    }

    /** Glowing sparks streaming down from the nozzle. */
    static void exhaustSparks(Graphics2D g, double x, double y, int f, double ig, double lp, double s) {
        if (ig <= 0) return;
        double reach = 40 + 260 * lp + 40 * ig;
        for (int k = 0; k < 24; k++) {
            double t = ((f * 5 + k * 23) % 40) / 40.0;
            double px = x + (hash(k, 5) * 2 - 1) * (5 + 22 * t) * (.4 + lp);
            double py = y + t * reach;
            double r = (2.5 + 7 * t) * (.5 + .5 * s);
            int a = a8(230 * (1 - t) * Math.min(1, ig * .9 + lp));
            Color col = k % 3 == 0 ? c(255, 255, 255, 255) : k % 3 == 1 ? c(120, 235, 255, 255) : c(90, 150, 255, 255);
            blob(g, px, py, r * 2.2, 1, 0, col, a);
        }
    }

    /** Afterimage trail: fading glows at the nozzle's recent positions. */
    static void launchTrail(Graphics2D g, int f, double x, double lp) {
        if (lp <= 0) return;
        for (int k = 1; k <= 12; k++) {
            int ff = f - k * 2;
            if (ff < 80) break;
            double fade = 1 - k / 13.0;
            double s = rocketScale(ff);
            blob(g, x, nozzleY(ff), (26 - k) * s + 6, 1.6, 0,
                    k % 2 == 0 ? new Color(120, 235, 255) : new Color(255, 255, 255), a8(150 * lp * fade));
        }
    }

    /** Light streaks rushing past during the launch. */
    static void launchStreaks(Graphics2D g, int f, double lp) {
        double k = lp * (1 - span(f, 150, 200));
        if (k <= 0) return;
        g.setStroke(new BasicStroke(1.6f));
        for (int i = 0; i < 22; i++) {
            double x = hash(i, 7) * W;
            double len = 60 + k * 220 + (i % 4) * 25;
            double y = ((hash(i, 8) * (H + 300)) + f * 26) % (H + 300) - 150;
            g.setPaint(new GradientPaint((float) x, (float) y, c(255, 255, 255, 0),
                    (float) x, (float) (y + len), c(120, 235, 255, a8(130 * k))));
            g.draw(new Line2D.Double(x, y, x, y + len));
        }
        g.setStroke(new BasicStroke(1));
    }

    // ------------------------------------------------------------ lurking bosses (decorative)
    static void lurker(Graphics2D g, int lvl, double x, double y, double scale, int f) {
        if (LB == null) LB = new BufferedImage(340, 340, BufferedImage.TYPE_INT_ARGB);
        Graphics2D b = LB.createGraphics();
        b.setComposite(AlphaComposite.Clear); b.fillRect(0, 0, 340, 340);
        b.setComposite(AlphaComposite.SrcOver);
        b.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        b.translate(30, 30); b.scale(scale, scale);
        BossArt.draw(b, lvl, true, 0, 0, 210, f, 3, 1.0, 1, Color.WHITE);
        b.setTransform(new AffineTransform());
        b.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_ATOP, .42f));
        b.setColor(new Color(40, 16, 96)); b.fillRect(0, 0, 340, 340);
        b.dispose();
        g.drawImage(LB, (int) x - 30, (int) y - 30, null);
    }

    /** Bosses sit fully inside the top corners, then the launch effects and the rocket are drawn. */
    public static void actors(Graphics2D g, int f) {
        double bt = ease(span(f, 100, 160));
        if (bt > 0) {
            Composite oc = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (0.55 * bt)));
            lurker(g, 4, 26, 28 + Math.sin(f * .04) * 4, 0.9, f);
            lurker(g, 8, W - 26 - 200, 28 + Math.sin(f * .04 + 2) * 4, 0.9, f);
            g.setComposite(oc);
        }
        if (f < 36) return;

        double y = rocketY(f), s = rocketScale(f);
        double x = TX + Math.sin(f * .07) * 2.5;
        double ig = span(f, 40, 80);
        double lp = easeIn(span(f, 80, 130));
        double ny = nozzleY(f);

        shockRing(g, x, ny, span(f, 38, 66));
        launchStreaks(g, f, lp);
        launchTrail(g, f, x, lp);
        exhaustSparks(g, x, ny, f, ig, lp, s);

        AffineTransform o = g.getTransform();
        g.translate(x, y); g.scale(s, s);
        flame(g, f, ig, lp);
        drawRocket(g);
        g.setTransform(o);
    }

    // ------------------------------------------------------------ flash and title
    /** Radial burst of light behind the title reveal. Kept subtle. */
    public static void flash(Graphics2D g, int f) {
        double k = span(f, 128, 142) * (1 - span(f, 142, 190));
        if (k <= 0) return;
        Composite oc = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, k)));
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI * 2 / 16 + f * .004, w = .06;
            Path2D.Double p = new Path2D.Double();
            p.moveTo(TX, TY);
            p.lineTo(TX + Math.cos(a - w) * 1000, TY + Math.sin(a - w) * 1000);
            p.lineTo(TX + Math.cos(a + w) * 1000, TY + Math.sin(a + w) * 1000);
            p.closePath();
            g.setColor(i % 2 == 0 ? c(255, 120, 255, 70) : c(120, 230, 255, 60));
            g.fill(p);
        }
        blob(g, TX, TY, 260, 1, 0, new Color(255, 255, 255), 200);
        g.setComposite(oc);
    }

    /** Sparks that burst outward from the title as it lands. */
    static void titleBurst(Graphics2D g, int f) {
        double t = span(f, 130, 185);
        if (t <= 0 || t >= 1) return;
        double fade = Math.pow(1 - t, 1.5);
        for (int i = 0; i < 24; i++) {
            double ang = i * Math.PI * 2 / 24 + hash(i, 2) * .3;
            double dist = 280 * ease(t) * (.6 + .4 * hash(i, 3));
            double x = TX + Math.cos(ang) * dist * 1.5;
            double y = TY + Math.sin(ang) * dist * .45;
            sparkle(g, x, y, 4 + 6 * (1 - t), a8(255 * fade));
        }
    }

    static Shape titleShape() {
        if (TITLE == null) {
            Font f = new Font("Arial Black", Font.BOLD, 100);
            TextLayout tl = new TextLayout("ASTRANUM", f, new FontRenderContext(null, true, true));
            Rectangle2D b = tl.getBounds();
            AffineTransform at = new AffineTransform();
            at.concatenate(AffineTransform.getShearInstance(-0.12, 0));
            at.concatenate(AffineTransform.getTranslateInstance(-b.getCenterX(), -b.getCenterY()));
            TITLE = tl.getOutline(at);
        }
        return TITLE;
    }

    /** Golden orbital ring. Back half behind the title, front half over it, with a traveling glint. */
    static void drawOrbit(Graphics2D g, int f, double t, boolean front) {
        if (t <= 0) return;
        double tilt = -.14 + .035 * Math.sin(f * .04);
        double rx = 385, ry = 74, ct = Math.cos(tilt), st = Math.sin(tilt);
        int N = 180;
        Path2D.Double p = new Path2D.Double();
        boolean moving = false;
        for (int i = 0; i <= N; i++) {
            double th = i * 2 * Math.PI / N;
            double X = rx * Math.cos(th), Y = ry * Math.sin(th);
            if ((Y > 0) != front) { moving = false; continue; }
            double x = X * ct - Y * st, y = X * st + Y * ct;
            if (!moving) { p.moveTo(x, y); moving = true; } else p.lineTo(x, y);
        }
        int a = a8(255 * t);
        g.setStroke(new BasicStroke(18f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(c(255, 200, 60, a8(60 * t))); g.draw(p);
        g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(c(255, 190, 50, a)); g.draw(p);
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(c(255, 248, 200, a)); g.draw(p);
        g.setStroke(new BasicStroke(1));

        double th = f * .07;
        double X = rx * Math.cos(th), Y = ry * Math.sin(th);
        if ((Y > 0) == front) sparkle(g, X * ct - Y * st, X * st + Y * ct, 16, a8(230 * t));
    }

    /** Title emerges under the rocket, grows with a soft overshoot, then shines. */
    public static void title(Graphics2D g, int f) {
        double t = span(f, 130, 172);
        if (t <= 0) return;
        double sc = .5 + .5 * easeOutBack(t);
        double reveal = ease(span(f, 130, 166));
        Shape shape = titleShape();

        Composite oc = g.getComposite();
        AffineTransform o = g.getTransform();
        Shape oldClip = g.getClip();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, t * 2)));
        g.clip(new Rectangle2D.Double(0, 215, W, 280 * reveal + 1));

        g.translate(TX, TY); g.scale(sc, sc);
        drawOrbit(g, f, t, false);

        for (int i = 10; i >= 1; i--) {
            AffineTransform s = g.getTransform();
            g.translate(i * .45, i * 1.0);
            g.setColor(i > 5 ? c(22, 14, 92, 255) : c(40, 22, 130, 255));
            g.fill(shape);
            g.setTransform(s);
        }
        for (int i = 4; i >= 1; i--) {
            g.setColor(c(170, 80, 255, 26 + i * 8));
            g.setStroke(new BasicStroke(12f + i * 7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(shape);
        }
        g.setColor(c(20, 8, 72, 255));
        g.setStroke(new BasicStroke(14f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(shape);
        g.setColor(c(150, 70, 255, 255));
        g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(shape);
        g.setPaint(new GradientPaint(0, -58, c(200, 255, 255, 255), 0, 52, c(40, 120, 255, 255)));
        g.fill(shape);

        if (f >= 160 && f <= 215) {
            Shape inner = g.getClip();
            g.clip(shape);
            double sx = lerp(-520, 520, span(f, 160, 215));
            Path2D.Double band = new Path2D.Double();
            band.moveTo(sx, 90); band.lineTo(sx + 70, -90); band.lineTo(sx + 100, -90); band.lineTo(sx + 30, 90);
            band.closePath();
            g.setColor(c(255, 255, 255, 170)); g.fill(band);
            g.setClip(inner);
        }

        drawOrbit(g, f, t, true);
        g.setTransform(o);
        g.setClip(oldClip);
        g.setComposite(oc);
        titleBurst(g, f);
    }

    // ------------------------------------------------------------ loading UI
    public static void loading(Graphics2D g, int f, String msg, double pr) {
        int bx = W / 2 - 250, by = 452, bw = 500, bh = 22;
        g.setFont(MSG_FONT);
        int mx = (W - g.getFontMetrics().stringWidth(msg)) / 2;
        g.setColor(c(10, 10, 50, 200)); g.drawString(msg, mx + 2, by - 10 + 2);
        g.setColor(c(200, 245, 255, 255)); g.drawString(msg, mx, by - 10);

        Shape frame = new RoundRectangle2D.Double(bx, by, bw, bh, 16, 16);
        g.setColor(c(6, 10, 56, 235)); g.fill(frame);
        Shape oc = g.getClip();
        g.clip(new RoundRectangle2D.Double(bx + 3, by + 3, bw - 6, bh - 6, 12, 12));
        int fw = (int) ((bw - 6) * pr);
        g.setPaint(new GradientPaint(bx, by, c(160, 250, 255, 255), bx, by + bh, c(40, 140, 240, 255)));
        g.fillRect(bx + 3, by + 3, fw, bh - 6);
        g.setColor(c(255, 255, 255, 70));
        for (int x = bx - 30 + (f * 2) % 30; x < bx + 3 + fw; x += 30)
            g.fillPolygon(new int[]{x, x + 12, x + 24, x + 12}, new int[]{by + bh, by, by, by + bh}, 4);
        if (fw > 0) blob(g, bx + 3 + fw, by + bh / 2.0, 26, 1, 0, new Color(170, 245, 255), 150);
        g.setClip(oc);
        double pulse = .5 + .5 * Math.sin(f * .12);
        g.setColor(c(60, 190, 255, a8(60 + 50 * pulse))); g.setStroke(new BasicStroke(7f)); g.draw(frame);
        g.setColor(c(120, 225, 255, 255)); g.setStroke(new BasicStroke(2.2f)); g.draw(frame);
        g.setStroke(new BasicStroke(1));
    }

    /** The 'Press any key to skip' pill. */
    public static void skip(Graphics2D g) {
        int px = W / 2 - 115, py = 604, pw = 230, ph = 30;
        Path2D.Double pill = new Path2D.Double();
        pill.moveTo(px + 14, py); pill.lineTo(px + pw - 14, py); pill.lineTo(px + pw, py + ph / 2.0);
        pill.lineTo(px + pw - 14, py + ph); pill.lineTo(px + 14, py + ph); pill.lineTo(px, py + ph / 2.0);
        pill.closePath();
        g.setColor(c(8, 18, 70, 215)); g.fill(pill);
        g.setColor(c(60, 190, 255, 80)); g.setStroke(new BasicStroke(5f)); g.draw(pill);
        g.setColor(c(120, 225, 255, 255)); g.setStroke(new BasicStroke(2f)); g.draw(pill);
        g.setStroke(new BasicStroke(1));
        g.setFont(SKIP_FONT);
        String s = "Press any key to skip";
        int sw = g.getFontMetrics().stringWidth(s);
        g.setColor(Color.WHITE); g.drawString(s, (W - sw) / 2, py + 20);
        g.setColor(c(120, 225, 255, 255));
        g.fillPolygon(new int[]{px + 24, px + 24, px + 34}, new int[]{py + 9, py + ph - 9, py + ph / 2}, 3);
        g.fillPolygon(new int[]{px + pw - 24, px + pw - 24, px + pw - 34}, new int[]{py + 9, py + ph - 9, py + ph / 2}, 3);
    }
}