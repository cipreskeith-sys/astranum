import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * Pilot profile art: 8 procedural astronaut avatars, 4 profile frames, pilot titles and theme colours.
 * Purely cosmetic. Avatars are rendered once into cached images, so drawing them every frame stays cheap.
 */
final class PilotArt {
    static final int AVATAR_COUNT = 8, FRAME_COUNT = 4, TITLE_COUNT = 6, THEME_COUNT = 6;
    static final String[] AVATAR_NAMES = {"ORBIT", "NEBULA", "COMET", "ECLIPSE", "EMBER", "MOSS", "SHADOW", "SOLAR"};
    static final String[] FRAME_NAMES = {"NEON RING", "ROYAL DASH", "GOLD HEX", "CHROME"};
    static final String[] TITLES = {"NAVIGATOR", "EXPLORER", "COMMANDER", "SPACE GUARDIAN", "STAR PILOT", "VOYAGER"};
    static final String[] THEME_NAMES = {"CYAN", "PURPLE", "RED", "GREEN", "GOLD", "WHITE"};
    static final Color[] THEMES = {
        new Color(20, 205, 255), new Color(182, 95, 255), new Color(255, 70, 85),
        new Color(80, 230, 130), new Color(255, 205, 60), new Color(235, 242, 255)};

    private static final Color[] SUITS = {
        new Color(245, 245, 250), new Color(120, 220, 200), new Color(150, 90, 230), new Color(255, 160, 60),
        new Color(220, 60, 60), new Color(90, 200, 90), new Color(50, 60, 96), new Color(230, 185, 60)};
    private static final Color[] VISORS = {
        new Color(60, 140, 230), new Color(80, 230, 200), new Color(230, 120, 255), new Color(255, 210, 90),
        new Color(255, 110, 110), new Color(180, 255, 120), new Color(90, 210, 255), new Color(255, 240, 160)};
    private static final int[] DECAL = {1, 4, 2, 3, 5, 1, 4, 2};   // chest emblem types (see PlayerLook.emblem)
    private static final Map<Long, BufferedImage> CACHE = new HashMap<>();

    private PilotArt() {}

