package astranum.story;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** Planet pictures for the memory preview, loaded from resources/stories. A missing picture returns null. */
public final class StoryArt {
    private static final Map<StoryPlanet, BufferedImage> CACHE = new EnumMap<>(StoryPlanet.class);

    private StoryArt() { }

    public static BufferedImage image(StoryPlanet planet) {
        if (CACHE.containsKey(planet)) return CACHE.get(planet);
        BufferedImage img = null;
        String path = "/stories/" + planet.name().toLowerCase() + ".png";
        try (InputStream in = StoryArt.class.getResourceAsStream(path)) {
            if (in != null) img = ImageIO.read(in);
        } catch (IOException e) {
            System.err.println("Could not load " + path + ": " + e.getMessage());
        }
        CACHE.put(planet, img);
        return img;
    }
}
