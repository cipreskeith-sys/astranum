
import java.awt.*;
import java.awt.font.TextLayout;
import java.awt.geom.*;

/**
 * Draws the ASTRANUM main menu (layout, scenery, title, hex buttons, pilot badge, footer).
 * It owns NO game logic: ASTRANUM still handles input, navigation and state.
 * Put this file next to ASTRANUM.java (same package).
 */
public class MainMenuRenderer {
    static final String[] TITLES = {"PLAY \u2013 SOLO", "CO-OP & VERSUS", "MY ACCOUNT",
                                    "HOW TO PLAY", "AUDIO", "LOG OUT"};
    static final String[] DETAILS = {"Single-player adventure", "Play with a friend", "Manage your account",
                                     "Learn the basics", "Music and sound effects", "Sign out of this pilot"};
    static final Color CYAN = new Color(20, 205, 255), PURPLE = new Color(182, 95, 255);
    static final double[] RF = {1.0, 0.78, 0.95, 0.7, 1.0, 0.82, 0.92, 0.74};

    private final ASTRANUM game;
    private final double[] anim = new double[TITLES.length];   // hover animation 0..1 per button

    MainMenuRenderer(ASTRANUM game){ this.game = game; }

    /** Hit-box / layout rectangle of button i (used by ASTRANUM.menuRect for mouse input). */
    Rectangle rect(int i){ return new Rectangle(ASTRANUM.GW / 2 - 195, 184 + i * 54, 390, 48); }

    /** Call once per frame: eases the hover glow toward the selected button. */
    void update(boolean active, int selected){
        for (int i = 0; i < anim.length; i++){
            double target = (active && i == selected) ? 1 : 0;
            anim[i] += (target - anim[i]) * 0.22;
        }
    }

