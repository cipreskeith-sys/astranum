import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;

/** The "Customize Your Astronaut" screen: live preview on the left, category tabs on the right. */
final class CustomizeScreen {
    static final String[] TABS = {"IDENTITY", "SUIT", "HELMET", "GEAR", "ROCKET", "EFFECTS"};
    private static final int SWATCH = 1, CHIP = 2, NAME = 3;
    private static final Rectangle PREVIEW = new Rectangle(40, 122, 392, 404);
    private static final Rectangle AREA = new Rectangle(452, 178, 608, 344);
    private static final Rectangle P1TAB = new Rectangle(40, 64, 250, 44), P2TAB = new Rectangle(300, 64, 250, 44);
    private static final Rectangle RESET = new Rectangle(40, 548, 250, 46), BACK = new Rectangle(450, 548, 200, 46),
        CONFIRM = new Rectangle(760, 548, 300, 46);

    // unlock requirements (cosmetic only): S = stars, L = planet reached, G = guardians defeated
    private static final String[] R_COLOR = {null, null, null, null, "S40", "S80", "L3", "G1"};
    private static final String[] R_PATTERN = {null, null, "S20", "L2", "G1"};
    private static final String[] R_STYLE = {null, "S30", "L4", "G2"};
    private static final String[] R_ACCENT = {null, null, null, "S25", "L3", "G1"};
    private static final String[] R_HELMET = {null, "S15", "L3", "G1"};
    private static final String[] R_VISOR = {null, null, null, "S20", "L4", "G2"};
    private static final String[] R_PACK = {null, "S10", "L2", "G2"};
    private static final String[] R_ANTENNA = {null, null, "S35", "G3"};
    private static final String[] R_BADGE = {null, "S5", "L2", "L5", "G4"};
    private static final String[] R_SKIN = {null, "S25", "L3", "G2", "L6"};
    private static final String[] R_FLAME = {null, "S30", "L4", "G3"};
    private static final String[] R_TRAIL = {null, null, "S15", "S30", "L3", "L5", "G2", "G5"};
    private static final String[] R_PART = {null, "S20", "L3", "G2"};
    private static final String[] R_GLOW = {null, null, "S50", "L5"};
    private static final String[] R_AVATAR = {null, "S10", "L2", "L3", "G1", "G3"};
    private static final String[] R_SHIP = {null, null, null, null, null};   // identity marks the garage-ownership rule

    private static final class Row {
        final String label; final int kind; final Color[] colors; final String[] names, req;
        final IntSupplier get; final IntConsumer set; final IntPredicate blocked;
        Row(String label, int kind, Color[] colors, String[] names, String[] req, IntSupplier get, IntConsumer set, IntPredicate blocked) {
            this.label = label; this.kind = kind; this.colors = colors; this.names = names; this.req = req;
            this.get = get; this.set = set; this.blocked = blocked;
        }
        int count() { return kind == SWATCH ? colors.length : names == null ? 0 : names.length; }
    }
    private static final class Box { Row row; int y; final List<Rectangle> rects = new ArrayList<>(); }

    private final ASTRANUM game;
    int tab = 0;
    private Point mouse = new Point(-1, -1);
    private String note = ""; private int noteUntil = 0;
    private boolean[] ownedShips = new boolean[PlayerLook.SHIP_NAMES.length];
    private PlayerLook snap1, snap2; private Color sSuit1, sSuit2, sVisor1, sVisor2; private String sName1, sName2;

    CustomizeScreen(ASTRANUM game) { this.game = game; }

