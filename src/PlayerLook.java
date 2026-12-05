import java.awt.*;
import java.awt.geom.*;
import java.util.prefs.Preferences;

/**
 * Cosmetic-only profile for ONE player (Player 1 or Player 2).
 * Nothing in here is ever read by gameplay logic (hitboxes, speed, damage, scoring),
 * so unlockable cosmetics can never give an unfair advantage.
 * Suit color and visor color stay in ASTRANUM (p1Suit/p1Visor/p2Suit/p2Visor) so the
 * existing Account save/load keeps working unchanged.
 */
final class PlayerLook {
    // indexes into v[]
    static final int ID = 0, AVATAR = 1, PATTERN = 2, ACCENT = 3, HELMET = 4, HELMET_COL = 5, BACKPACK = 6,
        ANTENNA = 7, BADGE = 8, BODY = 9, SKIN = 10, FLAME = 11, TRAIL = 12, PARTICLE = 13, GLOW = 14,
        SUIT_STYLE = 15, GARAGE = 16, SHIP = 17, COUNT = 18;
    static final String[] KEYS = {"id","avatar","pattern","accent","helmet","helmetCol","backpack","antenna",
        "badge","body","skin","flame","trail","particle","glow","suitStyle","garage","ship"};
    static final int[] LIMIT = {6,6,5,6,4,8,4,4,5,8,5,4,8,4,4,4,2,10};

    static final Color[] IDENTITY = {
        new Color(20,205,255), new Color(255,150,60), new Color(90,230,140),
        new Color(255,110,190), new Color(185,125,255), new Color(255,220,80)};
    static final String[] IDENTITY_NAMES = {"CYAN","ORANGE","GREEN","PINK","PURPLE","GOLD"};
    static final Color[] ACCENTS = {
        new Color(20,205,255), new Color(255,120,60), new Color(120,255,160),
        new Color(255,90,170), new Color(170,120,255), new Color(255,215,60)};
    static final Color[][] FLAMES = {
        {new Color(255,120,30), new Color(255,235,120)}, {new Color(60,140,255), new Color(190,235,255)},
        {new Color(40,210,110), new Color(200,255,190)}, {new Color(170,80,255), new Color(240,200,255)}};
    static final Color[] TRAILS = {
        new Color(255,190,60), new Color(80,225,255), new Color(255,130,200), new Color(120,255,180),
        new Color(240,245,255), new Color(190,130,255), new Color(255,100,90), Color.WHITE /* 7 = rainbow */};
    static final Color[] TRAIL_SWATCH = {TRAILS[0],TRAILS[1],TRAILS[2],TRAILS[3],TRAILS[4],TRAILS[5],TRAILS[6],new Color(255,255,255)};

    static final String[] AVATARS = {"CLASSIC","STAR","BOLT","PLANET","MOON","HEART"};
    static final String[] PATTERNS = {"PLAIN","STRIPES","CHEVRON","DOTS","STARS"};
    static final String[] SUIT_STYLES = {"STANDARD","FLIGHT","COMMANDER","EXPLORER"};
    static final String[] HELMETS = {"ROUND","DOME","WIDE VISOR","RETRO"};
    static final String[] BACKPACKS = {"NONE","TANK","JETPACK","WINGS"};
    static final String[] ANTENNAS = {"NONE","SINGLE","TWIN","DISH"};
    static final String[] BADGES = {"NONE","STAR","PLANET","BOLT","HEART"};
    static final String[] SKINS = {"STANDARD","STRIPES","FLAME DECAL","STARS","CHECKER"};
    static final String[] SHIP_MODE = {"CUSTOM ROCKET","GARAGE SHIP"};
    static final String[] SHIP_NAMES = {"FALCON","EAGLE","RACER","DEFENDER","DRIFTER",
                                        "SPRINTER","HAWK","TITAN","AURORA","PHOENIX"};
    static SpaceshipGarage.ShipDef shipDef(int i){ return SpaceshipGarage.CATALOG.get(Math.max(0, Math.min(SHIP_NAMES.length - 1, i))); }
    static final String[] FLAME_NAMES = {"CLASSIC","PLASMA","TOXIC","VIOLET"};
    static final String[] PARTICLES = {"DOTS","SPARKS","STARS","BUBBLES"};
    static final String[] GLOWS = {"OFF","SOFT","IDENTITY","PULSE"};
    static final int[] BADGE_EMBLEM = {0, 1, 3, 2, 5};   // badge index -> emblem type

