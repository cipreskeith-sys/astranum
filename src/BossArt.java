import java.awt.*;
import java.awt.geom.*;

/**
 * Cartoon-style art for Checkpoint Guardians (size ~112) and Planet Bosses (size ~210).
 * Visual only: everything is drawn inside the same size x size box the old boss used,
 * so hitboxes, health, attacks and boss bars are untouched.
 */
public final class BossArt {
    private BossArt() {}
    static final Color INK = new Color(28, 16, 44);

    // ---------------------------------------------------------------- entry
    /** state: 0 arriving, 1 fighting, 2 dying.  phase: 1-3 (planet bosses). */
    public static void draw(Graphics2D g0, int lvl, boolean planet, int x, int y, int s,
                            int age, int phase, double hpRatio, int state, Color accent) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(x, y);
        int mood = state == 2 ? 3 : planet ? (phase >= 3 ? 2 : phase == 2 ? 1 : 0) : (hpRatio < 0.4 ? 1 : 0);
        if (state == 2) g.rotate(Math.sin(age * 0.5) * 0.05, s / 2.0, s / 2.0);
        // soft contrast halo so the boss never melts into the backdrop
        g.setPaint(new RadialGradientPaint(new Point2D.Double(s / 2.0, s / 2.0), s * 0.72f,
                new float[]{0.55f, 1f}, new Color[]{new Color(10, 6, 24, 120), new Color(10, 6, 24, 0)}));
        g.fill(new Ellipse2D.Double(-s * 0.25, -s * 0.25, s * 1.5, s * 1.5));
        int l = Math.max(1, Math.min(8, lvl));
        if (planet) planetBoss(g, l, s, age, mood, accent); else guardian(g, l, s, age, mood);
        g.dispose();
    }

    // ---------------------------------------------------------------- helpers
    static Color mix(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
    static Color lite(Color c) { return mix(c, Color.WHITE, 0.38); }
    static Color dark(Color c) { return mix(c, new Color(10, 5, 30), 0.42); }
    static Color C(int r, int g, int b) { return new Color(r, g, b); }
    static Ellipse2D E(double x, double y, double w, double h) { return new Ellipse2D.Double(x, y, w, h); }

    static void outline(Graphics2D g, Shape sh, float w) {
        g.setColor(INK); g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(sh);
    }
    static void ball(Graphics2D g, Shape sh, Color c) { ball(g, sh, c, 4f); }
    static void ball(Graphics2D g, Shape sh, Color c, float ow) {
        Rectangle2D b = sh.getBounds2D();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(b.getX() + b.getWidth() * 0.35, b.getY() + b.getHeight() * 0.3),
                (float) Math.max(b.getWidth(), b.getHeight()) * 0.8f, new float[]{0f, 0.5f, 1f},
                new Color[]{lite(c), c, dark(c)}));
        g.fill(sh); outline(g, sh, ow);
    }
    static void gloss(Graphics2D g, double x, double y, double w, double h) {
        g.setColor(new Color(255, 255, 255, 120)); g.fill(E(x, y, w, h));
    }
    static Path2D poly(double... c) {
        Path2D.Double p = new Path2D.Double(); p.moveTo(c[0], c[1]);
        for (int i = 2; i + 1 < c.length; i += 2) p.lineTo(c[i], c[i + 1]);
        p.closePath(); return p;
    }
    static void line(Graphics2D g, double x1, double y1, double x2, double y2, float w, Color c) {
        g.setColor(c); g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    /** side: -1 left eye, +1 right eye. */
    static void eye(Graphics2D g, double cx, double cy, double r, int side, int mood, int age) {
        if (mood == 3) {
            line(g, cx - r * .7, cy - r * .7, cx + r * .7, cy + r * .7, 4f, INK);
            line(g, cx - r * .7, cy + r * .7, cx + r * .7, cy - r * .7, 4f, INK); return;
        }
        boolean blink = (age + (int) (cx * 7)) % 170 < 6;
        double h = blink ? r * 0.22 : r;
        Ellipse2D w = E(cx - r, cy - h, 2 * r, 2 * h);
        g.setColor(Color.WHITE); g.fill(w); outline(g, w, 3f);
        if (!blink) {
            double pr = r * 0.5;
            g.setColor(INK); g.fill(E(cx - r * 0.3 - pr * 0.6, cy + r * 0.05 - pr * 0.6, pr * 1.2, pr * 1.2));
            g.setColor(Color.WHITE); g.fill(E(cx - r * 0.38, cy - r * 0.18, r * 0.24, r * 0.24));
        }
        if (mood >= 1) line(g, cx + side * r * 1.25, cy - r * 1.15, cx - side * r * 0.95, cy - r * 0.35, mood == 2 ? 6f : 4.5f, INK);
    }
    static void bigEye(Graphics2D g, double cx, double cy, double r, Color iris, int mood, int age) {
        if (mood == 3) { eye(g, cx, cy, r * 0.5, -1, 3, age); return; }
        Ellipse2D w = E(cx - r, cy - r, 2 * r, 2 * r);
        g.setColor(Color.WHITE); g.fill(w); outline(g, w, 4f);
        double ir = r * 0.62, ox = -r * 0.18 + Math.sin(age * 0.07) * r * 0.08;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx + ox, cy), (float) ir, new float[]{0f, 1f}, new Color[]{lite(iris), dark(iris)}));
        g.fill(E(cx + ox - ir, cy - ir, 2 * ir, 2 * ir));
        g.setColor(INK); g.fill(E(cx + ox - ir * 0.42, cy - ir * 0.42, ir * 0.84, ir * 0.84));
        g.setColor(Color.WHITE); g.fill(E(cx + ox - ir * 0.5, cy - ir * 0.55, ir * 0.38, ir * 0.38));
        if (mood >= 1) line(g, cx + r * 1.0, cy - r * 1.05, cx - r * 0.9, cy - r * 0.45, mood == 2 ? 8f : 6f, INK);
    }
    /** Open mouth (lower half-ellipse) with tongue and top teeth. */
    static void maw(Graphics2D g, double x, double y, double w, double h, int teeth, boolean lower) {
        Shape m = new Arc2D.Double(x, y - h, w, 2 * h, 180, 180, Arc2D.CHORD);
        g.setColor(C(70, 14, 40)); g.fill(m);
        Shape oc = g.getClip(); g.clip(m);
        g.setColor(C(255, 110, 140)); g.fill(E(x + w * 0.25, y + h * 0.35, w * 0.5, h * 0.9));
        g.setClip(oc);
        double tw = w / teeth;
        for (int i = 0; i < teeth; i++) {
            Path2D t = poly(x + i * tw, y, x + (i + 1) * tw, y, x + (i + .5) * tw, y + h * 0.42);
            g.setColor(Color.WHITE); g.fill(t); outline(g, t, 2f);
            if (lower && i > 0) {
                Path2D b = poly(x + i * tw - tw * .5, y + h, x + i * tw + tw * .5, y + h, x + i * tw, y + h * 0.62);
                g.setColor(Color.WHITE); g.fill(b); outline(g, b, 2f);
            }
        }
        outline(g, m, 3.5f);
    }
    static void flame(Graphics2D g, double cx, double by, double w, double h, int age, int seed) {
        double sw = Math.sin(age * 0.2 + seed) * w * 0.25, hh = h * (0.9 + 0.1 * Math.sin(age * 0.3 + seed));
        Path2D.Double p = new Path2D.Double(); p.moveTo(cx - w / 2, by);
        p.quadTo(cx - w / 2, by - hh * .5, cx + sw, by - hh); p.quadTo(cx + w / 2, by - hh * .5, cx + w / 2, by); p.closePath();
        g.setColor(C(255, 120, 30)); g.fill(p);
        Path2D.Double q = new Path2D.Double(); q.moveTo(cx - w * .25, by);
        q.quadTo(cx - w * .25, by - hh * .35, cx + sw * .6, by - hh * .6); q.quadTo(cx + w * .25, by - hh * .35, cx + w * .25, by); q.closePath();
        g.setColor(C(255, 232, 90)); g.fill(q); outline(g, p, 3f);
    }
    static void bubbles(Graphics2D g, double s, int age, Color c, int n) {
        for (int i = 0; i < n; i++) {
            double t = ((age * 0.6 + i * 37) % 70) / 70.0;
            double bx = s * (0.15 + 0.7 * ((i * 53 % 100) / 100.0)), by = s * (1.0 - t * 0.9), r = 3 + (i % 3) * 2;
            g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (170 * (1 - t))));
            g.fill(E(bx - r, by - r, 2 * r, 2 * r));
        }
    }
    static Shape wavyTentacle(double x0, double y0, double len, double amp, double ph, double dirX, double dirY, int seg) {
        Path2D.Double p = new Path2D.Double(); p.moveTo(x0, y0);
        for (int i = 1; i <= seg; i++) {
            double t = i / (double) seg;
            p.lineTo(x0 + dirX * len * t - dirY * Math.sin(t * 5 + ph) * amp * t, y0 + dirY * len * t + dirX * Math.sin(t * 5 + ph) * amp * t);
        }
        return p;
    }

    // ================================================================ GUARDIANS
    static void guardian(Graphics2D g, int lvl, double s, int age, int mood) {
        double bob = Math.sin(age * 0.12) * 4;
        g.translate(0, bob);
        switch (lvl) {
            case 1: emberImp(g, s, age, mood); break;
            case 2: venomWisp(g, s, age, mood); break;
            case 3: moonGobbler(g, s, age, mood); break;
            case 4: dustWraith(g, s, age, mood); break;
            case 5: stormEye(g, s, age, mood); break;
            case 6: frostLurker(g, s, age, mood); break;
            case 7: tiltTentacle(g, s, age, mood); break;
            default: voidStarer(g, s, age, mood);
        }
    }

    static void emberImp(Graphics2D g, double s, int age, int mood) {
        double fl = Math.sin(age * 0.25) * s * 0.07;
        Color orange = C(250, 120, 40), wing = C(190, 50, 60);
        for (int side = -1; side <= 1; side += 2) {       // bat wings
            double cx = s / 2 + side * s * 0.36;
            Path2D w = poly(cx, s * .5, cx + side * s * .32, s * .18 - fl * side * 0, cx + side * s * .26, s * .4,
                    cx + side * s * .34, s * .52, cx + side * s * .18, s * .56, cx, s * .66);
            g.setColor(wing); g.fill(w); outline(g, w, 3.5f);
        }
        for (int i = -1; i <= 1; i++) flame(g, s / 2 + i * s * .13, s * .2, s * .16, s * (i == 0 ? .3 : .22), age, i + 3);
        for (int side = -1; side <= 1; side += 2) {       // horns
            double hx = s / 2 + side * s * .2;
            Path2D h = poly(hx - 6, s * .22, hx + 6, s * .22, hx + side * 9, s * .02);
            g.setColor(C(255, 240, 200)); g.fill(h); outline(g, h, 3f);
        }
        g.setColor(INK); g.setStroke(new BasicStroke(5f, 1, 1));       // spade tail
        g.draw(new QuadCurve2D.Double(s * .8, s * .8, s * 1.0, s * .85, s * .98, s * .62));
        g.setColor(C(255, 90, 70)); g.fill(poly(s * .98, s * .5, s * 1.06, s * .66, s * .9, s * .66));
        ball(g, E(s * .1, s * .5, s * .2, s * .1), dark(orange), 3f);
        ball(g, E(s * .7, s * .5, s * .2, s * .1), dark(orange), 3f);
        ball(g, E(s * .26, s * .84, s * .18, s * .12), dark(orange), 3f);
        ball(g, E(s * .56, s * .84, s * .18, s * .12), dark(orange), 3f);
        Shape body = E(s * .1, s * .18, s * .8, s * .74);
        ball(g, body, orange); gloss(g, s * .24, s * .24, s * .24, s * .12);
        g.setColor(C(255, 200, 110)); g.fill(E(s * .3, s * .6, s * .4, s * .26));
        eye(g, s * .34, s * .44, s * .12, -1, Math.max(1, mood), age); eye(g, s * .66, s * .44, s * .12, 1, Math.max(1, mood), age);
        maw(g, s * .32, s * .62, s * .36, s * .17, 5, false);
    }

    static void venomWisp(Graphics2D g, double s, int age, int mood) {
        Color lime = C(170, 225, 60);
        Path2D.Double p = new Path2D.Double();
        double sw = Math.sin(age * 0.15) * s * 0.06;
        p.moveTo(s * .3, s * .22);
        p.curveTo(s * .6, s * .1, s * .78, s * .4, s * .7, s * .58);
        p.curveTo(s * .78, s * .72, s * 1.0 + sw, s * .66, s * .98 + sw, s * .94);
        p.curveTo(s * .7, s * .96, s * .55, s * .9, s * .35, s * .88);
        p.curveTo(s * .05, s * .8, s * .0, s * .35, s * .3, s * .22);
        p.closePath();
        ball(g, p, lime);
        g.setColor(C(110, 175, 40)); for (int i = 0; i < 4; i++) g.fill(E(s * (.38 + i * .1), s * (.26 + (i % 2) * .08), s * .06, s * .06));
        gloss(g, s * .16, s * .3, s * .2, s * .1);
        eye(g, s * .28, s * .5, s * .12, -1, Math.max(1, mood), age); eye(g, s * .52, s * .5, s * .12, 1, Math.max(1, mood), age);
        maw(g, s * .24, s * .68, s * .34, s * .14, 6, false);
        g.setColor(C(150, 255, 90)); g.fill(E(s * .4, s * .8, s * .07, s * (.1 + .04 * Math.sin(age * .2)))); // drip
        bubbles(g, s, age, C(200, 255, 120), 4);
    }

    static void moonGobbler(Graphics2D g, double s, int age, int mood) {
        Color teal = C(70, 205, 175);
        for (int side = -1; side <= 1; side += 2) {       // fins
            double fx = s / 2 + side * s * .38;
            ball(g, poly(fx, s * .42, fx + side * s * .2, s * .22, fx + side * s * .1, s * .64), C(40, 150, 140), 3f);
        }
        Shape body = E(s * .06, s * .1, s * .88, s * .84);
        ball(g, body, teal);
        g.setColor(new Color(40, 150, 140, 150));
        g.fill(E(s * .72, s * .2, s * .12, s * .1)); g.fill(E(s * .64, s * .42, s * .08, s * .07)); g.fill(E(s * .16, s * .24, s * .1, s * .08));
        gloss(g, s * .22, s * .14, s * .26, s * .1);
        double open = s * (.2 + .05 * Math.sin(age * .2));
        maw(g, s * .16, s * .62, s * .68, open, 9, true);
        bigEye(g, s * .5, s * .36, s * .17, C(255, 200, 60), Math.max(0, mood), age);
    }

    static void dustWraith(Graphics2D g, double s, int age, int mood) {
        Color cloak = C(225, 85, 70);
        Path2D.Double p = new Path2D.Double(); p.moveTo(s * .12, s * .9);
        p.curveTo(s * .0, s * .2, s * .3, s * .02, s * .5, s * .02);
        p.curveTo(s * .75, s * .02, s * 1.0, s * .2, s * .88, s * .9);
        int teeth = 6; double w = s * .76;
        for (int i = 0; i < teeth; i++) {
            double x1 = s * .88 - w * (i + .5) / teeth, x2 = s * .88 - w * (i + 1) / teeth;
            double dy = Math.sin(age * .15 + i) * s * .04;
            p.lineTo(x1, s * 1.0 + dy); p.lineTo(x2, s * .9);
        }
        p.closePath(); ball(g, p, cloak);
        Shape hood = E(s * .2, s * .18, s * .6, s * .5);
        g.setColor(INK); g.fill(hood); g.setColor(C(80, 30, 50)); g.setStroke(new BasicStroke(3f)); g.draw(hood);
        for (int side = -1; side <= 1; side += 2) {
            double ex = s * .5 + side * s * .13;
            Path2D e = side < 0 ? poly(ex - s * .09, s * .36, ex + s * .08, s * .42, ex - s * .06, s * .5)
                                : poly(ex + s * .09, s * .36, ex - s * .08, s * .42, ex + s * .06, s * .5);
            if (mood == 3) { line(g, ex - 6, s * .38, ex + 6, s * .5, 3.5f, C(255, 230, 120)); line(g, ex - 6, s * .5, ex + 6, s * .38, 3.5f, C(255, 230, 120)); }
            else { g.setColor(new Color(255, 220, 80, 90)); g.fill(E(ex - 11, s * .33, 22, 24)); g.setColor(C(255, 240, 110)); g.fill(e); }
        }
        g.setColor(C(255, 240, 110)); g.setStroke(new BasicStroke(3f, 1, 1));
        for (int i = 0; i < 4; i++) g.draw(new Line2D.Double(s * .38 + i * s * .08, s * .56, s * .38 + i * s * .08, s * .6));
        for (int side = -1; side <= 1; side += 2) {   // floating claws
            double hx = s / 2 + side * s * .52, hy = s * .62 + Math.sin(age * .12 + side) * 6;
            ball(g, E(hx - 9, hy - 9, 18, 18), C(255, 120, 95), 3f);
            for (int k = -1; k <= 1; k++) line(g, hx + side * 6, hy + k * 5, hx + side * 15, hy + k * 7, 3f, INK);
        }
    }

    static void stormEye(Graphics2D g, double s, int age, int mood) {
        Color sand = C(240, 175, 90);
        boolean zap = (age / 8) % 3 == 0;
        Path2D bolt = poly(s * .5, s * .66, s * .62, s * .66, s * .54, s * .8, s * .68, s * .8, s * .46, s * 1.04, s * .52, s * .86, s * .4, s * .86);
        g.setColor(zap ? C(255, 250, 150) : C(255, 215, 60)); g.fill(bolt); outline(g, bolt, 3f);
        double[][] puffs = {{.04, .38, .36}, {.2, .12, .44}, {.46, .08, .46}, {.62, .34, .36}, {.14, .46, .5}, {.4, .42, .5}};
        for (double[] pf : puffs) ball(g, E(s * pf[0], s * pf[1], s * pf[2], s * pf[2] * .9), sand, 3.5f);
        for (double[] pf : puffs) { g.setPaint(new GradientPaint(0, (float) (s * pf[1]), lite(sand), 0, (float) (s * (pf[1] + pf[2])), sand)); g.fill(E(s * pf[0] + 2, s * pf[1] + 2, s * pf[2] - 4, s * pf[2] * .9 - 4)); }
        gloss(g, s * .26, s * .2, s * .22, s * .08);
        bigEye(g, s * .5, s * .46, s * .22, C(70, 160, 255), mood, age);
        maw(g, s * .38, s * .72, s * .24, s * .08, 4, false);
    }

    static void frostLurker(Graphics2D g, double s, int age, int mood) {
        Color ice = C(190, 175, 240), crystal = C(170, 240, 255);
        for (int i = 0; i < 3; i++) {
            double cx = s * (.28 + i * .22), h = s * (i == 1 ? .34 : .26);
            ball(g, poly(cx - s * .07, s * .28, cx + s * .07, s * .28, cx, s * .28 - h), crystal, 3f);
        }
        for (int side = -1; side <= 1; side += 2) {      // pincers
            double px = s / 2 + side * s * .46, py = s * .62 + Math.sin(age * .15) * 4 * side;
            line(g, s / 2 + side * s * .3, s * .58, px, py, 8f, INK); line(g, s / 2 + side * s * .3, s * .58, px, py, 4.5f, ice);
            ball(g, poly(px - 10, py - 4, px + side * 14, py - 12, px + side * 6, py, px + side * 14, py + 12, px - 10, py + 8), crystal, 3f);
        }
        Path2D body = poly(s * .1, s * .5, s * .22, s * .26, s * .78, s * .26, s * .9, s * .5, s * .78, s * .86, s * .22, s * .86);
        ball(g, body, ice);
        g.setColor(new Color(255, 255, 255, 90)); g.fill(poly(s * .24, s * .3, s * .5, s * .3, s * .34, s * .5));
        eye(g, s * .34, s * .5, s * .11, -1, Math.max(1, mood), age); eye(g, s * .66, s * .5, s * .11, 1, Math.max(1, mood), age);
        Path2D m = poly(s * .3, s * .68, s * .4, s * .74, s * .5, s * .68, s * .6, s * .74, s * .7, s * .68, s * .64, s * .8, s * .36, s * .8);
        g.setColor(C(60, 30, 90)); g.fill(m);
        for (int i = 0; i < 3; i++) { g.setColor(Color.WHITE); g.fill(poly(s * (.38 + i * .1), s * .72, s * (.44 + i * .1), s * .72, s * (.41 + i * .1), s * .8)); }
        outline(g, m, 3f);
    }

    static void tiltTentacle(Graphics2D g, double s, int age, int mood) {
        g.rotate(Math.sin(age * 0.05) * 0.12, s / 2, s / 2);
        Color cy = C(80, 220, 235);
        for (int i = 0; i < 5; i++) {
            double x0 = s * (.22 + i * .14);
            Shape t = wavyTentacle(x0, s * .6, s * .4, s * .1, age * .12 + i, 0.15 * (i - 2), 1, 14);
            g.setColor(INK); g.setStroke(new BasicStroke(13f, 1, 1)); g.draw(t);
            g.setColor(cy); g.setStroke(new BasicStroke(8f, 1, 1)); g.draw(t);
            g.setColor(C(255, 150, 200)); Point2D e = t.getBounds2D().getBounds2D().getBounds().getLocation();
            g.fill(E(x0 + 0.15 * (i - 2) * s * .4 - 3, s * 1.0 - 3, 7, 7));
        }
        ball(g, new Arc2D.Double(s * .06, s * .06, s * .88, s * .9, 0, 180, Arc2D.CHORD), cy);
        ball(g, E(s * .06, s * .46, s * .88, s * .24), dark(cy), 3.5f);
        ball(g, new Arc2D.Double(s * .06, s * .06, s * .88, s * .9, 0, 180, Arc2D.CHORD), cy);
        g.setColor(C(255, 150, 200)); for (int i = 0; i < 5; i++) g.fill(E(s * (.28 + i * .1), s * (.14 + (i % 2) * .05), s * .05, s * .05));
        gloss(g, s * .2, s * .14, s * .22, s * .09);
        eye(g, s * .3, s * .42, s * .1, -1, Math.max(1, mood), age); eye(g, s * .7, s * .42, s * .1, 1, Math.max(1, mood), age);
        eye(g, s * .5, s * .3, s * .08, 1, mood, age);
        maw(g, s * .36, s * .54, s * .28, s * .11, 5, false);
    }

    static void voidStarer(Graphics2D g, double s, int age, int mood) {
        Color vio = C(140, 110, 255);
        AffineTransform o = g.getTransform();
        g.rotate(age * 0.01, s / 2, s / 2);
        for (int i = 0; i < 8; i++) {
            AffineTransform t = g.getTransform(); g.rotate(i * Math.PI / 4, s / 2, s / 2);
            Path2D r = poly(s * .5 - s * .08, s * .12, s * .5 + s * .08, s * .12, s * .5, -s * .08);
            g.setColor(C(255, 200, 80)); g.fill(r); outline(g, r, 3f); g.setTransform(t);
        }
        g.setTransform(o);
        double[][] st = {{.1, .9, -1}, {.9, .9, 1}, {.5, 1.02, 0}};
        for (int i = 0; i < 3; i++) {        // small stalk eyes
            line(g, s * .5 + (st[i][0] - .5) * s * .6, s * .72, s * st[i][0], s * st[i][1], 5f, INK);
            eye(g, s * st[i][0], s * st[i][1], s * .075, (int) st[i][2] == 0 ? 1 : (int) st[i][2], mood, age + i * 20);
        }
        ball(g, E(s * .08, s * .08, s * .84, s * .84), vio);
        g.setColor(new Color(60, 30, 140, 120)); g.fill(E(s * .2, s * .64, s * .1, s * .1)); g.fill(E(s * .72, s * .3, s * .08, s * .08));
        gloss(g, s * .2, s * .14, s * .24, s * .1);
        bigEye(g, s * .5, s * .5, s * .3, C(255, 70, 150), mood, age);
    }

    // ================================================================ PLANET BOSSES
    static void planetBoss(Graphics2D g, int lvl, double s, int age, int mood, Color accent) {
        double bob = Math.sin(age * 0.05) * 4;
        g.translate(0, bob);
        switch (lvl) {
            case 1: behemoth(g, s, age, mood); break;
            case 2: hydra(g, s, age, mood); break;
            case 3: tyrant(g, s, age, mood); break;
            case 4: warlord(g, s, age, mood); break;
            case 5: colossus(g, s, age, mood); break;
            case 6: serpent(g, s, age, mood); break;
            case 7: titan(g, s, age, mood); break;
            default: leviathan(g, s, age, mood);
        }
    }
    static Shape clipBody(Graphics2D g, double s) { Shape c = g.getClip(); g.clip(E(s * .06, s * .06, s * .88, s * .88)); return c; }

    static void behemoth(Graphics2D g, double s, int age, int mood) {
        Color rock = C(150, 85, 55);
        for (int side = -1; side <= 1; side += 2) {      // horns
            double hx = s / 2 + side * s * .28;
            ball(g, poly(hx - s * .07, s * .16, hx + s * .07, s * .16, hx + side * s * .1, -s * .02), C(255, 235, 190), 4f);
        }
        for (int side = -1; side <= 1; side += 2) ball(g, E(s / 2 + side * s * .5 - s * .09, s * .56 + Math.sin(age * .1 + side) * 6, s * .18, s * .18), dark(rock), 4f);
        Shape body = E(s * .06, s * .06, s * .88, s * .88);
        ball(g, body, rock);
        Shape oc = clipBody(g, s);
        double[][] cr = {{.2, .3, .3, .5, .4, .62}, {.8, .35, .7, .5, .74, .66}, {.35, .85, .5, .78, .62, .9}};
        for (double[] c : cr) { double a = 0.6 + 0.4 * Math.sin(age * .06); g.setColor(new Color(255, 190, 40, (int) (230 * a)));
            g.setStroke(new BasicStroke(5f, 1, 1)); g.draw(new Line2D.Double(s * c[0], s * c[1], s * c[2], s * c[3])); g.draw(new Line2D.Double(s * c[2], s * c[3], s * c[4], s * c[5]));
            g.setColor(new Color(255, 110, 20, 120)); g.setStroke(new BasicStroke(10f, 1, 1)); g.draw(new Line2D.Double(s * c[0], s * c[1], s * c[2], s * c[3])); }
        g.setColor(new Color(90, 45, 35)); g.fill(E(s * .6, s * .15, s * .12, s * .09)); g.fill(E(s * .2, s * .62, s * .09, s * .07));
        g.setClip(oc);
        gloss(g, s * .2, s * .12, s * .3, s * .1);
        double ey = s * .38;
        for (int side = -1; side <= 1; side += 2) {
            double ex = s / 2 + side * s * .18;
            g.setColor(new Color(255, 200, 40, 110)); g.fill(E(ex - s * .13, ey - s * .1, s * .26, s * .2));
            eye(g, ex, ey, s * .1, side, Math.max(1, mood), age);
        }
        double open = s * (.13 + .03 * Math.sin(age * .18));
        g.setColor(new Color(255, 150, 30, 110)); g.fill(E(s * .2, s * .6, s * .6, s * .3));
        maw(g, s * .24, s * .62, s * .52, open, 8, true);
    }

    static void hydra(Graphics2D g, double s, int age, int mood) {
        Color body = C(215, 205, 90), neck = C(180, 175, 70);
        double[][] hd = {{.1, .2}, {.9, .2}};
        for (int i = 0; i < 2; i++) {
            double hx = s * hd[i][0], hy = s * hd[i][1] + Math.sin(age * .1 + i * 2) * 6, sd = i == 0 ? -1 : 1;
            Path2D.Double n = new Path2D.Double(); n.moveTo(s * .5, s * .5); n.quadTo(s * (.5 + sd * .3), s * .55, hx, hy);
            g.setColor(INK); g.setStroke(new BasicStroke(.13f * (float) s, 1, 1)); g.draw(n);
            g.setColor(neck); g.setStroke(new BasicStroke(.09f * (float) s, 1, 1)); g.draw(n);
        }
        ball(g, E(s * .1, s * .1, s * .8, s * .8), body);
        Shape oc = clipBody(g, s);
        g.setStroke(new BasicStroke(5f, 1, 1)); g.setColor(new Color(235, 160, 60, 170));
        for (int i = 0; i < 4; i++) g.draw(new Arc2D.Double(-s * .1, s * (.15 + i * .2), s * 1.2, s * .3, 190, 160, Arc2D.OPEN));
        g.setClip(oc);
        for (int i = 0; i < 2; i++) {      // side heads
            double hx = s * hd[i][0], hy = s * hd[i][1] + Math.sin(age * .1 + i * 2) * 6, sd = i == 0 ? -1 : 1, r = s * .13;
            ball(g, E(hx - r, hy - r, 2 * r, 2 * r), C(170, 225, 80));
            eye(g, hx - r * .45, hy - r * .15, r * .3, -1, Math.max(1, mood), age + i * 9); eye(g, hx + r * .45, hy - r * .15, r * .3, 1, Math.max(1, mood), age + i * 9);
            maw(g, hx - r * .5, hy + r * .3, r, r * .4, 3, false);
        }
        gloss(g, s * .24, s * .16, s * .24, s * .09);
        eye(g, s * .36, s * .44, s * .1, -1, Math.max(1, mood), age); eye(g, s * .64, s * .44, s * .1, 1, Math.max(1, mood), age);
        maw(g, s * .3, s * .62, s * .4, s * .15, 7, false);
        g.setColor(C(150, 255, 90)); g.fill(E(s * .36, s * .78, s * .06, s * (.07 + .03 * Math.sin(age * .2)))); g.fill(E(s * .6, s * .78, s * .05, s * .06));
    }

    static void tyrant(Graphics2D g, double s, int age, int mood) {
        Color blue = C(55, 130, 225);
        ball(g, E(s * .06, s * .06, s * .88, s * .88), blue);
        Shape oc = clipBody(g, s);
        g.setColor(C(70, 190, 95)); g.fill(E(s * .1, s * .5, s * .3, s * .2)); g.fill(E(s * .6, s * .2, s * .3, s * .2)); g.fill(E(s * .66, s * .66, s * .2, s * .2)); g.fill(E(s * .3, s * .78, s * .3, s * .14));
        g.setColor(new Color(255, 255, 255, 150)); g.fill(E(s * .08, s * .34, s * .4, s * .07)); g.fill(E(s * .5, s * .56, s * .4, s * .06));
        g.setClip(oc); gloss(g, s * .2, s * .14, s * .28, s * .1);
        // crown
        Path2D cr = poly(s * .26, s * .2, s * .22, s * -.04, s * .36, s * .08, s * .5, s * -.08, s * .64, s * .08, s * .78, s * -.04, s * .74, s * .2);
        g.setColor(C(255, 205, 40)); g.fill(cr); outline(g, cr, 4f);
        g.setColor(C(255, 70, 90)); g.fill(E(s * .46, s * .03, s * .08, s * .08)); g.setColor(C(80, 210, 255)); g.fill(E(s * .3, s * .1, s * .06, s * .06)); g.fill(E(s * .64, s * .1, s * .06, s * .06));
        outline(g, E(s * .46, s * .03, s * .08, s * .08), 2f);
        double ey = s * .4;
        eye(g, s * .34, ey, s * .1, -1, Math.max(1, mood), age); eye(g, s * .66, ey, s * .1, 1, Math.max(1, mood), age);
        g.setColor(new Color(255, 120, 150, 110)); g.fill(E(s * .16, s * .52, s * .12, s * .08)); g.fill(E(s * .72, s * .52, s * .12, s * .08));
        Path2D mu = new Path2D.Double(); mu.moveTo(s * .5, s * .56);
        mu.curveTo(s * .4, s * .46, s * .24, s * .5, s * .22, s * .64); mu.curveTo(s * .32, s * .6, s * .42, s * .62, s * .5, s * .6);
        mu.curveTo(s * .58, s * .62, s * .68, s * .6, s * .78, s * .64); mu.curveTo(s * .76, s * .5, s * .6, s * .46, s * .5, s * .56);
        g.setColor(C(250, 245, 235)); g.fill(mu); outline(g, mu, 3.5f);
        maw(g, s * .32, s * .68, s * .36, s * .13, 6, false);
    }

    static void warlord(Graphics2D g, double s, int age, int mood) {
        Color red = C(225, 80, 65);
        ball(g, E(s * .06, s * .06, s * .88, s * .88), red);
        Shape oc = clipBody(g, s);
        g.setColor(new Color(130, 40, 40, 170)); g.fill(E(s * .2, s * .6, s * .14, s * .1)); g.fill(E(s * .7, s * .62, s * .1, s * .08)); g.fill(E(s * .6, s * .8, s * .14, s * .08));
        g.setClip(oc);
        // helmet
        Shape dome = new Arc2D.Double(s * .06, s * .06, s * .88, s * .88, 18, 144, Arc2D.CHORD);
        ball(g, dome, C(150, 160, 185), 4.5f);
        for (int i = -1; i <= 1; i++) { double hx = s / 2 + i * s * .2; ball(g, poly(hx - s * .05, s * .17 + Math.abs(i) * s * .05, hx + s * .05, s * .17 + Math.abs(i) * s * .05, hx, -s * .06 + Math.abs(i) * s * .09), C(210, 215, 230), 3.5f); }
        g.setColor(C(255, 230, 120)); for (int i = 0; i < 5; i++) g.fill(E(s * (.2 + i * .15), s * (.3 - .03 * Math.abs(i - 2)) - 3, 6, 6));
        ball(g, poly(s * .47, s * .3, s * .53, s * .3, s * .5, s * .5), C(150, 160, 185), 3f);
        double ey = s * .44;
        eye(g, s * .34, ey, s * .095, -1, Math.max(1, mood), age); eye(g, s * .66, ey, s * .095, 1, Math.max(1, mood), age);
        line(g, s * .27, ey - s * .12, s * .4, ey + s * .1, 3f, C(255, 245, 230));  // scar
        double open = s * .13;
        maw(g, s * .3, s * .66, s * .4, open, 6, false);
        for (int side = -1; side <= 1; side += 2) { double tx = s / 2 + side * s * .17; ball(g, poly(tx - 6, s * .68, tx + 6, s * .68, tx + side * 6, s * .5), C(255, 245, 215), 3f); }
    }

    static void colossus(Graphics2D g, double s, int age, int mood) {
        Color tan = C(225, 175, 120);
        ball(g, E(s * .06, s * .06, s * .88, s * .88), tan);
        Shape oc = clipBody(g, s);
        for (int i = 0; i < 6; i++) { g.setColor(i % 2 == 0 ? new Color(180, 110, 70, 150) : new Color(250, 230, 190, 130)); g.fill(new Rectangle2D.Double(0, s * (.1 + i * .15), s, s * .08)); }
        g.setClip(oc);
        gloss(g, s * .2, s * .12, s * .3, s * .1);
        for (int i = 0; i < 2; i++) {     // orbiting minion moons
            double a = age * 0.04 + i * Math.PI, mx = s / 2 + Math.cos(a) * s * .56, my = s * .5 + Math.sin(a) * s * .16;
            if (Math.sin(a) > 0 || true) ball(g, E(mx - 9, my - 9, 18, 18), C(210, 210, 220), 3f);
        }
        bigEye(g, s * .5, s * .38, s * .21, C(215, 60, 50), Math.max(1, mood), age);
        Path2D brow = poly(s * .24, s * .2, s * .76, s * .2, s * .7, s * .26, s * .3, s * .26);
        g.setColor(C(140, 85, 60)); g.fill(brow); outline(g, brow, 3.5f);
        // blocky teeth
        Shape m = new RoundRectangle2D.Double(s * .22, s * .68, s * .56, s * .17, 18, 18);
        g.setColor(C(70, 14, 40)); g.fill(m);
        for (int i = 0; i < 6; i++) { g.setColor(Color.WHITE); g.fill(new Rectangle2D.Double(s * (.24 + i * .09), s * .69, s * .07, s * .06)); g.fill(new Rectangle2D.Double(s * (.24 + i * .09), s * .78, s * .07, s * .06)); }
        outline(g, m, 4f);
    }

    static void serpent(Graphics2D g, double s, int age, int mood) {
        Color gold = C(235, 205, 140), ringC = C(120, 190, 120);
        AffineTransform o = g.getTransform(); g.rotate(-0.3, s / 2, s / 2);
        Shape ring = new Ellipse2D.Double(-s * .06, s * .36, s * 1.12, s * .32);
        g.setColor(INK); g.setStroke(new BasicStroke(.13f * (float) s, 1, 1)); g.draw(new Arc2D.Double(-s * .06, s * .36, s * 1.12, s * .32, 0, 180, Arc2D.OPEN));
        g.setColor(ringC); g.setStroke(new BasicStroke(.09f * (float) s, 1, 1)); g.draw(new Arc2D.Double(-s * .06, s * .36, s * 1.12, s * .32, 0, 180, Arc2D.OPEN));
        g.setTransform(o);
        ball(g, E(s * .08, s * .08, s * .84, s * .84), gold);
        Shape oc = clipBody(g, s);
        for (int i = 0; i < 5; i++) { g.setColor(i % 2 == 0 ? new Color(190, 140, 80, 120) : new Color(255, 240, 200, 110)); g.fill(new Rectangle2D.Double(0, s * (.14 + i * .17), s, s * .09)); }
        g.setClip(oc); gloss(g, s * .22, s * .14, s * .26, s * .09);
        o = g.getTransform(); g.rotate(-0.3, s / 2, s / 2);
        g.setColor(INK); g.setStroke(new BasicStroke(.13f * (float) s, 1, 1)); g.draw(new Arc2D.Double(-s * .06, s * .36, s * 1.12, s * .32, 180, 180, Arc2D.OPEN));
        g.setColor(ringC); g.setStroke(new BasicStroke(.09f * (float) s, 1, 1)); g.draw(new Arc2D.Double(-s * .06, s * .36, s * 1.12, s * .32, 180, 180, Arc2D.OPEN));
        // snake head at the ring's front-left end
        double hx = s * .0, hy = s * .54 + Math.sin(age * .1) * 4;
        ball(g, new Ellipse2D.Double(hx - s * .1, hy - s * .07, s * .2, s * .14), C(100, 200, 120), 3.5f);
        g.setTransform(o);
        double hx2 = s * .02, hy2 = s * .66 + Math.sin(age * .1) * 4;
        line(g, hx2 - s * .08, hy2 + 2, hx2 - s * .17, hy2 + 4, 2.5f, C(255, 70, 100)); line(g, hx2 - s * .17, hy2 + 4, hx2 - s * .2, hy2, 2.5f, C(255, 70, 100)); line(g, hx2 - s * .17, hy2 + 4, hx2 - s * .2, hy2 + 8, 2.5f, C(255, 70, 100));
        eye(g, hx2 - 2, hy2 - 4, 5, 1, Math.max(1, mood), age);
        g.setColor(Color.WHITE); g.fill(poly(hx2 - 6, hy2 + 6, hx2 - 2, hy2 + 6, hx2 - 4, hy2 + 12));
        // planet face: sly half-lidded eyes
        for (int side = -1; side <= 1; side += 2) {
            double ex = s / 2 + side * s * .18, ey = s * .34;
            eye(g, ex, ey, s * .09, side, Math.max(1, mood), age);
        }
        Path2D grin = new Path2D.Double(); grin.moveTo(s * .3, s * .64); grin.quadTo(s * .5, s * .84, s * .72, s * .62);
        g.setColor(C(70, 14, 40)); g.setStroke(new BasicStroke(5f, 1, 1)); g.draw(grin);
        g.setColor(Color.WHITE); g.fill(poly(s * .36, s * .69, s * .42, s * .72, s * .39, s * .78)); g.fill(poly(s * .6, s * .72, s * .66, s * .68, s * .63, s * .78));
    }

    static void titan(Graphics2D g, double s, int age, int mood) {
        Color cyan = C(110, 215, 230), crystal = C(215, 250, 255);
        AffineTransform o = g.getTransform(); g.rotate(1.25, s / 2, s / 2);
        g.setColor(INK); g.setStroke(new BasicStroke(.1f * (float) s, 1, 1)); g.draw(new Arc2D.Double(s * .0, s * .32, s * 1.0, s * .36, 0, 180, Arc2D.OPEN));
        g.setColor(C(170, 230, 245)); g.setStroke(new BasicStroke(.06f * (float) s, 1, 1)); g.draw(new Arc2D.Double(s * .0, s * .32, s * 1.0, s * .36, 0, 180, Arc2D.OPEN));
        g.setTransform(o);
        for (int i = -2; i <= 2; i++) { double cx = s / 2 + i * s * .15, h = s * (.2 - Math.abs(i) * .03) + s * .06; ball(g, poly(cx - s * .06, s * .12, cx + s * .06, s * .12, cx + i * 2, s * .12 - h), crystal, 3.5f); }
        ball(g, E(s * .08, s * .08, s * .84, s * .84), cyan);
        Shape oc = clipBody(g, s);
        g.setColor(new Color(255, 255, 255, 120)); g.setStroke(new BasicStroke(3f, 1, 1));
        for (int side = -1; side <= 1; side += 2) { double fx = s / 2 + side * s * .3, fy = s * .6; for (int k = 0; k < 3; k++) { double a = k * Math.PI / 3; g.draw(new Line2D.Double(fx - Math.cos(a) * 9, fy - Math.sin(a) * 9, fx + Math.cos(a) * 9, fy + Math.sin(a) * 9)); } }
        g.setClip(oc); gloss(g, s * .22, s * .16, s * .26, s * .1);
        eye(g, s * .34, s * .4, s * .105, -1, Math.max(1, mood), age); eye(g, s * .66, s * .4, s * .105, 1, Math.max(1, mood), age);
        maw(g, s * .24, s * .6, s * .52, s * .17, 8, true);
        g.setColor(new Color(220, 250, 255, 150)); for (int i = 0; i < 3; i++) { double t = ((age + i * 15) % 45) / 45.0; g.fill(E(s * (.2 - t * .15) , s * (.72 + i * .05), 6 - t * 3, 6 - t * 3)); }
    }

    static void leviathan(Graphics2D g, double s, int age, int mood) {
        Color deep = C(60, 90, 220), fin = C(40, 60, 170);
        double fw = Math.sin(age * .1) * s * .03;
        ball(g, poly(s * .38, s * .1, s * .62, s * .1, s * .78, -s * .06 + fw, s * .5, s * .06), fin, 3.5f);
        for (int side = -1; side <= 1; side += 2) ball(g, poly(s / 2 + side * s * .4, s * .46, s / 2 + side * s * .64, s * .3 + fw * side, s / 2 + side * s * .56, s * .62, s / 2 + side * s * .4, s * .66), fin, 3.5f);
        // angler lure
        Path2D.Double lure = new Path2D.Double(); lure.moveTo(s * .5, s * .1); lure.curveTo(s * .3, -s * .1, s * .1, -s * .04, s * .1, s * .22);
        g.setColor(INK); g.setStroke(new BasicStroke(6f, 1, 1)); g.draw(lure); g.setColor(C(120, 150, 255)); g.setStroke(new BasicStroke(3f, 1, 1)); g.draw(lure);
        double pr = 1 + .2 * Math.sin(age * .2);
        g.setColor(new Color(130, 255, 255, 90)); g.fill(E(s * .1 - 16 * pr, s * .22 - 16 * pr, 32 * pr, 32 * pr));
        ball(g, E(s * .1 - 9, s * .22 - 9, 18, 18), C(150, 255, 255), 3f);
        ball(g, E(s * .06, s * .06, s * .88, s * .88), deep);
        Shape oc = clipBody(g, s);
        g.setColor(new Color(130, 170, 255, 130)); g.fill(new Rectangle2D.Double(0, s * .26, s, s * .06)); g.fill(new Rectangle2D.Double(0, s * .5, s, s * .07));
        g.setColor(new Color(30, 40, 130, 170)); g.fill(E(s * .64, s * .62, s * .2, s * .12));
        g.setClip(oc); gloss(g, s * .22, s * .14, s * .26, s * .1);
        for (int side = -1; side <= 1; side += 2) { double ex = s / 2 + side * s * .2; g.setColor(new Color(120, 255, 255, 100)); g.fill(E(ex - s * .12, s * .34 - s * .1, s * .24, s * .2)); eye(g, ex, s * .34, s * .095, side, Math.max(1, mood), age); }
        Shape m = new Arc2D.Double(s * .18, s * .46, s * .64, s * .4, 180, 180, Arc2D.CHORD);
        g.setColor(C(40, 8, 40)); g.fill(m);
        for (int i = 0; i < 8; i++) { double tx = s * (.2 + i * .075); g.setColor(Color.WHITE); g.fill(poly(tx, s * .66, tx + s * .06, s * .66, tx + s * .03, s * .76)); g.fill(poly(tx, s * .84, tx + s * .06, s * .84, tx + s * .03, s * .74 + (i % 2) * 2)); }
        outline(g, m, 4f);
        bubbles(g, s, age, C(190, 220, 255), 4);
    }
}
