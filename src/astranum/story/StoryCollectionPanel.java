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
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;

/** Full-screen Solo Mode story view: companion, collectible fragments, and memories. */
public class StoryCollectionPanel extends JPanel {
    private static final Color CYAN = new Color(65, 205, 255);
    private static final Color GOLD = new Color(255, 211, 55);
    private static final Color TEXT = new Color(232, 241, 255);
    private static final Color CARD = new Color(8, 24, 65, 238);
    private static final int[][] SLOT_POSITIONS = {
        {35, 327}, {170, 327}, {305, 327}, {440, 327},
        {35, 414}, {170, 414}, {305, 414}, {440, 414}
    };

    private final StoryProgress progress;
    private StoryPlanet selected = StoryPlanet.MERCURY;
    private Runnable onBack = () -> { };
    private Runnable onPlanetSelection = () -> { };
    private Runnable onGarage = () -> { };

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

    public void setOnPlanetSelection(Runnable onPlanetSelection) {
        this.onPlanetSelection = onPlanetSelection == null ? () -> { } : onPlanetSelection;
    }

    public void setOnGarage(Runnable onGarage) {
        this.onGarage = onGarage == null ? () -> { } : onGarage;
    }

    private void selectPlanet(StoryPlanet planet) {
        selected = planet;
        refresh();
    }

    public void refresh() {
        repaint();
    }

    private void handleClick(int x, int y) {
        if (y >= 270 && y <= 318 && x >= 18 && x <= 76) {
            onBack.run();
            return;
        }
        if (y >= 68 && y <= 158) {
            if (x >= 25 && x < 385) onPlanetSelection.run();
            else if (x >= 390 && x < 750) onGarage.run();
            return;
        }
        for (int i = 0; i < SLOT_POSITIONS.length; i++) {
            int sx = SLOT_POSITIONS[i][0];
            int sy = SLOT_POSITIONS[i][1];
            if (x >= sx && x <= sx + 124 && y >= sy && y <= sy + 78) {
                selectPlanet(StoryPlanet.values()[i]);
                return;
            }
        }
    }