    final int[] v = new int[COUNT];

    // ---------- creation / persistence ----------
    static PlayerLook defaults(int who) {
        PlayerLook l = new PlayerLook();
        l.v[ID] = who == 1 ? 0 : 1;
        l.v[BODY] = who == 1 ? 0 : 1;
        l.v[GLOW] = 2;
        l.v[GARAGE] = who == 1 ? 1 : 0;    // P1 keeps the garage ship by default; P2 has no garage ship
        return l;
    }
    static PlayerLook load(Preferences p, String key, int who) {
        PlayerLook l = defaults(who);
        try { for (int i = 0; i < COUNT; i++) l.v[i] = p.getInt(key + "." + KEYS[i], l.v[i]); }
        catch (Exception ignored) {}
        l.clamp();
        return l;
    }
    void save(Preferences p, String key) {
        try { for (int i = 0; i < COUNT; i++) p.putInt(key + "." + KEYS[i], v[i]); }
        catch (Exception ignored) {}
    }
    void clamp() { for (int i = 0; i < COUNT; i++) v[i] = Math.max(0, Math.min(LIMIT[i] - 1, v[i])); }
    PlayerLook copy() { PlayerLook c = new PlayerLook(); System.arraycopy(v, 0, c.v, 0, COUNT); return c; }
    void set(PlayerLook o) { System.arraycopy(o.v, 0, v, 0, COUNT); }
    /** Keeps the two players' identity colors different so they are always distinguishable. */
    void avoidIdentity(int other) { if (v[ID] == other) v[ID] = (other + 1) % LIMIT[ID]; }

    // ---------- unlock rules (cosmetic only) ----------
    static final class Stats { int stars, level, guardians; }
    /** req: null = free, "S40" = 40 stars collected, "L3" = reached planet 3, "G2" = 2 guardians defeated. */
    static boolean unlocked(String req, Stats s) {
        if (req == null || req.isEmpty()) return true;
        int n = Integer.parseInt(req.substring(1));
        switch (req.charAt(0)) {
            case 'S': return s.stars >= n;
            case 'L': return s.level >= n;
            case 'G': return s.guardians >= n;
            default:  return true;
        }
    }
    static String lockText(String req) {
        int n = Integer.parseInt(req.substring(1));
        switch (req.charAt(0)) {
            case 'S': return "COLLECT " + n + " STARS";
            case 'L': return "REACH PLANET " + n;
            default:  return "DEFEAT " + n + " GUARDIAN" + (n == 1 ? "" : "S");
        }
    }

