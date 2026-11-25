/** Regression test: a boss defeated while several of your shots are in flight must not crash the game. */
public class BossCrashTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    public static void main(String[] args) throws Exception {
        ASTRANUM game = new ASTRANUM(null);
        try {
            game.mode = ASTRANUM.Mode.SOLO;
            game.level = 1;
            game.startLevel(1);
            game.clearObjects();
            game.activeBoss = game.new Boss(true, 1);
            ASTRANUM.Boss boss = game.activeBoss;
            boss.x = boss.targetX; boss.state = 1; boss.hp = 1; boss.attack = 1000;
            boss.age = 0; boss.sway = 0;

            // Three of your shots in flight. The newest one is processed first and hits the boss.
            game.bullets.add(game.new Bullet(10, 10, 1));
            game.bullets.add(game.new Bullet(20, 20, 1));
            game.bullets.add(game.new Bullet(boss.targetX, ASTRANUM.GH / 2 - 3, 1));

            boolean crashed = false;
            try {
                game.updateCombat();
            } catch (RuntimeException ex) {
                crashed = true;
                System.out.println("      " + ex);
            }
            check("boss defeated with several shots in flight does not crash", !crashed);
            check("the boss is defeated", boss.state == 2);
            check("the remaining shots are cleared", game.bullets.isEmpty());
        } finally {
            game.timer.stop();
        }
        System.out.println(passed + " boss crash tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
