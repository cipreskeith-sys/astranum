import astranum.story.StoryCollectionPanel;
import astranum.story.StoryProgress;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

public class StoryCollectionPanelTest {
    private static int passed;

    public static void main(String[] args) {
        StoryCollectionPanel panel = new StoryCollectionPanel(new StoryProgress());
        panel.setSize(1100, 650);

        BufferedImage image = new BufferedImage(1100, 650, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        panel.paint(graphics);
        graphics.dispose();
        check((image.getRGB(550, 300) >>> 24) != 0, "story screen paints its collection backdrop");

        final int[] backCalls = {0};
        panel.setOnBack(() -> backCalls[0]++);
        panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, 30, 280, 1, false));
        check(backCalls[0] == 1, "story screen back control is clickable");

        final int[] planetCalls = {0};
        panel.setOnPlanetSelection(() -> planetCalls[0]++);
        panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, 100, 100, 1, false));
        check(planetCalls[0] == 1, "planet selection shortcut remains available");

        System.out.println(passed + " story collection tests passed");
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        passed++;
        System.out.println("PASS  " + description);
    }
}
