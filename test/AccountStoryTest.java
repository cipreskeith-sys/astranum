import java.nio.file.*;

/** Tests for per-account story fragment storage and the one-time legacy migration. */
public class AccountStoryTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("astranum-story-test");
        Path file = dir.resolve("accounts.dat");

        // Fragments belong to the account and persist across restarts
        AccountManager m = new AccountManager(file);
        PlayerAccount a = m.register("Pilot_one", "One", "secret", "secret");
        check("new account has no fragments", a.storyCount() == 0);
        check("first fragment is recorded", a.addStoryFragment(0));
        check("repeating a fragment is ignored", !a.addStoryFragment(0));
        check("out-of-range fragment is rejected", !a.addStoryFragment(8) && !a.addStoryFragment(-1));
        a.addStoryFragment(3);
        m.save();

        AccountManager reopened = new AccountManager(file);
        Account back = reopened.login("Pilot_one", "secret");
        check("fragments survive a restart", back.hasStoryFragment(0) && back.hasStoryFragment(3));
        check("only recovered fragments are reported", !back.hasStoryFragment(1) && back.storyCount() == 2);

        // Two accounts never share fragments
        PlayerAccount b = reopened.register("Pilot_two", "Two", "secret", "secret");
        check("a new account starts empty even after another account has fragments", b.storyCount() == 0);

        // Files written before this update (no story field) still load
        Path old = dir.resolve("old.dat");
        AccountManager maker = new AccountManager(old);
        maker.register("Old_pilot", "Old", "secret", "secret");
        maker.save();
        String oldLine = new String(Files.readAllBytes(old)).trim();
        Files.write(old, java.util.Arrays.asList(oldLine.replace("|story=0", "")));
        Account oldAcc = new AccountManager(old).login("Old_pilot", "secret");
        check("pre-update file loads with no fragments", oldAcc.storyCount() == 0);
        check("pre-update file keeps its credits", oldAcc.getCoins() == Account.STARTING_COINS);

        // Migration: first pilot to log in claims the legacy fragments, exactly once
        Path mig = dir.resolve("migrate.dat");
        AccountManager mm = new AccountManager(mig);
        PlayerAccount first = mm.register("First_pilot", "First", "secret", "secret");
        check("migration is available before any claim", !mm.isLegacyStoryClaimed());
        check("first pilot claims legacy fragments", mm.claimLegacyStory(0b00000111));
        check("claimed fragments land on the account", first.hasStoryFragment(0) && first.hasStoryFragment(2));
        check("claim is recorded as done", mm.isLegacyStoryClaimed());
        mm.logout();
        PlayerAccount second = mm.register("Second_pilot", "Second", "secret", "secret");
        check("second pilot cannot claim the legacy fragments", !mm.claimLegacyStory(0b11111111));
        check("second pilot starts with no fragments", second.storyCount() == 0);

        AccountManager afterRestart = new AccountManager(mig);
        check("claim survives a restart", afterRestart.isLegacyStoryClaimed());
        check("claim cannot be repeated after restart",
            !afterRestart.claimLegacyStory(0b11111111) && afterRestart.isLegacyStoryClaimed());

        // Guests never write story progress to disk
        AccountManager g = new AccountManager(dir.resolve("guest.dat"));
        g.loginGuest();
        check("guest cannot claim legacy progress", !g.claimLegacyStory(0b1));
        check("guest fragments are not written to disk",
            !Files.exists(dir.resolve("guest.dat")));

        System.out.println(passed + " story storage tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
