

import java.nio.file.*;
import java.util.Arrays;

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
        check("new account receives starter coins", a.getCoins() == Account.STARTING_COINS);
        check("coin spending accepts affordable purchases", a.spendCoins(1500));
        check("coin spending prevents negative balances", !a.spendCoins(Account.STARTING_COINS));
        check("duplicate username rejected (case-insensitive)", fails(() -> m.register("nova_01", "x", "secret", "secret")));
        check("short username rejected", fails(() -> m.register("ab", "x", "secret", "secret")));
        check("bad characters rejected", fails(() -> m.register("bad name!", "x", "secret", "secret")));
        check("short password rejected", fails(() -> m.register("Pilot2", "x", "abc", "abc")));
        check("mismatched confirm rejected", fails(() -> m.register("Pilot2", "x", "secret", "other")));

        // password never stored in plain text
        a.submitScore(1234); a.unlockLevel(4); a.recordGame(); a.addStars(9); a.setSuitRGB(0xFF112233);
        a.setAvatar(3); a.setFrame(2); a.setPilotTitle(4); a.setTheme(5);
        m.save();
        String raw = new String(Files.readAllBytes(tmp));
        check("password not stored in plain text", !raw.contains("secret"));
        String[] savedFields = raw.trim().split("\\|", -1);
        check("credits, story and intro progress are stored with the player account",
            savedFields.length == 19 && savedFields[12].equals("credits=18500")
                && savedFields[13].equals("story=0") && savedFields[14].equals("intro=0")
                && savedFields[15].equals("avatar=3") && savedFields[16].equals("frame=2")
                && savedFields[17].equals("title=4") && savedFields[18].equals("theme=5"));
        Path legacyPath = tmp.resolveSibling("legacy-accounts.dat");
        String legacyRecord = String.join("|", Arrays.copyOf(savedFields, 12)) + "|500|legacy ship data";
        Files.write(legacyPath, Arrays.asList(legacyRecord));
        AccountManager legacy = new AccountManager(legacyPath);
        Account legacyAccount = legacy.login("Nova_01", "secret");
        check("legacy account records with trailing garage data still load",
            legacyAccount.getHighScore() == 1234 && legacyAccount.getTotalStars() == 9
                && legacyAccount.getCoins() == Account.STARTING_COINS);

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
        check("credits reloaded", b.getCoins() == 18500);
        check("look reloaded: suit", b.getSuitRGB() == 0xFF112233);
        check("pilot profile reloaded", b.getAvatar() == 3 && b.getFrame() == 2
            && b.getPilotTitle() == 4 && b.getTheme() == 5);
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
        m2.loginGuest(); g = m2.getCurrent(); g.submitScore(999); g.addCoins(999); m2.save();
        check("guest progress not written", !new String(Files.readAllBytes(tmp)).contains("999"));
        check("guest currency is not persisted", m2.loginGuest().getCoins() == Account.STARTING_COINS);
        check("guest cannot edit account", fails(() -> m2.updateDisplayName("Hacker")));

        // DELETE
        AccountManager m3 = new AccountManager(tmp);
        m3.login("Nova_01", "newpass");
        check("delete needs correct password", fails(() -> m3.deleteCurrent("wrong")));
        m3.deleteCurrent("newpass");
        check("deleted account is gone", m3.count() == 0 && !m3.isLoggedIn());
        check("deleted stays gone after restart", new AccountManager(tmp).count() == 0);
        check("deleted account cannot log in", fails(() -> new AccountManager(tmp).login("Nova_01", "newpass")));

        menuFlow();
        garageEconomy();
        passwordVisibility();
        gameplayFeatures();

        System.out.println("\n" + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    static void menuFlow() {
        System.setProperty("java.awt.headless", "true");
        SoundFX.enabled = false;
        ASTRANUM game = new ASTRANUM(null);
        game.timer.stop();
        javax.swing.JLayeredPane layers = new javax.swing.JLayeredPane();
        game.garagePanel.setBounds(0, 0, ASTRANUM.GW, ASTRANUM.GH);
        layers.add(game.garagePanel, javax.swing.JLayeredPane.PALETTE_LAYER + 1);
        try {
            game.account = game.accounts.loginGuest();
            game.state = ASTRANUM.State.MENU;

            clickMenu(game, 4);
            check("audio menu opens the audio settings screen",
                game.state == ASTRANUM.State.AUDIO && game.statusText().equals("AUDIO"));
            press(game, java.awt.event.KeyEvent.VK_ESCAPE);
            check("audio settings returns to its menu item",
                game.state == ASTRANUM.State.MENU && game.menuIndex == 4);

            clickMenu(game, 0);
            check("Play - Solo opens the planet hub", game.state == ASTRANUM.State.SOLO_LEVELS);
            press(game, java.awt.event.KeyEvent.VK_ESCAPE);
            check("planet hub returns to the main menu", game.state == ASTRANUM.State.MENU);

            clickMenu(game, 1);
            check("co-op and versus opens the mode screen", game.state == ASTRANUM.State.MODE_SELECT);
            clickMode(game, 2);
            check("mode screen opens profile customization", game.state == ASTRANUM.State.PROFILE);
            press(game, java.awt.event.KeyEvent.VK_ESCAPE);
            check("profile returns to the mode screen", game.state == ASTRANUM.State.MODE_SELECT);
            press(game, java.awt.event.KeyEvent.VK_ESCAPE);

            clickModeAfterOpening(game, 0);
            check("co-op selection starts a co-op level", game.mode == ASTRANUM.Mode.COOP
                && game.state == ASTRANUM.State.LEVEL_INTRO);
            game.goMenu();
            clickModeAfterOpening(game, 1);
            check("versus selection starts a versus level", game.mode == ASTRANUM.Mode.VERSUS
                && game.state == ASTRANUM.State.LEVEL_INTRO);

            game.goMenu();
            clickMenu(game, 2);
            check("account menu opens account options", game.state == ASTRANUM.State.ACCOUNT);
            press(game, java.awt.event.KeyEvent.VK_ESCAPE);
            clickMenu(game, 0);
            clickSoloTile(game, 1);
            check("Solo submenu opens the garage", game.state == ASTRANUM.State.GARAGE
                && game.garagePanel.isVisible()
                && javax.swing.JLayeredPane.getLayer(game.garagePanel) == javax.swing.JLayeredPane.POPUP_LAYER
                && layers.getPosition(game.garagePanel) == 0);
            press(game, java.awt.event.KeyEvent.VK_ESCAPE);
            check("garage returns to the planet hub", game.state == ASTRANUM.State.SOLO_LEVELS
                && !game.garagePanel.isVisible());
            press(game, java.awt.event.KeyEvent.VK_ESCAPE);
            clickMenu(game, 3);
            check("how-to menu opens instructions", game.state == ASTRANUM.State.HOWTO);
            press(game, java.awt.event.KeyEvent.VK_ESCAPE);
            clickMenu(game, 5);
            check("log out returns to authentication", game.state == ASTRANUM.State.AUTH
                && game.account == null);
        } finally {
            game.timer.stop();
        }
    }

    static void garageEconomy() throws Exception {
        String oldHome = System.getProperty("user.home");
        Path tempHome = Files.createTempDirectory("astranum-garage-test");
        System.setProperty("user.home", tempHome.toString());
        try {
            PlayerAccount account = new PlayerAccount("GaragePilot", "GaragePilot", "salt", "hash");
            GarageTestHost host = new GarageTestHost(account);
            SpaceshipGarage.GarageData data = SpaceshipGarage.GarageData.load(account.getUsername(), false);
            SpaceshipGarage.GarageService service = new SpaceshipGarage.GarageService(host, data);
            SpaceshipGarage.ShipDef voidRacer = SpaceshipGarage.shipById("void_racer");

            SpaceshipGarage.Result insufficient = service.buy(voidRacer);
            check("locked ship rejects insufficient funds",
                !insufficient.ok && account.getCoins() == Account.STARTING_COINS && !data.isOwned(voidRacer));

            account.addCoins(voidRacer.price - account.getCoins());
            SpaceshipGarage.Result purchase = service.buy(voidRacer);
            check("affordable purchase deducts credits and unlocks ship",
                purchase.ok && account.getCoins() == 0 && data.isOwned(voidRacer));
            SpaceshipGarage.Result duplicate = service.buy(voidRacer);
            check("duplicate ship purchase is rejected without charging",
                !duplicate.ok && account.getCoins() == 0);

            check("owned ship can be equipped", service.equip(voidRacer).ok
                && "void_racer".equals(data.getEquipped()));
            check("upgrade rejects insufficient funds",
                !service.upgrade(voidRacer, SpaceshipGarage.Stat.SPEED).ok);
            account.addCoins(10000);
            SpaceshipGarage.Result upgrade = service.upgrade(voidRacer, SpaceshipGarage.Stat.SPEED);
            check("affordable upgrade charges credits and raises stat",
                upgrade.ok && account.getCoins() == 7500
                    && data.statValue(voidRacer, SpaceshipGarage.Stat.SPEED) == 335);

            SpaceshipGarage.GarageData reloaded =
                SpaceshipGarage.GarageData.load(account.getUsername(), false);
            check("ownership, equipped ship, and upgrades survive reload",
                reloaded.isOwned(voidRacer) && "void_racer".equals(reloaded.getEquipped())
                    && reloaded.level(voidRacer, SpaceshipGarage.Stat.SPEED) == 1);

            ASTRANUM game = new ASTRANUM(null);
            game.timer.stop();
            game.account = account;
            game.startGame(1);
            check("equipped garage ship loads when a game starts", "void_racer".equals(game.equippedShip.id));
            int voidRacerImage = renderPlayer(game);
            game.setEquippedShip("astro_falcon");
            check("gameplay player rendering changes with the equipped ship",
                voidRacerImage != renderPlayer(game));
            game.timer.stop();
        } finally {
            if (oldHome == null) System.clearProperty("user.home");
            else System.setProperty("user.home", oldHome);
        }
    }

    static int renderPlayer(ASTRANUM game) {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(180, 120,
            java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D graphics = image.createGraphics();
        game.drawPlayer(graphics, 50, 40, 1);
        graphics.dispose();
        int hash = 1;
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++)
                hash = 31 * hash + image.getRGB(x, y);
        return hash;
    }

    static final class GarageTestHost implements SpaceshipGarage.Host {
        private final Account account;
        GarageTestHost(Account account) { this.account = account; }
        public String getUsername() { return account.getUsername(); }
        public boolean isGuest() { return !account.canSaveProgress(); }
        public int getCoins() { return account.getCoins(); }
        public boolean spendCoins(int amount) { return account.spendCoins(amount); }
        public int getBestScore() { return account.getHighScore(); }
        public int getPilotLevel() { return account.getUnlockedLevel(); }
        public double getLevelProgress() { return 0; }
        public void onHome() { }
        public void onBack() { }
    }

    static void clickMenu(ASTRANUM game, int index) {
        java.awt.Rectangle r = game.menuRect(index);
        game.mousePressed(new java.awt.event.MouseEvent(game, java.awt.event.MouseEvent.MOUSE_PRESSED,
            System.currentTimeMillis(), 0, r.x+r.width/2, r.y+r.height/2, 1, false));
    }

    static void clickSoloTile(ASTRANUM game, int index) {
        java.awt.Rectangle r = game.soloTileRect(index);
        game.mousePressed(new java.awt.event.MouseEvent(game, java.awt.event.MouseEvent.MOUSE_PRESSED,
            System.currentTimeMillis(), 0, r.x+r.width/2, r.y+r.height/2, 1, false));
    }

    static void passwordVisibility() {
        System.setProperty("java.awt.headless", "true");
        SoundFX.enabled = false;
        ASTRANUM game = new ASTRANUM(null);
        game.timer.stop();
        try {
            game.goAuth();
            ASTRANUM.InputField password = game.fields.get(1);
            password.value.append("secret");
            java.awt.Rectangle toggle = game.authArt.passwordToggleRect(1);
            java.awt.Point point = new java.awt.Point(toggle.x+toggle.width/2, toggle.y+toggle.height/2);

            game.formMouse(point);
            check("password SHOW reveals without changing its value",
                password.visible && password.value.toString().equals("secret"));
            game.formMouse(point);
            check("password HIDE masks it again", !password.visible);
        } finally {
            game.timer.stop();
        }
    }

    static void clickMode(ASTRANUM game, int index) {
        java.awt.Rectangle r = game.modeRect(index);
        game.mousePressed(new java.awt.event.MouseEvent(game, java.awt.event.MouseEvent.MOUSE_PRESSED,
            System.currentTimeMillis(), 0, r.x+r.width/2, r.y+r.height/2, 1, false));
    }

    static void clickModeAfterOpening(ASTRANUM game, int index) {
        game.state = ASTRANUM.State.MENU;
        clickMenu(game, 1);
        clickMode(game, index);
    }

    static void press(ASTRANUM game, int key) {
        game.keyPressed(new java.awt.event.KeyEvent(game, java.awt.event.KeyEvent.KEY_PRESSED,
            System.currentTimeMillis(), 0, key, java.awt.event.KeyEvent.CHAR_UNDEFINED));
    }

    static void gameplayFeatures() {
        System.setProperty("java.awt.headless", "true");
        SoundFX.enabled = false;
        ASTRANUM game = new ASTRANUM(null);
        game.timer.stop();
        try {
            game.account = game.accounts.loginGuest();
            game.mode = ASTRANUM.Mode.SOLO;
            game.p1X = 100; game.p1Y = 100;
            game.stars.add(game.new Star(game.p1X+10,game.p1Y+5));
            game.crystals.add(game.new Crystal(game.p1X+10,game.p1Y+5));
            game.collideWith(game.p1Bounds(),1,game.asteroids,game.comets,game.stars,
                game.crystals,game.powerUps,game.flares);
            game.flushStats();
            check("star and crystal pickups update account stats",
                game.account.getTotalStars() == 1 && game.starsCollected == 1 && game.crystalsCollected == 1
                    && game.account.getCoins() == Account.STARTING_COINS
                        + ASTRANUM.COINS_PER_STAR + ASTRANUM.COINS_PER_CRYSTAL);

            game.mode = ASTRANUM.Mode.SOLO;
            game.level = 1;
            game.levelGoal = ASTRANUM.GOALS[0];
            game.levelProgress = Math.max(5, game.levelGoal / 2);
            game.state = ASTRANUM.State.PLAYING;
            game.checkCollisions();
            check("checkpoint progress starts the alien encounter",
                game.activeBoss != null && !game.activeBoss.planet);

            defeatBossWithOneShot(game);
            game.levelProgress = game.levelGoal;
            for(int i=0;i<151 && game.activeBoss==null;i++) game.checkCollisions();
            game.checkCollisions();
            check("planet goal starts the planet boss",
                game.activeBoss != null && game.activeBoss.planet);
            if (game.activeBoss != null){
                game.activeBoss.state = 1;
                game.activeBoss.hp = game.activeBoss.maxHp / 2;
                game.activeBoss.update();
                check("planet boss escalates its attacks in phase two", game.activeBoss.phase() == 2);
            }

            defeatBossWithOneShot(game);
            game.checkCollisions();
            check("planet advances only after its alien boss is defeated",
                game.state == ASTRANUM.State.LEVEL_COMPLETE);
            check("boss rewards add score", game.score >= 1500);
            check("level completion awards persistent garage credits",
                game.account.getCoins() == Account.STARTING_COINS
                    + ASTRANUM.COINS_PER_STAR + ASTRANUM.COINS_PER_CRYSTAL
                    + ASTRANUM.COINS_PER_LEVEL);
        } finally {
            game.timer.stop();
            game.save();
        }
    }

    static void defeatBossWithOneShot(ASTRANUM game) {
        ASTRANUM.Boss boss = game.activeBoss;
        boss.x = boss.targetX; boss.state = 1; boss.hp = 1; boss.attack = 1000;
        boss.age = 0; boss.sway = 0;
        game.bullets.add(game.new Bullet(boss.targetX, ASTRANUM.GH/2-3, 1));
        game.updateCombat();
        check("boss defeat clears remaining player shots", game.bullets.isEmpty() && boss.state == 2);
        for(int i=0;i<110 && game.activeBoss!=null;i++) game.updateCombat();
    }

    static boolean rise(Account a) {
        int before = a.getHighScore();
        a.submitScore(before - 1);      // lower score must be ignored
        a.submitScore(before + 100);    // higher score must be kept
        return a.getHighScore() == before + 100;
    }
}
