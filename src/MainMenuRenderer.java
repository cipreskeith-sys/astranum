import java.awt.*;
import java.awt.font.TextLayout;
import java.awt.geom.*;

/**
 * Draws the ASTRANUM main menu: a layered, animated space background, the title, hex buttons,
 * pilot card and footer. It owns NO game logic: ASTRANUM still handles input and state.
 * Layout, hit boxes and text are unchanged.
 */
public class MainMenuRenderer {
    static final String[] TITLES = {"PLAY \u2013 SOLO", "CO-OP & VERSUS", "MY ACCOUNT",
                                    "HOW TO PLAY", "AUDIO", "LOG OUT"};
    static final String[] DETAILS = {"Single-player adventure", "Play with a friend", "Manage your account",
                                     "Learn the basics", "Music and sound effects", "Sign out of this pilot"};
    static final Color CYAN = new Color(20, 205, 255), PURPLE = new Color(182, 95, 255);

    // ---- star layers (positions are fractions of the window, so they scale with it) ----
    private static final int SC_FAR = 420, SC_MID = 140, SC_NEAR = 26, SC_DUST = 60, SC_SHOOT = 3;
    private static final float[] FX = new float[SC_FAR], FY = new float[SC_FAR];
    private static final float[] MX = new float[SC_MID], MY = new float[SC_MID], MS = new float[SC_MID];
    private static final float[] NX = new float[SC_NEAR], NY = new float[SC_NEAR];
    private static final float[] DX = new float[SC_DUST], DY = new float[SC_DUST],
                                 DV = new float[SC_DUST], DS = new float[SC_DUST];
    private static java.awt.image.BufferedImage scCache;

    static {
        java.util.Random r = new java.util.Random(77);
        for (int i = 0; i < SC_FAR; i++)  { FX[i] = r.nextFloat(); FY[i] = r.nextFloat(); }
        for (int i = 0; i < SC_MID; i++)  { MX[i] = r.nextFloat(); MY[i] = r.nextFloat(); MS[i] = 1.5f + r.nextFloat() * 1.5f; }
        for (int i = 0; i < SC_NEAR; i++) { NX[i] = r.nextFloat(); NY[i] = r.nextFloat(); }
        for (int i = 0; i < SC_DUST; i++) {
            DX[i] = r.nextFloat(); DY[i] = r.nextFloat();
            DV[i] = 0.15f + r.nextFloat() * 0.45f; DS[i] = 0.6f + r.nextFloat() * 1.4f;
        }
    }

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
    // BACKGROUND
    // ============================================================
    /** Whole background: cached static layer, animated glows, planet spin, shooting stars, stars, dust and ship. */
    void drawScenery(Graphics2D g2){
        if (scCache == null) scCache = scBuildBackground();
        int W = ASTRANUM.GW, H = ASTRANUM.GH, t = game.frameCount;
        g2.drawImage(scCache, 0, 0, null);

        scNebulaBreath(g2, W, H, t);
        scGlow(g2, W, H, t);
        scSpinningBands(g2, W, H, t);
        scRingShimmer(g2, W, H, t);
        scShootingStars(g2, W, H, t);

        // cosmic dust drifting slowly to the left
        for (int i = 0; i < SC_DUST; i++){
            double x = ((DX[i] * W - t * DV[i]) % W + W) % W;
            double y = DY[i] * H + Math.sin(t * 0.01 + i) * 5;
            g2.setColor(new Color(200, 185, 255, 90));
            g2.fill(new Ellipse2D.Double(x, y, DS[i] * 2, DS[i] * 2));
        }

        // mid-layer stars, twinkling
        for (int i = 0; i < SC_MID; i++){
            double a = 0.45 + 0.55 * Math.sin(t * 0.04 + i * 1.7);
            g2.setColor(new Color(220, 235, 255, (int) (60 + 170 * a)));
            g2.fill(new Ellipse2D.Double(MX[i] * W, MY[i] * H, MS[i], MS[i]));
        }

        // near stars with cross flares
        for (int i = 0; i < SC_NEAR; i++){
            double a = 0.6 + 0.4 * Math.sin(t * 0.07 + i);
            double x = NX[i] * W, y = NY[i] * H;
            g2.setColor(new Color(255, 250, 235, (int) (120 + 120 * a)));
            g2.fill(new Ellipse2D.Double(x - 1.5, y - 1.5, 3, 3));
            if (i % 4 == 0){
                g2.setColor(new Color(170, 230, 255, (int) (70 * a)));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(new Line2D.Double(x - 8, y, x + 8, y));
                g2.draw(new Line2D.Double(x, y - 8, x, y + 8));
            }
        }

        // ship: bobs up and down and tilts gently
        double sx = 0.16 * W, sy = 0.47 * H + Math.sin(t * 0.03) * 8;
        scExhaust(g2, sx, sy, t);
        scShip(g2, sx, sy, 1.55, Math.sin(t * 0.03) * 0.04, t);
    }

