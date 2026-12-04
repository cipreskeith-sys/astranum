import astranum.story.VoiceService;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;

/** The AUDIO screen: sound on/off, separate MUSIC and EFFECTS volume, and a test sound. Saved automatically. */
final class AudioSettingsScreen {
    private static final int ON = 0, MUSIC = 1, SFX = 2, TEST = 3, BACK = 4, ROWS = 5;
    private static final Rectangle PANEL = new Rectangle(210, 130, 680, 430);
    private static final int BAR_X = 420, BAR_W = 330;

    private final ASTRANUM game;
    private int row;

    AudioSettingsScreen(ASTRANUM game) { this.game = game; }

    void open() { row = 0; }

    // ---------------- layout ----------------
    private static Rectangle toggleRect()     { return new Rectangle(BAR_X, 176, BAR_W, 48); }
    private static Rectangle testRect()       { return new Rectangle(BAR_X, 424, BAR_W, 44); }
    private static Rectangle backRect()       { return new Rectangle(BAR_X, 500, BAR_W, 44); }
    private static int rowTop(int r)          { return r == MUSIC ? 262 : 342; }
    private static Rectangle barRect(int r)   { return new Rectangle(BAR_X, rowTop(r), BAR_W, 44); }
    private static Rectangle minusRect(int r) { return new Rectangle(340, rowTop(r), 56, 44); }
    private static Rectangle plusRect(int r)  { return new Rectangle(764, rowTop(r), 56, 44); }

    private static int level(int r) { return r == MUSIC ? SoundFX.getMusicLevel() : SoundFX.getSfxLevel(); }

    private static void setLevel(int r, int v) {
        if (r == MUSIC) SoundFX.setMusicLevel(v);
        else SoundFX.setSfxLevel(v);
    }

    // ---------------- input ----------------
    void key(int k) {
        if (k == KeyEvent.VK_ESCAPE || k == KeyEvent.VK_BACK_SPACE) { back(); return; }
        if (k == KeyEvent.VK_UP || k == KeyEvent.VK_W) row = (row + ROWS - 1) % ROWS;
        else if (k == KeyEvent.VK_DOWN || k == KeyEvent.VK_S) row = (row + 1) % ROWS;
        else if (k == KeyEvent.VK_LEFT || k == KeyEvent.VK_A) adjust(-1);
        else if (k == KeyEvent.VK_RIGHT || k == KeyEvent.VK_D) adjust(1);
        else if (k == KeyEvent.VK_ENTER || k == KeyEvent.VK_SPACE) activate();
        else return;
        SoundFX.play(SoundFX.click);
    }

    void click(Point p) {
        if (toggleRect().contains(p)) { row = ON; toggle(); return; }
        if (testRect().contains(p))   { row = TEST; test(); return; }
        if (backRect().contains(p))   { back(); return; }
        for (int r : new int[]{MUSIC, SFX}) {
            if (minusRect(r).contains(p)) { row = r; setLevel(r, level(r) - 1); SoundFX.play(SoundFX.click); return; }
            if (plusRect(r).contains(p))  { row = r; setLevel(r, level(r) + 1); SoundFX.play(SoundFX.click); return; }
            if (barRect(r).contains(p)) {
                row = r;
                setLevel(r, (int) Math.round((p.x - BAR_X) / (double) BAR_W * 10));
                SoundFX.play(SoundFX.click);
                return;
            }
        }
    }

    private void adjust(int d) {
        if (row == MUSIC) setLevel(MUSIC, level(MUSIC) + d);
        else if (row == SFX) setLevel(SFX, level(SFX) + d);
    }

    private void activate() {
        switch (row) {
            case ON:   toggle(); break;
            case TEST: test(); break;
            case BACK: back(); break;
            default:   break;
        }
    }

    private void toggle() {
        boolean on = !SoundFX.isEnabled();
        SoundFX.setEnabled(on);
        VoiceService.setEnabled(on);
        game.soundBtn.setText("SOUND: " + (on ? "ON" : "OFF"));
        if (on) SoundFX.play(SoundFX.select);
    }

    private void test() { SoundFX.play(SoundFX.select); }

