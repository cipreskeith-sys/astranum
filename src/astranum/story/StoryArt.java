package astranum.story;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** Story pictures loaded from resources/stories. A missing picture returns null. */
public final class StoryArt {
    private static final Map<StoryPlanet, BufferedImage> CACHE = new EnumMap<>(StoryPlanet.class);
    private static BufferedImage puzzle;
    private static boolean puzzleLoaded;

    private StoryArt() { }

    public static BufferedImage image(StoryPlanet planet) {
        if (CACHE.containsKey(planet)) return CACHE.get(planet);
        BufferedImage img = load("/stories/" + planet.name().toLowerCase() + ".png");
        CACHE.put(planet, img);
        return img;
    }

    /** The single large picture the eight puzzle pieces are cut from (resources/stories/puzzle.png). */
    public static synchronized BufferedImage puzzle() {
        if (!puzzleLoaded) {
            puzzle = load("/stories/puzzle.png");
            puzzleLoaded = true;
        }
        return puzzle;
    }

    private static BufferedImage load(String path) {
        try (InputStream in = StoryArt.class.getResourceAsStream(path)) {
            if (in != null) return ImageIO.read(in);
        } catch (IOException e) {
            System.err.println("Could not load " + path + ": " + e.getMessage());
        }
        return null;
    }
}
