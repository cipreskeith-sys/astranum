package astranum.story;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.LinearGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Future;
import java.util.function.IntConsumer;

/**
 * The story scene. Only the current speaker is on screen: Eli when he speaks, NOVA when NOVA speaks.
 * When the speaker changes, the outgoing character fades out completely before the incoming one fades in,
 * so they never share the screen. NOVA's beam runs to the panel while NOVA is shown.
 */
public class DialogueBox extends JPanel {

    public enum Expression { HAPPY, CONFUSED, SURPRISED, WORRIED, EXCITED, DISAPPOINTED, DETERMINED }

    /** Who is talking. Only this character is on screen. */
    public enum Speaker { ELI, NOVA }

    /** One line of dialogue, optionally with answer choices. A line without a speaker is NOVA's. */
    public static final class Line {
        final Speaker speaker;
        final Expression expression;
        final String text;
        final List<String> choices;

        public Line(Expression expression, String text, String... choices) {
            this(Speaker.NOVA, expression, text, choices);
        }

        public Line(Speaker speaker, Expression expression, String text, String... choices) {
            this.speaker = speaker;
            this.expression = expression;
            this.text = text;
            this.choices = List.of(choices);
        }

        public String text() { return text; }
        public List<String> choices() { return choices; }
    }

    private static final int FRAME_MS = 30;
    /** How long a line waits for its voice before it types out with no audio (about 3.6 seconds). */
    private static final int VOICE_WAIT_FRAMES = 120;
    /** Presence change per frame during a speaker switch: about half a second for a full fade. */
    private static final float PRESENCE_STEP = 0.07f;

    private static final int PANEL_H = 222, PANEL_BOTTOM = 22, PANEL_MAX_W = 640, MARGIN = 24;
    private static final double REF_W = 1100, REF_H = 650;

    private static final Color CYAN = new Color(80, 220, 255);
    private static final Color GOLD = new Color(255, 214, 80);
    private static final Color TEXT = new Color(236, 244, 255);
    private static final Font NAME_FONT = new Font("Arial", Font.BOLD, 17);
    private static final Font TAG_FONT = new Font("Arial", Font.ITALIC, 13);
    private static final Font BODY_FONT = new Font("Arial", Font.PLAIN, 19);
    private static final Font SMALL_BODY_FONT = new Font("Arial", Font.PLAIN, 17);
    private static final Font HINT_FONT = new Font("Arial", Font.BOLD, 12);

    private static final Set<String> PLACES = Set.of(
            "mercury", "venus", "earth", "mars", "jupiter", "saturn", "uranus", "neptune",
            "astranum", "v.o.i.d", "nova", "eli", "reyes");
    private static final Set<String> MEMORY_WORDS = Set.of(
            "memory", "memories", "fragment", "fragments", "home", "truth", "signal");

    private final EliPortrait eli = new EliPortrait();
    private final NovaHologram nova = new NovaHologram();
    private final StoryBackdrop backdrop = new StoryBackdrop();
    private final JButton skipButton = new JButton("SKIP \u00BB");
    private final JButton continueButton = new JButton("CONTINUE \u00BB");
    private final JPanel choicePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    private final Timer frameTimer = new Timer(FRAME_MS, e -> onFrame());

    private List<Line> lines = List.of();
    private int index;
    private int frame;
    private boolean closing;
    private boolean typing;
    private boolean waitingVoice;
    private boolean waitingForChoice;
    private int waitFrames;
    private double charAcc;
    private int charPos;
    private double charsPerFrame = 0.9;
    private float sceneAlpha;
    private float panelReveal;   // 0..1, the panel eases in once per scene
    private float lineFade;      // 0..1, each new line's text eases in
    private Speaker shown = Speaker.NOVA;   // the one character currently on screen
    private float presence;                 // 0..1, how present the shown character is
    private double smoothed;
    private boolean speakingNow;
    private Future<VoiceService.Speech> pending;
    private VoiceService.Speech spoken;
    private IntConsumer onChoice = i -> { };
    private Runnable onFinished = () -> { };
    private Runnable closeAction = () -> { };

