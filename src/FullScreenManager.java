import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.KeyStroke;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

public final class FullScreenManager {

    private final JFrame frame;
    private boolean fullScreen;

    public FullScreenManager(JFrame frame) {
        this.frame = frame;
        bindKey();
    }

    private void bindKey() {
        JComponent root = frame.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "toggleFullScreen");
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.ALT_DOWN_MASK), "toggleFullScreen");
        root.getActionMap().put("toggleFullScreen", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggle();
            }
        });
    }

    public boolean isFullScreen() {
        return fullScreen;
    }

    public void toggle() {
        setFullScreen(!fullScreen);
    }

    public void setFullScreen(boolean on) {
        if (on == fullScreen) {
            return;
        }

        Rectangle screenBounds = null;
        if (frame.getGraphicsConfiguration() != null) {
            screenBounds = frame.getGraphicsConfiguration().getBounds();
        }
        if (on && screenBounds == null) {
            return;
        }

        frame.dispose();
        frame.setUndecorated(on);
        if (on) {
            frame.setBounds(screenBounds);
        } else {
            frame.pack();
            frame.setLocationRelativeTo(null);
        }
        frame.setVisible(true);
        frame.toFront();
        frame.requestFocus();

        fullScreen = on;
    }
}
