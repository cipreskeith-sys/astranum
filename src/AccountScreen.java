import java.awt.*;

/**
 * The MY ACCOUNT screen: profile card and stats on the left, pilot customisation on the right,
 * account controls along the bottom. Choices are previewed here and only become the account's
 * values when SAVE CHANGES is pressed.
 */
final class AccountScreen {
    static final String[] BTNS = {"EDIT DISPLAY NAME", "CHANGE PASSWORD", "DELETE ACCOUNT", "LOG OUT", "BACK", "SAVE CHANGES"};
    static final int BTN_SAVE = 5;

    private static final Rectangle CARD = new Rectangle(30, 96, 360, 428);
    private static final Rectangle PANEL = new Rectangle(410, 96, 660, 428);

    private final ASTRANUM game;
    int avatar, frame, title, theme;
    private Point mouse = new Point(-1, -1);

    AccountScreen(ASTRANUM game) { this.game = game; }

    static Rectangle btnRect(int i) { return new Rectangle(50 + i * 168, 540, 160, 42); }
    private static Rectangle avatarRect(int i) { return new Rectangle(430 + (i % 4) * 96, 132 + (i / 4) * 96, 84, 84); }
    private static Rectangle frameRect(int i)  { return new Rectangle(842 + (i % 2) * 106, 132 + (i / 2) * 84, 100, 76); }
    private static Rectangle titleRect(int i)  { return new Rectangle(430 + (i % 3) * 126, 348 + (i / 3) * 40, 118, 32); }
    private static Rectangle themeRect(int i)  { return new Rectangle(842 + (i % 3) * 44, 348 + (i / 3) * 44, 34, 34); }

    // ---------------- flow ----------------
    /** Loads the saved profile into the on-screen choices. Called every time the screen opens. */
    void open() {
        Account a = game.account;
        if (a == null) return;
        avatar = a.getAvatar(); frame = a.getFrame(); title = a.getPilotTitle(); theme = a.getTheme();
    }

    private boolean dirty(Account a) {
        return avatar != a.getAvatar() || frame != a.getFrame()
            || title != a.getPilotTitle() || theme != a.getTheme();
    }

    /** Commits the choices to the account and writes them to disk (registered players). */
    void save() {
        Account a = game.account;
        if (a == null) return;
        a.setAvatar(avatar); a.setFrame(frame); a.setPilotTitle(title); a.setTheme(theme);
        a.setSuitRGB(PilotArt.suitRGB(avatar));
        a.setVisorRGB(PilotArt.visorRGB(avatar));
        game.p1Suit = new Color(a.getSuitRGB(), true);
        game.p1Visor = new Color(a.getVisorRGB(), true);
        game.syncAccount();
        game.acctInfo = a.canSaveProgress() ? "Pilot profile saved." : "Pilot profile applied for this session.";
        SoundFX.play(SoundFX.powerup);
    }

    // ---------------- input ----------------
    void hover(Point p) {
        mouse = p;
        for (int i = 0; i < BTNS.length; i++) if (btnRect(i).contains(p)) game.menuIndex = i;
    }

    /** Returns true when the click was handled here. */
    boolean click(Point p) {
        for (int i = 0; i < PilotArt.AVATAR_COUNT; i++) if (avatarRect(i).contains(p)) { avatar = i; pick(); return true; }
        for (int i = 0; i < PilotArt.FRAME_COUNT; i++)  if (frameRect(i).contains(p))  { frame = i;  pick(); return true; }
        for (int i = 0; i < PilotArt.TITLE_COUNT; i++)  if (titleRect(i).contains(p))  { title = i;  pick(); return true; }
        for (int i = 0; i < PilotArt.THEME_COUNT; i++)  if (themeRect(i).contains(p))  { theme = i;  pick(); return true; }
        for (int i = 0; i < BTNS.length; i++) {
            if (btnRect(i).contains(p)) { game.menuIndex = i; game.activateAccountButton(i); return true; }
        }
        return false;
    }

    private static void pick() { SoundFX.play(SoundFX.click); }

