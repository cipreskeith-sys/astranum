import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Bright, colorful per-planet cosmic backdrops. Rendered once per level and cached, so it costs almost nothing per frame. */
public final class CosmosArt {
    private CosmosArt() {}
    static final int W = 1100, H = 650;
    public static final Color[] TOP = {c(24,34,110), c(30,36,114), c(16,42,128), c(42,30,114), c(32,36,114), c(28,42,116), c(10,54,130), c(16,26,124)};
    static final Color[] MID = {c(66,46,142), c(86,50,152), c(40,64,174), c(112,46,144), c(92,58,152), c(76,64,162), c(26,98,172), c(52,42,172)};
    public static final Color[] BOT = {c(150,72,146), c(170,92,152), c(92,62,176), c(180,72,134), c(160,94,146), c(132,92,172), c(82,102,192), c(102,58,192)};
    static final Color[][] NEB = {
        {c(60,200,255), c(150,90,255), c(255,140,150)}, {c(255,130,190), c(160,90,255), c(255,190,110)},
        {c(60,190,255), c(80,120,255), c(170,100,255)}, {c(255,100,150), c(170,80,230), c(255,150,120)},
        {c(255,170,130), c(150,100,240), c(90,200,240)}, {c(190,150,255), c(255,190,170), c(100,210,240)},
        {c(70,230,240), c(60,190,220), c(150,130,255)}, {c(90,120,255), c(170,90,255), c(255,120,200)}};
    static final BufferedImage[] CACHE = new BufferedImage[8];

    static Color c(int r, int g, int b) { return new Color(r, g, b); }
    static Color a(Color k, int al) { return new Color(k.getRed(), k.getGreen(), k.getBlue(), al); }
    static Color mix(Color p, Color q, double t) {
        return new Color((int) (p.getRed() + (q.getRed() - p.getRed()) * t), (int) (p.getGreen() + (q.getGreen() - p.getGreen()) * t), (int) (p.getBlue() + (q.getBlue() - p.getBlue()) * t));
    }

    public static synchronized BufferedImage image(int theme) {
        int t = Math.max(0, Math.min(7, theme));
        if (CACHE[t] == null) CACHE[t] = build(t);
        return CACHE[t];
    }
    public static void draw(Graphics2D g, int theme) { g.drawImage(image(theme), 0, 0, null); }

