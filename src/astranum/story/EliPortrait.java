package astranum.story;

import astranum.story.DialogueBox.Expression;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Eli Reyes for the story scenes, drawn with shapes so no image files are needed. He has five readable
 * expressions, blinks, breathes, moves his mouth while speaking, and slides in when a conversation starts.
 */
final class EliPortrait {
    static final int W = 260;
    static final int H = 340;

    private static final Color SKIN = new Color(176, 116, 82);
    private static final Color SKIN_SHADE = new Color(134, 84, 58);
    private static final Color HAIR = new Color(24, 16, 22);
    private static final Color SUIT_HI = new Color(244, 249, 255);
    private static final Color SUIT_LO = new Color(92, 120, 172);
    private static final Color CYAN = new Color(70, 220, 255);
    private static final Color AMBER = new Color(255, 200, 80);
    private static final Color NAVY = new Color(10, 22, 62);
    private static final Color MOUTH = new Color(96, 30, 42);
    private static final Color EYE_WHITE = new Color(236, 244, 255);
    private static final Color IRIS = new Color(40, 90, 150);

    private Expression expression = Expression.HAPPY;
    private boolean speaking;
    private boolean dim;
    private double bright = 1.0;
    private int enterFrame = 999;
    private int frame;
    private double mouthLevel;
    private double fade = 1.0;

    void enter() { enterFrame = 0; }
    void setExpression(Expression e) { expression = e; }
    void setSpeaking(boolean s) { speaking = s; }
    void setDim(boolean d) { dim = d; }

    /** Loudness of the voice right now, 0 to 1. Drives the mouth so it moves with the words. */
    void setMouthLevel(double level) { mouthLevel = level; }

    /** Overall opacity, used for the scene fade in and out. */
    void setFade(double f) { fade = f; }

    void tick() {
        frame++;
        if (enterFrame < 999) enterFrame++;
        double target = dim ? 0.55 : 1.0;
        bright += (target - bright) * 0.18;
    }

    void draw(Graphics2D base, int x, int y) {
        double t = Math.min(1.0, enterFrame / 26.0);
        double e = 1 - Math.pow(1 - t, 3);
        if (e <= 0) return;
        Graphics2D g = (Graphics2D) base.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(x - (1 - e) * 90, y + Math.sin(frame * 0.06) * 3 + (speaking ? Math.sin(frame * 0.35) * 1.5 : 0));
        g.setComposite(alpha(e * bright * fade));
        drawAura(g);
        drawHelmetBack(g);
        drawNeckAndSuit(g);
        drawHead(g);
        g.dispose();
    }