    // ---------------- drawing ----------------
    void draw(Graphics2D g2) {
        Account a = game.account;
        if (a == null) return;
        g2.setColor(new Color(0, 0, 20, 205));
        g2.fillRect(0, 0, ASTRANUM.GW, ASTRANUM.GH);

        g2.setFont(new Font("Arial", Font.BOLD, 38));
        g2.setColor(new Color(0, 190, 255, 60));
        center(g2, "MY ACCOUNT", ASTRANUM.GW / 2 + 2, 62);
        g2.setColor(new Color(110, 240, 255));
        center(g2, "MY ACCOUNT", ASTRANUM.GW / 2, 60);

        Color th = PilotArt.theme(theme);
        panel(g2, CARD, th);
        drawCard(g2, a, th);
        panel(g2, PANEL, th);
        drawChoices(g2, th);

        for (int i = 0; i < BTNS.length; i++) {
            boolean enabled = i >= 3 || a.canSaveProgress();
            String label = (i == 3 && !a.canSaveProgress()) ? "EXIT GUEST SESSION" : BTNS[i];
            boolean lit = enabled && (i == game.menuIndex || (i == BTN_SAVE && dirty(a)));
            button(g2, btnRect(i), label, lit, enabled);
        }

        g2.setFont(new Font("Arial", Font.BOLD, 14));
        if (!a.canSaveProgress()) {
            g2.setColor(new Color(255, 200, 120));
            center(g2, "Guest session: changes apply now but are not saved.", ASTRANUM.GW / 2, 606);
        } else if (!game.acctInfo.isEmpty()) {
            g2.setColor(new Color(130, 255, 160));
            center(g2, game.acctInfo, ASTRANUM.GW / 2, 606);
        } else if (dirty(a)) {
            g2.setColor(new Color(255, 205, 90));
            center(g2, "Unsaved pilot changes. Press SAVE CHANGES to keep them.", ASTRANUM.GW / 2, 606);
        }
    }

    private void drawCard(Graphics2D g2, Account a, Color th) {
        PilotArt.drawPortrait(g2, avatar, frame, th, 210, 170, 62);

        // Big name: the display name (the one shown on the main menu card)
        g2.setFont(new Font("Arial", Font.BOLD, 26));
        g2.setColor(Color.WHITE);
        center(g2, HudRenderer.fit(g2, a.getDisplayName(), 320), 210, 262);

        // Small line: the login username, so the account is still identifiable
        g2.setFont(new Font("Arial", Font.PLAIN, 13));
        g2.setColor(new Color(150, 190, 230));
        String login = a.canSaveProgress() ? "@" + a.getUsername() : "GUEST SESSION";
        center(g2, HudRenderer.fit(g2, login, 320), 210, 280);

        g2.setFont(new Font("Arial", Font.BOLD, 16));
        g2.setColor(th);
        center(g2, PilotArt.TITLES[title], 210, 302);
        g2.setFont(new Font("Arial", Font.PLAIN, 12));
        g2.setColor(new Color(170, 190, 230));
        center(g2, "RANK: " + a.getRankTitle().toUpperCase(), 210, 320);
        g2.setColor(PilotArt.alpha(th, 70));
        g2.drawLine(50, 330, 370, 330);

        String[][] rows = {
            {"USERNAME", a.canSaveProgress() ? a.getUsername() : "-"},
            {"ACCOUNT TYPE", a.getRole()},
            {"MEMBER SINCE", a.canSaveProgress() ? a.getCreatedText() : "-"},
            {"LAST LOGIN", a.canSaveProgress() ? a.getLastLoginText() : "-"},
            {"BEST SCORE", "" + Math.max(game.highScore, a.getHighScore())},
            {"LEVELS UNLOCKED", Math.max(game.unlockedLevel, a.getUnlockedLevel()) + " / " + ASTRANUM.MAX_LEVEL},
            {"GAMES PLAYED", "" + a.getGamesPlayed()},
            {"STARS COLLECTED", "" + (a.getTotalStars() + Math.max(0, game.starsCollected - game.starsReported))}
        };
        for (int i = 0; i < rows.length; i++) {
            int y = 352 + i * 22;
            g2.setFont(new Font("Arial", Font.BOLD, 12));
            g2.setColor(new Color(150, 210, 255));
            g2.drawString(rows[i][0], 52, y);
            g2.setFont(new Font("Arial", Font.PLAIN, 14));
            g2.setColor(Color.WHITE);
            g2.drawString(rows[i][1], 200, y);
        }
    }

    private void drawChoices(Graphics2D g2, Color th) {
        label(g2, "CHOOSE YOUR AVATAR  -  " + PilotArt.AVATAR_NAMES[avatar], 430, 122);
        for (int i = 0; i < PilotArt.AVATAR_COUNT; i++) {
            Rectangle r = avatarRect(i);
            tile(g2, r, i == avatar, r.contains(mouse), th);
            PilotArt.drawAvatar(g2, i, r.x + r.width / 2.0, r.y + r.height / 2.0, 32);
        }

        label(g2, "PROFILE FRAME  -  " + PilotArt.FRAME_NAMES[frame], 842, 122);
        for (int i = 0; i < PilotArt.FRAME_COUNT; i++) {
            Rectangle r = frameRect(i);
            tile(g2, r, i == frame, r.contains(mouse), th);
            PilotArt.drawPortrait(g2, avatar, i, th, r.x + r.width / 2.0, r.y + r.height / 2.0, 20);
        }

        label(g2, "PILOT TITLE", 430, 340);
        for (int i = 0; i < PilotArt.TITLE_COUNT; i++) {
            Rectangle r = titleRect(i);
            chip(g2, r, PilotArt.TITLES[i], i == title, r.contains(mouse), th);
        }

        label(g2, "THEME COLOR  -  " + PilotArt.THEME_NAMES[theme], 842, 340);
        for (int i = 0; i < PilotArt.THEME_COUNT; i++) {
            Rectangle r = themeRect(i);
            boolean sel = i == theme;
            g2.setColor(PilotArt.theme(i));
            g2.fillOval(r.x, r.y, r.width, r.height);
            g2.setColor(sel ? Color.WHITE : r.contains(mouse) ? new Color(150, 220, 255) : new Color(255, 255, 255, 90));
            g2.setStroke(new BasicStroke(sel ? 3f : 1.5f));
            g2.drawOval(r.x, r.y, r.width, r.height);
            g2.setStroke(new BasicStroke(1f));
            if (sel) check(g2, r.x + r.width / 2, r.y + r.height / 2);
        }

        g2.setFont(new Font("Arial", Font.PLAIN, 13));
        g2.setColor(new Color(185, 210, 245));
        g2.drawString("Choices preview here. Press SAVE CHANGES to keep them after you exit.", 430, 462);
        g2.setColor(new Color(150, 180, 225));
        g2.drawString("Pilot looks are cosmetic only - they never change speed, hitbox or damage.", 430, 484);
    }