    // ---------------- animated layers ----------------

    /** Pulsing glows over the cached scene: sun, planets, moon, ship and a central haze. Stronger than before. */
    private void scGlow(Graphics2D g, int W, int H, int t){
        double p = 0.8 + 0.2 * Math.sin(t * 0.035);
        glowAt(g, 0.96 * W, -0.10 * H, 560, new Color(255, 170, 255), (int) (95 * p));   // sun
        glowAt(g, 187, 880, 620, new Color(90, 220, 255), (int) (130 * p));              // big cyan planet
        glowAt(g, 0.945 * W, 0.72 * H, 230, new Color(200, 130, 255), (int) (120 * p));  // ringed planet
        glowAt(g, 0.94 * W, 0.24 * H, 170, new Color(170, 140, 255), (int) (110 * p));   // moon
        glowAt(g, 0.16 * W, 0.47 * H, 200, new Color(120, 230, 255), (int) (100 * p));   // ship
        glowAt(g, 0.50 * W, 0.45 * H, 620, new Color(150, 95, 255), (int) (45 * p));     // central haze
    }

    /** Nebula clouds that slowly brighten and dim out of phase with each other. */
    private void scNebulaBreath(Graphics2D g, int W, int H, int t){
        double b1 = 0.5 + 0.5 * Math.sin(t * 0.012), b2 = 0.5 + 0.5 * Math.sin(t * 0.009 + 2);
        glowAt(g, 0.30 * W, 0.25 * H, 0.45 * W, new Color(160, 80, 240), (int) (40 * b1));
        glowAt(g, 0.78 * W, 0.18 * H, 0.36 * W, new Color(220, 80, 200), (int) (34 * b2));
        glowAt(g, 0.55 * W, 0.72 * H, 0.48 * W, new Color(70, 110, 245), (int) (38 * b1));
    }

