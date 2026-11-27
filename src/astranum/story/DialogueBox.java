package astranum.story;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Sci-fi dialogue panel for the astronaut. Text types out letter by letter. Clicking the box
 * (or calling advance() from a key binding) finishes the line, then moves on. SKIP ends the
 * whole conversation. Lines with choices pause until the player picks one.
 */
public class DialogueBox extends JPanel {

    public enum Expression { HAPPY, CONFUSED, SURPRISED, WORRIED, EXCITED, DISAPPOINTED }

    /** One line of astronaut dialogue, optionally with answer choices. */
    public static final class Line {
        final Expression expression;
        final String text;
        final List<String> choices;

        public Line(Expression expression, String text, String... choices) {
            this.expression = expression;
            this.text = text;
            this.choices = List.of(choices);
        }

        public String text() { return text; }
        public List<String> choices() { return choices; }
    }

    private static final Color BG = new Color(8, 20, 48, 230);
    private static final Color EDGE = new Color(0, 190, 255);
    private static final Color GOLD = new Color(255, 215, 40);

    private final JLabel expressionTag = new JLabel();
    private final JTextArea body = new JTextArea();
    private final JPanel choicePanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
    private final JButton skipButton = new JButton("SKIP");
    private final Timer typewriter;

    private List<Line> lines = List.of();
    private int index;
    private int charPos;
    private boolean waitingForChoice;
    private IntConsumer onChoice = i -> { };
    private Runnable onFinished = () -> { };

    public DialogueBox() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        setPreferredSize(new Dimension(720, 190));

        JLabel name = new JLabel("ASTRONAUT");
        name.setForeground(GOLD);
        name.setFont(new Font("SansSerif", Font.BOLD, 16));

        expressionTag.setForeground(new Color(120, 220, 255));
        expressionTag.setFont(new Font("SansSerif", Font.ITALIC, 12));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(name, BorderLayout.WEST);
        header.add(expressionTag, BorderLayout.CENTER);
        skipButton.setFocusable(false);
        skipButton.addActionListener(e -> finish());
        header.add(skipButton, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        body.setEditable(false);
        body.setOpaque(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setForeground(new Color(230, 240, 255));
        body.setFont(new Font("SansSerif", Font.PLAIN, 15));
        add(body, BorderLayout.CENTER);

        choicePanel.setOpaque(false);
        add(choicePanel, BorderLayout.SOUTH);

        typewriter = new Timer(28, e -> typeNextCharacter());

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                advance();
            }
        });

        setVisible(false);
    }

    /**
     * Starts a conversation.
     * @param script         the lines to show, in order
     * @param choiceHandler  receives the index of the choice the player picked (may be null)
     * @param finishedHandler runs when the conversation ends, by reaching the end or by SKIP (may be null)
     */
    public void play(List<Line> script, IntConsumer choiceHandler, Runnable finishedHandler) {
        lines = List.copyOf(script);
        onChoice = choiceHandler == null ? i -> { } : choiceHandler;
        onFinished = finishedHandler == null ? () -> { } : finishedHandler;
        index = 0;
        setVisible(true);
        if (lines.isEmpty()) {
            finish();
        } else {
            showLine();
        }
    }

    /** Closes the conversation at once. Runs the finished handler, as if it had reached the end. */
    public void dismiss() {
        if (isVisible()) finish();
    }

    public boolean isPlaying() {
        return isVisible();
    }

    /** Click or key press: finish typing if mid-line, otherwise go to the next line. */
    public void advance() {
        if (!isVisible() || waitingForChoice) {
            return;
        }
        if (typewriter.isRunning()) {
            completeTyping();
            return;
        }
        index++;
        if (index >= lines.size()) {
            finish();
        } else {
            showLine();
        }
    }

    private void showLine() {
        Line line = lines.get(index);
        expressionTag.setText("[" + line.expression.name().toLowerCase() + "]");
        body.setText("");
        choicePanel.removeAll();
        choicePanel.revalidate();
        choicePanel.repaint();
        charPos = 0;
        waitingForChoice = false;
        typewriter.start();
    }

    private void typeNextCharacter() {
        String full = lines.get(index).text;
        if (charPos < full.length()) {
            charPos++;
            body.setText(full.substring(0, charPos));
        } else {
            completeTyping();
        }
    }

    private void completeTyping() {
        typewriter.stop();
        Line line = lines.get(index);
        body.setText(line.text);
        if (!line.choices.isEmpty()) {
            showChoices(line);
        }
    }

    private void showChoices(Line line) {
        waitingForChoice = true;
        for (int i = 0; i < line.choices.size(); i++) {
            final int choice = i;
            JButton button = new JButton(line.choices.get(i));
            button.setFocusable(false);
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
        if (index >= lines.size()) {
            finish();
        } else {
            showLine();
        }
    }

    private void finish() {
        typewriter.stop();
        waitingForChoice = false;
        lines = List.of();
        choicePanel.removeAll();
        setVisible(false);
        onFinished.run();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        g.setColor(BG);
        g.fillRoundRect(0, 0, w, h, 20, 20);
        g.setColor(EDGE);
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(1, 1, w - 3, h - 3, 20, 20);
        g.dispose();
    }
}
