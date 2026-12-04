package astranum.story;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Future;
import java.util.function.IntConsumer;

/**
 * The story scene. Eli is drawn on the left, NOVA's hologram sits above the panel on the right, and the dialogue
 * panel has its own band on the right, so nothing overlaps. Each line is spoken through VoiceService: the text types
 * out in step with the audio, the mouth and sound wave follow the real loudness, and SKIP ends the scene at once.
 */
public class DialogueBox extends JPanel {

    public enum Expression { HAPPY, CONFUSED, SURPRISED, WORRIED, EXCITED, DISAPPOINTED, DETERMINED }

    /** Who is talking. Eli is shown on the left, NOVA as a hologram on the right. */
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

    private static final int ELI_X = 24;
    private static final int PANEL_X = 440;
    private static final int PANEL_W = 620;
    private static final int PANEL_H = 230;
    private static final int PANEL_BOTTOM = 26;

    private static final Color CYAN = new Color(70, 220, 255);
    private static final Color GOLD = new Color(255, 215, 60);
    private static final Color TEXT = new Color(236, 244, 255);
    private static final Font NAME_FONT = new Font("Arial", Font.BOLD, 17);
    private static final Font TAG_FONT = new Font("Arial", Font.ITALIC, 13);
    private static final Font BODY_FONT = new Font("Arial", Font.PLAIN, 17);
    private static final Font SMALL_BODY_FONT = new Font("Arial", Font.PLAIN, 15);
    private static final Font HINT_FONT = new Font("Arial", Font.BOLD, 12);

    private static final Set<String> PLACES = Set.of(
            "mercury", "venus", "earth", "mars", "jupiter", "saturn", "uranus", "neptune",
            "astranum", "v.o.i.d", "nova", "eli", "reyes");
    private static final Set<String> MEMORY_WORDS = Set.of(
            "memory", "memories", "fragment", "fragments", "home", "truth", "signal");

    private final EliPortrait eli = new EliPortrait();
    private final NovaHologram nova = new NovaHologram();
    private final JButton skipButton = new JButton("SKIP");
    private final JPanel choicePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    private final Timer frameTimer = new Timer(FRAME_MS, e -> onFrame());
    private final Random rnd = new Random(7);
    private final double[][] motes = new double[36][4];

    private List<Line> lines = List.of();
    private int index;
    private int frame;
    private boolean closing;
    private boolean novaAppeared;
    private boolean typing;
    private boolean waitingVoice;
    private boolean waitingForChoice;
    private int waitFrames;
    private double charAcc;
    private int charPos;
    private double charsPerFrame = 0.9;
    private float sceneAlpha;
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

        choicePanel.setOpaque(false);
        add(choicePanel);

        for (double[] m : motes) {
            m[0] = rnd.nextDouble();
            m[1] = rnd.nextDouble();
            m[2] = 0.0012 + rnd.nextDouble() * 0.0025;
            m[3] = 1 + rnd.nextInt(2);
        }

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
        novaAppeared = false;
        sceneAlpha = 0f;
        nova.hide();
        eli.enter();
        for (Line line : lines) VoiceService.request(voiceOf(line), line.text);   // prepare every voice in the background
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

    /** Click or key press: finish the text if it is still typing, otherwise go to the next line. */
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
        waitingForChoice = false;
        choicePanel.removeAll();
        choicePanel.revalidate();
        choicePanel.repaint();

