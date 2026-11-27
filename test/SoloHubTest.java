import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.nio.file.*;

/** The Solo hub: picking planets, starting missions, and its three top tiles. */
public class SoloHubTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    static void click(ASTRANUM game, Rectangle r) {
        game.mousePressed(new MouseEvent(game, MouseEvent.MOUSE_PRESSED,
            System.currentTimeMillis(), 0, r.x + r.width / 2, r.y + r.height / 2, 1, false));
    }

    public static void main(String[] args) throws Exception {
        String oldHome = System.getProperty("user.home");
        System.setProperty("user.home", Files.createTempDirectory("solo-hub-home").toString());
        ASTRANUM game = null;
        try {
            game = new ASTRANUM(null);
            game.timer.stop();
            game.account = game.accounts.loginGuest();
            game.unlockedLevel = 1;
            game.state = ASTRANUM.State.MENU;

            game.goSoloHub();
            check("Solo opens the hub with Mercury selected", game.state == ASTRANUM.State.SOLO_LEVELS && game.levelCursor == 1);

            click(game, game.hubCardRect(2));
            check("clicking Earth selects it", game.levelCursor == 3);

            click(game, game.startRect());
            check("a locked planet cannot be started", game.state == ASTRANUM.State.SOLO_LEVELS);

            click(game, game.hubCardRect(0));
            click(game, game.startRect());
            check("START MISSION begins the selected unlocked planet", game.state == ASTRANUM.State.LEVEL_INTRO && game.level == 1);

            game.astronautDialogue.dismiss();   // leaving a level closes its briefing, as returning to the menu does
            game.goMenu();
            game.goSoloHub();
            click(game, game.soloTileRect(1));
            check("the garage tile opens the garage", game.state == ASTRANUM.State.GARAGE);

            game.goSoloHub();
            click(game, game.soloTileRect(2));
            check("the story tile opens the story collection", game.state == ASTRANUM.State.STORY_COLLECTION);

            game.goSoloHub();
            click(game, game.soloBackRect());
            check("BACK returns to the main menu", game.state == ASTRANUM.State.MENU);
        } finally {
            if (game != null) game.timer.stop();
            if (oldHome == null) System.clearProperty("user.home");
            else System.setProperty("user.home", oldHome);
        }
        System.out.println(passed + " solo hub tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