    private void drawAura(Graphics2D g) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(130, 170), 170f,
                new float[]{0f, 1f}, new Color[]{new Color(70, 220, 255, 60), new Color(70, 220, 255, 0)}));
        g.fill(new Ellipse2D.Double(-40, 0, 340, 340));
    }

    private void drawHelmetBack(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 40, SUIT_HI, 0, 240, SUIT_LO));
        g.fill(new Ellipse2D.Double(44, 40, 172, 200));
        g.setColor(NAVY);
        g.fill(new Ellipse2D.Double(56, 52, 148, 176));
        g.setColor(CYAN);
        g.setStroke(new BasicStroke(2.5f));
        g.draw(new Ellipse2D.Double(46, 42, 168, 196));
        g.setColor(new Color(255, 255, 255, 110));
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(62, 52, 136, 156, 110, 50, Arc2D.OPEN));
    }

    private void drawNeckAndSuit(Graphics2D g) {
        g.setColor(SKIN_SHADE);
        g.fill(new RoundRectangle2D.Double(112, 196, 36, 50, 12, 12));

        Path2D.Double torso = new Path2D.Double();
        torso.moveTo(14, H);
        torso.curveTo(18, 262, 62, 236, 130, 234);
        torso.curveTo(198, 236, 242, 262, 246, H);
        torso.closePath();
        g.setPaint(new GradientPaint(0, 232, SUIT_HI, 0, H, SUIT_LO));
        g.fill(torso);
        g.setColor(new Color(20, 40, 90));
        g.setStroke(new BasicStroke(2f));
        g.draw(torso);

        g.setColor(CYAN);
        g.setStroke(new BasicStroke(2.5f));
        g.draw(new Ellipse2D.Double(96, 226, 68, 22));

        g.setColor(NAVY);
        g.fill(new RoundRectangle2D.Double(92, 272, 76, 50, 12, 12));
        g.setColor(CYAN);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new RoundRectangle2D.Double(92, 272, 76, 50, 12, 12));
        for (int i = 0; i < 4; i++) {
            g.setColor(i % 2 == 0 ? CYAN : AMBER);
            g.fill(new Ellipse2D.Double(104 + i * 16, 282, 6, 6));
        }
        g.setColor(CYAN);
        g.fill(new RoundRectangle2D.Double(104, 300, 52, 6, 4, 4));

        g.setColor(AMBER);
        g.setStroke(new BasicStroke(3f));
        g.draw(new Line2D.Double(34, 262, 58, 300));
        g.draw(new Line2D.Double(226, 262, 202, 300));
    }

    private void drawHead(Graphics2D g) {
        g.setColor(SKIN_SHADE);
        g.fill(new Ellipse2D.Double(80, 146, 14, 24));
        g.fill(new Ellipse2D.Double(166, 146, 14, 24));

        g.setColor(SKIN);
        g.fill(new Ellipse2D.Double(86, 104, 88, 104));

        g.setColor(HAIR);
        g.fill(new Ellipse2D.Double(82, 84, 96, 50));

        if (expression == Expression.WORRIED || expression == Expression.DISAPPOINTED) {
            g.setColor(new Color(120, 200, 255, 220));
            g.fill(new Ellipse2D.Double(176, 128, 7, 10));
        }

        g.setColor(SKIN_SHADE);
        g.setStroke(new BasicStroke(2f));
        Path2D.Double nose = new Path2D.Double();
        nose.moveTo(131, 168);
        nose.lineTo(127, 182);
        nose.lineTo(134, 184);
        g.draw(nose);

        if (expression == Expression.HAPPY || expression == Expression.EXCITED) {
            g.setColor(new Color(240, 120, 130, 70));
            g.fill(new Ellipse2D.Double(94, 180, 18, 10));
            g.fill(new Ellipse2D.Double(148, 180, 18, 10));
        }

        drawEyes(g);
        drawBrows(g);
        drawMouth(g);
    }

    private void drawEyes(Graphics2D g) {
        boolean blink = frame % 150 < 5;
        double h = blink ? 2 : 14 * eyeOpen();
        for (int side = 0; side < 2; side++) {
            double cx = side == 0 ? 108 : 152;
            Ellipse2D eye = new Ellipse2D.Double(cx - 11, 162 - h / 2, 22, h);
            g.setColor(EYE_WHITE);
            g.fill(eye);
            if (!blink) {
                Shape oldClip = g.getClip();
                g.clip(eye);
                g.setColor(IRIS);
                g.fill(new Ellipse2D.Double(cx - 5, 156, 12, 12));
                g.setColor(new Color(8, 12, 28));
                g.fill(new Ellipse2D.Double(cx - 2, 159, 6, 6));
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Double(cx + 1, 157, 3, 3));
                g.setClip(oldClip);
            }
            g.setColor(HAIR);
            g.setStroke(new BasicStroke(1.8f));
            g.draw(eye);
        }
    }

    private void drawBrows(Graphics2D g) {
        double[] b = browLift();
        g.setColor(HAIR);
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(92, 148 + b[0], 122, 148 + b[0] + b[2]));
        g.draw(new Line2D.Double(138, 148 + b[1] + b[2], 168, 148 + b[1]));
    }

    private void drawMouth(Graphics2D g) {
        double open = mouthOpen();
        g.setColor(MOUTH);
        if (open > 0.12) {
            double mh = 4 + 14 * open;
            g.fill(new Ellipse2D.Double(116, 199 - mh / 2, 28, mh));
            return;
        }
        Path2D.Double m = new Path2D.Double();
        if (expression == Expression.CONFUSED) {
            m.moveTo(114, 199);
            m.quadTo(122, 194, 130, 199);
            m.quadTo(138, 204, 146, 199);
        } else {
            double c = mouthCurve();
            m.moveTo(112, 197 - 3 * c);
            m.quadTo(130, 197 + 10 * c, 148, 197 - 3 * c);
        }
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(m);
    }

    private double eyeOpen() {
        switch (expression) {
            case SURPRISED: return 1.25;
            case EXCITED: return 1.1;
            case WORRIED: return 0.92;
            case DISAPPOINTED: return 0.72;
            case DETERMINED: return 0.62;
            case HAPPY: return 0.8;
            default: return 1.0;
        }
    }

    /** Brow lift for the outer ends (left, right) and how far the inner ends move (negative = raised). */
    private double[] browLift() {
        switch (expression) {
            case EXCITED: return new double[]{-6, -6, 0};
            case WORRIED: return new double[]{-3, -3, -7};
            case DISAPPOINTED: return new double[]{1, 1, -5};
            case CONFUSED: return new double[]{-1, -9, 0};
            case SURPRISED: return new double[]{-11, -11, 0};
            case DETERMINED: return new double[]{2, 2, 6};
            default: return new double[]{-2, -2, 0};
        }
    }

    private double mouthOpen() {
        double base = expression == Expression.SURPRISED ? 0.9
                    : expression == Expression.EXCITED ? 0.25 : 0;
        if (speaking) base = Math.max(base, mouthLevel);
        return base;
    }

    private double mouthCurve() {
        switch (expression) {
            case HAPPY: return 1.0;
            case EXCITED: return 1.2;
            case WORRIED: return -0.8;
            case DISAPPOINTED: return -1.0;
            case DETERMINED: return -0.1;
            default: return 0.0;
        }
    }

    static AlphaComposite alpha(double a) {
        return AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, Math.min(1, a)));
    }
}