    static Color alpha(Color c, int a){
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    // ============================================================
    // SCENERY (drawn before the vignette)
    // ============================================================
    void drawScenery(Graphics2D g2){
        int t = game.frameCount;
        cloud(g2, 110, 190, 280, new Color(70, 70, 210), 70);
        cloud(g2, 930, 260, 320, new Color(130, 70, 210), 80);
        cloud(g2, 800, 560, 260, new Color(40, 100, 230), 55);
        cloud(g2, 330, 70, 220, new Color(30, 120, 235), 45);
        planetMoon(g2, 1038, 118, 58);
        bigPlanet(g2, t);
        station(g2, 905, 318, t);
        rock(g2, 1035, 470, 30, 0.5 + t * 0.002);
        rock(g2, 980, 565, 44, 1.7 - t * 0.002);
        rock(g2, 1075, 605, 60, 2.6 + t * 0.001);
        rock(g2, 40, 455, 26, 0.2);
        rock(g2, 150, 592, 40, 1.1 + t * 0.002);
        rock(g2, 255, 622, 34, 2.2);
        hero(g2, t);
    }

    void cloud(Graphics2D g2, int cx, int cy, int r, Color c, int a){
        g2.setPaint(new RadialGradientPaint(cx, cy, r, new float[]{0f, 1f},
            new Color[]{alpha(c, a), alpha(c, 0)}));
        g2.fillOval(cx - r, cy - r, r * 2, r * 2);
    }

    void planetMoon(Graphics2D g2, int cx, int cy, int r){
        g2.setPaint(new RadialGradientPaint(cx, cy, r * 1.5f, new float[]{0f, 0.66f, 1f},
            new Color[]{new Color(140, 110, 255, 0), new Color(140, 110, 255, 60), new Color(140, 110, 255, 0)}));
        g2.fillOval((int)(cx - r * 1.5), (int)(cy - r * 1.5), (int)(r * 3), (int)(r * 3));
        Shape body = new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
        g2.setPaint(new RadialGradientPaint(cx - r * 0.35f, cy - r * 0.35f, r * 1.5f, new float[]{0f, 0.55f, 1f},
            new Color[]{new Color(165, 150, 215), new Color(80, 62, 140), new Color(20, 14, 52)}));
        g2.fill(body);
        Shape oc = g2.getClip();
        g2.clip(body);
        g2.setColor(new Color(30, 22, 70, 100));
        g2.fillOval(cx - r / 2, cy - r / 3, r / 2, r / 3);
        g2.fillOval(cx + r / 5, cy + r / 6, r / 2, r / 3);
        g2.fillOval(cx - r / 6, cy + r / 2, r / 3, r / 4);
        g2.setPaint(new GradientPaint(cx, cy - r, new Color(0, 0, 0, 0), cx + r, cy + r, new Color(0, 0, 20, 150)));
        g2.fillRect(cx - r, cy - r, 2 * r, 2 * r);
        g2.setClip(oc);
        g2.setStroke(new BasicStroke(2f));
        g2.setColor(new Color(190, 170, 255, 130));
        g2.draw(new Arc2D.Double(cx - r, cy - r, 2 * r, 2 * r, 100, 110, Arc2D.OPEN));
        g2.setStroke(new BasicStroke(1f));
    }

    void bigPlanet(Graphics2D g2, int t){
        double cx = 80, cy = 820, R = 470, halo = 36;
        g2.setPaint(new RadialGradientPaint((float)cx, (float)cy, (float)(R + halo),
            new float[]{0f, (float)(R / (R + halo)), 1f},
            new Color[]{new Color(60, 170, 255, 0), new Color(90, 200, 255, 190), new Color(60, 170, 255, 0)}));
        g2.fill(new Ellipse2D.Double(cx - R - halo, cy - R - halo, 2 * R + 2 * halo, 2 * R + 2 * halo));
        Shape disc = new Ellipse2D.Double(cx - R, cy - R, 2 * R, 2 * R);
        Shape oc = g2.getClip();
        g2.clip(disc);
        g2.setPaint(new RadialGradientPaint(250f, 430f, 560f, new float[]{0f, 0.45f, 1f},
            new Color[]{new Color(150, 205, 255), new Color(40, 105, 215), new Color(4, 18, 78)}));
        g2.fill(disc);
        for (int i = 0; i < 12; i++){
            double x = ((i * 97 + t * 0.04 * (1 + i % 3)) % 620) - 60;
            int y = 380 + (i * 53) % 260, w = 90 + (i * 37) % 120, h = 18 + (i * 13) % 22;
            g2.setColor(new Color(255, 255, 255, 70 + (i % 3) * 30));
            g2.fillOval((int)x, y, w, h);
            g2.setColor(new Color(20, 70, 160, 70));
            g2.fillOval((int)x + 30, y + h, w / 2, h);
        }
        g2.setPaint(new GradientPaint(0, 380, new Color(0, 0, 0, 0), 420, 650, new Color(0, 5, 30, 110)));
        g2.fillRect(0, 330, 560, 330);
        g2.setClip(oc);
        g2.setStroke(new BasicStroke(8f));
        g2.setColor(new Color(120, 210, 255, 60));
        g2.draw(disc);
        g2.setStroke(new BasicStroke(3f));
        g2.setColor(new Color(170, 230, 255, 210));
        g2.draw(disc);
        g2.setStroke(new BasicStroke(1f));
    }

    void station(Graphics2D g2, int cx, int cy, int t){
        AffineTransform old = g2.getTransform();
        g2.translate(cx, cy);
        g2.rotate(-0.13);
        cloud(g2, 0, 0, 150, new Color(40, 140, 255), 45);
        g2.setPaint(new GradientPaint(-14, 0, new Color(150, 165, 190), 14, 0, new Color(50, 60, 90)));
        g2.fillRoundRect(-14, -62, 28, 150, 10, 10);
        g2.fillRoundRect(-8, -92, 16, 36, 6, 6);
        g2.fillPolygon(new int[]{-12, 12, 0}, new int[]{88, 88, 122}, 3);
        g2.fillRoundRect(-26, -70, 10, 26, 4, 4);
        g2.fillRoundRect(16, -52, 8, 20, 4, 4);
        g2.setPaint(new RadialGradientPaint(0f, -6f, 24f, new float[]{0f, 1f},
            new Color[]{new Color(180, 240, 255, 230), new Color(40, 170, 255, 0)}));
        g2.fillOval(-24, -30, 48, 48);
        Ellipse2D ring = new Ellipse2D.Double(-118, -28, 236, 56);
        g2.setStroke(new BasicStroke(20f));
        g2.setPaint(new GradientPaint(0, -28, new Color(175, 190, 215), 0, 28, new Color(60, 72, 110)));
        g2.draw(ring);
        g2.setStroke(new BasicStroke(2f));
        g2.setColor(new Color(225, 238, 255, 130));
        g2.draw(new Ellipse2D.Double(-118, -37, 236, 56));
        g2.setStroke(new BasicStroke(1f));
        for (int i = 0; i < 30; i++){
            double a = i * Math.PI * 2 / 30, s = Math.sin(a);
            if (s < 0) continue;
            int al = 150 + (int)(100 * Math.sin(t * 0.1 + i));
            g2.setColor(new Color(90, 225, 255, al));
            g2.fillRect((int)(Math.cos(a) * 118) - 3, (int)(s * 28) - 2, 6, 4);
        }
        g2.setTransform(old);
    }

    void rock(Graphics2D g2, int cx, int cy, int r, double rot){
        Path2D.Double p = new Path2D.Double();
        for (int i = 0; i < RF.length; i++){
            double a = rot + i * Math.PI * 2 / RF.length, rr = r * RF[i];
            double x = cx + Math.cos(a) * rr, y = cy + Math.sin(a) * rr;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        g2.setPaint(new RadialGradientPaint((float)(cx - r * 0.4), (float)(cy - r * 0.45), (float)(r * 1.6),
            new float[]{0f, 0.6f, 1f},
            new Color[]{new Color(120, 128, 170), new Color(52, 56, 96), new Color(12, 14, 34)}));
        g2.fill(p);
        g2.setColor(new Color(150, 175, 255, 70));
        g2.draw(p);
    }

    /** The player's ship flies in from the left with an engine trail. */
    void hero(Graphics2D g2, int t){
        double bob = Math.sin(t * 0.04) * 8, sc = 2.7, top = 250 + bob, mid = top + 21 * sc;
        g2.setPaint(new GradientPaint(0f, (float)mid, new Color(40, 170, 255, 0),
                                      95f, (float)mid, new Color(120, 225, 255, 235)));
        g2.fill(ASTRANUM.poly(0, mid - 2, 95, mid - 15, 95, mid + 15, 0, mid + 2));
        cloud(g2, 95, (int)mid, 50, new Color(60, 190, 255), 150);
        AffineTransform old = g2.getTransform();
        g2.translate(80, top);
        g2.scale(sc, sc);
        game.drawSpaceship(g2, 0, 0, true, accountSuit(), accountVisor());
        g2.setTransform(old);
    }

    /** Suit color of the signed-in pilot, or the local P1 color for guests. */
    private Color accountSuit(){
        return game.account != null ? new Color(game.account.getSuitRGB(), true) : game.p1Suit;
    }

    /** Visor color of the signed-in pilot, or the local P1 color for guests. */
    private Color accountVisor(){
        return game.account != null ? new Color(game.account.getVisorRGB(), true) : game.p1Visor;
    }

    // ============================================================
    // FOREGROUND: title, buttons, pilot badge, footer
    // ============================================================
    void draw(Graphics2D g2){
        int GW = ASTRANUM.GW, t = game.frameCount;
        // ---- title ----
        double pulse = 1 + Math.sin(t * 0.05) * 0.02;
        AffineTransform old = g2.getTransform();
        g2.translate(GW / 2.0, 140);
        g2.scale(pulse, pulse);
        Font tf = new Font("Arial", Font.BOLD | Font.ITALIC, 84);
        g2.setFont(tf);
        String title = "ASTRANUM";
        int w = g2.getFontMetrics().stringWidth(title);
        Shape ts = new TextLayout(title, tf, g2.getFontRenderContext())
            .getOutline(AffineTransform.getTranslateInstance(-w / 2.0, 0));
        for (int i = 3; i >= 1; i--){
            g2.setColor(new Color(0, 175, 255, 22));
            g2.setStroke(new BasicStroke(i * 6f));
            g2.draw(ts);
        }
        g2.setPaint(new GradientPaint(0, -66, Color.WHITE, 0, 6, new Color(35, 145, 255)));
        g2.fill(ts);
        g2.setStroke(new BasicStroke(2.5f));
        g2.setColor(new Color(80, 215, 255, 230));
        g2.draw(ts);
        g2.setStroke(new BasicStroke(1.8f));
        g2.setColor(new Color(255, 166, 63, 235));
        g2.draw(new Arc2D.Double(-w / 2.0 - 46, -70, w + 92, 96, 20, 145, Arc2D.OPEN));
        g2.setColor(new Color(20, 190, 255, 220));
        g2.draw(new Arc2D.Double(-w / 2.0 - 66, -58, w + 132, 82, 195, 150, Arc2D.OPEN));
        g2.setStroke(new BasicStroke(1f));
        spark(g2, -w / 2.0 + 30, -80, 15);
        g2.setTransform(old);

        // ---- buttons ----
        for (int i = 0; i < TITLES.length; i++) button(g2, i);

        pilotBadge(g2);
        footer(g2);
    }

    void spark(Graphics2D g2, double x, double y, double s){
        g2.setColor(new Color(120, 230, 255, 60));
        g2.fill(new Ellipse2D.Double(x - s, y - s, 2 * s, 2 * s));
        g2.setPaint(new GradientPaint((float)x, (float)(y - s * 1.7), Color.WHITE, (float)x, (float)(y + s * 1.7), new Color(60, 200, 255)));
        g2.fill(ASTRANUM.poly(x, y - 1.7 * s, x + .25 * s, y - .25 * s, x + 1.7 * s, y, x + .25 * s, y + .25 * s,
                              x, y + 1.7 * s, x - .25 * s, y + .25 * s, x - 1.7 * s, y, x - .25 * s, y - .25 * s));
    }

    Shape hex(Rectangle r, int in){
        int x = r.x + in, y = r.y + in, w = r.width - 2 * in, h = r.height - 2 * in, c = h / 3;
        return ASTRANUM.poly(x + c, y, x + w - c, y, x + w, y + h / 2.0, x + w - c, y + h, x + c, y + h, x, y + h / 2.0);
    }

    void button(Graphics2D g2, int i){
        Rectangle r = rect(i);
        double a = anim[i];
        boolean purple = (i == 1);
        Color accent = purple ? PURPLE : CYAN;
        AffineTransform old = g2.getTransform();
        double sc = 1 + 0.04 * a;
        g2.translate(r.getCenterX(), r.getCenterY());
        g2.scale(sc, sc);
        g2.translate(-r.getCenterX(), -r.getCenterY());

        Shape hex = hex(r, 0);
        if (a > 0.02){
            g2.setColor(alpha(accent, (int)(70 * a)));
            g2.fillRoundRect(r.x - 7, r.y - 6, r.width + 14, r.height + 12, 30, 30);
        }
        Color nt = purple ? new Color(40, 22, 110) : new Color(6, 22, 70);
        Color nb = purple ? new Color(22, 10, 70) : new Color(8, 12, 48);
        Color st = purple ? new Color(125, 60, 225) : new Color(0, 110, 195);
        Color sb = purple ? new Color(65, 25, 150) : new Color(4, 36, 120);
        g2.setPaint(new GradientPaint(r.x, r.y, ASTRANUM.blend(nt, st, a), r.x, r.y + r.height, ASTRANUM.blend(nb, sb, a)));
        g2.fill(hex);
        Shape oc = g2.getClip();
        g2.clip(hex);
        g2.setColor(new Color(255, 255, 255, (int)(24 + 34 * a)));
        g2.fillRect(r.x, r.y, r.width, r.height / 2 - 2);
        g2.setClip(oc);
        Color base = purple ? new Color(140, 85, 230) : new Color(45, 135, 220);
        g2.setStroke(new BasicStroke((float)(1.8 + 1.4 * a)));
        g2.setColor(ASTRANUM.blend(base, accent, a));
        g2.draw(hex);
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(alpha(accent, (int)(70 + 70 * a)));
        g2.draw(hex(r, 4));

        int ix = r.x + 38, iy = r.y + r.height / 2;
        g2.setColor(alpha(accent, (int)(50 + 50 * a)));
        g2.fillOval(ix - 17, iy - 17, 34, 34);
        icon(g2, i, ix, iy);

        g2.setFont(new Font("Arial", Font.BOLD, 16));
        FontMetrics fm = g2.getFontMetrics();
        int cxText = r.x + 72 + (r.width - 100) / 2;
        g2.setColor(Color.WHITE);
        g2.drawString(TITLES[i], cxText - fm.stringWidth(TITLES[i]) / 2, r.y + r.height / 2 - 1);
        g2.setFont(new Font("Arial", Font.PLAIN, 11));
        fm = g2.getFontMetrics();
        g2.setColor(new Color(185, 225, 255));
        g2.drawString(DETAILS[i], cxText - fm.stringWidth(DETAILS[i]) / 2, r.y + r.height / 2 + 14);
        g2.setTransform(old);
    }

    void icon(Graphics2D g2, int type, int cx, int cy){
        Graphics2D ic = (Graphics2D)g2.create();
        ic.translate(cx, cy);
        ic.setColor(Color.WHITE);
        ic.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (type){
            case 0: case 2:     // person
                ic.fillOval(-6, -12, 12, 12);
                ic.fillRoundRect(-11, 1, 22, 12, 10, 10);
                break;
            case 1:             // crossed swords
                ic.drawLine(-9, 9, 9, -9);
                ic.drawLine(9, 9, -9, -9);
                ic.drawLine(-12, 6, -6, 12);
                ic.drawLine(12, 6, 6, 12);
                break;
            case 3:             // open book
                ic.drawLine(0, -10, 0, 10);
                ic.drawLine(-1, -8, -11, -11);
                ic.drawLine(-11, -11, -11, 8);
                ic.drawLine(-11, 8, -1, 10);
                ic.drawLine(1, -8, 11, -11);
                ic.drawLine(11, -11, 11, 8);
                ic.drawLine(11, 8, 1, 10);
                break;
            case 4:             // speaker
                ic.fillPolygon(new int[]{-10, -5, 1, 1, -5, -10}, new int[]{-4, -4, -9, 9, 4, 4}, 6);
                ic.drawArc(3, -6, 8, 12, -50, 100);
                ic.drawArc(5, -9, 12, 18, -50, 100);
                break;
            default:            // log out
                ic.drawRoundRect(-10, -11, 13, 22, 2, 2);
                ic.drawLine(-5, 0, 11, 0);
                ic.drawLine(6, -5, 11, 0);
                ic.drawLine(6, 5, 11, 0);
                break;
        }
        ic.dispose();
    }

    void pilotBadge(Graphics2D g2){
        Account a = game.account;
        boolean signedIn = a != null;
        String name = signedIn ? a.getDisplayName() : "GUEST PILOT";
        Color th = signedIn ? PilotArt.theme(a.getTheme()) : new Color(170, 190, 230);
        Rectangle card = new Rectangle(ASTRANUM.GW - 268, 8, 256, 70);

        g2.setPaint(new GradientPaint(card.x, card.y, new Color(8, 22, 70, 235),
                card.x, card.y + card.height, new Color(3, 8, 36, 240)));
        g2.fillRoundRect(card.x, card.y, card.width, card.height, 22, 22);
        g2.setColor(PilotArt.alpha(th, 60));
        g2.setStroke(new BasicStroke(6f));
        g2.drawRoundRect(card.x, card.y, card.width, card.height, 22, 22);
        g2.setColor(th);
        g2.setStroke(new BasicStroke(1.8f));
        g2.drawRoundRect(card.x, card.y, card.width, card.height, 22, 22);
        g2.setStroke(new BasicStroke(1f));

        if (signedIn)
            PilotArt.drawPortrait(g2, a.getAvatar(), a.getFrame(), th, card.x + 36, card.y + card.height / 2.0, 24);
        else
            game.look1.drawAvatar(g2, card.x + 36, card.y + card.height / 2.0, 24, game.p1Visor);

        g2.setFont(new Font("Arial", Font.BOLD, 15));
        g2.setColor(Color.WHITE);
        g2.drawString(HudRenderer.fit(g2, name, card.width - 84), card.x + 72, card.y + 28);
        g2.setFont(new Font("Arial", Font.BOLD, 11));
        g2.setColor(th);
        g2.drawString(signedIn ? PilotArt.TITLES[a.getPilotTitle()] : "NO ACCOUNT", card.x + 72, card.y + 46);
        g2.setFont(new Font("Arial", Font.PLAIN, 10));
        g2.setColor(new Color(170, 190, 230));
        g2.drawString("RANK: " + (signedIn ? a.getRankTitle().toUpperCase() : "CADET"), card.x + 72, card.y + 60);
    }

    void footer(Graphics2D g2){
        int GW = ASTRANUM.GW, GH = ASTRANUM.GH, cx = GW / 2, top = GH - 42;
        g2.setStroke(new BasicStroke(2.5f));
        g2.setColor(new Color(30, 170, 255, 200));
        g2.drawLine(18, GH - 22, cx - 282, GH - 22);
        g2.drawLine(cx + 282, GH - 22, GW - 18, GH - 22);
        Path2D.Double panel = new Path2D.Double();
        panel.moveTo(cx - 300, GH); panel.lineTo(cx - 262, top); panel.lineTo(cx + 262, top); panel.lineTo(cx + 300, GH);
        g2.setPaint(new GradientPaint(0, top, new Color(0, 25, 75, 235), 0, GH, new Color(0, 10, 42, 245)));
        g2.fill(panel);
        g2.setColor(new Color(40, 180, 255, 230));
        g2.draw(panel);
        g2.setStroke(new BasicStroke(1f));

        Font f = new Font("Arial", Font.BOLD, 15);
        g2.setFont(f);
        FontMetrics fm = g2.getFontMetrics();
        String s1 = "BEST SCORE: " + game.highScore;
        String s2 = "LEVELS UNLOCKED: " + game.unlockedLevel + " / " + ASTRANUM.MAX_LEVEL;
        int iw = 26, gap = 8, sep = 44;
        int total = iw + gap + fm.stringWidth(s1) + sep + iw + gap + fm.stringWidth(s2);
        int x = cx - total / 2, base = GH - 14;
        Color gold = new Color(255, 210, 55);
        trophy(g2, x, base - 18);
        x += iw + gap;
        g2.setColor(gold);
        g2.drawString(s1, x, base);
        x += fm.stringWidth(s1) + sep / 2;
        g2.setColor(new Color(40, 180, 255));
        g2.drawLine(x, top + 8, x, GH - 8);
        x += sep / 2;
        g2.setColor(gold);
        bars(g2, x, base - 17);
        x += iw + gap;
        g2.drawString(s2, x, base);

        g2.setColor(new Color(90, 40, 220, 190));
        g2.setStroke(new BasicStroke(2f));
        g2.draw(new Arc2D.Double(GW - 78, GH - 59, 48, 30, 10, 320, Arc2D.OPEN));
        g2.draw(new Ellipse2D.Double(GW - 67, GH - 57, 26, 26));
        g2.setStroke(new BasicStroke(1f));
    }

    void trophy(Graphics2D g2, int x, int y){
        g2.setColor(new Color(255, 205, 40));
        g2.fillPolygon(new int[]{x + 4, x + 22, x + 19, x + 15, x + 11, x + 7}, new int[]{y, y, y + 10, y + 14, y + 14, y + 10}, 6);
        g2.fillRect(x + 11, y + 14, 4, 4);
        g2.fillRect(x + 7, y + 18, 12, 3);
        g2.setStroke(new BasicStroke(2f));
        g2.drawArc(x - 2, y + 1, 9, 8, 90, 180);
        g2.drawArc(x + 19, y + 1, 9, 8, -90, 180);
        g2.setStroke(new BasicStroke(1f));
    }

    void bars(Graphics2D g2, int x, int y){
        g2.setColor(new Color(255, 205, 40));
        g2.fillRect(x, y + 12, 6, 8);
        g2.fillRect(x + 9, y + 6, 6, 14);
        g2.fillRect(x + 18, y, 6, 20);
    }
}
