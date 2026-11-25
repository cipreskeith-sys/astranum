import java.nio.file.*;

/** A5 tests: repair kits are bought in the garage, stored with the pilot, and restore one heart per planet start. */
public class RepairKitTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    /** Pays from a fixed coin pool, like the game's own host. */
    static final class PoolHost implements SpaceshipGarage.Host {
        final String user; final boolean guest; int coins;
        PoolHost(String user, boolean guest, int coins) { this.user = user; this.guest = guest; this.coins = coins; }
        public String getUsername() { return user; }
        public boolean isGuest() { return guest; }
        public int getCoins() { return coins; }
        public boolean spendCoins(int n) {
            if (n <= 0 || coins < n) return false;
            coins -= n;
            return true;
        }
        public int getBestScore() { return 0; }
        public int getPilotLevel() { return 1; }
        public double getLevelProgress() { return 0; }
        public void onHome() { }
        public void onBack() { }
    }

    public static void main(String[] args) throws Exception {
        String oldHome = System.getProperty("user.home");
        Path home = Files.createTempDirectory("astranum-kit-home");
        System.setProperty("user.home", home.toString());
        ASTRANUM game = null;
        try {
            // Garage purchases
            PoolHost rich = new PoolHost("kit_pilot", false, 20000);
            SpaceshipGarage.GarageService svc = new SpaceshipGarage.GarageService(rich,
                SpaceshipGarage.GarageData.load("kit_pilot", false));
            SpaceshipGarage.GarageData data = SpaceshipGarage.GarageData.load("kit_pilot", false);
            check("a new pilot starts with no repair kits", data.getRepairKits() == 0);

            SpaceshipGarage.Result first = svc.buyRepairKit();
            check("a kit can be bought and charged", first.ok && rich.coins == 18500);
            check("the purchase is saved to the garage", SpaceshipGarage.GarageData.load("kit_pilot", false).getRepairKits() == 1);

            svc.buyRepairKit();
            svc.buyRepairKit();
            check("up to three kits can be held", SpaceshipGarage.GarageData.load("kit_pilot", false).getRepairKits() == 3);
            int before = rich.coins;
            SpaceshipGarage.Result fourth = svc.buyRepairKit();
            check("a fourth kit is refused without charging", !fourth.ok && rich.coins == before);

            PoolHost poor = new PoolHost("poor_pilot", false, 100);
            SpaceshipGarage.GarageService poorSvc = new SpaceshipGarage.GarageService(poor,
                SpaceshipGarage.GarageData.load("poor_pilot", false));
            check("a kit is refused without enough coins", !poorSvc.buyRepairKit().ok
                && poor.coins == 100 && SpaceshipGarage.GarageData.load("poor_pilot", false).getRepairKits() == 0);

            // Game: one kit restores one heart when a planet starts with a lost heart
            game = new ASTRANUM(null);
            PlayerAccount pilot = game.accounts.register("kit_game", "Kit", "secret", "secret");
            game.account = pilot;
            game.applyAccount();
            PoolHost accountHost = new PoolHost("kit_game", false, pilot.getCoins());
            SpaceshipGarage.GarageService gameSvc = new SpaceshipGarage.GarageService(accountHost,
                SpaceshipGarage.GarageData.load("kit_game", false));
            gameSvc.buyRepairKit();
            gameSvc.buyRepairKit();
            check("the game sees two kits in the garage", SpaceshipGarage.GarageData.load("kit_game", false).getRepairKits() == 2);

            game.lives = 1;
            game.startLevel(1);
            check("a planet start with a lost heart restores one heart", game.lives == 2);
            check("the restored heart uses one kit", SpaceshipGarage.GarageData.load("kit_game", false).getRepairKits() == 1);

            game.lives = 3;
            game.startLevel(1);
            check("full hearts use no kit", game.lives == 3
                && SpaceshipGarage.GarageData.load("kit_game", false).getRepairKits() == 1);

            game.lives = 1;
            game.startLevel(1);
            game.lives = 1;
            game.startLevel(1);
            check("with no kits left, a lost heart stays lost", game.lives == 1
                && SpaceshipGarage.GarageData.load("kit_game", false).getRepairKits() == 0);

            // Guests: kits live in the session only
            game.accounts.logout();
            game.account = game.accounts.loginGuest();
            game.applyAccount();
            PoolHost guestHost = new PoolHost("guest", true, 5000);
            new SpaceshipGarage.GarageService(guestHost, SpaceshipGarage.GarageData.load("guest", true)).buyRepairKit();
            game.lives = 1;
            game.startLevel(1);
            check("a guest's kit restores a heart during the session", game.lives == 2);
            check("guest kits are never written to disk",
                !Files.exists(home.resolve(".astranum").resolve("garage_guest.properties")));
        } finally {
            if (game != null) game.timer.stop();
            if (oldHome == null) System.clearProperty("user.home");
            else System.setProperty("user.home", oldHome);
        }

        System.out.println(passed + " repair kit tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
