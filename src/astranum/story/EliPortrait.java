package astranum.story;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Random;

/**
 * Eli Reyes, drawn in code. He blinks, sways, nods, and his mouth follows the speech loudness.
 * His expression follows the emotion of each line. The suit is the same in every scene.
 * Drawn inside a W x H box; DialogueBox places him on the left of the screen.
 */
public final class EliPortrait {
    public static final int W = 320, H = 470;

    private static final Color SKIN_LIGHT = new Color(236, 190, 152);
    private static final Color SKIN = new Color(214, 160, 122);
    private static final Color SKIN_SHADE = new Color(168, 112, 82);
    private static final Color HAIR = new Color(84, 50, 30);
    private static final Color HAIR_LIGHT = new Color(136, 88, 54);
    private static final Color SUIT = new Color(240, 245, 255);
    private static final Color SUIT_SHADE = new Color(172, 188, 214);
    private static final Color NAVY = new Color(28, 46, 96);
    private static final Color NAVY_DEEP = new Color(12, 22, 56);
    private static final Color CYAN = new Color(70, 220, 255);
    private static final Color GOLD = new Color(255, 215, 60);
    private static final Color LINE = new Color(48, 30, 22);

    private DialogueBox.Expression expr = DialogueBox.Expression.HAPPY;
    private boolean speaking;
    private double mouth;                       // 0 closed .. 1 wide open
    private float fade = 1f;
    private double dimTarget, dimNow;
    private int frame;
    private int enterT = 60;                    // 60 means fully on screen
    private int blinkLeft;
    private int nextBlink = 120;
    private final Random rnd = new Random(3);

    // ---------------- API used by DialogueBox ----------------
    public void enter() { enterT = 0; }
    public void setExpression(DialogueBox.Expression e) { expr = e; }
    public void setSpeaking(boolean on) { speaking = on; }
    public void setMouthLevel(double v) { mouth = clamp01(v); }
    public void setDim(boolean on) { dimTarget = on ? 1 : 0; }
    public void setFade(float a) { fade = (float) clamp01(a); }

    /** Advances blinking, the slide-in and the dimming. Call once per frame. */
    public void tick() {
        frame++;
        if (enterT < 60) enterT++;
        dimNow += (dimTarget - dimNow) * 0.15;
        if (blinkLeft > 0) {
            blinkLeft--;
        } else if (--nextBlink <= 0) {
            blinkLeft = 7;
            nextBlink = 110 + rnd.nextInt(110);
        }
    }

