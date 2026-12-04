package astranum.story;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;

/** NOVA as a holographic core for the story scenes. Her rings turn, and she brightens while speaking. */
final class NovaHologram {
    static final int W = 120;
    static final int H = 130;

    private static final Color CYAN = new Color(70, 220, 255);

    private int frame;
    private int appearFrame = -1;     // hidden until NOVA first speaks
    private double fade = 1.0;
    private boolean speaking;
    private boolean dim;
    private double bright = 0.55;
    private Color tint = CYAN;

    void appear() { appearFrame = 0; }
    void hide() { appearFrame = -1; }
    void setFade(double f) { fade = f; }
    void setSpeaking(boolean s) { speaking = s; }
    void setDim(boolean d) { dim = d; }
    void setTint(Color c) { tint = c; }

    void tick() {
        frame++;
        if (appearFrame >= 0 && appearFrame < 999) appearFrame++;
        double target = dim ? 0.45 : 1.0;
        bright += (target - bright) * 0.18;
    }

    void draw(Graphics2D base, int x, int y) {
        double t = Math.min(1.0, appearFrame / 22.0);
        double e = 1 - Math.pow(1 - t, 3);
        if (e <= 0) return;
        Graphics2D g = (Graphics2D) base.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(x + W / 2.0, y + H / 2.0 + Math.sin(frame * 0.07) * 3);
        double s = 0.5 + 0.5 * e;
        g.scale(s, s);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                (float) Math.max(0, Math.min(1, e * bright * fade))));

        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), 70f, new float[]{0f, 1f},
                new Color[]{tinted(90), tinted(0)}));
        g.fill(new Ellipse2D.Double(-70, -70, 140, 140));

        g.setStroke(new BasicStroke(1.6f));
        for (int i = 0; i < 3; i++) {
            AffineTransform old = g.getTransform();
            g.rotate(frame * 0.02 * (i + 1) + i * 1.05);
            g.setColor(tinted(170 - i * 40));
            double rx = 50 + i * 8;
            double ry = 14 + i * 4;
            g.draw(new Ellipse2D.Double(-rx, -ry, rx * 2, ry * 2));
            g.setTransform(old);
        }

        double pulse = 1 + 0.06 * Math.sin(frame * 0.12) + (speaking ? 0.05 * Math.sin(frame * 0.5) : 0);
        float r = (float) (30 * pulse);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(-6, -6), r, new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(255, 255, 255, 235), tinted(200), tinted(0)}));
        g.fill(new Ellipse2D.Double(-r, -r, 2 * r, 2 * r));

        int sy = (frame * 2) % 60 - 30;
        g.setColor(tinted(120));
        g.setStroke(new BasicStroke(1.2f));
        g.drawLine(-24, sy, 24, sy);
        g.dispose();
    }

    private Color tinted(int a) {
        return new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), Math.max(0, Math.min(255, a)));
    }
}
