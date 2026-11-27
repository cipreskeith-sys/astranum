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
                System.currentTimeMillis(), 0, 50, 30, 1, false));
        check(backCalls[0] == 1, "BACK returns to the Solo menu");

        panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, 550, 44, 1, false));
        check(backCalls[0] == 1, "the title does nothing: no duplicate navigation on this screen");

        System.out.println(passed + " story collection tests passed");
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        passed++;
        System.out.println("PASS  " + description);
    }
}