    // ---------- palette accessors ----------
    Color id()      { return IDENTITY[v[ID]]; }
    Color accent()  { return ACCENTS[v[ACCENT]]; }
    Color body()    { return ASTRANUM.SUIT_COLORS[v[BODY]]; }
    Color helmet()  { return ASTRANUM.SUIT_COLORS[v[HELMET_COL]]; }
    Color[] flame() { return FLAMES[v[FLAME]]; }
    Color trail(int t) { return v[TRAIL] == 7 ? Color.getHSBColor((Math.abs(t) % 90) / 90f, 0.75f, 1f) : TRAILS[v[TRAIL]]; }
    static Color alpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a))); }

    // ---------- in-game effects ----------
    /** Soft halo around the rocket. */
    void drawGlow(Graphics2D g, int px, int py, int w, int h, int frame) {
        int m = v[GLOW];
        if (m == 0) return;
        Color c = m == 1 ? new Color(210,235,255) : id();
        int a = m == 3 ? (int)(70 + 45 * Math.sin(frame * 0.12)) : (m == 1 ? 55 : 80);
        float r = w * 0.8f, cx = px + w / 2f, cy = py + h / 2f;
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), r, new float[]{0f, 1f},
            new Color[]{alpha(c, a), alpha(c, 0)}));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }

    /** One trail particle. Color must already be set on g. */
    static void drawParticle(Graphics2D g, int shape, double x, double y, int size, double vx, double vy) {
        int ix = (int) x, iy = (int) y;
        switch (shape) {
            case 1:
                g.setStroke(new BasicStroke(1.6f));
                g.drawLine(ix, iy, (int)(x - vx * 3), (int)(y - vy * 3));
                g.setStroke(new BasicStroke(1f));
                break;
            case 2:
                g.fillPolygon(new int[]{ix + size / 2, ix + size, ix + size / 2, ix},
                              new int[]{iy - 1, iy + size / 2, iy + size + 1, iy + size / 2}, 4);
                break;
            case 3: g.drawOval(ix, iy, size + 2, size + 2); break;
            default: g.fillOval(ix, iy, size, size);
        }
    }

    // ---------- rocket (72 x 42 design box, origin px,py) ----------
    void drawRocket(Graphics2D g, int px, int py, Color visor, int frame, boolean flameOn) {
        Color hull = body(), acc = accent();
        if (flameOn) {
            Color[] fc = flame();
            int len = 12 + (int)(5 + 5 * Math.sin(frame * 0.8));
            g.setColor(fc[0]);
            g.fillPolygon(new int[]{px + 8, px - len, px + 12}, new int[]{py + 14, py + 21, py + 28}, 3);
            g.setColor(fc[1]);
            g.fillPolygon(new int[]{px + 9, px - len / 2, px + 13}, new int[]{py + 17, py + 21, py + 25}, 3);
        }
        Polygon body = new Polygon(new int[]{px+3, px+23, px+52, px+72, px+52, px+23},
                                   new int[]{py+21, py+11, py+14, py+21, py+28, py+31}, 6);
        g.setPaint(new GradientPaint(px, py + 10, hull.brighter(), px, py + 32, hull.darker()));
        g.fillPolygon(body);
        Shape oc = g.getClip();
        g.clip(body);
        switch (v[SKIN]) {
            case 1: g.setColor(alpha(acc, 200)); g.fillRect(px + 20, py + 10, 6, 24); g.fillRect(px + 30, py + 10, 4, 24); break;
            case 2: g.setColor(alpha(flame()[0], 230));
                    g.fillPolygon(new int[]{px + 3, px + 24, px + 24}, new int[]{py + 21, py + 12, py + 30}, 3);
                    g.setColor(alpha(flame()[1], 230));
                    g.fillPolygon(new int[]{px + 8, px + 22, px + 22}, new int[]{py + 21, py + 16, py + 26}, 3); break;
            case 3: g.setColor(new Color(255,255,255,220));
                    for (int k = 0; k < 3; k++) { int sx = px + 26 + k * 9, sy = py + 17 + (k % 2) * 8;
                        g.fillPolygon(new int[]{sx, sx + 2, sx, sx - 2}, new int[]{sy - 3, sy, sy + 3, sy}, 4); } break;
            case 4: g.setColor(alpha(acc, 170));
                    for (int i = 0; i < 5; i++) for (int j = 0; j < 3; j++)
                        if ((i + j) % 2 == 0) g.fillRect(px + 22 + i * 6, py + 12 + j * 6, 6, 6); break;
            default: break;
        }
        g.setClip(oc);
        g.setColor(new Color(35,45,75,200));
        g.drawPolygon(body);
        g.setColor(acc);
        g.setStroke(new BasicStroke(2));
        g.drawLine(px + 18, py + 21, px + 59, py + 21);
        g.setStroke(new BasicStroke(1));
        g.setColor(new Color(255,255,255,190));
        g.fillRoundRect(px + 34, py + 14, 22, 14, 10, 10);
        g.setPaint(new GradientPaint(px + 38, py + 15, visor, px + 56, py + 28, visor.darker().darker()));
        g.fillRoundRect(px + 38, py + 16, 16, 10, 8, 8);
        g.setColor(helmet());                       // the pilot's helmet shows in the cockpit
        g.fillOval(px + 42, py + 17, 8, 8);
        g.setColor(visor.brighter());
        g.fillOval(px + 46, py + 19, 4, 4);
        g.setColor(new Color(255,255,255,170));
        g.fillOval(px + 51, py + 17, 3, 2);
        g.setColor(new Color(35,45,75));
        g.fillRect(px + 8, py + 18, 7, 6);
    }

    // ---------- astronaut (bust, origin at centre, ~170 units tall at scale 1) ----------
    void drawAstronaut(Graphics2D g0, double cx, double cy, double s, Color suit, Color visor) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(cx, cy);
        g.scale(s, s);
        Color acc = accent(), hel = helmet();
        switch (v[BACKPACK]) {
            case 1: g.setColor(new Color(150,158,175)); g.fillRoundRect(-68, 6, 30, 72, 12, 12);
                    g.setColor(new Color(100,108,126)); g.fillRect(-68, 44, 30, 6); break;
            case 2: g.setColor(new Color(125,133,155)); g.fillRoundRect(-72, 4, 20, 64, 10, 10); g.fillRoundRect(-52, 12, 20, 64, 10, 10);
                    g.setColor(acc); g.fillRect(-69, 64, 14, 6); g.fillRect(-49, 72, 14, 6); break;
            case 3: g.setColor(acc);
                    g.fillPolygon(new int[]{-44, -98, -90, -50}, new int[]{24, -6, 44, 52}, 4);
                    g.fillPolygon(new int[]{44, 98, 90, 50}, new int[]{24, -6, 44, 52}, 4);
                    g.setColor(new Color(0,0,0,60)); g.drawLine(-44, 30, -92, 8); g.drawLine(44, 30, 92, 8); break;
            default: break;
        }
        RoundRectangle2D torso = new RoundRectangle2D.Double(-46, 14, 92, 84, 40, 40);
        g.setPaint(new GradientPaint(0, 14, suit.brighter(), 0, 98, suit.darker()));
        g.fill(torso);
        Shape oc = g.getClip();
        g.clip(torso);
        pattern(g, v[PATTERN], acc);
        if (v[SUIT_STYLE] == 3) { g.setColor(acc); g.setStroke(new BasicStroke(8f)); g.drawLine(-38, 20, 34, 94); g.setStroke(new BasicStroke(1f)); }
        g.setClip(oc);
        g.setColor(new Color(0,0,0,70)); g.setStroke(new BasicStroke(2f)); g.draw(torso); g.setStroke(new BasicStroke(1f));
        if (v[SUIT_STYLE] == 1) { g.setColor(acc); g.fillOval(-60, 18, 30, 24); g.fillOval(30, 18, 30, 24); }
        if (v[SUIT_STYLE] == 2) { g.setColor(new Color(30,40,70)); g.fillRoundRect(-20, 42, 40, 28, 8, 8);
                                  g.setColor(acc); g.fillOval(-12, 50, 8, 8); g.fillOval(4, 50, 8, 8); }
        if (BADGE_EMBLEM[v[BADGE]] != 0) { g.setColor(new Color(255,255,255,235)); emblem(g, BADGE_EMBLEM[v[BADGE]], -33, 54, 8); }
        g.setColor(acc); g.fillRoundRect(-28, 2, 56, 12, 10, 10);            // neck ring

        double hx, hy, hw, hh;
        switch (v[HELMET]) {
            case 1: hx = -42; hy = -98; hw = 84; hh = 108; break;
            case 3: hx = -48; hy = -84; hw = 96; hh = 92; break;
            default: hx = -44; hy = -84; hw = 88; hh = 90;
        }
        // antenna sits behind the helmet
        g.setColor(new Color(170,176,192)); g.setStroke(new BasicStroke(4f));
        switch (v[ANTENNA]) {
            case 1: g.drawLine(18, (int)hy + 8, 26, (int)hy - 24); g.setColor(acc); g.fillOval(20, (int)hy - 31, 12, 12); break;
            case 2: g.drawLine(-18, (int)hy + 8, -28, (int)hy - 22); g.drawLine(18, (int)hy + 8, 28, (int)hy - 22);
                    g.setColor(acc); g.fillOval(-34, (int)hy - 29, 11, 11); g.fillOval(23, (int)hy - 29, 11, 11); break;
            case 3: g.drawLine(18, (int)hy + 8, 24, (int)hy - 16); g.setColor(acc); g.fillOval(10, (int)hy - 28, 30, 12);
                    g.setColor(new Color(255,255,255,120)); g.fillOval(18, (int)hy - 26, 10, 4); break;
            default: break;
        }
        g.setStroke(new BasicStroke(1f));
        Ellipse2D helm = new Ellipse2D.Double(hx, hy, hw, hh);
        g.setPaint(new GradientPaint((float) hx, (float) hy, hel.brighter(), (float)(hx + hw), (float)(hy + hh), hel.darker()));
        g.fill(helm);
        g.setColor(new Color(0,0,0,80)); g.setStroke(new BasicStroke(2.5f)); g.draw(helm); g.setStroke(new BasicStroke(1f));
        if (v[HELMET] == 3) {
            g.setColor(new Color(60,70,100));
            for (int k = 0; k < 12; k++) { double a = k * Math.PI / 6; g.fillOval((int)(hx + hw / 2 + Math.cos(a) * (hw / 2 - 5) - 2), (int)(hy + hh / 2 + Math.sin(a) * (hh / 2 - 5) - 2), 4, 4); }
        }
        Shape vs;
        switch (v[HELMET]) {
            case 1: vs = new Ellipse2D.Double(-30, -72, 60, 56); break;
            case 2: vs = new RoundRectangle2D.Double(-40, -62, 80, 34, 34, 34); break;
            case 3: vs = new Ellipse2D.Double(-38, -72, 76, 60); break;
            default: vs = new RoundRectangle2D.Double(-32, -64, 64, 44, 40, 40);
        }
        g.setPaint(new GradientPaint(-30, -72, visor.brighter(), 30, -20, visor.darker().darker()));
        g.fill(vs);
        g.setColor(new Color(20,30,60,200)); g.setStroke(new BasicStroke(3f)); g.draw(vs); g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(255,255,255,150)); g.fillOval(-22, -56, 20, 9);
        g.dispose();
    }

    private static void pattern(Graphics2D g, int type, Color acc) {
        Color a = alpha(acc, 205);
        g.setColor(a);
        switch (type) {
            case 1: g.fillRect(-14, 14, 8, 90); g.fillRect(6, 14, 8, 90); break;
            case 2: g.setStroke(new BasicStroke(6f));
                    for (int k = 0; k < 3; k++) { Path2D p = new Path2D.Double(); p.moveTo(-46, 40 + k * 16); p.lineTo(0, 62 + k * 16); p.lineTo(46, 40 + k * 16); g.draw(p); }
                    g.setStroke(new BasicStroke(1f)); break;
            case 3: for (int i = 0; i < 5; i++) for (int j = 0; j < 4; j++) g.fillOval(-38 + i * 19, 30 + j * 18, 7, 7); break;
            case 4: int[][] pts = {{-26,40},{0,58},{26,40},{-14,80},{14,80}};
                    for (int[] p : pts) emblem(g, 1, p[0], p[1], 7); break;
            default: break;
        }
    }

    /** Small symbols: 1 star, 2 bolt, 3 planet, 4 moon, 5 heart. Uses the current color. */
    static void emblem(Graphics2D g, int type, double cx, double cy, double s) {
        switch (type) {
            case 1: { Path2D p = new Path2D.Double();
                for (int i = 0; i < 10; i++) { double r = i % 2 == 0 ? s : s * 0.42, a = -Math.PI / 2 + i * Math.PI / 5;
                    double x = cx + Math.cos(a) * r, y = cy + Math.sin(a) * r; if (i == 0) p.moveTo(x, y); else p.lineTo(x, y); }
                p.closePath(); g.fill(p); break; }
            case 2: { double[][] q = {{0.15,-1},{-0.55,0.1},{-0.05,0.1},{-0.25,1},{0.6,-0.2},{0.05,-0.2}};
                Path2D p = new Path2D.Double(); for (int i = 0; i < q.length; i++) { double x = cx + q[i][0] * s, y = cy + q[i][1] * s; if (i == 0) p.moveTo(x, y); else p.lineTo(x, y); }
                p.closePath(); g.fill(p); break; }
            case 3: { g.fill(new Ellipse2D.Double(cx - s * 0.55, cy - s * 0.55, s * 1.1, s * 1.1));
                Stroke os = g.getStroke(); g.setStroke(new BasicStroke((float) Math.max(1, s * 0.18)));
                AffineTransform t = g.getTransform(); g.rotate(-0.4, cx, cy);
                g.draw(new Ellipse2D.Double(cx - s, cy - s * 0.28, s * 2, s * 0.56));
                g.setTransform(t); g.setStroke(os); break; }
            case 4: { Area a = new Area(new Ellipse2D.Double(cx - s, cy - s, s * 2, s * 2));
                a.subtract(new Area(new Ellipse2D.Double(cx - s * 0.45, cy - s * 1.15, s * 1.8, s * 1.8))); g.fill(a); break; }
            case 5: { Path2D p = new Path2D.Double(); double x = cx - s, y = cy - s;
                p.moveTo(cx, cy + s); p.curveTo(x - s * 0.1, cy, x + s * 0.2, y - s * 0.1, cx, cy - s * 0.35);
                p.curveTo(cx + s * 0.8, y - s * 0.1, cx + s * 1.1, cy, cx, cy + s); g.fill(p); break; }
            default: break;
        }
    }

    // ---------- avatar (round portrait used in HUD panels and tabs) ----------
    void drawAvatar(Graphics2D g0, double cx, double cy, double r, Color visor) {
        Graphics2D a = (Graphics2D) g0.create();
        a.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color id = id();
        a.setPaint(new GradientPaint((float) cx, (float)(cy - r), id.brighter(), (float) cx, (float)(cy + r), id.darker().darker()));
        a.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        double hr = r * 0.74;
        Color hel = helmet();
        a.setPaint(new GradientPaint((float)(cx - hr), (float)(cy - hr), hel.brighter(), (float)(cx + hr), (float)(cy + hr), hel.darker()));
        a.fill(new Ellipse2D.Double(cx - hr, cy - hr * 0.95, hr * 2, hr * 2 * 0.95));
        a.setPaint(new GradientPaint((float)(cx - hr), (float)(cy - hr * 0.5), visor.brighter(), (float)(cx + hr), (float)(cy + hr * 0.5), visor.darker().darker()));
        a.fill(new RoundRectangle2D.Double(cx - hr * 0.68, cy - hr * 0.5, hr * 1.36, hr * 0.95, hr * 0.9, hr * 0.9));
        a.setColor(new Color(255,255,255,150));
        a.fill(new Ellipse2D.Double(cx - hr * 0.45, cy - hr * 0.4, hr * 0.5, hr * 0.2));
        if (v[AVATAR] > 0) { a.setColor(new Color(255,255,255,235)); emblem(a, v[AVATAR], cx + hr * 0.12, cy + hr * 0.12, hr * 0.3); }
        a.setColor(new Color(255,255,255,200));
        a.setStroke(new BasicStroke((float) Math.max(1.5, r * 0.09)));
        a.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        a.dispose();
    }
}