    // ---------------- open / back / reset ----------------
    void open() {
        ownedShips = game.ownedShipFlags();
        game.profileEditing = 1; tab = 0; note = "";
        snap1 = game.look1.copy(); snap2 = game.look2.copy();
        sSuit1 = game.p1Suit; sSuit2 = game.p2Suit; sVisor1 = game.p1Visor; sVisor2 = game.p2Visor;
        sName1 = game.p1Name; sName2 = game.p2Name;
    }
    void back() {
        if (snap1 != null) {
            game.look1.set(snap1); game.look2.set(snap2);
            game.p1Suit = sSuit1; game.p2Suit = sSuit2; game.p1Visor = sVisor1; game.p2Visor = sVisor2;
            game.p1Name = sName1; game.p2Name = sName2;
        }
        game.save();
        game.state = ASTRANUM.State.MODE_SELECT; game.menuIndex = 2;
        click();
    }
    void reset() {
        boolean p1 = game.profileEditing == 1;
        PlayerLook d = PlayerLook.defaults(p1 ? 1 : 2);
        d.avoidIdentity((p1 ? game.look2 : game.look1).v[PlayerLook.ID]);
        look().set(d);
        if (p1) { game.p1Suit = ASTRANUM.SUIT_COLORS[0]; game.p1Visor = ASTRANUM.VISOR_COLORS[0]; }
        else    { game.p2Suit = ASTRANUM.SUIT_COLORS[1]; game.p2Visor = ASTRANUM.VISOR_COLORS[1]; }
        setNote("CUSTOMIZATION RESET");
        click();
    }
    void nextTab(int d) { tab = (tab + d + TABS.length) % TABS.length; click(); }
    private void click() { SoundFX.play(SoundFX.click); }
    private void setNote(String s) { note = s; noteUntil = game.frameCount + 120; }

    // ---------------- data helpers ----------------
    private PlayerLook look() { return game.profileEditing == 1 ? game.look1 : game.look2; }
    private PlayerLook other() { return game.profileEditing == 1 ? game.look2 : game.look1; }
    private String name(int p) { return p == 1 ? game.p1Name : game.p2Name; }
    private Color suit() { return game.profileEditing == 1 ? game.p1Suit : game.p2Suit; }
    private Color visor() { return game.profileEditing == 1 ? game.p1Visor : game.p2Visor; }

    private PlayerLook.Stats stats() {
        PlayerLook.Stats s = new PlayerLook.Stats();
        s.stars = game.account != null ? game.account.getTotalStars() + Math.max(0, game.starsCollected - game.starsReported) : game.starsCollected;
        s.level = game.unlockedLevel; s.guardians = game.guardiansDefeated;
        return s;
    }
    private boolean locked(Row r, int idx) {
        if (r.req == R_SHIP) return !ownedShips[idx];
        return r.req != null && !PlayerLook.unlocked(r.req[idx], stats());
    }
    private String lockTip(Row r, int i) {
        return r.req == R_SHIP ? "BUY THIS SHIP IN THE GARAGE FIRST" : "LOCKED  -  " + PlayerLook.lockText(r.req[i]);
    }
    private static int indexOf(Color[] a, Color c) { for (int i = 0; i < a.length; i++) if (a[i].equals(c)) return i; return -1; }

    private Row lookSw(String label, int idx, Color[] c, String[] req) {
        PlayerLook L = look(); return new Row(label, SWATCH, c, null, req, () -> L.v[idx], x -> L.v[idx] = x, null);
    }
    private Row lookCh(String label, int idx, String[] names, String[] req) {
        PlayerLook L = look(); return new Row(label, CHIP, null, names, req, () -> L.v[idx], x -> L.v[idx] = x, null);
    }
    private Row visorRow(String label) {
        boolean p1 = game.profileEditing == 1;
        return new Row(label, SWATCH, ASTRANUM.VISOR_COLORS, null, R_VISOR, () -> indexOf(ASTRANUM.VISOR_COLORS, visor()),
            x -> { if (p1) game.p1Visor = ASTRANUM.VISOR_COLORS[x]; else game.p2Visor = ASTRANUM.VISOR_COLORS[x]; }, null);
    }
    private Row shipRow() {
        PlayerLook L = look();
        return new Row("SHIP CHOICE", CHIP, null, PlayerLook.SHIP_NAMES, R_SHIP,
            () -> L.v[PlayerLook.SHIP], x -> L.v[PlayerLook.SHIP] = x, null);
    }
    private Row suitRow() {
        boolean p1 = game.profileEditing == 1;
        return new Row("SUIT COLOR", SWATCH, ASTRANUM.SUIT_COLORS, null, R_COLOR, () -> indexOf(ASTRANUM.SUIT_COLORS, suit()),
            x -> { if (p1) game.p1Suit = ASTRANUM.SUIT_COLORS[x]; else game.p2Suit = ASTRANUM.SUIT_COLORS[x]; }, null);
    }