    public DialogueBox() {
        setOpaque(false);
        setLayout(null);
        setVisible(false);

        styleButton(skipButton, 13);
        skipButton.addActionListener(e -> beginClose());
        add(skipButton);

        styleButton(continueButton, 14);
        continueButton.addActionListener(e -> advance());
        add(continueButton);

        choicePanel.setOpaque(false);
        add(choicePanel);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                advance();
            }
        });
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y, width, height);
        layoutChildren();
    }

    @Override
    public void doLayout() {
        layoutChildren();
    }

    /**
     * Starts a conversation.
     * @param script          the lines to show, in order
     * @param choiceHandler   receives the index of the choice the player picked (may be null)
     * @param finishedHandler runs when the conversation ends, by reaching the end or by SKIP (may be null)
     */
    public void play(List<Line> script, IntConsumer choiceHandler, Runnable finishedHandler) {
        if (closing) finishNow();
        VoiceService.stop();
        lines = List.copyOf(script);
        onChoice = choiceHandler == null ? i -> { } : choiceHandler;
        onFinished = finishedHandler == null ? () -> { } : finishedHandler;
        index = 0;
        sceneAlpha = 0f;
        panelReveal = 0f;
        presence = 0f;
        shown = lines.isEmpty() ? Speaker.NOVA : lines.get(0).speaker;
        smoothed = 0;
        nova.hide();
        nova.appear();
        eli.enter();
        eli.setDim(false);
        nova.setDim(false);
        for (Line line : lines) VoiceService.request(voiceOf(line), line.text);
        setVisible(true);
        layoutChildren();
        frameTimer.start();
        if (lines.isEmpty()) beginClose();
        else showLine();
    }

    /** Closes the conversation, as if it had reached the end. */
    public void dismiss() {
        beginClose();
    }

    /** True while the scene is on screen, including the moment it fades out. */
    public boolean isPlaying() {
        return isVisible();
    }

    /** Click, key press or CONTINUE: finish the text if it is still typing, otherwise go to the next line. */
    public void advance() {
        if (!isVisible() || closing || waitingForChoice) return;
        if (waitingVoice) {
            beginTyping();
            completeTyping();
            return;
        }
        if (typing) {
            completeTyping();
            return;
        }
        index++;
        if (index >= lines.size()) beginClose();
        else showLine();
    }

    private void showLine() {
        Line line = lines.get(index);
        VoiceService.stop();
        spoken = null;
        typing = false;
        waitingVoice = true;
        waitFrames = 0;
        charPos = 0;
        charAcc = 0;
        lineFade = 0f;
        waitingForChoice = false;
        choicePanel.removeAll();

        pending = VoiceService.request(voiceOf(line), line.text);
        eli.setExpression(line.expression);
        nova.setTint(tintFor(line.expression));
        updateButtons();
        choicePanel.revalidate();
        repaint();
    }

    private void beginTyping() {
        waitingVoice = false;
        typing = true;
        Line line = lines.get(index);
        spoken = null;
        if (pending != null && pending.isDone() && VoiceService.isEnabled()) {
            try {
                spoken = pending.get();
            } catch (Exception e) {
                spoken = null;
            }
        }
        if (spoken != null) {
            VoiceService.play(spoken);
            double frames = Math.max(1, spoken.durationMs() / (double) FRAME_MS);
            charsPerFrame = Math.max(0.2, line.text.length() / frames);   // text finishes with the audio
        } else {
            charsPerFrame = 0.9;
        }
    }

    private void onFrame() {
        frame++;
        if (closing) {
            sceneAlpha = Math.max(0f, sceneAlpha - 0.09f);
            if (sceneAlpha <= 0f) finishNow();
            repaint();
            return;
        }
        sceneAlpha = Math.min(1f, sceneAlpha + 0.07f);
        panelReveal += (1f - panelReveal) * 0.1f;
        lineFade += (1f - lineFade) * 0.12f;
        eli.tick();
        nova.tick();

        if (waitingVoice) {
            waitFrames++;
            if (pending == null || pending.isDone() || waitFrames >= VOICE_WAIT_FRAMES) beginTyping();
        }
        if (typing) {
            int length = currentText().length();
            charAcc += charsPerFrame;
            charPos = (int) Math.min(length, charAcc);
            if (charPos >= length) completeTyping();
        }
        updateSpeaking();
        updatePresence();
        repaint();
    }

    /** Reads the live loudness of the voice and drives the mouth, waveform and NOVA's pulse. */
    private void updateSpeaking() {
        Line line = lines.get(index);
        boolean eliSpeaks = line.speaker == Speaker.ELI;
        boolean voicePlaying = spoken != null && VoiceService.isPlaying();
        boolean talking = typing || voicePlaying;

        double target = 0;
        if (voicePlaying) target = VoiceService.level();
        else if (typing) target = 0.2 + 0.35 * Math.abs(Math.sin(frame * 0.45));
        smoothed += (target - smoothed) * 0.55;

        speakingNow = talking;
        eli.setSpeaking(eliSpeaks && talking);
        eli.setMouthLevel(eliSpeaks ? smoothed : 0);
        nova.setSpeaking(!eliSpeaks && talking);
    }

    /**
     * Only one character is ever on screen. When the speaker changes, the shown character fades out
     * completely first; only then does the new speaker take the spot and fade in.
     */
    private void updatePresence() {
        if (lines.isEmpty()) return;
        Speaker want = lines.get(index).speaker;
        if (want == shown) {
            presence = Math.min(1f, presence + PRESENCE_STEP);
        } else {
            presence = Math.max(0f, presence - PRESENCE_STEP);
            if (presence <= 0f) shown = want;
        }
        boolean eliShown = shown == Speaker.ELI;
        eli.setFade(eliShown ? sceneAlpha * presence : 0f);
        nova.setFade(eliShown ? 0f : sceneAlpha * presence);
    }

    private void completeTyping() {
        typing = false;
        charPos = currentText().length();
        Line line = lines.get(index);
        if (!line.choices.isEmpty()) showChoices(line);
        updateButtons();
    }

    private void showChoices(Line line) {
        waitingForChoice = true;
        for (int i = 0; i < line.choices.size(); i++) {
            final int choice = i;
            JButton button = new JButton(line.choices.get(i));
            styleButton(button, 14);
            button.addActionListener(e -> pick(choice));
            choicePanel.add(button);
        }
        choicePanel.revalidate();
        choicePanel.repaint();
    }

    private void pick(int choice) {
        waitingForChoice = false;
        choicePanel.removeAll();
        onChoice.accept(choice);
        index++;
        if (index >= lines.size()) beginClose();
        else showLine();
    }

    /** Starts the fade out. Voice stops at once, so nothing keeps talking over the next scene. */
    private void beginClose() {
        if (closing || !isVisible()) return;
        closing = true;
        VoiceService.stop();
        typing = false;
        waitingVoice = false;
        waitingForChoice = false;
        choicePanel.removeAll();
        closeAction = onFinished;
        updateButtons();
    }

    private void finishNow() {
        frameTimer.stop();
        closing = false;
        lines = List.of();
        index = 0;
        spoken = null;
        pending = null;
        typing = false;
        waitingVoice = false;
        waitingForChoice = false;
        sceneAlpha = 0f;
        panelReveal = 0f;
        presence = 0f;
        choicePanel.removeAll();
        setVisible(false);
        Runnable done = closeAction;
        closeAction = () -> { };
        done.run();
    }

    /** Shows SKIP while the scene runs, CONTINUE between lines, and the answers when a choice is waiting. */
    private void updateButtons() {
        boolean live = isVisible() && !closing && !lines.isEmpty();
        skipButton.setVisible(live);
        continueButton.setVisible(live && !waitingForChoice);
        choicePanel.setVisible(live && waitingForChoice);
    }

    private String currentText() {
        return lines.get(index).text;
    }

    private static VoiceService.Voice voiceOf(Line line) {
        return line.speaker == Speaker.ELI ? VoiceService.Voice.ELI : VoiceService.Voice.NOVA;
    }

    private static Color tintFor(Expression e) {
        switch (e) {
            case WORRIED:
            case DISAPPOINTED: return new Color(255, 180, 110);
            case DETERMINED:   return new Color(170, 130, 255);
            default:           return CYAN;
        }
    }

    private static void styleButton(JButton b, int size) {
        b.setFocusable(false);
        b.setFont(new Font("Arial", Font.BOLD, size));
        b.setForeground(TEXT);
        b.setBackground(new Color(14, 34, 92));
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(90, 220, 255, 200), 1),
                BorderFactory.createEmptyBorder(5, 14, 5, 14)));
    }

    /** Scale for the characters. Based on the 1100x650 game canvas, clamped so they never get too small or large. */
    private static double scale(int w, int h) {
        return Math.max(0.7, Math.min(1.15, Math.min(w / REF_W, h / REF_H)));
    }

    /** The panel is right-aligned and scales with the window width, with a fixed height. */
    private static Rectangle panelBounds(int w, int h) {
        int pw = Math.min(PANEL_MAX_W, (int) (w * 0.58));
        return new Rectangle(w - pw - MARGIN, h - PANEL_H - PANEL_BOTTOM, pw, PANEL_H);
    }

    /** The single spot on the left where whichever character is speaking appears. */
    private static Point2D speakerSpot(int w, int h, double k) {
        return new Point2D.Double(w * 0.02 + 160 * k, h - 260 * k);
    }

    private void layoutChildren() {
        if (skipButton == null || continueButton == null || choicePanel == null) return;
        Rectangle p = panelBounds(getWidth(), getHeight());
        skipButton.setBounds(p.x + p.width - 124, p.y + 14, 104, 30);
        continueButton.setBounds(p.x + p.width - 218, p.y + p.height - 48, 194, 34);
        choicePanel.setBounds(p.x + 24, p.y + p.height - 48, p.width - 48, 36);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        double k = scale(w, h);

        g.setComposite(composite(sceneAlpha));
        backdrop.draw(g, w, h, frame);

        boolean anyoneShown = !lines.isEmpty() && presence > 0.01f;
        if (anyoneShown && shown == Speaker.ELI) {
            Graphics2D eg = (Graphics2D) g.create();
            eg.translate(w * 0.02, h - (EliPortrait.H + 20) * k);
            eg.scale(k, k);
            eli.draw(eg, 0, 0);
            eg.dispose();
        }

        Point2D spot = speakerSpot(w, h, k);
        if (anyoneShown && shown == Speaker.NOVA) {
            Graphics2D ng = (Graphics2D) g.create();
            ng.translate(spot.getX(), spot.getY());
            ng.scale(k, k);
            nova.draw(ng, -NovaHologram.W / 2, -NovaHologram.H / 2);
            ng.dispose();
            if (!lines.isEmpty()) {
                Rectangle p = panelBounds(w, h);
                if (panelReveal > 0.01f) transmission(g, spot, k, p);
            }
        }

        if (!lines.isEmpty()) paintPanel(g, panelBounds(w, h));
        g.dispose();
    }

    /** A light beam from NOVA's projector base to the panel, with pulses travelling along it. */
    private void transmission(Graphics2D g, Point2D spot, double k, Rectangle p) {
        double x0 = spot.getX(), y0 = spot.getY() + 140 * k;
        double x1 = p.x, y1 = p.y + p.height * 0.5;
        double cx = (x0 + x1) / 2, cy = y0 + 40;
        QuadCurve2D.Double curve = new QuadCurve2D.Double(x0, y0, cx, cy, x1, y1);

        Composite old = g.getComposite();
        g.setComposite(composite(sceneAlpha * panelReveal * presence));
        g.setPaint(new LinearGradientPaint(new Point2D.Double(x0, y0), new Point2D.Double(x1, y1),
                new float[]{0f, 1f}, new Color[]{alpha(CYAN, 30), alpha(CYAN, 120)}));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(curve);
        for (int i = 0; i < 3; i++) {
            double t = (frame * 0.008 + i / 3.0) % 1.0;
            double px = (1 - t) * (1 - t) * x0 + 2 * (1 - t) * t * cx + t * t * x1;
            double py = (1 - t) * (1 - t) * y0 + 2 * (1 - t) * t * cy + t * t * y1;
            g.setColor(alpha(CYAN, (int) (210 * Math.sin(Math.PI * t))));
            g.fill(new Ellipse2D.Double(px - 2.5, py - 2.5, 5, 5));
        }
        g.setComposite(old);
    }

    private void paintPanel(Graphics2D g, Rectangle p) {
        int px = p.x, py = p.y, pw = p.width, ph = p.height;
        Line line = lines.get(index);
        boolean eliSpeaks = line.speaker == Speaker.ELI;
        Color accent = eliSpeaks ? GOLD : CYAN;
        double pulse = 0.6 + 0.4 * Math.sin(frame * 0.12);

        Composite old = g.getComposite();
        g.setComposite(composite(sceneAlpha * panelReveal));
        int lift = (int) ((1 - panelReveal) * 14);
        g.translate(0, lift);

        RoundRectangle2D shape = new RoundRectangle2D.Double(px, py, pw, ph, 18, 18);

        for (int i = 3; i >= 1; i--) {
            g.setColor(new Color(70, 200, 255, 10 * i));
            g.setStroke(new BasicStroke(2f + i * 3f));
            g.draw(shape);
        }

        g.setPaint(new GradientPaint(px, py, new Color(10, 26, 78, 214), px, py + ph, new Color(4, 10, 38, 232)));
        g.fill(shape);

        Shape oc = g.getClip();
        g.clip(shape);
        g.setColor(new Color(120, 220, 255, 9));
        for (int y = py + (frame % 4); y < py + ph; y += 4) g.fillRect(px, y, pw, 1);
        int sweepX = px - 140 + (int) ((frame * 2) % (pw + 280));
        g.setPaint(new LinearGradientPaint(sweepX - 80, 0, sweepX + 80, 0, new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(120, 230, 255, 0), new Color(120, 230, 255, 26), new Color(120, 230, 255, 0)}));
        g.fillRect(px, py, pw, ph);
        g.setClip(oc);

        g.setColor(new Color(170, 235, 255, 70));
        g.drawLine(px + 18, py + 1, px + pw - 18, py + 1);
        g.setStroke(new BasicStroke(1.6f));
        g.setColor(new Color(80, 215, 255, 200));
        g.draw(shape);
        g.setStroke(new BasicStroke(2.4f));
        g.setColor(accent);
        bracket(g, px + 8, py + 8, 1, 1);
        bracket(g, px + pw - 8, py + 8, -1, 1);
        bracket(g, px + 8, py + ph - 8, 1, -1);
        bracket(g, px + pw - 8, py + ph - 8, -1, -1);

        g.setFont(NAME_FONT);
        FontMetrics fm = g.getFontMetrics();
        String name = eliSpeaks ? "ELI REYES" : "NOVA";
        int pillX = px + 22, pillY = py + 16, pillH = 32;
        int pillW = fm.stringWidth(name) + 46;
        g.setColor(new Color(8, 22, 64, 235));
        g.fillRoundRect(pillX, pillY, pillW, pillH, 16, 16);
        g.setColor(accent);
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(pillX, pillY, pillW, pillH, 16, 16);
        g.setColor(withAlpha(accent, (int) (120 + 110 * pulse)));
        g.fill(new Ellipse2D.Double(pillX + 12, pillY + 12, 8, 8));
        g.setColor(accent);
        g.drawString(name, pillX + 28, pillY + 22);

        g.setFont(TAG_FONT);
        String tag = "[" + line.expression.name().toLowerCase(Locale.ROOT) + "]";
        int tagX = pillX + pillW + 12;
        g.setColor(new Color(150, 200, 255, 220));
        g.drawString(tag, tagX, pillY + 21);
        int tagEnd = tagX + g.getFontMetrics().stringWidth(tag);

        int waveX = tagEnd + 16, waveEnd = px + pw - 140;
        if (waveEnd - waveX >= 60) drawWave(g, waveX, pillY + pillH / 2, waveEnd - waveX, 24, accent);

        g.setComposite(composite(sceneAlpha * panelReveal * lineFade));
        paintText(g, line, px, py, pw);
        g.setComposite(composite(sceneAlpha * panelReveal));

        if (!typing && !waitingForChoice && !closing) {
            g.setFont(HINT_FONT);
            g.setColor(new Color(150, 220, 255, (int) (140 + 80 * pulse)));
            g.drawString("CLICK / ENTER TO CONTINUE", px + 26, py + ph - 22);
        }

        g.translate(0, -lift);
        g.setComposite(old);
    }

    /** Dialogue text, typed out. The newest few letters are slightly dimmer so typing feels smooth. */
    private void paintText(Graphics2D g, Line line, int px, int py, int pw) {
        int textX = px + 28;
        int maxW = pw - 56;
        g.setFont(BODY_FONT);
        List<String> wrapped = wrap(line.text, g.getFontMetrics(), maxW);
        int lineH = 28;
        if (wrapped.size() > 3) {
            g.setFont(SMALL_BODY_FONT);
            wrapped = wrap(line.text, g.getFontMetrics(), maxW);
            lineH = 25;
        }
        FontMetrics fm = g.getFontMetrics();
        int y = py + 84;
        int remaining = charPos;
        for (String ln : wrapped) {
            if (remaining <= 0) break;
            int take = Math.min(ln.length(), remaining);
            String part = ln.substring(0, take);
            if (typing && take > 6) {
                String solid = part.substring(0, part.length() - 6);
                drawHighlighted(g, fm, solid, textX, y);
                g.setColor(new Color(TEXT.getRed(), TEXT.getGreen(), TEXT.getBlue(), 150));
                g.drawString(part.substring(part.length() - 6), textX + fm.stringWidth(solid), y);
            } else {
                drawHighlighted(g, fm, part, textX, y);
            }
            remaining -= ln.length() + 1;
            y += lineH;
        }
    }

    private void drawWave(Graphics2D g, int x, int yc, int w, int h, Color color) {
        int bars = Math.max(10, w / 7);
        int step = w / bars;
        for (int i = 0; i < bars; i++) {
            double amp;
            if (speakingNow) {
                double wobble = 0.5 + 0.5 * Math.sin(frame * 0.45 + i * 0.8) * Math.cos(frame * 0.21 + i * 0.37);
                amp = 0.12 + 0.88 * Math.abs(wobble) * (0.3 + 0.7 * smoothed);
            } else {
                amp = 0.12 + 0.08 * Math.sin(frame * 0.08 + i * 0.5);
            }
            int bh = Math.max(3, (int) (h * Math.min(1, amp)));
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), speakingNow ? 230 : 100));
            g.fill(new RoundRectangle2D.Double(x + i * step, yc - bh / 2.0, 3.5, bh, 3, 3));
        }
    }

    private static void bracket(Graphics2D g, int x, int y, int dx, int dy) {
        int c = 24;
        g.drawLine(x, y, x + dx * c, y);
        g.drawLine(x, y, x, y + dy * c);
    }

    private void drawHighlighted(Graphics2D g, FontMetrics fm, String part, int x, int y) {
        int cx = x;
        for (String word : part.split(" ", -1)) {
            g.setColor(colorFor(word));
            g.drawString(word, cx, y);
            cx += fm.stringWidth(word + " ");
        }
    }

    private static Color colorFor(String word) {
        String key = word.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z.]", "")
                .replaceAll("^\\.+|\\.+$", "");
        if (PLACES.contains(key)) return GOLD;
        if (MEMORY_WORDS.contains(key)) return CYAN;
        return TEXT;
    }

    private static List<String> wrap(String text, FontMetrics fm, int maxWidth) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : text.split(" ")) {
            String trial = cur.length() == 0 ? word : cur + " " + word;
            if (fm.stringWidth(trial) > maxWidth && cur.length() > 0) {
                out.add(cur.toString());
                cur = new StringBuilder(word);
            } else {
                cur = new StringBuilder(trial);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    private static AlphaComposite composite(float a) {
        return AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, a)));
    }

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    private static Color withAlpha(Color c, int a) {
        return alpha(c, a);
    }
}