    public void draw(Graphics2D base, int x, int y) {
        double e = easeOut(enterT / 60.0);
        float a = (float) clamp01(fade * e * (1 - 0.45 * dimNow));
        if (a <= 0f) return;

        Graphics2D g = (Graphics2D) base.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a));
        g.translate(x - (1 - e) * 40, y);

        Pose p = poseFor(expr);
        double t = frame * 0.04;
        drawHalo(g, t);
        drawTorso(g, t);
        drawNeck(g);
        drawHead(g, p);
        g.dispose();
    }

    // ---------------- expressions ----------------
    private static final class Pose {
        double eye = 1, brow = 0, smile = 0.3, blush = 0, tilt = 0;
        boolean sweat, star;
    }

    /** brow > 0 raises the inner brows (worry); brow < 0 lowers them (determination). smile < 0 is a frown. */
    private static Pose poseFor(DialogueBox.Expression e) {
        Pose p = new Pose();
        switch (e) {
            case HAPPY:        p.smile = 0.9; p.blush = 0.7; p.eye = 0.9; break;
            case CONFUSED:     p.brow = 0.6; p.smile = -0.1; p.tilt = -0.08; break;
            case SURPRISED:    p.eye = 1.35; p.brow = 0.9; p.smile = 0; break;
            case WORRIED:      p.brow = 0.9; p.smile = -0.6; p.sweat = true; break;
            case EXCITED:      p.smile = 1; p.blush = 0.9; p.eye = 1.1; p.star = true; break;
            case DISAPPOINTED: p.brow = 0.35; p.smile = -0.8; p.eye = 0.7; p.tilt = 0.05; break;
            case DETERMINED:   p.brow = -0.8; p.smile = 0.1; p.eye = 0.7; p.tilt = -0.04; break;
            default: break;
        }
        return p;
    }

    // ---------------- drawing ----------------
    private void drawHalo(Graphics2D g, double t) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(160, 215), 200f, new float[]{0f, 0.7f, 1f},
                new Color[]{alpha(CYAN, 70), alpha(CYAN, 26), alpha(CYAN, 0)}));
        g.fill(new Ellipse2D.Double(-40, 15, 400, 400));
        g.setStroke(new BasicStroke(3f));
        g.setColor(alpha(CYAN, 120));
        double ang = Math.toDegrees(t * 0.8);
        g.draw(new Arc2D.Double(20, 60, 280, 280, ang, 80, Arc2D.OPEN));
        g.draw(new Arc2D.Double(20, 60, 280, 280, ang + 180, 60, Arc2D.OPEN));
        g.setStroke(new BasicStroke(1f));
    }

    private void drawTorso(Graphics2D g, double t) {
        RoundRectangle2D torso = new RoundRectangle2D.Double(28, 292, 264, 200, 96, 96);
        g.setPaint(new GradientPaint(0, 292, SUIT, 0, 492, SUIT_SHADE));
        g.fill(torso);

        Shape oc = g.getClip();
        g.clip(torso);
        g.setColor(alpha(SUIT_SHADE, 150));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Arc2D.Double(40, 300, 240, 120, 200, 140, Arc2D.OPEN));
        g.draw(new Line2D.Double(160, 300, 160, 470));

        RoundRectangle2D plate = new RoundRectangle2D.Double(110, 338, 100, 104, 22, 22);
        g.setPaint(new GradientPaint(0, 338, NAVY, 0, 442, NAVY_DEEP));
        g.fill(plate);
        g.setColor(alpha(CYAN, 130));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(plate);
        g.setClip(oc);

        g.setColor(alpha(SUIT_SHADE, 200));
        g.setStroke(new BasicStroke(2.5f));
        g.draw(torso);
        g.setStroke(new BasicStroke(1f));

        // chest light: brighter while he talks
        double glow = speaking ? 0.75 + 0.25 * mouth : 0.6 + 0.1 * Math.sin(t * 2);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(160, 382), 34f, new float[]{0f, 0.4f, 1f},
                new Color[]{alpha(new Color(220, 250, 255), (int) (255 * glow)),
                            alpha(CYAN, (int) (160 * glow)), alpha(CYAN, 0)}));
        g.fill(new Ellipse2D.Double(126, 348, 68, 68));
        g.setColor(alpha(new Color(240, 255, 255), (int) (255 * glow)));
        g.fill(new Ellipse2D.Double(152, 374, 16, 16));

        // left shoulder badge
        g.setColor(NAVY);
        g.fill(new Ellipse2D.Double(52, 310, 48, 48));
        g.setColor(GOLD);
        g.setStroke(new BasicStroke(2.5f));
        g.draw(new Ellipse2D.Double(52, 310, 48, 48));
        g.fill(star(76, 334, 15, 6));

        // name tag
        g.setColor(new Color(18, 36, 90));
        g.fill(new RoundRectangle2D.Double(200, 336, 84, 22, 8, 8));
        g.setColor(CYAN);
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(200, 336, 84, 22, 8, 8));
        g.setFont(new Font("Arial", Font.BOLD, 11));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Color.WHITE);
        g.drawString("REYES", 242 - fm.stringWidth("REYES") / 2, 351);
    }

    private void drawNeck(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 226, SKIN, 0, 300, SKIN_SHADE));
        g.fill(new RoundRectangle2D.Double(140, 226, 40, 74, 14, 14));
    }

    private void drawHead(Graphics2D g, Pose p) {
        AffineTransform old = g.getTransform();
        double bob = Math.sin(frame * 0.05) * 1.6;
        double sway = Math.sin(frame * 0.02) * 0.02;
        double nod = speaking ? mouth * 0.012 : 0;
        g.translate(0, bob);
        g.rotate(p.tilt + sway + nod, 160, 258);

        // back hair and ears
        g.setPaint(new GradientPaint(0, 96, HAIR_LIGHT, 0, 226, HAIR));
        g.fill(new Ellipse2D.Double(90, 96, 140, 124));
        g.setColor(SKIN_SHADE);
        g.fill(new Ellipse2D.Double(90, 176, 24, 36));
        g.fill(new Ellipse2D.Double(206, 176, 24, 36));

        // face
        g.setPaint(new RadialGradientPaint(new Point2D.Double(140, 166), 112f, new float[]{0f, 0.65f, 1f},
                new Color[]{SKIN_LIGHT, SKIN, SKIN_SHADE}));
        g.fill(new Ellipse2D.Double(100, 112, 120, 148));

        if (p.blush > 0) {
            g.setColor(alpha(new Color(255, 120, 130), (int) (120 * p.blush)));
            g.fill(new Ellipse2D.Double(116, 204, 30, 18));
            g.fill(new Ellipse2D.Double(174, 204, 30, 18));
        }

        // front hair with a swept fringe and a few tufts
        g.setPaint(new GradientPaint(0, 92, HAIR_LIGHT, 0, 170, HAIR));
        Path2D fringe = new Path2D.Double();
        fringe.moveTo(96, 186);
        fringe.curveTo(88, 120, 128, 90, 168, 94);
        fringe.curveTo(206, 98, 230, 130, 224, 170);
        fringe.curveTo(212, 146, 196, 132, 172, 134);
        fringe.curveTo(150, 136, 130, 150, 118, 168);
        fringe.curveTo(110, 176, 102, 180, 96, 186);
        fringe.closePath();
        g.fill(fringe);
        Path2D tufts = new Path2D.Double();
        tufts.moveTo(128, 124); tufts.lineTo(136, 86); tufts.lineTo(150, 112); tufts.lineTo(162, 80);
        tufts.lineTo(170, 110); tufts.lineTo(186, 84); tufts.lineTo(190, 114); tufts.closePath();
        g.fill(tufts);

        // eyes
        double blink = blinkLeft > 0 ? 1 - Math.abs(blinkLeft - 3.5) / 3.5 : 0;
        double eh = 14 * p.eye * (1 - blink) + 1;
        drawEye(g, 136, 186, eh);
        drawEye(g, 184, 186, eh);

        // eyebrows
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(HAIR);
        drawBrow(g, 122, 150, p.brow);
        drawBrow(g, 198, 170, p.brow);

        // nose
        Path2D nose = new Path2D.Double();
        nose.moveTo(160, 196);
        nose.quadTo(150, 214, 158, 218);
        nose.quadTo(162, 220, 168, 216);
        g.setColor(alpha(SKIN_SHADE, 200));
        g.setStroke(new BasicStroke(2f));
        g.draw(nose);

        drawMouth(g, p);

        if (p.sweat) {
            g.setColor(new Color(130, 210, 255, 230));
            Path2D drop = new Path2D.Double();
            drop.moveTo(216, 130);
            drop.lineTo(224, 150);
            drop.curveTo(228, 160, 206, 160, 208, 150);
            drop.closePath();
            g.fill(drop);
        }
        if (p.star) {
            double pulse = 0.6 + 0.4 * Math.sin(frame * 0.25);
            g.setColor(alpha(GOLD, (int) (230 * pulse)));
            g.fill(star(250, 118, 10, 4.5));
            g.fill(star(232, 96, 6, 2.6));
        }

        g.setTransform(old);
        g.setStroke(new BasicStroke(1f));
    }

    private void drawEye(Graphics2D g, double cx, double cy, double eh) {
        Shape eye = new Ellipse2D.Double(cx - 13, cy - eh / 2, 26, eh);
        g.setColor(new Color(244, 248, 255));
        g.fill(eye);

        Shape oc = g.getClip();
        g.clip(eye);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), 9f, new float[]{0f, 1f},
                new Color[]{new Color(120, 170, 235), new Color(40, 70, 130)}));
        g.fill(new Ellipse2D.Double(cx - 8, cy - 8, 16, 16));
        g.setColor(new Color(16, 12, 14));
        g.fill(new Ellipse2D.Double(cx - 4, cy - 4, 8, 8));
        g.setColor(new Color(255, 255, 255, 230));
        g.fill(new Ellipse2D.Double(cx - 4, cy - 6, 4, 4));
        g.setClip(oc);

        g.setColor(LINE);
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(cx - 13, cy - eh / 2, 26, eh, 0, 180, Arc2D.OPEN));
        g.setStroke(new BasicStroke(1f));
    }

    private void drawBrow(Graphics2D g, double outerX, double innerX, double brow) {
        g.draw(new Line2D.Double(outerX, 166 + brow * 2, innerX, 166 - brow * 7));
    }

    private void drawMouth(Graphics2D g, Pose p) {
        boolean surprised = expr == DialogueBox.Expression.SURPRISED;
        if (surprised || mouth > 0.06) {
            double h = surprised ? 12 + 12 * mouth : 16 * mouth;
            double w = surprised ? 16 : 24;
            Shape open = new Ellipse2D.Double(160 - w / 2, 238 - h / 2, w, h);
            g.setColor(new Color(92, 22, 34));
            g.fill(open);
            Shape oc = g.getClip();
            g.clip(open);
            g.setColor(new Color(246, 246, 252));
            g.fill(new Rectangle2D.Double(160 - w / 2, 238 - h / 2, w, Math.min(5, h * 0.35)));
            g.setClip(oc);
        } else {
            Path2D m = new Path2D.Double();
            m.moveTo(147, 238 - p.smile * 3);
            m.quadTo(160, 238 + p.smile * 8, 173, 238 - p.smile * 3);
            g.setColor(new Color(150, 60, 70));
            g.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(m);
        }
    }

    private static Path2D star(double cx, double cy, double r, double inner) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double rr = i % 2 == 0 ? r : inner;
            double a = -Math.PI / 2 + i * Math.PI / 5;
            double x = cx + Math.cos(a) * rr, y = cy + Math.sin(a) * rr;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    private static double clamp01(double v) { return Math.max(0, Math.min(1, v)); }

    private static double easeOut(double t) {
        double c = clamp01(t);
        return 1 - Math.pow(1 - c, 3);
    }
}