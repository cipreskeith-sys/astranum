import astranum.story.DialogueBox.Line;
import astranum.story.StoryArt;
import astranum.story.StoryCollectionPanel;
import astranum.story.StoryPlanet;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.List;

/** The opening, the planet briefings, the planet pictures, and the story screen, end to end. */
public class IntroBriefingTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    public static void main(String[] args) throws Exception {
        String oldHome = System.getProperty("user.home");
        Path home = Files.createTempDirectory("astranum-intro-home");
        System.setProperty("user.home", home.toString());
        Path dir = Files.createTempDirectory("astranum-intro");
        ASTRANUM game = null;
        try {
            // The opening
            List<Line> intro = NovaDialogue.introduction();
            check("the opening has four lines", intro.size() == 4);
            check("NOVA introduces herself first", intro.get(0).text().contains("NOVA"));
            check("the opening names Eli Reyes and Mercury",
                intro.get(2).text().contains("Eli Reyes") && intro.get(3).text().contains("Mercury"));
            check("the opening has no answer choices", intro.get(3).choices().isEmpty());

            // A briefing for every planet
            boolean briefingsOk = true;
            for (StoryPlanet p : StoryPlanet.values()) {
                List<Line> b = NovaDialogue.briefing(p);
                if (b.size() != 1 || !b.get(0).text().contains(p.displayName())) briefingsOk = false;
            }
            check("every planet has a mission briefing that names it", briefingsOk);

            // The planet pictures
            boolean artOk = true;
            for (StoryPlanet p : StoryPlanet.values()) {
                BufferedImage art = StoryArt.image(p);
                if (art == null || art.getWidth() != 944 || art.getHeight() != 376) artOk = false;
            }
            check("all eight planet pictures load at 944 x 376", artOk);

            // The opening is heard once per account
            AccountManager m = new AccountManager(dir.resolve("accounts.dat"));
            PlayerAccount pilot = m.register("Intro_one", "I", "secret", "secret");
            check("a new pilot has not heard the opening", !pilot.hasSeenIntro());
            pilot.markIntroSeen();
            m.save();
            check("the opening stays heard after a restart",
                new AccountManager(dir.resolve("accounts.dat")).login("Intro_one", "secret").hasSeenIntro());
            List<String> lines = Files.readAllLines(dir.resolve("accounts.dat"));
            Files.write(dir.resolve("old.dat"), List.of(lines.get(0).replace("|intro=1", "")));
            check("an account saved before this update hears the opening once",
                !new AccountManager(dir.resolve("old.dat")).login("Intro_one", "secret").hasSeenIntro());

            // The game: first sign-in plays the opening, later sign-ins do not
            game = new ASTRANUM(null);
            game.timer.stop();   // this test drives the game from its own thread, so the game's timer stays off
            PlayerAccount fresh = game.accounts.register("Intro_two", "T", "secret", "secret");
            game.account = fresh;
            game.applyAccount();
            check("first sign-in plays the opening", game.astronautDialogue.isPlaying());
            game.astronautDialogue.dismiss();
            check("the opening is marked heard when it ends", fresh.hasSeenIntro());

            PlayerAccount seen = game.accounts.register("Intro_three", "T", "secret", "secret");
            seen.markIntroSeen();
            game.accounts.logout();
            game.account = seen;
            game.applyAccount();
            check("a returning pilot does not hear the opening again", !game.astronautDialogue.isPlaying());

            // Briefings: the current planet is briefed once, then stays quiet on retries
            game.startLevel(1);
            check("starting Mercury plays its mission briefing", game.astronautDialogue.isPlaying());
            game.astronautDialogue.dismiss();
            game.startLevel(1);
            check("retrying Mercury does not repeat the briefing", !game.astronautDialogue.isPlaying());

            // The story screen draws a recovered planet's picture without error
            astranum.story.StoryProgress progress = game.storyProgress;
            game.accounts.logout();
            game.account = seen;
            game.bindStory();
            progress.award(StoryPlanet.MERCURY);
            StoryCollectionPanel panel = new StoryCollectionPanel(progress);
            panel.setSize(1100, 620);
            BufferedImage canvas = new BufferedImage(1100, 620, BufferedImage.TYPE_INT_ARGB);
            boolean painted = true;
            try { panel.paint(canvas.createGraphics()); } catch (RuntimeException ex) { painted = false; }
            check("the story screen paints a recovered planet's picture", painted);
        } finally {
            if (game != null) game.timer.stop();
            if (oldHome == null) System.clearProperty("user.home");
            else System.setProperty("user.home", oldHome);
        }

        System.out.println(passed + " opening and briefing tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
