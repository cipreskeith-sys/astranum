
import java.awt.*;
import java.awt.font.TextLayout;
import java.awt.geom.*;

/**
 * Draws the ASTRANUM login / registration screen.
 * No authentication logic lives here: ASTRANUM still owns the form fields,
 * validation and AccountManager calls.
 */
public class AuthScreenRenderer {
    static final int PW = 460, TOP = 164;
    static final Color CYAN = new Color(20, 205, 255), PURPLE = new Color(182, 95, 255);

    private final ASTRANUM game;
    private final double[] anim = new double[3];
    private int hover = -1;

    AuthScreenRenderer(ASTRANUM game){ this.game = game; }

    int n(){ return Math.max(2, game.fields.size()); }
    boolean reg(){ return game.registerTab; }
    int px(){ return ASTRANUM.GW / 2 - PW / 2; }

    Rectangle fieldRect(int i){ return new Rectangle(px() + 36, TOP + 84 + i * 64, PW - 72, 42); }
    Rectangle passwordToggleRect(int i){
        Rectangle r = fieldRect(i);
        return new Rectangle(r.x + r.width - 70, r.y + 4, 62, r.height - 8);
    }
    Rectangle primaryRect(){ return new Rectangle(px() + 36, TOP + 84 + (n() - 1) * 64 + 42 + 22, PW - 72, 44); }
    Rectangle secondaryRect(){ Rectangle p = primaryRect(); return new Rectangle(p.x, p.y + 52, p.width, 44); }
    Rectangle linkRect(){ return new Rectangle(px() + 36, secondaryRect().y + secondaryRect().height + 16, PW - 72, 20); }
    void hover(Point p){
        int h = -1;
        for (int i = 0; i < game.fields.size(); i++){
            if (game.fields.get(i).secret && passwordToggleRect(i).contains(p)){
                hover = -1;
                game.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                return;
            }
        }
        if (primaryRect().contains(p)) h = 0;
        else if (secondaryRect().contains(p)) h = 1;
        else if (!reg() && linkRect().contains(p)) h = 2;
        hover = h;
        game.setCursor(Cursor.getPredefinedCursor(h >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    static Color alpha(Color c, int a){
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    void draw(Graphics2D g2){
        for (int i = 0; i < anim.length; i++) anim[i] += ((hover == i ? 1 : 0) - anim[i]) * 0.22;
        title(g2);
        panel(g2);
        footer(g2);
    }

    void title(Graphics2D g2){
        int GW = ASTRANUM.GW, t = game.frameCount;
        double pulse = 1 + Math.sin(t * 0.05) * 0.015;
        AffineTransform old = g2.getTransform();
        g2.translate(GW / 2.0, 102);
        g2.scale(pulse, pulse);
        Font tf = new Font("Arial", Font.BOLD | Font.ITALIC, 72);
        g2.setFont(tf);
        String s = "ASTRANUM";
        int w = g2.getFontMetrics().stringWidth(s);
        Shape ts = new TextLayout(s, tf, g2.getFontRenderContext())
            .getOutline(AffineTransform.getTranslateInstance(-w / 2.0, 0));
        for (int i = 3; i >= 1; i--){
            g2.setColor(new Color(0, 175, 255, 22));
            g2.setStroke(new BasicStroke(i * 6f));
            g2.draw(ts);
        }
        g2.setPaint(new GradientPaint(0, -56, Color.WHITE, 0, 6, new Color(35, 145, 255)));
        g2.fill(ts);
        g2.setStroke(new BasicStroke(2.4f));
        g2.setColor(new Color(80, 215, 255, 230));
        g2.draw(ts);
        g2.setStroke(new BasicStroke(1.8f));
        g2.setColor(new Color(255, 166, 63, 235));
        g2.draw(new Arc2D.Double(-w / 2.0 - 40, -62, w + 80, 84, 20, 145, Arc2D.OPEN));
        g2.setColor(new Color(20, 190, 255, 220));
        g2.draw(new Arc2D.Double(-w / 2.0 - 58, -52, w + 116, 70, 195, 150, Arc2D.OPEN));
        g2.setStroke(new BasicStroke(1f));
        g2.setTransform(old);

        g2.setFont(new Font("Arial", Font.BOLD | Font.ITALIC, 18));
        FontMetrics fm = g2.getFontMetrics();
        String sub = "S P A C E   A D V E N T U R E";
        int sw = fm.stringWidth(sub), cx = GW / 2, y = 140;
        g2.setColor(new Color(0, 170, 255, 70));
        g2.drawString(sub, cx - sw / 2 + 1, y + 1);
        g2.setPaint(new GradientPaint(0, y - 14, Color.WHITE, 0, y, new Color(80, 205, 255)));
        g2.drawString(sub, cx - sw / 2, y);
        g2.setStroke(new BasicStroke(2f));
        for (int k = 0; k < 2; k++){
            int ly = y - 9 + k * 5, len = 110 - k * 30;
            g2.setColor(new Color(40, 190, 255, 200 - k * 70));
            g2.drawLine(cx - sw / 2 - 18 - len, ly, cx - sw / 2 - 18, ly);
            g2.drawLine(cx + sw / 2 + 18, ly, cx + sw / 2 + 18 + len, ly);
        }
        g2.setStroke(new BasicStroke(1f));
    }

    void panel(Graphics2D g2){
        int x = px(), y = TOP, w = PW, h = (secondaryRect().y + secondaryRect().height + (reg() ? 36 : 82)) - TOP, c = 22;
        Shape shape = ASTRANUM.poly(x + c, y, x + w - c, y, x + w, y + c, x + w, y + h - c,
                                    x + w - c, y + h, x + c, y + h, x, y + h - c, x, y + c);
        g2.setColor(new Color(0, 170, 255, 34));
        g2.setStroke(new BasicStroke(16f));
        g2.draw(shape);
        g2.setColor(new Color(0, 190, 255, 50));
        g2.setStroke(new BasicStroke(8f));
        g2.draw(shape);
        g2.setPaint(new GradientPaint(x, y, new Color(10, 22, 70, 238), x, y + h, new Color(3, 8, 34, 245)));
        g2.fill(shape);

        Shape oc = g2.getClip();
        g2.clip(shape);
        g2.setPaint(new GradientPaint(x, y, new Color(0, 115, 195, 165), x, y + 46, new Color(0, 40, 110, 95)));
        g2.fillRect(x, y, w, 46);
        g2.setClip(oc);
        g2.setStroke(new BasicStroke(1.6f));
        g2.setColor(new Color(60, 210, 255, 170));
        g2.drawLine(x + 10, y + 46, x + w - 10, y + 46);

        g2.setPaint(new GradientPaint(x, y, new Color(90, 230, 255), x, y + h, new Color(20, 110, 235)));
        g2.setStroke(new BasicStroke(3f));
        g2.draw(shape);
        g2.setStroke(new BasicStroke(1.2f));
        g2.setColor(new Color(120, 220, 255, 90));
        g2.draw(ASTRANUM.poly(x + c + 6, y + 6, x + w - c - 6, y + 6, x + w - 6, y + c + 2, x + w - 6, y + h - c - 2,
                              x + w - c - 6, y + h - 6, x + c + 6, y + h - 6, x + 6, y + h - c - 2, x + 6, y + c + 2));

        g2.setStroke(new BasicStroke(2.2f));
        g2.setColor(new Color(40, 200, 255, 170));
        for (int k = 0; k < 3; k++){
            int hx = x + 24 + k * 9;
            g2.drawLine(hx, y + 36, hx + 14, y + 10);
            g2.drawLine(x + w - 24 - k * 9, y + 36, x + w - 38 - k * 9, y + 10);
        }
        g2.setStroke(new BasicStroke(1f));

        g2.setFont(new Font("Arial", Font.BOLD | Font.ITALIC, 26));
        String head = reg() ? "REGISTER" : "LOGIN";
        int hw = g2.getFontMetrics().stringWidth(head);
        g2.setColor(new Color(0, 190, 255, 90));
        g2.drawString(head, ASTRANUM.GW / 2 - hw / 2 + 1, y + 35);
        g2.setColor(Color.WHITE);
        g2.drawString(head, ASTRANUM.GW / 2 - hw / 2, y + 34);

        for (int i = 0; i < game.fields.size(); i++) field(g2, i);

        button(g2, primaryRect(), 0, reg() ? "CREATE ACCOUNT" : "LOG IN", reg() ? 2 : 0, false);
        button(g2, secondaryRect(), 1, reg() ? "BACK TO LOGIN" : "PLAY AS GUEST", reg() ? 3 : 1, true);
        if (!reg()) link(g2);
        message(g2);
    }

    void field(Graphics2D g2, int i){
        ASTRANUM.InputField f = game.fields.get(i);
        Rectangle r = fieldRect(i);
        boolean focus = (i == game.fieldFocus);
        int arc = r.height;
        if (focus){
            g2.setColor(new Color(0, 210, 255, 45));
            g2.fillRoundRect(r.x - 4, r.y - 4, r.width + 8, r.height + 8, arc + 8, arc + 8);
        }
        g2.setPaint(new GradientPaint(r.x, r.y, new Color(10, 20, 70, 240), r.x, r.y + r.height, new Color(4, 8, 38, 245)));
        g2.fillRoundRect(r.x, r.y, r.width, r.height, arc, arc);
        g2.setStroke(new BasicStroke(focus ? 2.6f : 1.6f));
        g2.setColor(focus ? CYAN : new Color(50, 120, 220));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, arc, arc);
        g2.setStroke(new BasicStroke(1f));

        int ix = r.x + 28, iy = r.y + r.height / 2;
        Graphics2D ic = (Graphics2D)g2.create();
        ic.translate(ix, iy);
        ic.setColor(new Color(190, 225, 255));
        if (i == 0){
            ic.fillOval(-5, -10, 10, 10);
            ic.fillRoundRect(-9, 1, 18, 9, 8, 8);
        } else {
            ic.setStroke(new BasicStroke(2f));
            ic.drawArc(-5, -11, 10, 12, 0, 180);
            ic.setStroke(new BasicStroke(1f));
            ic.fillRoundRect(-8, -2, 16, 12, 4, 4);
            ic.setColor(new Color(10, 20, 70));
            ic.fillOval(-2, 2, 4, 4);
        }
        ic.dispose();

        int tx = r.x + 56;
        int maxW = f.secret ? passwordToggleRect(i).x - tx - 8 : r.width - 80;
        String raw = f.value.toString();
        if (raw.isEmpty()){
            g2.setFont(new Font("Arial", Font.ITALIC, 18));
            g2.setColor(new Color(125, 150, 200));
            String ph = f.label.charAt(0) + f.label.substring(1).toLowerCase();
            g2.drawString(ph, tx, r.y + (r.height + g2.getFontMetrics().getAscent()) / 2 - 3);
        }
        g2.setFont(new Font("Arial", Font.PLAIN, 20));
        FontMetrics fm = g2.getFontMetrics();
        String t = f.secret && !f.visible ? "\u2022".repeat(raw.length()) : raw;
        while (fm.stringWidth(t) > maxW && t.length() > 1) t = t.substring(1);
        int ty = r.y + (r.height + fm.getAscent()) / 2 - 3;
        g2.setColor(Color.WHITE);
        g2.drawString(t, tx, ty);
        if (f.secret){
            Rectangle toggle = passwordToggleRect(i);
            g2.setFont(new Font("Arial", Font.BOLD, 11));
            g2.setColor(f.visible ? CYAN : new Color(155, 195, 235));
            String label = f.visible ? "HIDE" : "SHOW";
            FontMetrics toggleMetrics = g2.getFontMetrics();
            g2.drawString(label, toggle.x + (toggle.width - toggleMetrics.stringWidth(label)) / 2,
                r.y + (r.height + toggleMetrics.getAscent()) / 2 - 3);
        }
        if (focus && (game.frameCount / 30) % 2 == 0)
            g2.fillRect(tx + fm.stringWidth(t) + 2, r.y + 10, 2, r.height - 20);
    }

    Shape hex(Rectangle r){
        int c = r.height / 3;
        return ASTRANUM.poly(r.x + c, r.y, r.x + r.width - c, r.y, r.x + r.width, r.y + r.height / 2.0,
                             r.x + r.width - c, r.y + r.height, r.x + c, r.y + r.height, r.x, r.y + r.height / 2.0);
    }

    void button(Graphics2D g2, Rectangle r, int idx, String text, int icon, boolean purple){
        double a = anim[idx];
        Color accent = purple ? PURPLE : CYAN;
        AffineTransform old = g2.getTransform();
        double sc = 1 + 0.03 * a;
        g2.translate(r.getCenterX(), r.getCenterY());
        g2.scale(sc, sc);
        g2.translate(-r.getCenterX(), -r.getCenterY());
        Shape hex = hex(r);
        if (a > 0.02){
            g2.setColor(alpha(accent, (int)(70 * a)));
            g2.fillRoundRect(r.x - 6, r.y - 5, r.width + 12, r.height + 10, 28, 28);
        }
        Color t0 = purple ? ASTRANUM.blend(new Color(70, 35, 170), new Color(125, 62, 228), a)
                          : ASTRANUM.blend(new Color(0, 145, 215), new Color(40, 195, 250), a);
        Color t1 = purple ? ASTRANUM.blend(new Color(35, 15, 105), new Color(65, 25, 150), a)
                          : ASTRANUM.blend(new Color(0, 80, 160), new Color(0, 125, 205), a);
        g2.setPaint(new GradientPaint(r.x, r.y, t0, r.x, r.y + r.height, t1));
        g2.fill(hex);
        Shape oc = g2.getClip();
        g2.clip(hex);
        g2.setColor(new Color(255, 255, 255, (int)(34 + 34 * a)));
        g2.fillRect(r.x, r.y, r.width, r.height / 2 - 2);
        g2.setClip(oc);
        g2.setStroke(new BasicStroke((float)(2.4 + a)));
        g2.setColor(ASTRANUM.blend(accent, Color.WHITE, 0.25 * a));
        g2.draw(hex);
        g2.setStroke(new BasicStroke(1f));

        g2.setFont(new Font("Arial", Font.BOLD | Font.ITALIC, 19));
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(text), total = 26 + 10 + tw;
        int sx = r.x + (r.width - total) / 2, cy = r.y + r.height / 2;
        icon(g2, icon, sx + 13, cy);
        g2.setColor(Color.WHITE);
        g2.drawString(text, sx + 36, cy + fm.getAscent() / 2 - 2);
        g2.setTransform(old);
    }

    void icon(Graphics2D g2, int type, int cx, int cy){
        Graphics2D ic = (Graphics2D)g2.create();
        ic.translate(cx, cy);
        ic.setColor(Color.WHITE);
        ic.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (type){
            case 0: ic.drawLine(-4, -5, -4, 5); ic.drawLine(-4, 0, 4, 0); ic.drawLine(4, -5, 4, 5); break;
            case 1: ic.drawOval(-5, -5, 10, 10); ic.drawLine(0, -8, 0, -2); break;
            case 2: ic.drawLine(-5, 0, 5, 0); ic.drawLine(0, -5, 0, 5); break;
            case 3: ic.drawLine(-5, -5, 5, 5); ic.drawLine(-5, 5, 5, -5); break;
            default: break;
        }
        ic.dispose();
    }

    void message(Graphics2D g2){
        g2.setFont(new Font("Arial", Font.BOLD, 14));
        if (!game.formError.isEmpty()){
            g2.setColor(new Color(255, 110, 110));
            game.drawCentered(g2, game.formError, 585);
        } else if (!game.formInfo.isEmpty()){
            g2.setColor(new Color(130, 255, 160));
            game.drawCentered(g2, game.formInfo, 585);
        }
    }

    void footer(Graphics2D g2){
        g2.setStroke(new BasicStroke(2f));
        g2.setColor(new Color(90, 230, 255, 180));
        g2.drawLine(330, 595, 450, 595);
        g2.drawLine(650, 595, 770, 595);

        g2.setFont(new Font("Arial", Font.BOLD | Font.ITALIC, 18));
        g2.setColor(new Color(135, 225, 255));
        game.drawCentered(g2, "Blast. Explore. Survive.", 607);
    }

    void link(Graphics2D g2){
        Rectangle r = linkRect();
        g2.setFont(new Font("Arial", Font.BOLD, 13));
        g2.setColor(new Color(120, 220, 255));
        String txt = "NEW PILOT? REGISTER";
        int x = r.x + (r.width - g2.getFontMetrics().stringWidth(txt)) / 2;
        g2.drawString(txt, x, r.y + 15);
    }
}