    private Row[] rows() {
        PlayerLook L = look(), O = other();
        switch (tab) {
            case 0: return new Row[]{
                new Row("ASTRONAUT NAME", NAME, null, null, null, () -> 0, x -> {}, null),
                lookCh("AVATAR", PlayerLook.AVATAR, PlayerLook.AVATARS, R_AVATAR),
                new Row("PLAYER COLOR", SWATCH, PlayerLook.IDENTITY, null, null, () -> L.v[PlayerLook.ID], x -> L.v[PlayerLook.ID] = x,
                    x -> O.v[PlayerLook.ID] == x)};
            case 1: return new Row[]{ suitRow(),
                lookCh("SUIT PATTERN", PlayerLook.PATTERN, PlayerLook.PATTERNS, R_PATTERN),
                lookCh("SUIT STYLE", PlayerLook.SUIT_STYLE, PlayerLook.SUIT_STYLES, R_STYLE),
                lookSw("ACCENT COLOR", PlayerLook.ACCENT, PlayerLook.ACCENTS, R_ACCENT)};
            case 2: return new Row[]{
                lookCh("HELMET STYLE", PlayerLook.HELMET, PlayerLook.HELMETS, R_HELMET),
                lookSw("HELMET COLOR", PlayerLook.HELMET_COL, ASTRANUM.SUIT_COLORS, R_COLOR),
                visorRow("VISOR COLOR")};
            case 3: return new Row[]{
                lookCh("BACKPACK", PlayerLook.BACKPACK, PlayerLook.BACKPACKS, R_PACK),
                lookCh("ANTENNA", PlayerLook.ANTENNA, PlayerLook.ANTENNAS, R_ANTENNA),
                lookCh("BADGE", PlayerLook.BADGE, PlayerLook.BADGES, R_BADGE)};
            case 4: {
                ArrayList<Row> l = new ArrayList<>();
                l.add(lookCh("ROCKET", PlayerLook.GARAGE, PlayerLook.SHIP_MODE, null));
                l.add(shipRow());
                l.add(lookSw("ROCKET BODY COLOR", PlayerLook.BODY, ASTRANUM.SUIT_COLORS, R_COLOR));
                l.add(lookCh("ROCKET SKIN", PlayerLook.SKIN, PlayerLook.SKINS, R_SKIN));
                l.add(visorRow("COCKPIT GLOW"));
                return l.toArray(new Row[0]); }
            default: return new Row[]{
                lookCh("ENGINE FLAME", PlayerLook.FLAME, PlayerLook.FLAME_NAMES, R_FLAME),
                lookSw("TRAIL COLOR  (last = rainbow)", PlayerLook.TRAIL, PlayerLook.TRAIL_SWATCH, R_TRAIL),
                lookCh("TRAIL PARTICLES", PlayerLook.PARTICLE, PlayerLook.PARTICLES, R_PART),
                lookCh("ROCKET GLOW", PlayerLook.GLOW, PlayerLook.GLOWS, R_GLOW)};
        }
    }

    private List<Box> layout(Row[] rows) {
        List<Box> out = new ArrayList<>();
        int y = AREA.y;
        for (Row r : rows) {
            Box b = new Box(); b.row = r; b.y = y; int ly = y + 18;
            if (r.kind == NAME) { b.rects.add(new Rectangle(AREA.x, ly, 200, 32)); y += 18 + 32 + 10; }
            else {
                boolean sw = r.kind == SWATCH;
                int w = sw ? 36 : 112, h = sw ? 28 : 26, gap = sw ? 8 : 6, per = sw ? 8 : 5;
                int n = r.count();
                for (int i = 0; i < n; i++) b.rects.add(new Rectangle(AREA.x + (i % per) * (w + gap), ly + (i / per) * (h + gap), w, h));
                y += 18 + ((n + per - 1) / per) * (h + gap) + 2;
            }
            out.add(b);
        }
        return out;
    }

