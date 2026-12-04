import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;

/** Gameplay HUD for Solo and Co-op. Every rectangle is derived from GW so panels never overlap. */
final class HudRenderer {
    private final ASTRANUM game;
    private final int[] lastLives = {3, 3}, lastScore = {0, 0};
    private final int[] lossFrame = {-999, -999}, gainFrame = {-999, -999}, pickFrame = {-999, -999};
    private static final class Floater { int who, born, off; String text; boolean bad; }
    private final ArrayList<Floater> floaters = new ArrayList<>();

    HudRenderer(ASTRANUM game) { this.game = game; }

    // ---------------- layout ----------------
    int sideW()          { return Math.min(310, (ASTRANUM.GW - 60) * 30 / 100); }
    Rectangle p1Rect()   { return new Rectangle(10, 8, sideW(), 88); }
    Rectangle p2Rect()   { return new Rectangle(ASTRANUM.GW - 10 - sideW(), 8, sideW(), 88); }
    Rectangle centerRect() { int x = 10 + sideW() + 10; return new Rectangle(x, 8, ASTRANUM.GW - 2 * x, 88); }
    Rectangle bossRect() { Rectangle c = centerRect(); int w = Math.min(c.width, 460); return new Rectangle(c.x + (c.width - w) / 2, 104, w, 62); }

    private boolean coop() { return game.mode == ASTRANUM.Mode.COOP; }
    private PlayerLook look(int i) { return i == 0 ? game.look1 : game.look2; }
    private String name(int i) { return i == 0 ? game.p1Name : game.p2Name; }
    private Color visor(int i) { return i == 0 ? game.p1Visor : game.p2Visor; }
    private static Color alpha(Color c, int a) { return PlayerLook.alpha(c, a); }

