package astranum.story;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Locale;

/** Full-screen Solo Mode story view: one eight-piece puzzle, a memory panel, and the companion. */
public class StoryCollectionPanel extends JPanel {
    private static final Color CYAN = new Color(65, 205, 255);
    private static final Color GOLD = new Color(255, 211, 55);
    private static final Color TEXT = new Color(232, 241, 255);
    private static final Color CARD = new Color(8, 24, 65, 238);

    // Puzzle: 4 columns x 2 rows of pieces with a small gap between them.
    private static final int PUZZLE_X = 35, PUZZLE_Y = 134;
    private static final int PIECE_W = 140, PIECE_H = 128, KNOB = 11;
    // Memory panel on the right.
    private static final Rectangle DETAIL = new Rectangle(612, 134, 452, 256);

    private final StoryProgress progress;
    private StoryPlanet selected = StoryPlanet.MERCURY;
    private Runnable onBack = () -> { };

    public StoryCollectionPanel(StoryProgress progress) {
        this.progress = progress;
        setOpaque(false);
        setCursor(Cursor.getDefaultCursor());
        progress.addListener(this::selectPlanet);
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                handleClick(e.getX(), e.getY());
            }
        });
        addMouseMotionListener(new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                setCursor(cursorAt(e.getX(), e.getY()));
            }
        });
        refresh();
    }

    public void setOnBack(Runnable onBack) {
        this.onBack = onBack == null ? () -> { } : onBack;
    }

    private void selectPlanet(StoryPlanet planet) {
        selected = planet;
        refresh();
    }

    public void refresh() {
        repaint();
    }

    private static Rectangle pieceRect(int i) {
        return new Rectangle(PUZZLE_X + (i % 4) * PIECE_W, PUZZLE_Y + (i / 4) * PIECE_H, PIECE_W, PIECE_H);
    }

    private static boolean inBack(int x, int y) {
        return x >= 18 && x <= 118 && y >= 14 && y <= 54;
    }

    private void handleClick(int x, int y) {
        if (inBack(x, y)) {
            onBack.run();
            return;
        }
        for (int i = 0; i < StoryPlanet.values().length; i++) {
            if (pieceRect(i).contains(x, y)) {
                selectPlanet(StoryPlanet.values()[i]);
                return;
            }
        }
    }

    private Cursor cursorAt(int x, int y) {
        if (inBack(x, y)) return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
        for (int i = 0; i < StoryPlanet.values().length; i++) {
            if (pieceRect(i).contains(x, y)) return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
        }
        return Cursor.getDefaultCursor();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        drawBackdrop(g);
        drawHeader(g);
        drawCollection(g);
        drawNovaBar(g);
        g.dispose();
    }

    private void drawBackdrop(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, new Color(3, 8, 34), 0, 650, new Color(7, 18, 58)));
        g.fillRect(0, 0, getWidth(), getHeight());
        for (int i = 0; i < 90; i++) {
            int x = (i * 193 + 37) % Math.max(1, getWidth());
            int y = (i * 97 + 19) % Math.max(1, getHeight());
            int alpha = 90 + (i * 31) % 150;
            g.setColor(new Color(190, 225, 255, alpha));
            g.fillOval(x, y, i % 9 == 0 ? 3 : 2, i % 9 == 0 ? 3 : 2);
        }
        g.setColor(new Color(0, 170, 255, 100));
        g.setStroke(new BasicStroke(2f));
        g.drawLine(18, 54, getWidth() - 18, 54);
    }

    /** What the companion says right now: the next planet to explore, or the ending once all 8 are recovered. */
    public static String objectiveText(StoryProgress progress) {
        StoryPlanet next = progress.nextObjective();
        if (next == null) {
            return "We did it... All 8 memories are back. Now I remember. I'm not alone.";
        }
        return "Next objective: explore " + next.displayName() + ". Each memory brings us closer to the truth about our mission.";
    }

    private void drawHeader(Graphics2D g) {
        g.setColor(CARD);
        g.fillRoundRect(18, 14, 100, 40, 12, 12);
        g.setStroke(new BasicStroke(2f));
        g.setColor(CYAN);
        g.drawRoundRect(18, 14, 100, 40, 12, 12);
        g.setFont(new Font("Arial", Font.BOLD, 15));
        g.setColor(TEXT);
        drawCentered(g, "BACK", 68, 40);
        g.setFont(new Font("Arial", Font.BOLD, 24));
        drawCentered(g, "STORY COLLECTION", 550, 44);
    }

    /** One guide for the whole screen: NOVA names the next objective, or the ending once all eight are recovered. */
    private void drawNovaBar(Graphics2D g) {
        panel(g, 18, 418, 1064, 150, new Color(10, 14, 53, 242), new Color(84, 83, 211));
        drawAstronaut(g, 34, 432, 0.9, progress.isComplete());
        g.setFont(new Font("Arial", Font.BOLD, 16));
        g.setColor(GOLD);
        g.drawString("NOVA", 210, 452);
        g.setFont(new Font("Arial", Font.PLAIN, 16));
        g.setColor(TEXT);
        drawWrapped(g, objectiveText(progress), 210, 484, 840, 26, 3);
    }

    private void drawCollection(Graphics2D g) {
        panel(g, 18, 70, 1064, 330, new Color(4, 12, 39, 242), new Color(25, 137, 226));

        int total = StoryPlanet.values().length;
        int count = progress.count();
        g.setFont(new Font("Arial", Font.BOLD, 15));
        g.setColor(GOLD);
        g.drawString("COLLECTION PROGRESS: " + count + " / " + total, 35, 98);

        // Progress bar with a percentage badge on the right.
        int barX = 35, barY = 108, barW = 930, barH = 14;
        g.setColor(new Color(10, 34, 80));
        g.fillRoundRect(barX, barY, barW, barH, 14, 14);
        int fill = (int) Math.round(barW * count / (double) total);
        if (fill > 0) {
            g.setPaint(new GradientPaint(barX, 0, new Color(0, 190, 255), barX + barW, 0, GOLD));
            g.fillRoundRect(barX, barY, Math.max(fill, barH), barH, 14, 14);
        }
        g.setStroke(new BasicStroke(1.5f));
        g.setColor(new Color(60, 150, 230));
        g.drawRoundRect(barX, barY, barW, barH, 14, 14);
        g.setColor(new Color(8, 24, 65));
        g.fillRoundRect(980, 102, 84, 26, 14, 14);
        g.setColor(CYAN);
        g.drawRoundRect(980, 102, 84, 26, 14, 14);
        g.setFont(new Font("Arial", Font.BOLD, 14));
        g.setColor(TEXT);
        drawCentered(g, String.format(Locale.ROOT, "%.1f%%", count * 100.0 / total), 1022, 121);

        // Draw the selected piece last so its outline is never covered.
        for (StoryPlanet planet : StoryPlanet.values()) {
            if (planet != selected) drawPiece(g, planet);
        }
        drawPiece(g, selected);
        drawDetail(g);
    }

    /**
     * The jigsaw outline of a piece. It owns a knob on its right and bottom edges and has a matching
     * notch cut out on its left and top edges, so the eight pieces tile into one picture.
     */
    private Shape pieceShape(int i) {
        Rectangle r = pieceRect(i);
        int kr = KNOB;
        Area shape = new Area(new Rectangle(r.x, r.y, r.width, r.height));
        if (i % 4 != 3) shape.add(new Area(new Ellipse2D.Float(r.x + r.width - kr, r.y + r.height / 2f - kr, kr * 2, kr * 2)));
        if (i < 4) shape.add(new Area(new Ellipse2D.Float(r.x + r.width / 2f - kr, r.y + r.height - kr, kr * 2, kr * 2)));
        if (i % 4 != 0) shape.subtract(new Area(new Ellipse2D.Float(r.x - kr, r.y + r.height / 2f - kr, kr * 2, kr * 2)));
        if (i >= 4) shape.subtract(new Area(new Ellipse2D.Float(r.x + r.width / 2f - kr, r.y - kr, kr * 2, kr * 2)));
        return shape;
    }

    private void drawPiece(Graphics2D g, StoryPlanet planet) {
        int i = planet.ordinal();
        Rectangle r = pieceRect(i);
        boolean collected = progress.isCollected(planet);
        boolean chosen = planet == selected;
        Shape shape = pieceShape(i);

        BufferedImage whole = collected ? StoryArt.puzzle() : null;
        BufferedImage art = collected && whole == null ? StoryArt.image(planet) : null;
        boolean pictured = whole != null || art != null;
        Shape oldClip = g.getClip();
        g.clip(shape);
        if (whole != null) {
            // One big picture: every piece shows its own part of it.
            drawCover(g, whole, PUZZLE_X, PUZZLE_Y, PIECE_W * 4, PIECE_H * 2);
        } else if (art != null) {
            drawCover(g, art, r.x, r.y, r.width, r.height);
        } else {
            g.setPaint(new GradientPaint(r.x, r.y, new Color(14, 24, 60), r.x, r.y + r.height, new Color(6, 10, 30)));
            g.fillRect(r.x - KNOB, r.y - KNOB, r.width + KNOB * 2, r.height + KNOB * 2);
            if (collected) {
                g.setColor(new Color(255, 204, 40, 60));
                g.fillOval(r.x + r.width / 2 - 34, r.y + r.height / 2 - 34, 68, 68);
            } else {
                drawLock(g, r.x + r.width / 2, r.y + r.height / 2 - 14);
            }
        }
        if (pictured) {
            g.setPaint(new GradientPaint(0, r.y + r.height - 26, new Color(0, 0, 0, 0),
                    0, r.y + r.height - 14, new Color(0, 0, 0, 215)));
            g.fillRect(r.x, r.y + r.height - 26, r.width, 12);
            g.setColor(new Color(0, 0, 0, 215));
            g.fillRect(r.x, r.y + r.height - 14, r.width, 14);
        }
        g.setClip(oldClip);

        g.setStroke(new BasicStroke(chosen ? 3.5f : 1.6f));
        g.setColor(chosen ? CYAN : collected ? new Color(190, 225, 255, 170) : new Color(88, 98, 128));
        g.draw(shape);

        g.setFont(new Font("Arial", Font.BOLD, pictured ? 11 : 13));
        g.setColor(collected ? GOLD : new Color(170, 185, 215));
        drawCentered(g, planet.displayName().toUpperCase(), r.x + r.width / 2, r.y + r.height - (pictured ? 4 : 14));
    }

    private void drawDetail(Graphics2D g) {
        Rectangle d = DETAIL;
        boolean collected = progress.isCollected(selected);
        panel(g, d.x, d.y, d.width, d.height, new Color(5, 15, 48, 245), new Color(72, 162, 245));

        g.setFont(new Font("Arial", Font.BOLD, 20));
        g.setColor(GOLD);
        drawCentered(g, selected.displayName().toUpperCase(), d.x + d.width / 2, d.y + 30);

        int ax = d.x + 14, ay = d.y + 42, aw = d.width - 28, ah = 100;
        Shape oldClip = g.getClip();
        g.clip(new RoundRectangle2D.Float(ax, ay, aw, ah, 12, 12));
        BufferedImage art = collected ? StoryArt.image(selected) : null;
        if (art != null) {
            drawCover(g, art, ax, ay, aw, ah);
        } else {
            g.setPaint(new GradientPaint(ax, ay, new Color(37, 28, 121), ax + aw, ay + ah, new Color(142, 49, 185)));
            g.fillRect(ax, ay, aw, ah);
            if (!collected) {
                g.setColor(new Color(0, 0, 0, 120));
                g.fillRect(ax, ay, aw, ah);
                drawLock(g, ax + aw / 2, ay + ah / 2 - 8);
            }
        }
        g.setClip(oldClip);
        g.setStroke(new BasicStroke(1.5f));
        g.setColor(new Color(72, 162, 245));
        g.drawRoundRect(ax, ay, aw, ah, 12, 12);

        if (collected) {
            g.setFont(new Font("Arial", Font.BOLD, 14));
            g.setColor(GOLD);
            g.drawString("Memory Fragment - " + selected.theme(), d.x + 16, d.y + 166);
            g.setFont(new Font("Arial", Font.ITALIC, 13));
            g.setColor(TEXT);
            drawWrapped(g, selected.memory(), d.x + 16, d.y + 190, d.width - 32, 17, 4);
        } else {
            g.setFont(new Font("Arial", Font.BOLD, 14));
            g.setColor(new Color(190, 207, 235));
            g.drawString("???", d.x + 16, d.y + 166);
            g.setFont(new Font("Arial", Font.ITALIC, 13));
            g.setColor(TEXT);
            drawWrapped(g, "A distant memory. Complete the mission on " + selected.displayName()
                    + " to recover this piece.", d.x + 16, d.y + 190, d.width - 32, 17, 3);
        }
    }

    /** Draws an image scaled to fill the box, cropping the overflow evenly (caller sets the clip). */
    private void drawCover(Graphics2D g, BufferedImage img, int x, int y, int w, int h) {
        double scale = Math.max(w / (double) img.getWidth(), h / (double) img.getHeight());
        int dw = (int) Math.ceil(img.getWidth() * scale);
        int dh = (int) Math.ceil(img.getHeight() * scale);
        g.drawImage(img, x + (w - dw) / 2, y + (h - dh) / 2, dw, dh, null);
    }

    private void drawLock(Graphics2D g, int cx, int cy) {
        // A soft light disc behind the lock so it stays visible on dark pieces.
        g.setColor(new Color(120, 150, 210, 45));
        g.fillOval(cx - 26, cy - 22, 52, 52);
        g.setColor(new Color(225, 235, 252));
        g.setStroke(new BasicStroke(3.5f));
        g.drawArc(cx - 9, cy - 16, 18, 26, 0, 180);
        g.setColor(new Color(170, 188, 222));
        g.fillRoundRect(cx - 14, cy - 2, 28, 22, 6, 6);
        g.setColor(new Color(40, 52, 88));
        g.fillOval(cx - 3, cy + 5, 6, 6);
        g.fillRect(cx - 1, cy + 9, 2, 6);
    }

    private void drawAstronaut(Graphics2D g, int x, int y, double scale, boolean happy) {
        Graphics2D a = (Graphics2D) g.create();
        a.translate(x, y);
        a.scale(scale, scale);
        a.setColor(new Color(115, 205, 255, 100));
        a.fillOval(4, 6, 90, 88);
        a.setPaint(new GradientPaint(26, 45, new Color(255, 255, 255), 75, 96, new Color(75, 147, 244)));
        a.fillRoundRect(24, 48, 52, 48, 20, 20);
        a.setColor(new Color(30, 81, 173));
        a.fillRoundRect(13, 59, 17, 31, 8, 8);
        a.fillRoundRect(70, 59, 17, 31, 8, 8);
        a.setColor(new Color(220, 238, 255));
        a.fillOval(15, 5, 72, 67);
        a.setPaint(new GradientPaint(24, 24, new Color(33, 75, 150), 75, 57, new Color(9, 20, 60)));
        a.fillOval(24, 15, 54, 48);
        a.setColor(new Color(160, 228, 255, 160));
        a.fillOval(32, 21, 17, 8);
        a.setColor(Color.WHITE);
        a.fillOval(43, 30, 5, 7);
        a.fillOval(60, 30, 5, 7);
        a.setColor(new Color(20, 32, 70));
        a.fillOval(45, 32, 2, 3);
        a.fillOval(62, 32, 2, 3);
        a.setColor(new Color(246, 139, 154));
        a.fillOval(38, 42, 10, 5);
        a.fillOval(61, 42, 10, 5);
        a.setColor(new Color(145, 55, 74));
        if (happy) a.drawArc(49, 38, 13, 12, 200, 140);
        else a.drawLine(51, 45, 60, 45);
        a.setColor(CYAN);
        a.fillOval(30, 75, 12, 12);
        a.dispose();
    }

    private void panel(Graphics2D g, int x, int y, int w, int h, Color fill, Color edge) {
        g.setColor(fill);
        g.fillRoundRect(x, y, w, h, 20, 20);
        g.setStroke(new BasicStroke(2f));
        g.setColor(edge);
        g.drawRoundRect(x, y, w, h, 20, 20);
    }

    private void drawWrapped(Graphics2D g, String text, int x, int y, int maxWidth, int lineHeight, int maxLines) {
        FontMetrics metrics = g.getFontMetrics();
        StringBuilder line = new StringBuilder();
        int lines = 0;
        for (String word : text.split("\\s+")) {
            String next = line.length() == 0 ? word : line + " " + word;
            if (metrics.stringWidth(next) > maxWidth && line.length() > 0) {
                g.drawString(line.toString(), x, y + lines * lineHeight);
                lines++;
                if (lines >= maxLines) return;
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(next);
            }
        }
        if (line.length() > 0 && lines < maxLines) g.drawString(line.toString(), x, y + lines * lineHeight);
    }

    private void drawCentered(Graphics2D g, String text, int centerX, int baseline) {
        g.drawString(text, centerX - g.getFontMetrics().stringWidth(text) / 2, baseline);
    }
}
