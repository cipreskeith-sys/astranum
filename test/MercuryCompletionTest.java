import astranum.story.StoryPlanet;
import java.nio.file.*;
import javax.swing.SwingUtilities;

/**
 * Test-only check of the Mercury finish: the memory is recorded on the pilot's account,
 * the Story Collection count goes up, and NOVA's memory dialogue starts. It does not replace playing a level.
 */
public class MercuryCompletionTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    public static void main(String[] args) throws Exception {
        String oldHome = System.getProperty("user.home");
        System.setProperty("user.home", Files.createTempDirectory("astranum-mercury-home").toString());
        ASTRANUM game = null;
        try {
            game = new ASTRANUM(null);
            PlayerAccount pilot = game.accounts.register("mercury_pilot", "Mercury", "secret", "secret");
            pilot.markIntroSeen();
            game.account = pilot;
            game.applyAccount();
            game.mode = ASTRANUM.Mode.SOLO;
            game.level = 1;

            check("before the finish: Story Collection is empty", game.storyProgress.count() == 0);
            check("before the finish: dialogue is not playing", !game.astronautDialogue.isPlaying());

            game.completeLevel();
            SwingUtilities.invokeAndWait(() -> { });   // let the dialogue start on the display thread

            check("Mercury is recorded on the pilot's account", pilot.hasStoryFragment(0));
            check("Story Collection shows Mercury as collected", game.storyProgress.isCollected(StoryPlanet.MERCURY));
            check("Story Collection count is 1 of 8", game.storyProgress.count() == 1);
            check("the memory is saved to disk", new AccountManager(
                Paths.get(System.getProperty("user.home"), ".astranum", "accounts.dat"))
                .login("mercury_pilot", "secret").hasStoryFragment(0));
            check("NOVA's memory dialogue starts", game.astronautDialogue.isPlaying());
            check("Venus is unlocked next in the story", game.storyProgress.isUnlocked(StoryPlanet.VENUS));

            game.completeLevel();
            check("finishing Mercury again does not add a second memory", game.storyProgress.count() == 1);
        } finally {
            if (game != null) game.timer.stop();
            if (oldHome == null) System.clearProperty("user.home");
            else System.setProperty("user.home", oldHome);
        }

        System.out.println(passed + " Mercury completion tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