    // ---------------- input ----------------
    void hover(Point p) { mouse = p; }
    void mouse(Point p) {
        if (CONFIRM.contains(p)) { game.closeProfile(); return; }
        if (BACK.contains(p)) { back(); return; }
        if (RESET.contains(p)) { reset(); return; }
        if (P1TAB.contains(p)) { game.profileEditing = 1; click(); return; }
        if (P2TAB.contains(p)) { game.profileEditing = 2; click(); return; }
        for (int i = 0; i < TABS.length; i++) if (tabRect(i).contains(p)) { tab = i; click(); return; }
        for (Box b : layout(rows())) {
            for (int i = 0; i < b.rects.size(); i++) {
                if (!b.rects.get(i).contains(p)) continue;
                if (b.row.kind == NAME) { game.renameCurrentPlayer(); return; }
                if (locked(b.row, i)) { setNote(lockTip(b.row, i)); SoundFX.play(SoundFX.wrong); return; }
                if (b.row.blocked != null && b.row.blocked.test(i)) { setNote("ALREADY USED BY THE OTHER PLAYER"); SoundFX.play(SoundFX.wrong); return; }
                b.row.set.accept(i); click(); return;
            }
        }
    }
    private Rectangle tabRect(int i) { return new Rectangle(452 + i * 102, 122, 98, 36); }

    // ---------------- drawing ----------------
    void draw(Graphics2D g2) {
        g2.setPaint(new GradientPaint(0, 0, new Color(3, 8, 36, 222), 0, ASTRANUM.GH, new Color(10, 14, 56, 232)));
        g2.fillRect(0, 0, ASTRANUM.GW, ASTRANUM.GH);
        g2.setFont(new Font("Arial", Font.BOLD, 34));
        String t = "CUSTOMIZE YOUR ASTRONAUT";
        int tx = (ASTRANUM.GW - g2.getFontMetrics().stringWidth(t)) / 2;
        g2.setColor(new Color(0, 190, 255, 70)); g2.drawString(t, tx + 2, 49);
        g2.setColor(new Color(110, 235, 255)); g2.drawString(t, tx, 47);

        playerTab(g2, P1TAB, 1); playerTab(g2, P2TAB, 2);
        preview(g2);

        for (int i = 0; i < TABS.length; i++) categoryTab(g2, tabRect(i), TABS[i], i == tab);
        g2.setPaint(new GradientPaint(0, 162, new Color(12, 24, 78, 230), 0, 526, new Color(6, 12, 44, 235)));
        g2.fillRoundRect(452, 162, 608, 364, 22, 22);
        g2.setColor(new Color(60, 190, 255, 150)); g2.setStroke(new BasicStroke(2f));
        g2.drawRoundRect(452, 162, 608, 364, 22, 22); g2.setStroke(new BasicStroke(1f));

        String tip = null; Color tipColor = new Color(255, 215, 90);
        for (Box b : layout(rows())) {
            g2.setFont(new Font("Arial", Font.BOLD, 14)); g2.setColor(new Color(150, 215, 255));
            g2.drawString(b.row.label, AREA.x, b.y + 14);
            for (int i = 0; i < b.rects.size(); i++) {
                Rectangle r = b.rects.get(i);
                boolean hov = r.contains(mouse), lock = b.row.kind != NAME && locked(b.row, i);
                boolean blocked = b.row.blocked != null && b.row.blocked.test(i);
                boolean sel = b.row.kind != NAME && b.row.get.getAsInt() == i;
                if (b.row.kind == NAME) nameButton(g2, r, hov);
                else if (b.row.kind == SWATCH) swatch(g2, r, b.row.colors[i], sel, hov, lock, blocked);
                else chip(g2, r, b.row.names[i], sel, hov, lock);
                if (hov && lock) tip = lockTip(b.row, i);
                else if (hov && blocked) { tip = "ALREADY USED BY THE OTHER PLAYER"; tipColor = new Color(255, 140, 140); }
            }
        }
        if (tip == null && game.frameCount < noteUntil) tip = note;
        if (tip == null) { tip = "Cosmetics only - they never change speed, hitbox or damage.  Unlock more by playing."; tipColor = new Color(150, 180, 225); }
        g2.setFont(new Font("Arial", Font.BOLD, 13)); g2.setColor(tipColor);
        g2.drawString(tip, 470, 513);

        button(g2, RESET, "RESET CUSTOMIZATION", 0);
        button(g2, BACK, "BACK", 1);
        button(g2, CONFIRM, "CONFIRM & CONTINUE", 2);
    }