        pending = VoiceService.request(voiceOf(line), line.text);
        eli.setExpression(line.expression);
        nova.setTint(tintFor(line.expression));
        boolean eliSpeaks = line.speaker == Speaker.ELI;
        eli.setDim(!eliSpeaks);
        nova.setDim(eliSpeaks);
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
            charsPerFrame = 0.9;                                          // silent text: about 30 characters a second
        }
        if (line.speaker == Speaker.NOVA && !novaAppeared) {
            nova.appear();
            novaAppeared = true;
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
        eli.tick();
        nova.tick();
        eli.setFade(sceneAlpha);
        nova.setFade(sceneAlpha);
        moveMotes();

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
        repaint();
    }

    /** Reads the live loudness of the voice and moves the mouth, sound wave and expression to match. */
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

    private void completeTyping() {
        typing = false;
        charPos = currentText().length();
        Line line = lines.get(index);
        if (!line.choices.isEmpty()) showChoices(line);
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
        choicePanel.removeAll();
        setVisible(false);
        Runnable done = closeAction;
        closeAction = () -> { };
        done.run();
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
            case DISAPPOINTED: return new Color(255, 170, 80);
            case DETERMINED: return new Color(200, 120, 255);
            default: return CYAN;
        }
    }

    private static void styleButton(JButton b, int size) {
        b.setFocusable(false);
        b.setFont(new Font("Arial", Font.BOLD, size));
        b.setForeground(TEXT);
        b.setBackground(new Color(16, 38, 96));
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CYAN, 1),
                BorderFactory.createEmptyBorder(5, 14, 5, 14)));
    }

    private int panelTop(int h) {
        return h - PANEL_BOTTOM - PANEL_H;
    }

    private void layoutChildren() {
        if (skipButton == null || choicePanel == null) return;
        int py = panelTop(getHeight());
        skipButton.setBounds(PANEL_X + PANEL_W - 100, py + 14, 80, 26);
        choicePanel.setBounds(PANEL_X + 24, py + PANEL_H - 52, PANEL_W - 48, 36);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();

        g.setComposite(alpha(sceneAlpha));
        paintScrim(g, w, h);
        paintMotes(g, w, h);
        eli.draw(g, ELI_X, h - EliPortrait.H - 12);
        nova.draw(g, PANEL_X + PANEL_W - NovaHologram.W - 24, panelTop(h) - NovaHologram.H - 16);
        if (!lines.isEmpty()) paintPanel(g);
        g.dispose();
    }

    private void paintScrim(Graphics2D g, int w, int h) {
        g.setPaint(new GradientPaint(0, h - 360, new Color(4, 8, 30, 0), 0, h, new Color(4, 8, 30, 215)));
        g.fillRect(0, h - 360, w, 360);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.6, h), 520f, new float[]{0f, 1f},
                new Color[]{new Color(120, 60, 220, 55), new Color(120, 60, 220, 0)}));
        g.fillRect(0, h - 360, w, 360);
    }

    private void paintMotes(Graphics2D g, int w, int h) {
        for (int i = 0; i < motes.length; i++) {
            double[] m = motes[i];
            int a = (int) (70 + 60 * Math.sin(frame * 0.09 + i));
            g.setColor(new Color(190, 230, 255, Math.max(0, Math.min(255, a))));
            double s = m[3];
            g.fill(new Ellipse2D.Double(m[0] * w, h * (0.45 + 0.55 * m[1]), s, s));
        }
    }

    private void moveMotes() {
        for (double[] m : motes) {
            m[1] -= m[2];
            if (m[1] < 0) {
                m[1] = 1;
                m[0] = rnd.nextDouble();
            }
        }
    }

    private void paintPanel(Graphics2D g) {
        int px = PANEL_X;
        int py = panelTop(getHeight());
        int pw = PANEL_W;
        int ph = PANEL_H;
        Line line = lines.get(index);

        RoundRectangle2D shape = new RoundRectangle2D.Double(px, py, pw, ph, 22, 22);
        g.setPaint(new GradientPaint(px, py, new Color(14, 30, 84, 226), px, py + ph, new Color(6, 12, 42, 236)));
        g.fill(shape);
        g.setColor(new Color(60, 190, 255, 45));
        g.setStroke(new BasicStroke(9f));
        g.draw(shape);
        g.setColor(CYAN);
        g.setStroke(new BasicStroke(2f));
        g.draw(shape);

        g.setColor(GOLD);
        g.setStroke(new BasicStroke(2.5f));
        g.drawLine(px + 12, py + 40, px + 12, py + 12);
        g.drawLine(px + 12, py + 12, px + 40, py + 12);
        g.drawLine(px + pw - 12, py + ph - 40, px + pw - 12, py + ph - 12);
        g.drawLine(px + pw - 12, py + ph - 12, px + pw - 40, py + ph - 12);

        // Nameplate, then the expression tag, then the sound wave in the space left before SKIP.
        boolean eliSpeaks = line.speaker == Speaker.ELI;
        String name = eliSpeaks ? "ELI REYES" : "NOVA";
        Color nameColor = eliSpeaks ? GOLD : CYAN;
        g.setFont(NAME_FONT);
        int pillW = g.getFontMetrics().stringWidth(name) + 28;
        int pillX = px + 22;
        int pillY = py + 16;
        g.setColor(new Color(10, 26, 70, 235));
        g.fillRoundRect(pillX, pillY, pillW, 30, 14, 14);
        g.setColor(nameColor);
        g.setStroke(new BasicStroke(1.6f));
        g.drawRoundRect(pillX, pillY, pillW, 30, 14, 14);
        g.drawString(name, pillX + 14, pillY + 21);

        g.setFont(TAG_FONT);
        String tag = "[" + line.expression.name().toLowerCase(Locale.ROOT) + "]";
        int tagX = pillX + pillW + 12;
        g.setColor(new Color(150, 220, 255, 220));
        g.drawString(tag, tagX, pillY + 21);
        int tagEnd = tagX + g.getFontMetrics().stringWidth(tag);

        int waveX = tagEnd + 16;
        int waveEnd = px + pw - 112;
        if (waveEnd - waveX >= 60) drawWave(g, waveX, pillY + 4, waveEnd - waveX, 22, nameColor);

        // Dialogue text, highlighted and typed out.
        int maxW = pw - 48;
        g.setFont(BODY_FONT);
        List<String> wrapped = wrap(line.text, g.getFontMetrics(), maxW);
        if (wrapped.size() > 4) {
            g.setFont(SMALL_BODY_FONT);
            wrapped = wrap(line.text, g.getFontMetrics(), maxW);
        }
        FontMetrics fm = g.getFontMetrics();
        int textX = px + 24;
        int y = py + 72;
        int remaining = charPos;
        for (String ln : wrapped) {
            if (remaining <= 0) break;
            String part = ln.substring(0, Math.min(ln.length(), remaining));
            drawHighlighted(g, fm, part, textX, y);
            remaining -= ln.length() + 1;
            y += 25;
        }

        if (!typing && !waitingForChoice && !closing) {
            drawGlowArrow(g, px + pw - 36, py + ph - 30);
            g.setFont(HINT_FONT);
            g.setColor(new Color(150, 220, 255, 200));
            String hint = "CLICK / ENTER";
            int hw = g.getFontMetrics().stringWidth(hint);
            g.drawString(hint, px + pw - 52 - hw, py + ph - 24);
        }
    }

    private void drawWave(Graphics2D g, int x, int y, int w, int h, Color color) {
        int bars = Math.max(10, w / 6);
        int step = w / bars;
        for (int i = 0; i < bars; i++) {
            double amp;
            if (speakingNow) {
                double wobble = 0.5 + 0.5 * Math.sin(frame * 0.5 + i * 0.9) * Math.cos(frame * 0.23 + i * 0.37);
                amp = 0.15 + 0.85 * Math.abs(wobble) * (0.25 + 0.75 * smoothed);
            } else {
                amp = 0.1;
            }
            int bh = Math.max(3, (int) (h * Math.min(1, amp)));
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), speakingNow ? 230 : 90));
            g.fillRoundRect(x + i * step, y + (h - bh) / 2, 3, bh, 3, 3);
        }
    }

    private void drawGlowArrow(Graphics2D g, int cx, int cy) {
        double pulse = 0.5 + 0.5 * Math.sin(frame * 0.2);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), 18f, new float[]{0f, 1f},
                new Color[]{new Color(70, 220, 255, (int) (110 * pulse) + 30), new Color(70, 220, 255, 0)}));
        g.fillOval(cx - 18, cy - 18, 36, 36);
        g.setColor(new Color(160, 240, 255, (int) (120 + 110 * pulse)));
        g.fillPolygon(new Polygon(new int[]{cx - 6, cx - 6, cx + 7}, new int[]{cy - 7, cy + 7, cy}, 3));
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

    private static AlphaComposite alpha(float a) {
        return AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, a)));
    }
}