    /** Soft glow centred on (cx, cy), limited to its own bounds. */
    private void glowAt(Graphics2D g, double cx, double cy, double r, Color c, int a){
        if (a <= 0) return;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) r, new float[]{0f, 1f},
            new Color[]{alpha(c, a), alpha(c, 0)}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
    }

    /** Cloud bands of the big cyan planet drift across its face, clipped to the disc. */
    private void scSpinningBands(Graphics2D g, int W, int H, int t){
        double cx = 187, cy = 880, R = 420;
        Shape oc = g.getClip();
        g.clip(new Ellipse2D.Double(cx - R, cy - R, 2 * R, 2 * R));
        for (int k = 0; k < 9; k++){
            double phase = (t * 0.25 + k * 90) % (R * 3);
            double x = cx - R * 1.5 + phase;
            double y = cy + (k - 4) * R * 0.2;
            double w = R * 0.55, h = R * (0.035 + 0.025 * Math.abs(Math.cos(k * 1.3)));
            g.setColor(new Color(230, 250, 255, 34));
            g.fill(new Ellipse2D.Double(x, y, w, h));
        }
        g.setClip(oc);
    }

    /** A shimmering pass of light along the ring of the ringed planet. */
    private void scRingShimmer(Graphics2D g, int W, int H, int t){
        double cx = 0.945 * W, cy = 0.72 * H;
        AffineTransform at = g.getTransform();
        Shape oc = g.getClip();
        g.translate(cx, cy);
        g.rotate(-0.34);
        double ang = (t * 0.02) % (Math.PI * 2);
        double sweep = (Math.cos(ang) + 1) / 2;              // 0..1 across the ring
        double x = -150 + sweep * 300;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x, 0), 40f, new float[]{0f, 1f},
            new Color[]{new Color(255, 255, 255, 90), new Color(255, 255, 255, 0)}));
        g.fill(new Ellipse2D.Double(x - 40, -40 * 0.3 - 40 * 0.3, 80, 80 * 0.6));
        g.setTransform(at);
        g.setClip(oc);
    }

    /** Occasional shooting stars that streak across the upper sky. */
    private void scShootingStars(Graphics2D g, int W, int H, int t){
        for (int k = 0; k < SC_SHOOT; k++){
            int period = 420 + k * 170;
            int age = (t + k * 137) % period;
            if (age > 60) continue;
            double p = age / 60.0;
            double x0 = W * (0.2 + 0.25 * k) + p * 160;
            double y0 = H * (0.08 + 0.06 * k) + p * 70;
            double fade = 1 - p;
            g.setPaint(new LinearGradientPaint((float) x0, (float) y0, (float) (x0 - 90), (float) (y0 - 40),
                new float[]{0f, 1f},
                new Color[]{new Color(255, 255, 255, (int) (220 * fade)), new Color(170, 220, 255, 0)}));
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(x0, y0, x0 - 90, y0 - 40));
            g.setStroke(new BasicStroke(1f));
        }
    }

    // ---------------- cached scene ----------------

    /** Builds the static layers once: sky, nebula, galaxy band, light rays, planets and vignette. */
    private java.awt.image.BufferedImage scBuildBackground(){
        int W = ASTRANUM.GW, H = ASTRANUM.GH;
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(W, H, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        // 1. base: deep navy into purple
        g.setPaint(new LinearGradientPaint(0, 0, 0, H, new float[]{0f, 0.5f, 1f},
            new Color[]{new Color(8, 6, 30), new Color(34, 18, 96), new Color(12, 8, 50)}));
        g.fillRect(0, 0, W, H);

        // 2. layered nebula clouds (brighter)
        scNebula(g, 0.30 * W, 0.25 * H, 0.42 * W, new Color(160, 80, 240), 170, 11);
        scNebula(g, 0.78 * W, 0.18 * H, 0.34 * W, new Color(220, 80, 200), 140, 23);
        scNebula(g, 0.55 * W, 0.72 * H, 0.46 * W, new Color(70, 100, 245), 150, 37);
        scNebula(g, 0.98 * W, 0.78 * H, 0.30 * W, new Color(140, 70, 230), 140, 41);
        scNebula(g, 0.05 * W, 0.05 * H, 0.30 * W, new Color(80, 130, 250), 110, 53);

        // 3. diagonal galaxy band with dense distant stars
        AffineTransform at = g.getTransform();
        g.rotate(-0.32, W / 2.0, H / 2.0);
        g.setPaint(new LinearGradientPaint(0, (float) (H / 2.0 - 110), 0, (float) (H / 2.0 + 110),
            new float[]{0f, 0.5f, 1f},
            new Color[]{new Color(170, 150, 255, 0), new Color(205, 185, 255, 95), new Color(170, 150, 255, 0)}));
        g.fill(new Rectangle2D.Double(-300, H / 2.0 - 110, W + 600, 220));
        java.util.Random br = new java.util.Random(31);
        for (int i = 0; i < 900; i++){
            double x = -300 + br.nextDouble() * (W + 600);
            double y = H / 2.0 + br.nextGaussian() * 36;
            double s = 0.6 + br.nextDouble() * 1.1;
            g.setColor(new Color(235, 228, 255, 50 + br.nextInt(150)));
            g.fill(new Ellipse2D.Double(x, y, s, s));
        }
        g.setTransform(at);

        // 4. sun glow and soft light rays from the top right
        double sx = 0.96 * W, sy = -0.10 * H;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(sx, sy), 460f, new float[]{0f, 1f},
            new Color[]{new Color(255, 190, 255, 80), new Color(255, 190, 255, 0)}));
        g.fillRect(0, 0, W, H);
        for (int k = 0; k < 7; k++){
            double ang = Math.toRadians(102 + k * 7);
            double len = 1100;
            Path2D.Double ray = new Path2D.Double();
            ray.moveTo(sx, sy);
            ray.lineTo(sx + Math.cos(ang - 0.02) * len, sy + Math.sin(ang - 0.02) * len);
            ray.lineTo(sx + Math.cos(ang + 0.02) * len, sy + Math.sin(ang + 0.02) * len);
            ray.closePath();
            g.setColor(new Color(215, 185, 255, 14 + (k % 3) * 5));
            g.fill(ray);
        }

        // 5. far stars in cyan, pink and white
        for (int i = 0; i < SC_FAR; i++){
            Color c = i % 5 == 0 ? new Color(170, 230, 255)
                    : i % 5 == 1 ? new Color(255, 200, 240) : new Color(235, 240, 255);
            g.setColor(alpha(c, 60 + (i * 37) % 150));
            double s = (i % 9 == 0) ? 1.8 : 1.0;
            g.fill(new Ellipse2D.Double(FX[i] * W, FY[i] * H, s, s));
        }

        // 6. planets
        scMoon(g, 0.94 * W, 0.24 * H, 50);
        scRingPlanet(g, 0.945 * W, 0.72 * H, 54);
        scPlanet(g, 187, 880, 420);

        // 7. readability: darker top behind the logo, darker bottom behind the footer, soft vignette
        g.setPaint(new LinearGradientPaint(0, 0, 0, H, new float[]{0f, 0.3f, 0.8f, 1f},
            new Color[]{new Color(4, 4, 20, 120), new Color(4, 4, 20, 0), new Color(4, 4, 20, 0), new Color(4, 4, 20, 160)}));
        g.fillRect(0, 0, W, H);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(W / 2.0, H / 2.0), (float) (W * 0.75),
            new float[]{0.55f, 1f}, new Color[]{new Color(0, 0, 10, 0), new Color(0, 0, 10, 140)}));
        g.fillRect(0, 0, W, H);

        g.dispose();
        return img;
    }

    /** Soft coloured nebula cloud made of several jittered glow blobs. */
    private void scNebula(Graphics2D g, double cx, double cy, double r, Color c, int a, long seed){
        java.util.Random rr = new java.util.Random(seed);
        for (int k = 0; k < 6; k++){
            double ox = cx + (rr.nextDouble() - 0.5) * r * 0.9;
            double oy = cy + (rr.nextDouble() - 0.5) * r * 0.6;
            double br = r * (0.45 + rr.nextDouble() * 0.45);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(ox, oy), (float) br, new float[]{0f, 0.5f, 1f},
                new Color[]{alpha(c, a), alpha(c, a / 3), alpha(c, 0)}));
            g.fill(new Rectangle2D.Double(ox - br, oy - br, 2 * br, 2 * br));
        }
    }

    /** Violet moon with a halo, craters and a shadowed side. */
    private void scMoon(Graphics2D g, double cx, double cy, double r){
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) (r * 1.9), new float[]{0.45f, 1f},
            new Color[]{new Color(150, 120, 255, 100), new Color(150, 120, 255, 0)}));
        g.fill(new Ellipse2D.Double(cx - r * 1.9, cy - r * 1.9, r * 3.8, r * 3.8));

        Ellipse2D disc = new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.4, cy - r * 0.45), (float) (r * 1.6),
            new float[]{0f, 0.55f, 1f},
            new Color[]{new Color(190, 170, 240), new Color(110, 84, 180), new Color(40, 26, 90)}));
        g.fill(disc);

        Shape oc = g.getClip();
        g.clip(disc);
        double[][] craters = {{-0.35, -0.2, 0.30}, {0.25, -0.35, 0.22}, {0.2, 0.25, 0.34}, {-0.25, 0.4, 0.18}, {0.55, 0.05, 0.14}};
        for (double[] c : craters){
            double d = c[2] * r, x = cx + c[0] * r - d / 2, y = cy + c[1] * r - d / 2;
            g.setColor(new Color(35, 20, 80, 130));
            g.fill(new Ellipse2D.Double(x, y, d, d));
            g.setColor(new Color(220, 205, 255, 70));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(new Arc2D.Double(x, y + 1, d, d, 200, 150, Arc2D.OPEN));
        }
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.4, cy - r * 0.45), (float) (r * 1.3),
            new float[]{0.5f, 1f}, new Color[]{new Color(0, 0, 0, 0), new Color(10, 4, 30, 170)}));
        g.fill(disc);
        g.setClip(oc);
    }

    /** Large cyan world with cloud bands, craters, night side lights and a brighter atmosphere rim. */
    private void scPlanet(Graphics2D g, double cx, double cy, double R){
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) (R * 1.22), new float[]{0f, 0.82f, 0.92f, 1f},
            new Color[]{new Color(90, 220, 255, 0), new Color(90, 220, 255, 0), new Color(120, 235, 255, 150), new Color(120, 235, 255, 0)}));
        g.fill(new Ellipse2D.Double(cx - R * 1.22, cy - R * 1.22, R * 2.44, R * 2.44));

        Ellipse2D disc = new Ellipse2D.Double(cx - R, cy - R, 2 * R, 2 * R);
        double lx = cx - R * 0.38, ly = cy - R * 0.52;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(lx, ly), (float) (R * 1.7), new float[]{0f, 0.3f, 0.7f, 1f},
            new Color[]{new Color(180, 250, 255), new Color(60, 190, 240), new Color(20, 100, 180), new Color(8, 38, 100)}));
        g.fill(disc);

        Shape oc = g.getClip();
        g.clip(disc);

        // static cloud bands; the animated ones are drawn each frame
        AffineTransform at = g.getTransform();
        g.rotate(-0.18, cx, cy);
        for (int k = 0; k < 9; k++){
            double y = cy + (k - 4) * R * 0.2 + Math.sin(k * 1.7) * R * 0.03;
            double w = R * (1.5 + 0.3 * Math.sin(k * 2.1));
            double h = R * (0.035 + 0.025 * Math.abs(Math.cos(k * 1.3)));
            g.setColor(new Color(230, 250, 255, 26));
            g.fill(new Ellipse2D.Double(cx - w / 2 + Math.sin(k) * R * 0.2, y, w, h));
        }
        g.setTransform(at);

        double[][] craters = {{-0.45, -0.40, 0.20}, {-0.10, -0.62, 0.10}, {0.22, -0.30, 0.16}, {0.42, 0.05, 0.22},
                              {-0.30, 0.18, 0.12}, {0.05, 0.38, 0.18}, {-0.62, 0.25, 0.08}, {0.60, -0.30, 0.10}};
        for (double[] c : craters){
            double d = c[2] * R, x = cx + c[0] * R, y = cy + c[1] * R;
            g.setColor(new Color(10, 60, 110, 120));
            g.fill(new Ellipse2D.Double(x - d / 2, y - d / 2, d, d * 0.8));
            g.setColor(new Color(200, 250, 255, 90));
            g.setStroke(new BasicStroke(1.6f));
            g.draw(new Arc2D.Double(x - d / 2, y - d / 2 + 1, d, d * 0.8, 200, 140, Arc2D.OPEN));
        }

        g.setPaint(new RadialGradientPaint(new Point2D.Double(lx, ly), (float) (R * 1.9), new float[]{0.42f, 0.8f, 1f},
            new Color[]{new Color(3, 8, 30, 0), new Color(3, 8, 30, 120), new Color(3, 8, 30, 235)}));
        g.fill(disc);

        g.setColor(new Color(160, 240, 255, 150));
        double[][] lights = {{0.30, 0.35}, {0.45, 0.10}, {0.55, 0.45}, {0.20, 0.55}, {0.62, 0.22}, {0.38, 0.62}, {0.70, 0.48}};
        for (double[] p : lights) g.fill(new Ellipse2D.Double(cx + R * p[0], cy + R * p[1], 2.5, 2.5));

        g.setClip(oc);

        g.setStroke(new BasicStroke(2.8f));
        g.setColor(new Color(190, 250, 255, 220));
        g.draw(new Arc2D.Double(cx - R, cy - R, 2 * R, 2 * R, 100, 120, Arc2D.OPEN));
        g.setStroke(new BasicStroke(1f));
    }

    /** Ringed planet: back half of the ring, the planet, then the front half of the ring. */
    private void scRingPlanet(Graphics2D g, double cx, double cy, double r){
        scRingBands(g, cx, cy, false);
        scSphere(g, cx, cy, r);
        scRingBands(g, cx, cy, true);
    }

    /** Ring drawn as banded ellipses with a Cassini-style gap. front=true draws only the near half. */
    private void scRingBands(Graphics2D g, double cx, double cy, boolean front){
        AffineTransform at = g.getTransform();
        Shape oc = g.getClip();
        g.translate(cx, cy);
        g.rotate(-0.34);
        if (front) g.clip(new Rectangle2D.Double(-220, 0, 440, 220));
        for (double rad = 92; rad <= 152; rad += 2){
            if (rad > 116 && rad < 122) continue;
            int a = (int) (100 + 100 * Math.abs(Math.sin(rad * 0.45)));
            g.setColor(rad > 132 ? new Color(150, 230, 255, a) : new Color(215, 185, 255, a));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Double(-rad, -rad * 0.3, rad * 2, rad * 0.6));
        }
        g.setStroke(new BasicStroke(1f));
        g.setTransform(at);
        g.setClip(oc);
    }

    /** Shaded sphere for the ringed planet, with a brighter rim. */
    private void scSphere(Graphics2D g, double cx, double cy, double r){
        double lx = cx - r * 0.35, ly = cy - r * 0.4;
        Ellipse2D disc = new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(lx, ly), (float) (r * 1.4), new float[]{0f, 0.55f, 1f},
            new Color[]{new Color(250, 228, 255), new Color(170, 115, 240), new Color(50, 28, 120)}));
        g.fill(disc);

        Shape oc = g.getClip();
        g.clip(disc);
        for (int k = -2; k <= 2; k++){
            g.setColor(new Color(255, 220, 255, 36));
            g.fill(new Rectangle2D.Double(cx - r, cy + k * r * 0.32 - r * 0.05, 2 * r, r * 0.1));
        }
        g.setPaint(new RadialGradientPaint(new Point2D.Double(lx, ly), (float) (r * 1.6), new float[]{0.4f, 0.85f, 1f},
            new Color[]{new Color(12, 6, 40, 0), new Color(12, 6, 40, 160), new Color(12, 6, 40, 230)}));
        g.fill(disc);
        g.setClip(oc);

        g.setColor(new Color(210, 245, 255, 200));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(disc);
        g.setStroke(new BasicStroke(1f));
    }

    /** Engine exhaust: particles streaming behind the ship. Stateless. */
    private void scExhaust(Graphics2D g, double x, double y, int t){
        for (int k = 0; k < 26; k++){
            double age = (t * 0.9 + k * 9.0) % 70.0;
            double p = age / 70.0;
            double px = x - 72 - age * 2.2;
            double py = y + Math.sin(k * 2.3) * (2 + p * 7);
            double s = 1.2 + 2.2 * (1 - p);
            Color c = k % 3 == 0 ? new Color(150, 240, 255) : new Color(255, 150, 220);
            g.setColor(alpha(c, (int) (185 * (1 - p))));
            g.fill(new Ellipse2D.Double(px, py, s, s));
        }
    }

    /** Sleek futuristic fighter, nose to the right. (x, y) is the hull centre; s is the scale. */
    private void scShip(Graphics2D g, double x, double y, double s, double tilt, int t){
        AffineTransform old = g.getTransform();
        g.translate(x, y);
        g.rotate(tilt);
        g.scale(s, s);

        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), 84f, new float[]{0f, 1f},
            new Color[]{new Color(120, 220, 255, 85), new Color(120, 220, 255, 0)}));
        g.fill(new Ellipse2D.Double(-84, -84, 168, 168));

        double fl = 24 + 6 * Math.sin(t * 0.5) + 3 * Math.sin(t * 1.7);
        for (int sg = -1; sg <= 1; sg += 2){
            double ey = sg * 5;
            Path2D.Double flame = new Path2D.Double();
            flame.moveTo(-42, ey - 3.5);
            flame.lineTo(-42 - fl, ey);
            flame.lineTo(-42, ey + 3.5);
            flame.closePath();
            g.setPaint(new LinearGradientPaint(-42f, 0f, (float) (-42 - fl), 0f, new float[]{0f, 0.35f, 1f},
                new Color[]{new Color(255, 255, 255, 245), new Color(120, 230, 255, 220), new Color(160, 90, 255, 0)}));
            g.fill(flame);
        }

        Path2D.Double hull = new Path2D.Double();
        hull.moveTo(58, 0);
        hull.curveTo(40, -7, 16, -11, -14, -10);
        hull.lineTo(-40, -8);
        hull.lineTo(-46, -4);
        hull.lineTo(-46, 4);
        hull.lineTo(-40, 8);
        hull.lineTo(-14, 10);
        hull.curveTo(16, 11, 40, 7, 58, 0);
        hull.closePath();

        for (int sg = -1; sg <= 1; sg += 2){
            Path2D.Double fin = new Path2D.Double();
            fin.moveTo(-14, sg * 8);
            fin.lineTo(-38, sg * 27);
            fin.lineTo(-46, sg * 27);
            fin.lineTo(-38, sg * 7);
            fin.closePath();
            g.setPaint(new LinearGradientPaint(0f, sg * 8f, 0f, sg * 27f, new float[]{0f, 1f},
                new Color[]{new Color(135, 90, 240), new Color(60, 35, 125)}));
            g.fill(fin);
            g.setColor(new Color(120, 230, 255, 200));
            g.setStroke(new BasicStroke(0.9f));
            g.draw(fin);
        }

        g.setColor(new Color(150, 225, 255, 70));
        g.setStroke(new BasicStroke(5f));
        g.draw(hull);
        g.setPaint(new LinearGradientPaint(0f, -11f, 0f, 11f, new float[]{0f, 0.45f, 1f},
            new Color[]{new Color(240, 220, 255), new Color(160, 100, 240), new Color(60, 38, 130)}));
        g.fill(hull);
        g.setColor(new Color(20, 12, 50, 200));
        g.setStroke(new BasicStroke(0.8f));
        g.draw(hull);

        g.setColor(new Color(120, 230, 255, 235));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new Line2D.Double(-34, 3, 40, 2));
        g.setColor(new Color(40, 25, 95, 180));
        g.setStroke(new BasicStroke(0.7f));
        g.draw(new Line2D.Double(-20, -6, 10, -6));
        g.draw(new Line2D.Double(-20, 6, 10, 6));

        g.setPaint(new LinearGradientPaint(0f, -5f, 0f, 5f, new float[]{0f, 1f},
            new Color[]{new Color(220, 252, 255), new Color(40, 120, 200)}));
        g.fill(new Ellipse2D.Double(6, -5, 26, 10));

        for (int sg = -1; sg <= 1; sg += 2){
            g.setColor(new Color(30, 22, 60));
            g.fill(new RoundRectangle2D.Double(-50, sg * 5 - 4, 8, 8, 4, 4));
        }
        // nose light pulses
        g.setColor(new Color(255, 120, 220, (int) (150 + 90 * Math.sin(t * 0.2))));
        g.fill(new Ellipse2D.Double(55, -2, 4, 4));

        g.setTransform(old);
    }

    // ============================================================
    // FOREGROUND: title, buttons, pilot badge, footer
    // ============================================================
    void draw(Graphics2D g2){
        int GW = ASTRANUM.GW, t = game.frameCount;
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
        // brighter, pulsing title glow
        double gl = 0.7 + 0.3 * Math.sin(t * 0.05);
        for (int i = 4; i >= 1; i--){
            g2.setColor(new Color(0, 175, 255, (int) (30 * gl)));
            g2.setStroke(new BasicStroke(i * 7f));
            g2.draw(ts);
        }
        g2.setPaint(new GradientPaint(0, -66, Color.WHITE, 0, 6, new Color(35, 145, 255)));
        g2.fill(ts);
        g2.setStroke(new BasicStroke(2.5f));
        g2.setColor(new Color(80, 215, 255, 240));
        g2.draw(ts);
        g2.setStroke(new BasicStroke(1.8f));
        g2.setColor(new Color(255, 166, 63, 235));
        g2.draw(new Arc2D.Double(-w / 2.0 - 46, -70, w + 92, 96, 20, 145, Arc2D.OPEN));
        g2.setColor(new Color(20, 190, 255, 230));
        g2.draw(new Arc2D.Double(-w / 2.0 - 66, -58, w + 132, 82, 195, 150, Arc2D.OPEN));
        g2.setStroke(new BasicStroke(1f));
        spark(g2, -w / 2.0 + 30, -80, 15);
        g2.setTransform(old);

        for (int i = 0; i < TITLES.length; i++) button(g2, i);

        pilotBadge(g2);
        footer(g2);
    }

    void spark(Graphics2D g2, double x, double y, double s){
        g2.setColor(new Color(120, 230, 255, 70));
        g2.fill(new Ellipse2D.Double(x - s, y - s, 2 * s, 2 * s));
        g2.setPaint(new GradientPaint((float) x, (float) (y - s * 1.7), Color.WHITE, (float) x, (float) (y + s * 1.7), new Color(60, 200, 255)));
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
            g2.setColor(alpha(accent, (int) (90 * a)));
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
        g2.setColor(new Color(255, 255, 255, (int) (24 + 34 * a)));
        g2.fillRect(r.x, r.y, r.width, r.height / 2 - 2);
        g2.setClip(oc);
        Color base = purple ? new Color(140, 85, 230) : new Color(45, 135, 220);
        g2.setStroke(new BasicStroke((float) (1.8 + 1.4 * a)));
        g2.setColor(ASTRANUM.blend(base, accent, a));
        g2.draw(hex);
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(alpha(accent, (int) (70 + 70 * a)));
        g2.draw(hex(r, 4));

        int ix = r.x + 38, iy = r.y + r.height / 2;
        g2.setColor(alpha(accent, (int) (50 + 50 * a)));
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
        Graphics2D ic = (Graphics2D) g2.create();
        ic.translate(cx, cy);
        ic.setColor(Color.WHITE);
        ic.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (type){
            case 0: case 2:
                ic.fillOval(-6, -12, 12, 12);
                ic.fillRoundRect(-11, 1, 22, 12, 10, 10);
                break;
            case 1:
                ic.drawLine(-9, 9, 9, -9);
                ic.drawLine(9, 9, -9, -9);
                ic.drawLine(-12, 6, -6, 12);
                ic.drawLine(12, 6, 6, 12);
                break;
            case 3:
                ic.drawLine(0, -10, 0, 10);
                ic.drawLine(-1, -8, -11, -11);
                ic.drawLine(-11, -11, -11, 8);
                ic.drawLine(-11, 8, -1, 10);
                ic.drawLine(1, -8, 11, -11);
                ic.drawLine(11, -11, 11, 8);
                ic.drawLine(11, 8, 1, 10);
                break;
            case 4:
                ic.fillPolygon(new int[]{-10, -5, 1, 1, -5, -10}, new int[]{-4, -4, -9, 9, 4, 4}, 6);
                ic.drawArc(3, -6, 8, 12, -50, 100);
                ic.drawArc(5, -9, 12, 18, -50, 100);
                break;
            default:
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