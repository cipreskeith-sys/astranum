package astranum.story;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Story Collection state for the signed-in pilot. It keeps no progress of its own: every
 * fragment is read from and written to the bound FragmentStore (the active account).
 * With nothing bound, the collection is empty and nothing can be awarded.
 */
public class StoryProgress {

    /** Where the active account keeps its fragments. Implemented by the game, which owns the accounts. */
    public interface FragmentStore {
        boolean has(int index);
        /** Returns true only if the fragment was not already recovered. */
        boolean add(int index);
        /** Writes the account to disk (a no-op for guests). */
        void persist();
    }

    private final List<Consumer<StoryPlanet>> listeners = new ArrayList<>();
    private FragmentStore store;

    public void addListener(Consumer<StoryPlanet> listener) {
        listeners.add(listener);
    }

    public void bind(FragmentStore newStore) { this.store = newStore; }

    public void unbind() { this.store = null; }

    public boolean isCollected(StoryPlanet planet) {
        return store != null && store.has(planet.ordinal());
    }

    public boolean isUnlocked(StoryPlanet planet) {
        return planet.ordinal() == 0
                || isCollected(StoryPlanet.values()[planet.ordinal() - 1]);
    }

    public int count() {
        int n = 0;
        for (StoryPlanet planet : StoryPlanet.values()) {
            if (isCollected(planet)) n++;
        }
        return n;
    }

    /** The next planet to explore, or null once every memory is recovered. */
    public StoryPlanet nextObjective() {
        for (StoryPlanet planet : StoryPlanet.values()) {
            if (!isCollected(planet)) return planet;
        }
        return null;
    }

    public boolean isComplete() {
        return count() == StoryPlanet.values().length;
    }

    public boolean award(StoryPlanet planet) {
        if (store == null || !store.add(planet.ordinal())) {
            return false;
        }
        store.persist();
        for (Consumer<StoryPlanet> listener : listeners) {
            listener.accept(planet);
        }
        return true;
    }

    /** Records a fragment without NOVA's reaction. Used to repair older saves. */
    public boolean restore(StoryPlanet planet) {
        if (store == null || !store.add(planet.ordinal())) {
            return false;
        }
        store.persist();
        return true;
    }

    /** The old single-file save written before story progress moved into accounts. */
    public static Path legacyFile() {
        return Paths.get(System.getProperty("user.home"), ".astranum_story");
    }

    /** Reads the old save and returns a bit mask (bit i = planet i). Missing or bad lines are ignored. */
    public static int readLegacyMask(Path file) {
        int mask = 0;
        if (!Files.exists(file)) return 0;
        try {
            for (String line : Files.readAllLines(file)) {
                try {
                    mask |= 1 << StoryPlanet.valueOf(line.trim()).ordinal();
                } catch (IllegalArgumentException ignored) {
                    // not a planet name
                }
            }
        } catch (IOException e) {
            System.err.println("Could not read old story progress: " + e.getMessage());
        }
        return mask;
    }

    /** Keeps the old save as a .migrated copy so it is never read again. */
    public static void retireLegacy(Path file) {
        try {
            Files.move(file, file.resolveSibling(file.getFileName() + ".migrated"),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("Could not retire old story progress: " + e.getMessage());
        }
    }
}
