import java.nio.file.*;

/** Plain-Java tests (no libraries needed). Run: see README "Run the tests". */
public class AccountManagerTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    static boolean fails(Runnable0 r) {
        try { r.run(); return false; } catch (AccountException e) { return true; }
    }
    interface Runnable0 { void run() throws AccountException; }

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("astranum-test").resolve("accounts.dat");
        AccountManager m = new AccountManager(tmp);

        // CREATE
        PlayerAccount a = m.register("Nova_01", "Nova", "secret", "secret");
        check("register creates account", a != null && m.count() == 1);
        check("register logs the player in", m.getCurrent() == a);
        check("duplicate username rejected (case-insensitive)", fails(() -> m.register("nova_01", "x", "secret", "secret")));
        check("short username rejected", fails(() -> m.register("ab", "x", "secret", "secret")));
        check("bad characters rejected", fails(() -> m.register("bad name!", "x", "secret", "secret")));
        check("short password rejected", fails(() -> m.register("Pilot2", "x", "abc", "abc")));
        check("mismatched confirm rejected", fails(() -> m.register("Pilot2", "x", "secret", "other")));

        // password never stored in plain text
        a.submitScore(1234); a.unlockLevel(4); a.recordGame(); a.addStars(9); a.setSuitRGB(0xFF112233);
        m.save();
        String raw = new String(Files.readAllBytes(tmp));
        check("password not stored in plain text", !raw.contains("secret"));

        // PERSISTENCE: "close and reopen the game"
        AccountManager m2 = new AccountManager(tmp);
        check("account survives restart", m2.count() == 1);

        // LOGIN / LOGOUT
        check("wrong password rejected", fails(() -> m2.login("Nova_01", "nope")));
        check("unknown user rejected", fails(() -> m2.login("ghost", "secret")));
        Account b = m2.login("nova_01", "secret");
        check("login works (case-insensitive name)", b != null && m2.isLoggedIn());
        check("progress reloaded: score", b.getHighScore() == 1234);
        check("progress reloaded: level", b.getUnlockedLevel() == 4);
        check("progress reloaded: games", b.getGamesPlayed() == 1);
        check("progress reloaded: stars", b.getTotalStars() == 9);
        check("look reloaded: suit", b.getSuitRGB() == 0xFF112233);
        m2.logout();
        check("logout clears session", !m2.isLoggedIn());

        // READ is covered above; UPDATE
        m2.login("Nova_01", "secret");
        m2.updateDisplayName("Captain Nova");
        check("display name updated", m2.getCurrent().getDisplayName().equals("Captain Nova"));
        check("empty name rejected", fails(() -> m2.updateDisplayName("   ")));
        m2.changePassword("secret", "newpass", "newpass");
        m2.logout();
        check("old password no longer works", fails(() -> m2.login("Nova_01", "secret")));
        check("new password works", m2.login("Nova_01", "newpass") != null);
        check("change password needs correct current", fails(() -> m2.changePassword("bad", "abcd", "abcd")));
        check("score only goes up", rise(m2.getCurrent()));

        // GUEST (polymorphism)
        m2.logout();
        Account g = m2.loginGuest();
        check("guest cannot save", !g.canSaveProgress() && g instanceof GuestAccount);
        check("registered can save", new AccountManager(tmp).login("Nova_01", "newpass").canSaveProgress());
        m2.loginGuest(); g.submitScore(999); m2.save();
        check("guest progress not written", !new String(Files.readAllBytes(tmp)).contains("999"));
        check("guest cannot edit account", fails(() -> m2.updateDisplayName("Hacker")));

        // DELETE
        AccountManager m3 = new AccountManager(tmp);
        m3.login("Nova_01", "newpass");
        check("delete needs correct password", fails(() -> m3.deleteCurrent("wrong")));
        m3.deleteCurrent("newpass");
        check("deleted account is gone", m3.count() == 0 && !m3.isLoggedIn());
        check("deleted stays gone after restart", new AccountManager(tmp).count() == 0);
        check("deleted account cannot log in", fails(() -> new AccountManager(tmp).login("Nova_01", "newpass")));

        System.out.println("\n" + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    static boolean rise(Account a) {
        int before = a.getHighScore();
        a.submitScore(before - 1);      // lower score must be ignored
        a.submitScore(before + 100);    // higher score must be kept
        return a.getHighScore() == before + 100;
    }
}