    static void blob(Graphics2D g, double x, double y, double rad, double squash, double rot, Color col, int alpha) {
        AffineTransform o = g.getTransform();
        g.translate(x, y); g.rotate(rot); g.scale(1, squash);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) rad, new float[]{0f, 1f}, new Color[]{a(col, alpha), a(col, 0)}));
        g.fill(new Ellipse2D.Double(-rad, -rad, rad * 2, rad * 2));
        g.setTransform(o);
    }

    static BufferedImage build(int t) {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Random r = new Random(7919L * (t + 3));
        g.setPaint(new LinearGradientPaint(0, 0, 0, H, new float[]{0f, .5f, 1f}, new Color[]{TOP[t], MID[t], BOT[t]}));
        g.fillRect(0, 0, W, H);

        // soft nebula streaks (kept gentle so gameplay objects stay readable)
        for (int s = 0; s < 4; s++) {
            Color col = NEB[t][s % 3];
            double cx = 100 + r.nextDouble() * (W - 200), cy = 80 + r.nextDouble() * (H - 220), ang = r.nextDouble() * Math.PI;
            for (int i = 0; i < 9; i++) {
                double d = (i - 4) * 70;
                blob(g, cx + Math.cos(ang) * d + r.nextGaussian() * 25, cy + Math.sin(ang) * d * .5 + r.nextGaussian() * 25,
                        110 + r.nextInt(120), .5 + r.nextDouble() * .4, ang, col, 24 + r.nextInt(16));
            }
        }
        blob(g, W * .15, H * .95, 380, .6, 0, NEB[t][0], 46);
        blob(g, W * .9, H * .12, 320, .7, .4, NEB[t][1], 46);

        // distant spiral galaxy
        double gx = (t % 2 == 0) ? 880 : 210, gy = 120 + (t % 3) * 22, rot = -.5 + t * .25;
        AffineTransform o = g.getTransform();
        g.translate(gx, gy); g.rotate(rot); g.scale(1, .45);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), 100f, new float[]{0f, 1f}, new Color[]{a(mix(NEB[t][1], Color.WHITE, .4), 80), a(NEB[t][1], 0)}));
        g.fill(new Ellipse2D.Double(-100, -100, 200, 200));
        for (int arm = 0; arm < 2; arm++)
            for (int k = 0; k < 150; k++) {
                double ang = k * .09 + arm * Math.PI, rr = 5 + k * .55, sz = 1.5 + r.nextDouble() * 2;
                g.setColor(a(mix(Color.WHITE, NEB[t][arm == 0 ? 0 : 2], .35), (int) (140 * (1 - k / 160.0))));
                g.fill(new Ellipse2D.Double(Math.cos(ang) * rr + r.nextGaussian() * 3 - sz / 2, Math.sin(ang) * rr + r.nextGaussian() * 3 - sz / 2, sz, sz));
            }
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), 24f, new float[]{0f, 1f}, new Color[]{new Color(255, 245, 225, 235), new Color(255, 220, 200, 0)}));
        g.fill(new Ellipse2D.Double(-24, -24, 48, 48));
        g.setTransform(o);

        // faint star dust + a few soft glowing stars
        for (int i = 0; i < 140; i++) { g.setColor(new Color(255, 255, 255, 30 + r.nextInt(50))); g.fillRect(r.nextInt(W), r.nextInt(H), 1, 1); }
        for (int i = 0; i < 10; i++) {
            double sx = r.nextDouble() * W, sy = r.nextDouble() * (H - 120);
            Color sc = mix(Color.WHITE, NEB[t][i % 3], .35);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(sx, sy), 9f, new float[]{0f, 1f}, new Color[]{a(sc, 150), a(sc, 0)}));
            g.fill(new Ellipse2D.Double(sx - 9, sy - 9, 18, 18));
            g.setColor(new Color(255, 255, 255, 190)); g.fill(new Ellipse2D.Double(sx - 1.2, sy - 1.2, 2.4, 2.4));
        }

        // two muted distant planets
        for (int i = 0; i < 2; i++) {
            double pr = 30 + r.nextInt(16), px = i == 0 ? 520 + r.nextInt(200) : 40 + r.nextInt(120), py = i == 0 ? 60 + r.nextInt(50) : 250 + r.nextInt(90);
            Color base = mix(MID[t], NEB[t][i + 1], .45);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(px - pr * .3, py - pr * .3), (float) (pr * 1.3), new float[]{0f, .6f, 1f},
                    new Color[]{mix(base, Color.WHITE, .3), base, mix(base, TOP[t], .6)}));
            g.fill(new Ellipse2D.Double(px - pr, py - pr, pr * 2, pr * 2));
            g.setColor(a(mix(base, Color.WHITE, .5), 70)); g.setStroke(new BasicStroke(2f)); g.draw(new Ellipse2D.Double(px - pr, py - pr, pr * 2, pr * 2));
        }

        // curved planet horizon at the bottom-left, with an atmosphere rim (stays below the flight lane)
        double R = 620, hx = 260, hy = 575 + R;
        Color rim = mix(NEB[t][0], Color.WHITE, .35), body = mix(MID[t], NEB[t][0], .35);
        Ellipse2D pl = new Ellipse2D.Double(hx - R, hy - R, 2 * R, 2 * R);
        g.setPaint(new GradientPaint(0, (float) (hy - R), mix(body, Color.WHITE, .25), 0, (float) (hy - R + 110), mix(body, BOT[t], .6)));
        g.fill(pl);
        Shape oc = g.getClip(); g.clip(pl);
        for (int i = 0; i < 6; i++) blob(g, 60 + r.nextInt(520), hy - R + 30 + r.nextInt(80), 90 + r.nextInt(70), .25, 0, Color.WHITE, 26);
        g.setClip(oc);
        for (int i = 0; i < 5; i++) { g.setStroke(new BasicStroke(14 - i * 3f)); g.setColor(a(rim, 14 + i * 14)); g.draw(pl); }
        g.setStroke(new BasicStroke(2f)); g.setColor(a(Color.WHITE, 150)); g.draw(pl);
        g.dispose();
        return im;
    }
}