    // ---------------- small helpers ----------------
    private static void center(Graphics2D g2, String s, int cx, int y) {
        g2.drawString(s, cx - g2.getFontMetrics().stringWidth(s) / 2, y);
    }

    private static void label(Graphics2D g2, String s, int x, int y) {
        g2.setFont(new Font("Arial", Font.BOLD, 13));
        g2.setColor(new Color(150, 210, 255));
        g2.drawString(s, x, y);
    }

    private static void panel(Graphics2D g2, Rectangle r, Color edge) {
        g2.setPaint(new GradientPaint(r.x, r.y, new Color(12, 24, 70, 235), r.x, r.y + r.height, new Color(6, 12, 42, 240)));
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 22, 22);
        g2.setColor(PilotArt.alpha(edge, 150));
        g2.setStroke(new BasicStroke(2f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 22, 22);
        g2.setStroke(new BasicStroke(1f));
    }

    private static void tile(Graphics2D g2, Rectangle r, boolean sel, boolean hov, Color th) {
        g2.setColor(new Color(10, 18, 56, 235));
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 18, 18);
        if (sel) {
            g2.setColor(PilotArt.alpha(th, 55));
            g2.setStroke(new BasicStroke(7f));
            g2.drawRoundRect(r.x - 2, r.y - 2, r.width + 4, r.height + 4, 22, 22);
        }
        g2.setColor(sel ? th : hov ? new Color(150, 220, 255) : new Color(70, 100, 175));
        g2.setStroke(new BasicStroke(sel ? 3f : 1.5f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 18, 18);
        g2.setStroke(new BasicStroke(1f));
        if (sel) {
            g2.setColor(th);
            g2.fillOval(r.x + r.width - 20, r.y + 4, 16, 16);
            check(g2, r.x + r.width - 12, r.y + 12);
        }
    }

    private static void chip(Graphics2D g2, Rectangle r, String text, boolean sel, boolean hov, Color th) {
        g2.setColor(sel ? PilotArt.alpha(th, 140) : new Color(18, 28, 78, 230));
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 14, 14);
        g2.setColor(sel ? th : hov ? new Color(150, 220, 255) : new Color(70, 100, 175));
        g2.setStroke(new BasicStroke(sel ? 2.4f : 1.4f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 14, 14);
        g2.setStroke(new BasicStroke(1f));
        g2.setFont(new Font("Arial", Font.BOLD, 11));
        g2.setColor(sel ? Color.WHITE : new Color(190, 210, 240));
        center(g2, HudRenderer.fit(g2, text, r.width - 14), r.x + r.width / 2, r.y + 21);
    }

    private static void button(Graphics2D g2, Rectangle r, String text, boolean sel, boolean en) {
        g2.setPaint(new GradientPaint(r.x, r.y, sel ? new Color(0, 160, 215) : new Color(28, 34, 80),
                r.x, r.y + r.height, sel ? new Color(0, 80, 150) : new Color(14, 14, 45)));
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 20, 20);
        g2.setStroke(new BasicStroke(sel ? 2.6f : 1.4f));
        g2.setColor(sel ? Color.CYAN : new Color(90, 110, 180));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 20, 20);
        g2.setStroke(new BasicStroke(1f));
        g2.setFont(new Font("Arial", Font.BOLD, 12));
        g2.setColor(en ? Color.WHITE : Color.GRAY);
        center(g2, text, r.x + r.width / 2, r.y + r.height / 2 + 5);
    }

    private static void check(Graphics2D g2, int cx, int cy) {
        g2.setColor(new Color(8, 14, 40));
        g2.setStroke(new BasicStroke(2.6f));
        g2.drawLine(cx - 6, cy, cx - 2, cy + 5);
        g2.drawLine(cx - 2, cy + 5, cx + 6, cy - 5);
        g2.setStroke(new BasicStroke(1f));
    }
}
