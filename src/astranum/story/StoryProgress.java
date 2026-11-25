package astranum.story;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;

public class StoryProgress {
    private static final Path SAVE_FILE = Paths.get(System.getProperty("user.home"), ".astranum_story");
    private final EnumSet<StoryPlanet> collected = EnumSet.noneOf(StoryPlanet.class);
    private final List<Consumer<StoryPlanet>> listeners = new ArrayList<>();

    public StoryProgress() {
        load();
    }

    public void addListener(Consumer<StoryPlanet> listener) {
        listeners.add(listener);
    }

    public boolean isCollected(StoryPlanet planet) {
        return collected.contains(planet);
    }

    public boolean isUnlocked(StoryPlanet planet) {
        return planet.ordinal() == 0
                || collected.contains(StoryPlanet.values()[planet.ordinal() - 1]);
    }

    public int count() {
        return collected.size();
    }

    public boolean isComplete() {
        return collected.size() == StoryPlanet.values().length;
    }

    public boolean award(StoryPlanet planet) {
        if (!collected.add(planet)) {
            return false;
        }
        save();
        for (Consumer<StoryPlanet> listener : listeners) {
            listener.accept(planet);
        }
        return true;
    }

    private void load() {
        if (!Files.exists(SAVE_FILE)) return;
        try {
            for (String line : Files.readAllLines(SAVE_FILE)) {
                try {
                    collected.add(StoryPlanet.valueOf(line.trim()));
                } catch (IllegalArgumentException ignored) {}
            }
        } catch (IOException e) {
            System.err.println("Could not load story progress: " + e.getMessage());
        }
    }

    private void save() {
        List<String> names = new ArrayList<>();
        for (StoryPlanet planet : collected) names.add(planet.name());
        try {
            Files.write(SAVE_FILE, names);
        } catch (IOException e) {
            System.err.println("Could not save story progress: " + e.getMessage());
        }
    }
}