    private Cursor cursorAt(int x, int y) {
        if ((y >= 270 && y <= 318 && x >= 18 && x <= 76)
                || (y >= 68 && y <= 158 && x < 750)) {
            return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
        }
        for (int[] pos : SLOT_POSITIONS) {
            if (x >= pos[0] && x <= pos[0] + 124 && y >= pos[1] && y <= pos[1] + 78) {
                return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
            }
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
        drawSoloCards(g);
        drawCompanionPrompt(g);
        drawCollection(g);
        drawJourneyEnding(g);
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

    private void drawSoloCards(Graphics2D g) {
        g.setFont(new Font("Arial", Font.BOLD, 18));
        drawCentered(g, "SOLO MODE", getWidth() / 2, 36);
        drawMenuCard(g, 26, 68, 350, 90, "PLANET SELECTION", "(8 PLANETS)", 0, false);
        drawMenuCard(g, 392, 68, 350, 90, "SPACESHIP GARAGE", "(UPGRADES)", 1, false);
        drawMenuCard(g, 758, 68, 316, 90, "STORY COLLECTION", "(MEMORY FRAGMENTS)", 2, true);
    }

    private void drawMenuCard(Graphics2D g, int x, int y, int w, int h,
                              String title, String subtitle, int icon, boolean selectedCard) {
        g.setPaint(new GradientPaint(x, y, selectedCard ? new Color(66, 54, 27) : new Color(12, 35, 84),
                x, y + h, new Color(5, 15, 48)));
        g.fillRoundRect(x, y, w, h, 22, 22);
        g.setStroke(new BasicStroke(selectedCard ? 3f : 2f));
        g.setColor(selectedCard ? GOLD : new Color(45, 154, 235));
        g.drawRoundRect(x + 1, y + 1, w - 2, h - 2, 22, 22);

        int cx = x + 47;
        int cy = y + h / 2;
        if (icon == 0) drawPlanetIcon(g, cx, cy);
        else if (icon == 1) drawShipIcon(g, cx, cy);
        else drawPuzzlePiece(g, cx, cy - 3, 40, 36, GOLD);

        g.setFont(new Font("Arial", Font.BOLD, 15));
        g.setColor(TEXT);
        g.drawString(title, x + 84, y + 40);
        g.setFont(new Font("Arial", Font.PLAIN, 12));
        g.setColor(new Color(195, 220, 255));
        g.drawString(subtitle, x + 84, y + 61);
    }

    private void drawCompanionPrompt(Graphics2D g) {
        drawAstronaut(g, 30, 165, 0.83, progress.isComplete());
        panel(g, 145, 169, 930, 78, new Color(5, 18, 54, 235), CYAN);
        g.setFont(new Font("Arial", Font.BOLD, 16));
        g.setColor(GOLD);
        g.drawString("ASTRONAUT", 168, 193);
        g.setFont(new Font("Arial", Font.BOLD, 15));
        g.setColor(TEXT);
        drawWrapped(g, objectiveText(progress), 168, 216, 864, 20, 2);
        g.setColor(CYAN);
        g.fillPolygon(new int[]{1040, 1050, 1060}, new int[]{220, 230, 220}, 3);
    }

    /** What the companion says right now: the next planet to explore, or the ending once all 8 are recovered. */
    public static String objectiveText(StoryProgress progress) {
        StoryPlanet next = progress.nextObjective();
        if (next == null) {
            return "We did it... All 8 memories are back. Now I remember. I'm not alone.";
        }
        return "Next objective: explore " + next.displayName() + ". Each memory brings us closer to the truth about our mission.";
    }

    private void drawCollection(Graphics2D g) {
        panel(g, 18, 258, 1064, 246, new Color(4, 12, 39, 242), new Color(25, 137, 226));
        g.setColor(CYAN);
        g.setStroke(new BasicStroke(3f));
        g.drawRoundRect(19, 259, 1062, 244, 22, 22);

        g.setFont(new Font("Arial", Font.BOLD, 22));
        g.setColor(TEXT);
        drawCentered(g, "STORY COLLECTION", 550, 291);
        g.setFont(new Font("Arial", Font.BOLD, 15));
        g.setColor(GOLD);
        g.drawString("COLLECTION PROGRESS: " + progress.count() + " / " + StoryPlanet.values().length, 692, 291);

        g.setColor(new Color(8, 32, 78));
        g.fillRoundRect(25, 302, 550, 188, 16, 16);
        g.setColor(new Color(25, 90, 160));
        g.drawRoundRect(25, 302, 550, 188, 16, 16);

        for (StoryPlanet planet : StoryPlanet.values()) {
            drawSlot(g, planet);
        }
        drawMemoryPreview(g);
    }

    private void drawSlot(Graphics2D g, StoryPlanet planet) {
        int x = SLOT_POSITIONS[planet.ordinal()][0];
        int y = SLOT_POSITIONS[planet.ordinal()][1];
        boolean collected = progress.isCollected(planet);
        boolean chosen = planet == selected;

        g.setColor(new Color(8, 18, 50, 245));
        g.fillRoundRect(x, y, 124, 78, 13, 13);
        g.setStroke(new BasicStroke(chosen ? 3f : 1.5f));
        g.setColor(chosen ? CYAN : collected ? GOLD : new Color(88, 98, 128));
        g.drawRoundRect(x + 1, y + 1, 122, 76, 13, 13);

        g.setFont(new Font("Arial", Font.BOLD, 12));
        g.setColor(collected ? GOLD : new Color(190, 207, 235));
        drawCentered(g, planet.displayName().toUpperCase(), x + 62, y + 17);
        if (collected) {
            for (int i = 3; i >= 1; i--) {
                g.setColor(new Color(255, 204, 40, 22));
                g.fillOval(x + 47 - i * 4, y + 24 - i * 4, 34 + i * 8, 34 + i * 8);
            }
            drawPuzzlePiece(g, x + 62, y + 45, 40, 32, GOLD);
        } else {
            drawPuzzlePiece(g, x + 62, y + 45, 40, 32, new Color(76, 81, 103));
            drawLock(g, x + 62, y + 46);
        }
    }

    private void drawMemoryPreview(Graphics2D g) {
        int x = 592, y = 302, w = 472, h = 188;
        g.setColor(new Color(5, 15, 48, 245));
        g.fillRoundRect(x, y, w, h, 16, 16);
        g.setStroke(new BasicStroke(2f));
        g.setColor(new Color(72, 162, 245));
        g.drawRoundRect(x + 1, y + 1, w - 2, h - 2, 16, 16);

        java.awt.image.BufferedImage art = progress.isCollected(selected) ? StoryArt.image(selected) : null;
        if (art != null) {
            java.awt.Shape oldClip = g.getClip();
            g.clip(new java.awt.geom.RoundRectangle2D.Float(x + 12, y + 12, w - 24, 94, 12, 12));
            int artW = w - 24;
            int artH = (int) Math.round(artW * art.getHeight() / (double) art.getWidth());
            g.drawImage(art, x + 12, y - 5, artW, artH, null);
            g.setClip(oldClip);
        } else {
        g.setPaint(new GradientPaint(x, y, new Color(37, 28, 121), x + w, y + 104, new Color(142, 49, 185)));
        g.fillRoundRect(x + 12, y + 12, w - 24, 94, 12, 12);
        g.setColor(new Color(78, 193, 255, 160));
        g.fillOval(x + 36, y + 30, 72, 72);
        g.setColor(new Color(255, 189, 71, 220));
        g.fillOval(x + w - 126, y + 42, 59, 59);
        for (int i = 0; i < 22; i++) {
            int sx = x + 20 + (i * 67) % (w - 40);
            int sy = y + 17 + (i * 29) % 75;
            g.setColor(new Color(235, 245, 255, 150));
            g.fillOval(sx, sy, 2, 2);
        }
        }
        drawAstronaut(g, x + 195, y + 38, 0.43, progress.isComplete());

        if (progress.isCollected(selected)) {
            g.setFont(new Font("Arial", Font.BOLD, 13));
            g.setColor(GOLD);
            g.drawString(selected.displayName() + " - " + selected.theme(), x + 16, y + 127);
            g.setFont(new Font("Arial", Font.ITALIC, 12));
            g.setColor(TEXT);
            drawWrapped(g, selected.memory(), x + 16, y + 148, w - 32, 15, 2);
        } else {
            g.setFont(new Font("Arial", Font.ITALIC, 13));
            g.setColor(TEXT);
            drawCentered(g, "A distant memory...", x + w / 2, y + 132);
            drawCentered(g, "Something important awaits.", x + w / 2, y + 153);
        }
    }

    private void drawJourneyEnding(Graphics2D g) {
        panel(g, 18, 512, 1064, 126, new Color(10, 14, 53, 242), new Color(84, 83, 211));
        g.setPaint(new GradientPaint(20, 514, new Color(61, 43, 141, 170),
                1080, 638, new Color(12, 24, 83, 220)));
        g.fillRoundRect(20, 514, 1060, 122, 18, 18);
        g.setColor(new Color(86, 82, 200, 190));
        g.drawRoundRect(20, 514, 1060, 122, 18, 18);

        drawAstronaut(g, 45, 520, 0.95, progress.isComplete());
        g.setFont(new Font("Arial", Font.BOLD, 16));
        g.setColor(GOLD);
        g.drawString("ASTRONAUT", 206, 542);
        g.setFont(new Font("Arial", Font.PLAIN, 15));
        g.setColor(TEXT);
        if (progress.isComplete()) {
            g.drawString("We did it... All 8 memories are back. Now I remember...", 206, 566);
            g.drawString("I'm not alone. You were with me all along.", 206, 588);
            g.drawString("Together, we'll find our way home.", 206, 610);
            g.setFont(new Font("Arial", Font.BOLD | Font.ITALIC, 16));
            g.setColor(GOLD);
            g.drawString("Thank you, fellow explorer!", 720, 611);
        } else {
            g.drawString("Each planet brings another piece of the mission back.", 206, 570);
            g.drawString("Keep exploring. The full story is still waiting for us.", 206, 594);
        }
    }

    private void drawPlanetIcon(Graphics2D g, int cx, int cy) {
        g.setPaint(new GradientPaint(cx - 18, cy - 18, new Color(80, 233, 255),
                cx + 18, cy + 18, new Color(35, 84, 225)));
        g.fillOval(cx - 20, cy - 20, 40, 40);
        g.setColor(new Color(86, 220, 145));
        g.fillOval(cx - 10, cy - 10, 12, 8);
        g.fillOval(cx + 2, cy + 1, 11, 10);
        g.setColor(new Color(230, 245, 255, 190));
        g.drawOval(cx - 20, cy - 20, 40, 40);
    }

    private void drawShipIcon(Graphics2D g, int cx, int cy) {
        g.setColor(new Color(0, 195, 255, 100));
        g.fillOval(cx - 25, cy - 13, 49, 26);
        g.setPaint(new GradientPaint(cx - 15, cy - 16, Color.WHITE, cx + 18, cy + 15, new Color(57, 134, 255)));
        g.fillPolygon(new int[]{cx - 23, cx + 22, cx + 7, cx - 8, cx - 26},
                new int[]{cy, cy - 4, cy + 7, cy + 14, cy + 8}, 5);
        g.setColor(new Color(42, 189, 255));
        g.fillOval(cx - 1, cy - 8, 13, 8);
    }

    private void drawPuzzlePiece(Graphics2D g, int cx, int cy, int w, int h, Color color) {
        int x = cx - w / 2;
        int y = cy - h / 2;
        Path2D.Double piece = new Path2D.Double();
        piece.moveTo(x, y + h / 4.0);
        piece.lineTo(x + w * .34, y + h / 4.0);
        piece.curveTo(x + w * .25, y - h * .08, x + w * .75, y - h * .08, x + w * .66, y + h / 4.0);
        piece.lineTo(x + w, y + h / 4.0);
        piece.lineTo(x + w, y + h * .60);
        piece.curveTo(x + w * 1.25, y + h * .52, x + w * 1.25, y + h * .98, x + w, y + h * .90);
        piece.lineTo(x + w, y + h);
        piece.lineTo(x, y + h);
        piece.closePath();
        g.setColor(color);
        g.fill(piece);
        g.setColor(new Color(255, 255, 255, 185));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(piece);
    }

    private void drawLock(Graphics2D g, int cx, int cy) {
        g.setColor(new Color(13, 20, 42, 220));
        g.fillRoundRect(cx - 10, cy - 1, 20, 15, 4, 4);
        g.setColor(new Color(188, 201, 223));
        g.setStroke(new BasicStroke(2.5f));
        g.drawArc(cx - 6, cy - 10, 12, 17, 0, 180);
        g.fillOval(cx - 1, cy + 4, 3, 3);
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
