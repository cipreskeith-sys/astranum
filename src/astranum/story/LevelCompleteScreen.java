package astranum.story;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The Level Complete screen: a title that pops in, a mission report that fills in row by row, a portal that
 * powers up, and the next destination. The NEXT MISSION variant is shown after the memory story.
 */
public final class LevelCompleteScreen {
    private LevelCompleteScreen() { }

    /** The numbers shown on the screen, filled in by the game when the level ends. */
    public static final class Results {
        public int level;
        public int bonus;
        public int stars;
        public int crystals;
        public int revives;
        public int bestCombo;
        public String scoreLabel = "Score";
        public String scoreValue = "0";
        public String nextPlanet = "";
        public StoryPlanet fragment;
        public boolean fragmentNew;
    }

    private static final Color CYAN = new Color(70, 220, 255);
    private static final Color GOLD = new Color(255, 215, 60);
    private static final Color GREEN = new Color(110, 255, 160);
    private static final Color TEXT = new Color(236, 244, 255);
    private static final Color LABEL = new Color(150, 210, 255);

    /**
     * @param announce false for the results (with the report card), true for the NEXT MISSION view shown after the story
     */
    public static void draw(Graphics2D base, int w, int h, Results r, int frame, boolean announce) {
        Graphics2D g = (Graphics2D) base.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(3, 6, 26, 205), 0, h, new Color(10, 6, 36, 225)));
        g.fillRect(0, 0, w, h);

        drawTitle(g, w, r, frame, announce);
        if (!announce) drawCard(g, r, frame);
        double cx = announce ? w / 2.0 : w - 290;
        drawPortal(g, cx, 300, announce ? 150 : 110, frame, !announce);
        drawBanner(g, w, r, frame, announce);
        g.dispose();
    }

    private static void drawTitle(Graphics2D g, int w, Results r, int frame, boolean announce) {
        String title = announce ? "NEXT MISSION" : "LEVEL " + r.level + " COMPLETE!";
        double s = 0.6 + 0.4 * easeOutBack(clamp(frame / 24.0));
        g.setFont(new Font("Arial", Font.BOLD, 52));
        int tw = g.getFontMetrics().stringWidth(title);
        AffineTransform old = g.getTransform();
        g.translate(w / 2.0, 104);
        g.scale(s, s);
        int x = -tw / 2;
        double glow = 0.5 + 0.5 * Math.sin(frame * 0.08);
        g.setColor(argb(90, 255, 150, 40 + 40 * glow));
        g.drawString(title, x - 3, 0);
        g.drawString(title, x + 3, 0);
        g.drawString(title, x, -3);
        g.drawString(title, x, 3);
        g.setColor(new Color(10, 20, 50, 200));
        g.drawString(title, x + 3, 4);
        g.setPaint(new GradientPaint(x, -40, GREEN, x + tw, 10, CYAN));
        g.drawString(title, x, 0);
        g.setTransform(old);
    }

    private static void drawCard(Graphics2D g, Results r, int frame) {
        int x = 120, y = 150, cw = 400, ch = 290;
        RoundRectangle2D card = new RoundRectangle2D.Double(x, y, cw, ch, 22, 22);
        g.setPaint(new GradientPaint(x, y, new Color(14, 28, 80, 230), x, y + ch, new Color(6, 12, 44, 236)));
        g.fill(card);
        g.setColor(new Color(60, 190, 255, 45));
        g.setStroke(new BasicStroke(9f));
        g.draw(card);
        g.setColor(CYAN);
        g.setStroke(new BasicStroke(2f));
        g.draw(card);

        g.setFont(new Font("Arial", Font.BOLD, 16));
        g.setColor(GOLD);
        g.drawString("MISSION REPORT", x + 26, y + 40);

        String[][] rows = {
            {"Planet bonus", "+" + r.bonus},
            {r.scoreLabel, r.scoreValue},
            {"Stars collected", String.valueOf(r.stars)},
            {"Crystals collected", String.valueOf(r.crystals)},
            {"Revives used", String.valueOf(r.revives)},
            {"Best combo", "x" + r.bestCombo},
        };
        for (int i = 0; i < rows.length; i++) {
            double a = clamp((frame - 14 - i * 7) / 12.0);
            if (a <= 0) continue;
            int rowY = y + 74 + i * 36;
            g.setFont(new Font("Arial", Font.BOLD, 15));
            g.setColor(withAlpha(LABEL, a));
            g.drawString(rows[i][0], x + 26, rowY);
            boolean gold = i == 0 || i == 1;
            drawValue(g, rows[i][1], x + cw - 26, rowY, cw - 150, withAlpha(gold ? GOLD : TEXT, a));
            g.setColor(withAlpha(CYAN, a * 0.25));
            g.setStroke(new BasicStroke(1f));
            g.drawLine(x + 20, rowY + 10, x + cw - 20, rowY + 10);
        }
    }

    /** Right-aligned value. Shrinks, then trims, so long player names never run past the card. */
    private static void drawValue(Graphics2D g, String value, int rightX, int baseY, int maxW, Color color) {
        g.setFont(new Font("Arial", Font.BOLD, 19));
        if (g.getFontMetrics().stringWidth(value) > maxW) g.setFont(new Font("Arial", Font.BOLD, 14));
        FontMetrics fm = g.getFontMetrics();
        while (fm.stringWidth(value) > maxW && value.length() > 3) {
            value = value.substring(0, value.length() - 3) + "...";
        }
        g.setColor(color);
        g.drawString(value, rightX - fm.stringWidth(value), baseY);
    }

    private static void drawPortal(Graphics2D g, double cx, double cy, double R, int frame, boolean label) {
        double p = smooth(clamp((frame - 30) / 90.0));
        float gr = (float) (R * 1.7);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), gr, new float[]{0f, 0.6f, 1f},
                new Color[]{argb(120, 230, 255, 90 * p), argb(150, 90, 255, 60 * p), argb(150, 90, 255, 0)}));
        g.fill(new Ellipse2D.Double(cx - gr, cy - gr, gr * 2, gr * 2));

        double core = R * (0.15 + 0.85 * p);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) Math.max(1, core),
                new float[]{0f, 0.7f, 1f},
                new Color[]{argb(235, 250, 255, 220 * p), argb(60, 150, 255, 200 * p), argb(40, 20, 110, 0)}));
        g.fill(new Ellipse2D.Double(cx - core, cy - core, core * 2, core * 2));

        g.setStroke(new BasicStroke(3f));
        for (int i = 0; i < 3; i++) {
            double rad = R * (0.72 + 0.2 * i) * (0.3 + 0.7 * p);
            double ang = frame * 0.03 * (i % 2 == 0 ? 1 : -1) + i * (Math.PI / 3);
            AffineTransform old = g.getTransform();
            g.rotate(ang, cx, cy);
            g.setColor(withAlpha(i == 1 ? GOLD : CYAN, p));
            g.draw(new Ellipse2D.Double(cx - rad, cy - rad * 0.35, rad * 2, rad * 0.7));
            g.setTransform(old);
        }

        for (int i = 0; i < 28; i++) {
            double a = i * (Math.PI * 2 / 28) + frame * 0.02;
            double dist = R * (1.6 - 0.8 * p) * (0.75 + 0.25 * Math.sin(i * 7.3));
            double sx = cx + Math.cos(a) * dist;
            double sy = cy + Math.sin(a) * dist * 0.9;
            g.setColor(withAlpha(i % 2 == 0 ? CYAN : GOLD, p * 0.9));
            g.fill(new Ellipse2D.Double(sx - 2, sy - 2, 4, 4));
        }

        if (label && p > 0.8) {
            String s = "PORTAL ACTIVATED";
            g.setFont(new Font("Arial", Font.BOLD, 20));
            int tw = g.getFontMetrics().stringWidth(s);
            g.setColor(withAlpha(GREEN, clamp((p - 0.8) / 0.2)));
            g.drawString(s, (float) (cx - tw / 2.0), (float) (cy + R * 1.35));
        }
    }

    private static void drawBanner(Graphics2D g, int w, Results r, int frame, boolean announce) {
        double a = clamp((frame - 110) / 20.0);
        if (a > 0) {
            int bx = 130, by = 500, bw = w - 260, bh = 56;
            RoundRectangle2D box = new RoundRectangle2D.Double(bx, by, bw, bh, 18, 18);
            g.setColor(withAlpha(new Color(14, 26, 84), a * 0.92));
            g.fill(box);
            g.setColor(withAlpha(GOLD, a));
            g.setStroke(new BasicStroke(2f));
            g.draw(box);
            g.setFont(new Font("Arial", Font.BOLD, 26));
            String text = "NEXT DESTINATION: " + r.nextPlanet.toUpperCase();
            int tw = g.getFontMetrics().stringWidth(text);
            g.setColor(withAlpha(GOLD, a));
            g.drawString(text, (w - tw) / 2, by + 38);
        }
        if (frame > 150 && (frame / 25) % 2 == 0) {
            String prompt = announce ? "Press ENTER or click to launch the mission"
                                     : "Press ENTER or click to continue";
            g.setFont(new Font("Arial", Font.BOLD, 20));
            int tw = g.getFontMetrics().stringWidth(prompt);
            g.setColor(CYAN);
            g.drawString(prompt, (w - tw) / 2, 602);
        }
    }

    private static double clamp(double t) { return Math.max(0, Math.min(1, t)); }

    private static double smooth(double t) { return t * t * (3 - 2 * t); }

    private static double easeOutBack(double t) {
        double c1 = 1.2;
        double c3 = c1 + 1;
        return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
    }

    private static Color withAlpha(Color c, double a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.round(255 * clamp(a)));
    }

    private static Color argb(int r, int g, int b, double a) {
        return new Color(r, g, b, (int) Math.round(Math.max(0, Math.min(255, a))));
    }
}