    private void back() {
        game.state = ASTRANUM.State.MENU;
        game.menuIndex = 4;
        SoundFX.play(SoundFX.click);
    }

    // ---------------- drawing ----------------
    void draw(Graphics2D g) {
        int GW = ASTRANUM.GW, GH = ASTRANUM.GH;
        g.setColor(new Color(0, 0, 20, 215));
        g.fillRect(0, 0, GW, GH);

        g.setFont(new Font("Arial", Font.BOLD, 38));
        g.setColor(new Color(0, 190, 255, 60));
        center(g, "AUDIO", GW / 2 + 2, 82);
        g.setColor(new Color(110, 240, 255));
        center(g, "AUDIO", GW / 2, 80);

        RoundRectangle2D panel = new RoundRectangle2D.Double(PANEL.x, PANEL.y, PANEL.width, PANEL.height, 24, 24);
        g.setPaint(new GradientPaint(0, PANEL.y, new Color(12, 24, 70, 235), 0, PANEL.y + PANEL.height, new Color(6, 12, 42, 240)));
        g.fill(panel);
        g.setColor(new Color(60, 190, 255, 170));
        g.setStroke(new BasicStroke(2f));
        g.draw(panel);
        g.setStroke(new BasicStroke(1f));

        boolean on = SoundFX.isEnabled();
        label(g, "SOUND", 262, 205, row == ON);
        button(g, toggleRect(), on ? "SOUND: ON" : "SOUND: OFF", row == ON, on);

        volumeRow(g, MUSIC, "MUSIC", new Color(70, 220, 255));
        volumeRow(g, SFX, "EFFECTS", new Color(255, 215, 60));

        button(g, testRect(), "PLAY TEST SOUND", row == TEST, true);
        button(g, backRect(), "BACK", row == BACK, true);

        g.setFont(new Font("Arial", Font.PLAIN, 13));
        g.setColor(new Color(185, 210, 245));
        center(g, "Up / Down to choose, Left / Right to adjust. Settings save automatically.", GW / 2, 556);
    }

    private void volumeRow(Graphics2D g, int r, String name, Color fill) {
        int lv = level(r), top = rowTop(r);
        label(g, name, 262, top + 27, row == r);
        button(g, minusRect(r), "-", false, true);
        button(g, plusRect(r), "+", false, true);
        for (int i = 0; i < 10; i++) {
            g.setColor(i < lv ? fill : new Color(40, 60, 110, 200));
            g.fill(new RoundRectangle2D.Double(BAR_X + i * 33, top + 12, 30, 20, 6, 6));
        }
        g.setFont(new Font("Arial", Font.BOLD, 14));
        g.setColor(Color.WHITE);
        g.drawString(lv + " / 10", 826, top + 27);
    }

    private static void label(Graphics2D g, String text, int x, int y, boolean selected) {
        g.setFont(new Font("Arial", Font.BOLD, 14));
        g.setColor(selected ? new Color(255, 215, 60) : new Color(150, 210, 255));
        g.drawString(text, x, y);
    }

    private static void button(Graphics2D g, Rectangle r, String text, boolean sel, boolean en) {
        g.setPaint(new GradientPaint(r.x, r.y, sel ? new Color(0, 160, 215) : new Color(28, 34, 80),
                r.x, r.y + r.height, sel ? new Color(0, 80, 150) : new Color(14, 14, 45)));
        g.fillRoundRect(r.x, r.y, r.width, r.height, 20, 20);
        g.setStroke(new BasicStroke(sel ? 2.6f : 1.4f));
        g.setColor(sel ? Color.CYAN : new Color(90, 110, 180));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 20, 20);
        g.setStroke(new BasicStroke(1f));
        g.setFont(new Font("Arial", Font.BOLD, 16));
        g.setColor(en ? Color.WHITE : Color.GRAY);
        center(g, text, r.x + r.width / 2, r.y + r.height / 2 + 6);
    }

    private static void center(Graphics2D g, String s, int cx, int y) {
        g.drawString(s, cx - g.getFontMetrics().stringWidth(s) / 2, y);
    }
}