    static Color theme(int i) { return THEMES[clamp(i, THEME_COUNT)]; }
    static int suitRGB(int avatar)  { return SUITS[clamp(avatar, AVATAR_COUNT)].getRGB(); }
    static int visorRGB(int avatar) { return VISORS[clamp(avatar, AVATAR_COUNT)].getRGB(); }
    static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }
    static int clamp(int v, int n) { return Math.max(0, Math.min(n - 1, v)); }

    /** Avatar bust only, centred on cx,cy with radius r. */
    static void drawAvatar(Graphics2D g, int avatar, double cx, double cy, double r) {
        int size = (int) Math.max(48, Math.round(r * 4));
        BufferedImage img = image(clamp(avatar, AVATAR_COUNT), size);
        g.drawImage(img, (int) Math.round(cx - r), (int) Math.round(cy - r),
                (int) Math.round(2 * r), (int) Math.round(2 * r), null);
    }

    /** Avatar bust plus its profile frame. */
    static void drawPortrait(Graphics2D g, int avatar, int frame, Color theme, double cx, double cy, double r) {
        drawAvatar(g, avatar, cx, cy, r);
        drawFrame(g, frame, theme, cx, cy, r);
    }

    static void drawFrame(Graphics2D g0, int frame, Color t, double cx, double cy, double r) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        switch (clamp(frame, FRAME_COUNT)) {
            case 1: {   // ROYAL DASH: dashed ring with a soft glow
                g.setColor(alpha(t, 70)); g.setStroke(new BasicStroke(7f));
                g.draw(circle(cx, cy, r + 4));
                g.setColor(t);
                g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{9f, 6f}, 0f));
                g.draw(circle(cx, cy, r + 4));
                break;
            }
            case 2: {   // GOLD HEX: gold ring with six tick marks
                g.setColor(new Color(255, 205, 70)); g.setStroke(new BasicStroke(3f));
                g.draw(circle(cx, cy, r + 4));
                g.setStroke(new BasicStroke(3.5f));
                for (int k = 0; k < 6; k++) {
                    double a = k * Math.PI / 3;
                    g.draw(new Line2D.Double(cx + Math.cos(a) * (r + 4), cy + Math.sin(a) * (r + 4),
                            cx + Math.cos(a) * (r + 11), cy + Math.sin(a) * (r + 11)));
                }
                break;
            }
            case 3: {   // CHROME: split silver ring
                double rr = r + 5;
                g.setPaint(new GradientPaint((float) (cx - rr), (float) (cy - rr), new Color(245, 248, 255),
                        (float) (cx + rr), (float) (cy + rr), new Color(90, 100, 130)));
                g.setStroke(new BasicStroke(5f));
                g.draw(new Arc2D.Double(cx - rr, cy - rr, 2 * rr, 2 * rr, 15, 150, Arc2D.OPEN));
                g.draw(new Arc2D.Double(cx - rr, cy - rr, 2 * rr, 2 * rr, 195, 150, Arc2D.OPEN));
                break;
            }
            default: {  // NEON RING
                g.setColor(alpha(t, 80)); g.setStroke(new BasicStroke(9f));
                g.draw(circle(cx, cy, r + 4));
                g.setColor(t); g.setStroke(new BasicStroke(2.6f));
                g.draw(circle(cx, cy, r + 4));
            }
        }
        g.dispose();
    }

    private static Ellipse2D circle(double cx, double cy, double rad) {
        return new Ellipse2D.Double(cx - rad, cy - rad, 2 * rad, 2 * rad);
    }

    // ---------------- cache ----------------
    private static BufferedImage image(int avatar, int size) {
        long key = ((long) avatar << 32) | size;
        BufferedImage img = CACHE.get(key);
        if (img == null) {
            img = render(avatar, size);
            CACHE.put(key, img);
        }
        return img;
    }

    // ---------------- avatar rendering ----------------
    private static BufferedImage render(int avatar, int s) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double c = s / 2.0, r = s / 2.0 - 1;
        Color suit = SUITS[avatar], visor = VISORS[avatar];
        Shape disc = new Ellipse2D.Double(c - r, c - r, 2 * r, 2 * r);

        // space backdrop
        g.setPaint(new RadialGradientPaint((float) c, (float) (c - r * 0.4), (float) (r * 1.3),
                new float[]{0f, 1f}, new Color[]{new Color(34, 58, 130), new Color(4, 8, 36)}));
        g.fill(disc);
        g.clip(disc);
        g.setColor(new Color(220, 235, 255, 140));
        for (int i = 0; i < 9; i++) {
            double x = c - r + ((i * 37 + avatar * 13) % 97) / 97.0 * 2 * r;
            double y = c - r + ((i * 53 + avatar * 7) % 89) / 89.0 * 2 * r;
            g.fill(new Ellipse2D.Double(x, y, 2, 2));
        }

        // shoulders with chest emblem
        g.setPaint(new GradientPaint(0, (float) (c + r * 0.3), suit.brighter(), 0, (float) (c + r), suit.darker()));
        g.fill(new RoundRectangle2D.Double(c - r * 0.92, c + r * 0.42, r * 1.84, r * 1.2, r * 1.1, r * 1.1));
        g.setColor(visor);
        PlayerLook.emblem(g, DECAL[avatar], c, c + r * 0.74, r * 0.16);

        // neck ring
        g.setColor(suit.darker().darker());
        g.fill(new RoundRectangle2D.Double(c - r * 0.24, c + r * 0.2, r * 0.48, r * 0.3, r * 0.2, r * 0.2));

        double hcx = c, hcy = c - r * 0.12, hr = r * 0.56;

        // antenna on some designs (drawn behind the helmet)
        if (avatar % 3 == 2) {
            g.setColor(new Color(190, 200, 220));
            g.setStroke(new BasicStroke((float) Math.max(1.5, r * 0.07)));
            g.draw(new Line2D.Double(hcx + hr * 0.55, hcy - hr * 0.75, hcx + hr * 0.85, hcy - hr * 1.35));
            g.setStroke(new BasicStroke(1f));
            g.setColor(visor);
            g.fill(new Ellipse2D.Double(hcx + hr * 0.85 - r * 0.07, hcy - hr * 1.35 - r * 0.07, r * 0.14, r * 0.14));
        }

        // helmet
        Ellipse2D helm = new Ellipse2D.Double(hcx - hr, hcy - hr, 2 * hr, 2 * hr);
        g.setPaint(new RadialGradientPaint((float) (hcx - hr * 0.35), (float) (hcy - hr * 0.4), (float) (hr * 1.7),
                new float[]{0f, 0.65f, 1f}, new Color[]{suit.brighter().brighter(), suit, suit.darker()}));
        g.fill(helm);
        g.setColor(new Color(255, 255, 255, 110));
        g.setStroke(new BasicStroke((float) Math.max(1.2, r * 0.05)));
        g.draw(helm);
        g.setStroke(new BasicStroke(1f));

        // visor: three shapes so avatars look different
        int style = avatar % 3;
        double vw = style == 1 ? hr * 1.5 : hr * 1.3;
        double vh = style == 0 ? hr * 0.95 : style == 1 ? hr * 0.62 : hr * 0.45;
        double vx = hcx - vw / 2, vy = hcy - vh / 2 + hr * 0.08;
        Shape visorShape = new RoundRectangle2D.Double(vx, vy, vw, vh, vh * 0.9, vh * 0.9);
        g.setPaint(new GradientPaint((float) vx, (float) vy, visor.brighter(),
                (float) (vx + vw), (float) (vy + vh), visor.darker().darker()));
        g.fill(visorShape);
        g.setColor(new Color(10, 16, 40, 200));
        g.setStroke(new BasicStroke((float) Math.max(1.2, r * 0.04)));
        g.draw(visorShape);
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(255, 255, 255, 140));
        g.fill(new Ellipse2D.Double(vx + vw * 0.14, vy + vh * 0.18, vw * 0.28, vh * 0.2));

        g.dispose();
        return img;
    }
}