    static String fit(Graphics2D g, String s, int maxW) {
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(s) <= maxW) return s;
        while (s.length() > 1 && fm.stringWidth(s + "\u2026") > maxW) s = s.substring(0, s.length() - 1);
        return s + "\u2026";
    }
    private static void shadow(Graphics2D g, String s, int x, int y, Color c) {
        g.setColor(new Color(0, 0, 0, 170)); g.drawString(s, x + 1, y + 1);
        g.setColor(c); g.drawString(s, x, y);
    }

    // ---------------- per-frame tracking (animations) ----------------
    void track() {
        int[] lv = {game.lives, game.lives2}, sc = {game.score, game.score2};
        boolean live = game.state == ASTRANUM.State.PLAYING;
        for (int i = 0; i < 2; i++) {
            if (live && (i == 0 || coop())) {
                if (lv[i] < lastLives[i]) { lossFrame[i] = game.frameCount; addFloater(i, "-1 HEART", true); }
                else if (lv[i] > lastLives[i]) { gainFrame[i] = game.frameCount; addFloater(i, "+1 HEART", false); }
                int d = sc[i] - lastScore[i];
                if (d > 0) { pickFrame[i] = game.frameCount; addFloater(i, "+" + d, false); }
            }
            lastLives[i] = lv[i]; lastScore[i] = sc[i];
        }
        floaters.removeIf(f -> game.frameCount - f.born > 50);
    }
    private void addFloater(int who, String text, boolean bad) {
        Floater f = new Floater(); f.who = who; f.text = text; f.bad = bad; f.born = game.frameCount;
        for (Floater o : floaters) if (o.who == who && game.frameCount - o.born < 14) f.off += 15;
        floaters.add(f);
    }

    // ---------------- main HUD ----------------
    void draw(Graphics2D g2) {
        drawPlayerPanel(g2, 0, p1Rect());
        if (coop()) drawPlayerPanel(g2, 1, p2Rect());
        drawCenter(g2);
        drawBoss(g2);
        drawPowerUps(g2);
        drawMessage(g2);
    }

    /** The account's custom astronaut shows only in Solo. Co-op and Versus keep the in-game rocket look. */
    private boolean useAccountPortrait(int i) {
        return i == 0 && game.account != null && game.mode == ASTRANUM.Mode.SOLO;
    }

    private void drawPlayerPanel(Graphics2D g2, int i, Rectangle r) {
        PlayerLook lk = look(i);
        Color id = lk.id();
        int lives = i == 0 ? game.lives : game.lives2, score = i == 0 ? game.score : game.score2;
        boolean alive = i == 0 ? game.p1Alive : game.p2Alive;
        game.hudPanel(g2, r.x, r.y, r.width, r.height);
        g2.setColor(alpha(id, 220)); g2.setStroke(new BasicStroke(2.6f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 18, 18);
        g2.setStroke(new BasicStroke(1f));
        if (i == 0) g2.fillRoundRect(r.x + 1, r.y + 16, 5, r.height - 32, 4, 4);
        else g2.fillRoundRect(r.x + r.width - 6, r.y + 16, 5, r.height - 32, 4, 4);

        if (useAccountPortrait(i)) {
            Account a = game.account;
            PilotArt.drawPortrait(g2, a.getAvatar(), a.getFrame(), PilotArt.theme(a.getTheme()), r.x + 38, r.y + 34, 22);
        } else {
            lk.drawAvatar(g2, r.x + 38, r.y + 34, 22, visor(i));
        }
        int tx = r.x + 70, heartsW = 3 * 27;
        g2.setFont(new Font("Arial", Font.BOLD, 17));
        shadow(g2, fit(g2, name(i), r.width - 70 - heartsW - 18), tx, r.y + 30, Color.WHITE);

        int sinceLoss = game.frameCount - lossFrame[i], sinceGain = game.frameCount - gainFrame[i];
        int shake = sinceLoss < 14 ? (int)(Math.sin(sinceLoss * 1.7) * 3) : 0;
        int x0 = r.x + r.width - 14 - heartsW;
        for (int k = 0; k < 3; k++) {
            int hx = x0 + k * 27 + shake, hy = r.y + 12;
            boolean full = k < lives;
            double pop = (full && k == lives - 1 && sinceGain < 18) ? 1 + 0.6 * Math.sin(sinceGain / 18.0 * Math.PI) : 1;
            AffineTransform old = g2.getTransform();
            if (pop != 1) { g2.translate(hx + 10, hy + 10); g2.scale(pop, pop); g2.translate(-(hx + 10), -(hy + 10)); }
            game.drawHeart(g2, hx, hy, 20, full);
            g2.setTransform(old);
            if (!full && k == lives && sinceLoss < 22) {       // the lost heart pops and fades out
                float a = 1f - sinceLoss / 22f; double sc = 1 + sinceLoss * 0.04;
                Composite oc = g2.getComposite();
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a));
                g2.translate(hx + 10, hy + 10); g2.scale(sc, sc); g2.translate(-(hx + 10), -(hy + 10));
                game.drawHeart(g2, hx, hy, 20, true);
                g2.setTransform(old); g2.setComposite(oc);
            }
        }
        g2.setFont(new Font("Arial", Font.PLAIN, 11)); g2.setColor(new Color(160, 195, 235));
        g2.drawString("SCORE", tx, r.y + 52);
        int lw = g2.getFontMetrics().stringWidth("SCORE ");
        boolean popScore = game.frameCount - pickFrame[i] < 10;
        g2.setFont(new Font("Arial", Font.BOLD, popScore ? 19 : 17));
        g2.setColor(popScore ? Color.YELLOW : Color.WHITE);
        g2.drawString("" + score, tx + lw + 4, r.y + 53);

        int y3 = r.y + 76;
        g2.setFont(new Font("Arial", Font.BOLD, 13));
        if (!alive) { g2.setColor(new Color(255, 110, 110)); g2.drawString("ELIMINATED", tx, y3); }
        else if (i == 0) {
            g2.setColor(new Color(255, 215, 70)); g2.fill(star(tx + 7, y3 - 5, 8));
            g2.setColor(Color.WHITE); g2.drawString("" + game.starsCollected, tx + 20, y3);
            int cx = tx + 70;
            g2.setPaint(new GradientPaint(cx, y3 - 12, new Color(200, 255, 255), cx, y3, new Color(40, 170, 235)));
            g2.fillPolygon(new int[]{cx + 5, cx + 11, cx + 5, cx - 1}, new int[]{y3 - 13, y3 - 5, y3 + 3, y3 - 5}, 4);
            g2.setColor(Color.WHITE); g2.drawString("" + game.crystalsCollected, cx + 18, y3);
        } else {
            g2.setFont(new Font("Arial", Font.PLAIN, 11)); g2.setColor(new Color(160, 195, 235));
            g2.drawString("UP / DOWN  \u2022  FIRE: ENTER", tx, y3);
        }
        if (sinceLoss < 24) {
            g2.setColor(new Color(255, 40, 60, (int)(95 * (1 - sinceLoss / 24.0))));
            g2.fillRoundRect(r.x, r.y, r.width, r.height, 18, 18);
        }
        if (!alive) { g2.setColor(new Color(0, 0, 0, 110)); g2.fillRoundRect(r.x, r.y, r.width, r.height, 18, 18); }
    }

    private static Shape star(double cx, double cy, double s) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double r = i % 2 == 0 ? s : s * 0.42, a = -Math.PI / 2 + i * Math.PI / 5;
            double x = cx + Math.cos(a) * r, y = cy + Math.sin(a) * r;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath(); return p;
    }

    private String objective() {
        ASTRANUM.Boss b = game.activeBoss;
        if (b != null) return (b.planet ? "DEFEAT THE PLANET BOSS: " : "DEFEAT THE GUARDIAN: ") + b.name;
        if (game.levelProgress >= game.levelGoal) return game.planetBossDefeated ? "MISSION COMPLETE" : "PLANET BOSS INCOMING";
        if (!game.checkpointBossDefeated && game.levelProgress >= game.levelGoal / 2) return "CHECKPOINT GUARDIAN INCOMING";
        return "COLLECT STARS & CRYSTALS";
    }

    private void drawCenter(Graphics2D g2) {
        Rectangle r = centerRect();
        game.hudPanel(g2, r.x, r.y, r.width, r.height);
        g2.setFont(new Font("Arial", Font.BOLD, 18));
        String t = fit(g2, "PLANET " + game.level + "  \u2022  " + ASTRANUM.PLANETS[game.level - 1], r.width - 24);
        g2.setColor(new Color(130, 225, 255));
        g2.drawString(t, r.x + (r.width - g2.getFontMetrics().stringWidth(t)) / 2, r.y + 27);
        g2.setFont(new Font("Arial", Font.BOLD, 12));
        String o = fit(g2, objective(), r.width - 24);
        g2.setColor(game.activeBoss != null ? new Color(255, 190, 110) : new Color(215, 230, 255));
        g2.drawString(o, r.x + (r.width - g2.getFontMetrics().stringWidth(o)) / 2, r.y + 47);

        int bx = r.x + 18, bw = r.width - 18 - 84, by = r.y + 58;
        double ratio = Math.min(1.0, game.levelProgress / (double) Math.max(1, game.levelGoal));
        g2.setColor(new Color(255, 255, 255, 40)); g2.fillRoundRect(bx, by, bw, 12, 10, 10);
        g2.setPaint(new GradientPaint(bx, 0, new Color(0, 210, 255), bx + bw, 0, new Color(255, 215, 0)));
        g2.fillRoundRect(bx, by, (int)(bw * ratio), 12, 10, 10);
        int cp = bx + bw / 2;                                  // checkpoint guardian marker
        g2.setColor(game.checkpointBossDefeated ? new Color(255, 215, 0) : new Color(255, 255, 255, 190));
        g2.fillRect(cp - 1, by - 3, 3, 18);
        g2.setColor(new Color(255, 255, 255, 190)); g2.fillRect(bx + bw - 1, by - 3, 3, 18);   // planet boss marker
        g2.setFont(new Font("Arial", Font.BOLD, 13)); g2.setColor(Color.WHITE);
        String n = game.levelProgress + " / " + game.levelGoal;
        g2.drawString(n, r.x + r.width - 14 - g2.getFontMetrics().stringWidth(n), by + 11);
    }

    void drawBoss(Graphics2D g2) {
        ASTRANUM.Boss b = game.activeBoss;
        if (b == null) return;
        Rectangle r = bossRect();
        game.hudPanel(g2, r.x, r.y, r.width, r.height);
        g2.setColor(new Color(255, 70, 90, 230)); g2.setStroke(new BasicStroke(2.6f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 18, 18); g2.setStroke(new BasicStroke(1f));
        guardianIcon(g2, r.x + 34, r.y + 33, 22, b.color, b.planet);
        int tx = r.x + 68;
        g2.setFont(new Font("Arial", Font.BOLD, 11));
        g2.setColor(b.planet ? new Color(255, 120, 150) : new Color(255, 205, 90));
        g2.drawString(b.planet ? "PLANET BOSS" : "CHECKPOINT GUARDIAN", tx, r.y + 20);
        g2.setFont(new Font("Arial", Font.BOLD, 15));
        shadow(g2, fit(g2, b.name, r.width - 68 - 90), tx, r.y + 38, Color.WHITE);
        double ratio = Math.max(0, b.hp / (double) b.maxHp);
        int bx = tx, bw = r.width - 68 - 16, by = r.y + 44;
        g2.setColor(new Color(30, 8, 18, 220)); g2.fillRoundRect(bx, by, bw, 12, 8, 8);
        int a = ratio < 0.3 ? (int)(200 + 55 * Math.sin(game.frameCount * 0.3)) : 255;
        g2.setPaint(new GradientPaint(bx, 0, new Color(255, 60, 70, a), bx + bw, 0, new Color(255, 60, 170, a)));
        g2.fillRoundRect(bx, by, (int)(bw * ratio), 12, 8, 8);
        g2.setColor(new Color(0, 0, 0, 110));
        for (int k = 1; k < 10; k++) g2.fillRect(bx + bw * k / 10, by, 1, 12);
        if (b.planet) { g2.setColor(new Color(255, 255, 255, 220)); g2.fillRect(bx + bw / 3, by - 2, 2, 16); g2.fillRect(bx + bw * 2 / 3, by - 2, 2, 16); }
        g2.setColor(new Color(255, 120, 130)); g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(bx, by, bw, 12, 8, 8); g2.setStroke(new BasicStroke(1f));
        g2.setFont(new Font("Arial", Font.BOLD, 10)); g2.setColor(new Color(255, 200, 205));
        String hp = b.hp + " / " + b.maxHp;
        g2.drawString(hp, r.x + r.width - 16 - g2.getFontMetrics().stringWidth(hp), r.y + 38);

        if (b.age < 600) {
            g2.setFont(new Font("Arial", Font.BOLD, 12));
            String hint = coop() ? fit(g2, game.p1Name, 160) + ": SPACE      " + fit(g2, game.p2Name, 160) + ": ENTER" : "HOLD SPACE TO FIRE";
            shadow(g2, hint, r.x + (r.width - g2.getFontMetrics().stringWidth(hint)) / 2, r.y + r.height + 16, new Color(220, 235, 255));
        }
        if (game.bossBannerTimer > 0) {
            int elapsed = 170 - game.bossBannerTimer;
            int al = Math.max(0, Math.min(255, Math.min(elapsed * 18, game.bossBannerTimer * 10)));
            g2.setColor(new Color(120, 0, 10, Math.min(185, al)));
            g2.fillRect(0, ASTRANUM.GH / 2 - 55, ASTRANUM.GW, 110);
            g2.setColor(new Color(255, 70, 70, al));
            g2.setFont(new Font("Arial", Font.BOLD, 46));
            game.drawCentered(g2, "WARNING: " + b.name, ASTRANUM.GH / 2 + 15);
        }
    }

    private void guardianIcon(Graphics2D g, int cx, int cy, int r, Color c, boolean crown) {
        if (crown) {
            g.setColor(new Color(255, 215, 80));
            for (int k = -1; k <= 1; k++)
                g.fillPolygon(new int[]{cx + k * 11 - 5, cx + k * 11, cx + k * 11 + 5}, new int[]{cy - r + 3, cy - r - 8, cy - r + 3}, 3);
        }
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx - r * 0.3f, cy - r * 0.3f), r * 1.5f, new float[]{0f, 1f},
            new Color[]{c.brighter(), c.darker()}));
        g.fillOval(cx - r, cy - r, r * 2, r * 2);
        g.setColor(new Color(255, 255, 255, 210)); g.setStroke(new BasicStroke(2f)); g.drawOval(cx - r, cy - r, r * 2, r * 2);
        int ex = (int)(r * 0.42), ey = cy - (int)(r * 0.12), ew = (int)(r * 0.5), eh = (int)(r * 0.46);
        g.setColor(Color.WHITE);
        g.fillOval(cx - ex - ew / 2, ey - eh / 2, ew, eh); g.fillOval(cx + ex - ew / 2, ey - eh / 2, ew, eh);
        g.setColor(new Color(20, 10, 20));
        g.fillOval(cx - ex - 2, ey - 2, 5, 6); g.fillOval(cx + ex - 3, ey - 2, 5, 6);
        g.setStroke(new BasicStroke(2.4f));
        g.drawLine(cx - ex - ew / 2 - 1, ey - eh / 2 - 3, cx - ex + ew / 2, ey - eh / 2 + 2);
        g.drawLine(cx + ex + ew / 2 + 1, ey - eh / 2 - 3, cx + ex - ew / 2, ey - eh / 2 + 2);
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(40, 10, 20)); g.fillArc(cx - r / 2, cy + (int)(r * 0.15), r, (int)(r * 0.5), 180, 180);
        g.setColor(Color.WHITE);
        for (int k = 0; k < 3; k++) g.fillPolygon(new int[]{cx - r / 3 + k * (r / 3) - 2, cx - r / 3 + k * (r / 3) + 2, cx - r / 3 + k * (r / 3)},
            new int[]{cy + (int)(r * 0.4), cy + (int)(r * 0.4), cy + (int)(r * 0.4) + 5}, 3);
    }

    // ---------------- power-up chips (one row under each player's panel) ----------------
    private void drawPowerUps(Graphics2D g2) {
        chips(g2, 0, 10);
        if (coop()) chips(g2, 1, ASTRANUM.GW - 10 - sideW());
    }
    private void chips(Graphics2D g2, int i, int x) {
        boolean[] on = i == 0 ? new boolean[]{game.sh1, game.mg1, game.sp1, game.db1} : new boolean[]{game.sh2, game.mg2, game.sp2, game.db2};
        double[] rt = i == 0
            ? new double[]{game.sh1T / (double) Math.max(1, game.sh1Max), game.mg1T / 600.0, game.sp1T / 360.0, game.db1T / 600.0}
            : new double[]{game.sh2T / 600.0, game.mg2T / 600.0, game.sp2T / 360.0, game.db2T / 600.0};
        String[] lb = {"SHIELD", "MAGNET", "SPEED", "2X SCORE"}, ty = {"SHIELD", "MAGNET", "SPEED", "DOUBLE"};
        Color id = look(i).id();
        int cx = x;
        for (int k = 0; k < 4; k++) {
            if (!on[k]) continue;
            game.hudPanel(g2, cx, 102, 76, 22);
            g2.setColor(id); g2.fillRoundRect(cx + 4, 108, 3, 11, 2, 2);
            Color c = game.powerColor(ty[k]);
            g2.setFont(new Font("Arial", Font.BOLD, 10)); g2.setColor(c);
            g2.drawString(lb[k], cx + 11, 114);
            g2.fillRoundRect(cx + 11, 118, (int)(60 * Math.max(0, Math.min(1, rt[k]))), 2, 2, 2);
            cx += 80;
        }
    }

    private void drawMessage(Graphics2D g2) {
        if (game.messageTimer > 0 && game.state != ASTRANUM.State.LEVEL_INTRO) {
            g2.setFont(new Font("Arial", Font.BOLD, 22));
            int tw = g2.getFontMetrics().stringWidth(game.message);
            shadow(g2, game.message, (ASTRANUM.GW - tw) / 2, ASTRANUM.GH - 70, Color.YELLOW);
        }
    }

    // ---------------- identity markers that follow each rocket ----------------
    void drawMarkers(Graphics2D g2) {
        Rectangle[] tags = new Rectangle[2];
        Rectangle[] ships = new Rectangle[2];
        int n = coop() ? 2 : 1;
        for (int i = 0; i < n; i++) {
            int px = i == 0 ? game.p1X : game.p2X, py = i == 0 ? game.p1Y : game.p2Y;
            ships[i] = new Rectangle(px - 4, py, game.PW + 8, game.PH);
        }
        g2.setFont(new Font("Arial", Font.BOLD, 12));
        for (int i = 0; i < n; i++) {
            boolean alive = i == 0 ? game.p1Alive : game.p2Alive;
            int px = i == 0 ? game.p1X : game.p2X, py = i == 0 ? game.p1Y : game.p2Y;
            if (!alive || px + game.PW < 0) continue;
            PlayerLook lk = look(i); Color id = lk.id();
            int cx = px + game.PW / 2;
            int since = game.frameCount - pickFrame[i];
            if (since < 18) {
                g2.setColor(alpha(id, (int)(160 * (1 - since / 18.0)))); g2.setStroke(new BasicStroke(2.5f));
                int rr = 26 + since * 2; g2.drawOval(cx - rr, py + game.PH / 2 - rr, rr * 2, rr * 2); g2.setStroke(new BasicStroke(1f));
            }
            int loss = game.frameCount - lossFrame[i];
            if (loss < 20) {
                g2.setColor(new Color(255, 60, 70, (int)(170 * (1 - loss / 20.0)))); g2.setStroke(new BasicStroke(3f));
                int rr = 24 + loss * 2; g2.drawOval(cx - rr, py + game.PH / 2 - rr, rr * 2, rr * 2); g2.setStroke(new BasicStroke(1f));
            }
            String nm = fit(g2, name(i), 120);
            int tw = g2.getFontMetrics().stringWidth(nm), w = 8 + 16 + 6 + tw + 10, h = 22;
            int bob = (int)(Math.sin(game.frameCount * 0.12 + i) * 2);
            boolean preferAbove = py - 36 >= 100;
            Rectangle[] cand = {tagRect(cx, py, w, h, preferAbove, bob), tagRect(cx, py, w, h, !preferAbove, bob)};
            Rectangle pick = null; boolean above = preferAbove;
            for (int k = 0; k < 2 && pick == null; k++) {
                Rectangle c = cand[k]; boolean ok = true;
                for (int j = 0; j < n; j++) {
                    if (j != i && ships[j] != null && c.intersects(ships[j])) ok = false;
                    if (j < i && tags[j] != null && c.intersects(grow(tags[j], 4))) ok = false;
                }
                if (ok) { pick = c; above = k == 0 ? preferAbove : !preferAbove; }
            }
            if (pick == null) {                                  // last resort: slide sideways past the other tag
                pick = cand[0]; above = preferAbove;
                if (tags[0] != null) pick = new Rectangle(tags[0].x + tags[0].width + 8, pick.y, w, h);
            }
            tags[i] = pick;
            int ax = Math.max(pick.x + 8, Math.min(pick.x + pick.width - 8, cx));
            Polygon arrow = above
                ? new Polygon(new int[]{ax - 7, ax + 7, ax}, new int[]{pick.y + h + 1, pick.y + h + 1, pick.y + h + 10}, 3)
                : new Polygon(new int[]{ax - 7, ax + 7, ax}, new int[]{pick.y - 1, pick.y - 1, pick.y - 10}, 3);
            g2.setColor(new Color(5, 10, 40, 220)); g2.fillRoundRect(pick.x, pick.y, pick.width, h, h, h);
            g2.setColor(id); g2.setStroke(new BasicStroke(1.8f)); g2.drawRoundRect(pick.x, pick.y, pick.width, h, h, h);
            g2.setStroke(new BasicStroke(1f));
            g2.fillPolygon(arrow);
            g2.setColor(new Color(5, 10, 40)); g2.drawPolygon(arrow);
            if (useAccountPortrait(i)) PilotArt.drawAvatar(g2, game.account.getAvatar(), pick.x + 14, pick.y + h / 2.0, 8);
            else lk.drawAvatar(g2, pick.x + 14, pick.y + h / 2.0, 8, i == 0 ? game.p1Visor : game.p2Visor);
            g2.setColor(Color.WHITE); g2.drawString(nm, pick.x + 28, pick.y + 15);
        }
        for (Floater f : floaters) {
            int age = game.frameCount - f.born;
            boolean alive = f.who == 0 ? game.p1Alive : game.p2Alive;
            if (f.who == 1 && !coop() || !alive) continue;
            int px = f.who == 0 ? game.p1X : game.p2X, py = f.who == 0 ? game.p1Y : game.p2Y;
            int a = Math.max(0, Math.min(255, 255 - age * 5));
            g2.setFont(new Font("Arial", Font.BOLD, 15));
            g2.setColor(new Color(0, 0, 0, a / 2)); g2.drawString(f.text, px + game.PW + 11, py + 12 - age - f.off + 1);
            g2.setColor(f.bad ? new Color(255, 90, 100, a) : alpha(look(f.who).id(), a));
            g2.drawString(f.text, px + game.PW + 10, py + 11 - age - f.off);
        }
    }
    private Rectangle tagRect(int cx, int py, int w, int h, boolean above, int bob) {
        int x = Math.max(4, Math.min(ASTRANUM.GW - 4 - w, cx - w / 2));
        int y = above ? py - 14 - h + bob : py + game.PH + 12 - bob;
        return new Rectangle(x, y, w, h);
    }
    private static Rectangle grow(Rectangle r, int m) { return new Rectangle(r.x - m, r.y - m, r.width + 2 * m, r.height + 2 * m); }
}
