import astranum.story.StoryPlanet;
import astranum.story.StoryProgress;
import java.nio.file.*;
import java.util.Arrays;

/** A2 tests: story fragments belong to the signed-in account; old single-file progress migrates once. */
public class StoryProgressTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    /** Same rule the game uses: fragments live on the account and are saved through the manager. */
    static StoryProgress.FragmentStore storeFor(Account acc, AccountManager mgr) {
        return new StoryProgress.FragmentStore() {
            public boolean has(int i) { return acc.hasStoryFragment(i); }
            public boolean add(int i) { return acc.addStoryFragment(i); }
            public void persist() { mgr.save(); }
        };
    }

    public static void main(String[] args) throws Exception {
        String oldHome = System.getProperty("user.home");
        Path home = Files.createTempDirectory("astranum-story-home");
        System.setProperty("user.home", home.toString());
        Path dir = Files.createTempDirectory("astranum-story");
        ASTRANUM game = null;
        try {
            // Nobody signed in
            StoryProgress sp = new StoryProgress();
            check("nobody signed in: nothing collected", sp.count() == 0 && !sp.isCollected(StoryPlanet.MERCURY));
            check("nobody signed in: award is refused", !sp.award(StoryPlanet.MERCURY));

            // A registered pilot
            AccountManager m = new AccountManager(dir.resolve("accounts.dat"));
            PlayerAccount p = m.register("Pilot_a", "A", "secret", "secret");
            sp.bind(storeFor(p, m));
            int[] fired = {0};
            sp.addListener(planet -> fired[0]++);
            check("award records the planet", sp.award(StoryPlanet.MERCURY));
            check("collection reads from the account", sp.count() == 1 && p.hasStoryFragment(0));
            check("repeat award is refused", !sp.award(StoryPlanet.MERCURY));
            sp.award(StoryPlanet.VENUS);
            sp.award(StoryPlanet.VENUS);
            check("listeners fire once per new fragment", fired[0] == 2);
            check("award is written to the accounts file",
                new AccountManager(dir.resolve("accounts.dat")).login("Pilot_a", "secret").storyCount() == 2);

            // Switching pilots
            PlayerAccount q = m.register("Pilot_b", "B", "secret", "secret");
            sp.bind(storeFor(q, m));
            check("a different pilot starts with nothing", sp.count() == 0);
            check("the second pilot collects their own", sp.award(StoryPlanet.MERCURY) && q.hasStoryFragment(0));
            sp.bind(storeFor(p, m));
            check("switching back restores the first pilot's fragments", sp.count() == 2);

            // Guest: in memory only
            AccountManager gm = new AccountManager(dir.resolve("guest.dat"));
            GuestAccount g = gm.loginGuest();
            StoryProgress gsp = new StoryProgress();
            gsp.bind(storeFor(g, gm));
            check("guest collects during the session", gsp.award(StoryPlanet.EARTH) && gsp.count() == 1);
            check("guest progress is not written to disk", !Files.exists(dir.resolve("guest.dat")));

            // Old single-file save
            Path legacy = StoryProgress.legacyFile();
            check("old save path is inside the user's home", legacy.startsWith(home));
            Files.write(legacy, Arrays.asList("MARS", "NEPTUNE", "NOT_A_PLANET"));
            check("old save maps planet names to fragments",
                StoryProgress.readLegacyMask(legacy) == ((1 << 3) | (1 << 7)));
            StoryProgress.retireLegacy(legacy);
            check("old save is kept as .migrated and no longer read",
                !Files.exists(legacy) && Files.exists(legacy.resolveSibling(legacy.getFileName() + ".migrated"))
                    && StoryProgress.readLegacyMask(legacy) == 0);

            // Real migration through the game: first registered pilot claims, others do not
            Files.write(legacy, Arrays.asList("MARS", "NEPTUNE"));
            game = new ASTRANUM(null);
            PlayerAccount first = game.accounts.register("First_p", "F", "secret", "secret");
            game.account = first;
            game.applyAccount();
            game.migrateLegacyStory();
            check("first pilot receives the old fragments", first.hasStoryFragment(3) && first.hasStoryFragment(7));
            check("the game's collection shows them", game.storyProgress.count() == 2);
            check("old save is retired after claiming", !Files.exists(legacy));

            game.accounts.logout();
            game.account = null;
            game.bindStory();
            PlayerAccount second = game.accounts.register("Second_p", "S", "secret", "secret");
            game.account = second;
            game.applyAccount();
            check("second pilot starts empty", game.storyProgress.count() == 0);
            game.migrateLegacyStory();
            check("second pilot cannot claim again", second.storyCount() == 0);
        } finally {
            if (game != null) game.timer.stop();
            if (oldHome == null) System.clearProperty("user.home");
            else System.setProperty("user.home", oldHome);
        }

        System.out.println(passed + " story progress tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