    private void playerTab(Graphics2D g2, Rectangle r, int p) {
        PlayerLook L = p == 1 ? game.look1 : game.look2;
        boolean sel = game.profileEditing == p;
        Color id = L.id();
        g2.setPaint(new GradientPaint(r.x, r.y, sel ? new Color(20, 60, 140) : new Color(18, 24, 64), r.x, r.y + r.height, sel ? new Color(8, 24, 80) : new Color(10, 12, 40)));
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 22, 22);
        if (sel) { g2.setColor(PlayerLook.alpha(id, 60)); g2.setStroke(new BasicStroke(7f)); g2.drawRoundRect(r.x, r.y, r.width, r.height, 22, 22); }
        g2.setColor(sel ? id : new Color(80, 100, 170)); g2.setStroke(new BasicStroke(sel ? 2.6f : 1.5f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 22, 22); g2.setStroke(new BasicStroke(1f));
        L.drawAvatar(g2, r.x + 28, r.y + r.height / 2.0, 16, p == 1 ? game.p1Visor : game.p2Visor);
        g2.setFont(new Font("Arial", Font.BOLD, 16)); g2.setColor(Color.WHITE);
        g2.drawString(HudRenderer.fit(g2, name(p), r.width - 100), r.x + 52, r.y + r.height / 2 + 6);
        g2.setColor(sel ? id : new Color(70, 85, 140));
        g2.fillRoundRect(r.x + r.width - 40, r.y + 12, 30, 20, 12, 12);
        g2.setColor(new Color(5, 10, 40)); g2.setFont(new Font("Arial", Font.BOLD, 12));
        g2.drawString("P" + p, r.x + r.width - 33, r.y + 27);
    }

    private void categoryTab(Graphics2D g2, Rectangle r, String text, boolean sel) {
        g2.setPaint(new GradientPaint(r.x, r.y, sel ? new Color(0, 150, 215) : new Color(20, 28, 74), r.x, r.y + r.height, sel ? new Color(0, 80, 160) : new Color(10, 14, 44)));
        g2.fillRoundRect(r.x, r.y, r.width, r.height + 10, 16, 16);
        g2.setColor(sel ? new Color(110, 235, 255) : new Color(70, 100, 175)); g2.setStroke(new BasicStroke(sel ? 2.4f : 1.4f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height + 10, 16, 16); g2.setStroke(new BasicStroke(1f));
        g2.setFont(new Font("Arial", Font.BOLD, 13)); g2.setColor(sel ? Color.WHITE : new Color(170, 195, 235));
        g2.drawString(text, r.x + (r.width - g2.getFontMetrics().stringWidth(text)) / 2, r.y + 23);
    }

    private void swatch(Graphics2D g2, Rectangle r, Color c, boolean sel, boolean hov, boolean lock, boolean blocked) {
        g2.setColor(c); g2.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        if (lock || blocked) { g2.setColor(new Color(4, 8, 30, 175)); g2.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12); }
        g2.setColor(sel ? Color.WHITE : hov ? new Color(150, 230, 255) : new Color(255, 255, 255, 90));
        g2.setStroke(new BasicStroke(sel ? 3.5f : 1.6f)); g2.drawRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        g2.setStroke(new BasicStroke(1f));
        if (sel) { g2.setColor(new Color(10, 20, 50)); g2.setStroke(new BasicStroke(3f)); int cx = r.x + r.width / 2, cy = r.y + r.height / 2;
            g2.drawLine(cx - 7, cy, cx - 2, cy + 6); g2.drawLine(cx - 2, cy + 6, cx + 8, cy - 6); g2.setStroke(new BasicStroke(1f)); }
        if (lock) padlock(g2, r.x + r.width / 2, r.y + r.height / 2);
        if (blocked && !lock) { g2.setColor(new Color(255, 120, 120)); g2.setStroke(new BasicStroke(3f));
            g2.drawLine(r.x + 10, r.y + 10, r.x + r.width - 10, r.y + r.height - 10); g2.setStroke(new BasicStroke(1f)); }
    }

    private void chip(Graphics2D g2, Rectangle r, String text, boolean sel, boolean hov, boolean lock) {
        g2.setPaint(new GradientPaint(r.x, r.y, sel ? new Color(0, 150, 215) : new Color(24, 34, 86), r.x, r.y + r.height, sel ? new Color(0, 85, 165) : new Color(12, 16, 50)));
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 14, 14);
        g2.setColor(sel ? new Color(130, 240, 255) : hov ? new Color(120, 200, 255) : new Color(70, 100, 175));
        g2.setStroke(new BasicStroke(sel ? 2.4f : 1.4f)); g2.drawRoundRect(r.x, r.y, r.width, r.height, 14, 14); g2.setStroke(new BasicStroke(1f));
        g2.setFont(new Font("Arial", Font.BOLD, 11));
        g2.setColor(lock ? new Color(120, 135, 170) : Color.WHITE);
        String s = HudRenderer.fit(g2, text, r.width - 44);
        g2.drawString(s, r.x + 10, r.y + 18);
        if (lock) padlock(g2, r.x + r.width - 16, r.y + r.height / 2);
        else if (sel) { g2.setColor(Color.WHITE); g2.setStroke(new BasicStroke(2.2f)); int cx = r.x + r.width - 16, cy = r.y + r.height / 2;
            g2.drawLine(cx - 5, cy, cx - 1, cy + 4); g2.drawLine(cx - 1, cy + 4, cx + 6, cy - 5); g2.setStroke(new BasicStroke(1f)); }
    }

    private void padlock(Graphics2D g2, int cx, int cy) {
        g2.setColor(new Color(235, 240, 255)); g2.fillRoundRect(cx - 6, cy - 2, 12, 10, 3, 3);
        g2.setStroke(new BasicStroke(2f)); g2.drawArc(cx - 4, cy - 9, 8, 10, 0, 180); g2.setStroke(new BasicStroke(1f));
    }

    private void nameButton(Graphics2D g2, Rectangle r, boolean hov) {
        g2.setPaint(new GradientPaint(r.x, r.y, new Color(0, 150, 210), r.x, r.y + r.height, new Color(0, 75, 150)));
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 20, 20);
        g2.setColor(hov ? Color.WHITE : new Color(255, 230, 90)); g2.setStroke(new BasicStroke(2.4f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 20, 20); g2.setStroke(new BasicStroke(1f));
        g2.setFont(new Font("Arial", Font.BOLD, 17)); g2.setColor(Color.WHITE);
        String s = "CHANGE NAME";
        g2.drawString(s, r.x + (r.width - g2.getFontMetrics().stringWidth(s)) / 2, r.y + 25);
        g2.setFont(new Font("Arial", Font.BOLD, 18)); g2.setColor(look().id());
        g2.drawString(HudRenderer.fit(g2, name(game.profileEditing), 330), r.x + r.width + 18, r.y + 25);
    }

    private void button(Graphics2D g2, Rectangle r, String text, int style) {
        Color a = style == 2 ? new Color(0, 175, 235) : new Color(26, 34, 86), b = style == 2 ? new Color(0, 90, 175) : new Color(12, 14, 46);
        Color edge = style == 2 ? new Color(90, 235, 255) : style == 0 ? new Color(255, 130, 130) : new Color(90, 130, 220);
        if (r.contains(mouse)) edge = Color.WHITE;
        if (style == 2) { g2.setColor(new Color(0, 200, 255, 55)); g2.fillRoundRect(r.x - 4, r.y - 4, r.width + 8, r.height + 8, 34, 34); }
        g2.setPaint(new GradientPaint(r.x, r.y, a, r.x, r.y + r.height, b));
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 26, 26);
        g2.setColor(edge); g2.setStroke(new BasicStroke(style == 2 ? 3f : 1.8f)); g2.drawRoundRect(r.x, r.y, r.width, r.height, 26, 26);
        g2.setStroke(new BasicStroke(1f));
        g2.setFont(new Font("Arial", Font.BOLD, 17)); g2.setColor(Color.WHITE);
        g2.drawString(text, r.x + (r.width - g2.getFontMetrics().stringWidth(text)) / 2, r.y + 29);
    }

    private void preview(Graphics2D g2) {
        Rectangle R = PREVIEW;
        PlayerLook L = look(); Color id = L.id();
        int p = game.profileEditing;
        g2.setPaint(new RadialGradientPaint(new Point2D.Float(R.x + R.width / 2f, R.y + R.height * 0.45f), R.width * 0.75f, new float[]{0f, 1f},
            new Color[]{new Color(28, 48, 118, 240), new Color(5, 10, 38, 245)}));
        g2.fillRoundRect(R.x, R.y, R.width, R.height, 26, 26);
        g2.setColor(PlayerLook.alpha(id, 50)); g2.setStroke(new BasicStroke(7f)); g2.drawRoundRect(R.x, R.y, R.width, R.height, 26, 26);
        g2.setColor(PlayerLook.alpha(id, 235)); g2.setStroke(new BasicStroke(2.4f)); g2.drawRoundRect(R.x, R.y, R.width, R.height, 26, 26);
        g2.setStroke(new BasicStroke(1f));

        L.drawAvatar(g2, R.x + 40, R.y + 40, 24, visor());
        g2.setFont(new Font("Arial", Font.BOLD, 22)); g2.setColor(Color.WHITE);
        g2.drawString(HudRenderer.fit(g2, name(p), R.width - 72 - 70), R.x + 76, R.y + 40);
        g2.setFont(new Font("Arial", Font.PLAIN, 12)); g2.setColor(id);
        g2.drawString("PLAYER COLOR: " + PlayerLook.IDENTITY_NAMES[L.v[PlayerLook.ID]], R.x + 76, R.y + 58);
        g2.setColor(id); g2.fillRoundRect(R.x + R.width - 60, R.y + 24, 42, 28, 14, 14);
        g2.setColor(new Color(5, 10, 40)); g2.setFont(new Font("Arial", Font.BOLD, 16));
        g2.drawString("P" + p, R.x + R.width - 50, R.y + 44);

        Shape oc = g2.getClip();
        g2.clip(new RoundRectangle2D.Double(R.x + 3, R.y + 66, R.width - 6, R.height - 72, 22, 22));
        double bob = Math.sin(game.frameCount * 0.05) * 3;
        L.drawAstronaut(g2, R.x + R.width / 2.0, R.y + 168 + bob, 0.82, suit(), visor());

        double sc = 2.8, rcx = R.x + R.width / 2.0 + 16, rcy = R.y + 290 + bob * 1.5;
        AffineTransform old = g2.getTransform();
        g2.translate(rcx - 36 * sc, rcy - 21 * sc); g2.scale(sc, sc);
        L.drawGlow(g2, 0, 0, 72, 42, game.frameCount);
        SpaceshipGarage.ShipDef sd = PlayerLook.shipDef(L.v[PlayerLook.SHIP]);
        boolean garage = L.v[PlayerLook.GARAGE] == 1;
        if (garage) { g2.setTransform(old); SpaceshipGarage.drawShip(g2, sd, rcx, rcy, 72 * sc / 250.0, game.frameCount / 60.0); }
        else L.drawRocket(g2, 0, 0, visor(), game.frameCount, true);
        g2.setTransform(old);
        double rear = rcx - 36 * sc - 40;                           // trail preview behind the engine
        for (int k = 0; k < 12; k++) {
            double age = (game.frameCount * 0.6 + k * 5) % 60;
            double x = rear - age * 2.4, y = rcy + ((k % 3) - 1) * 9;
            if (x < R.x + 10) continue;
            g2.setColor(PlayerLook.alpha(L.trail(game.frameCount + k * 8), (int)(230 * (1 - age / 60))));
            PlayerLook.drawParticle(g2, L.v[PlayerLook.PARTICLE], x, y, 7, -2.5, 0);
        }
        g2.setClip(oc);

        g2.setFont(new Font("Arial", Font.BOLD, 13)); g2.setColor(new Color(200, 225, 255));
        g2.drawString("SUIT: " + PlayerLook.SUIT_STYLES[L.v[PlayerLook.SUIT_STYLE]] + " \u2022 " + PlayerLook.PATTERNS[L.v[PlayerLook.PATTERN]], R.x + 22, R.y + R.height - 36);
        String rk = garage ? sd.name : PlayerLook.SKINS[L.v[PlayerLook.SKIN]] + " SKIN";
        g2.drawString("ROCKET: " + rk + " \u2022 " + PlayerLook.FLAME_NAMES[L.v[PlayerLook.FLAME]] + " FLAME", R.x + 22, R.y + R.height - 16);
    }
}
