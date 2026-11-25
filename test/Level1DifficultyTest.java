/** Level 1 (Mercury) is gentler; levels 2 and up keep their original numbers. */
public class Level1DifficultyTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    public static void main(String[] args) throws Exception {
        check("Mercury needs 10 stars to finish", ASTRANUM.GOALS[0] == 10);
        check("Venus still needs 20", ASTRANUM.GOALS[1] == 20);
        check("Neptune still needs 75", ASTRANUM.GOALS[7] == 75);

        ASTRANUM game = new ASTRANUM(null);
        try {
            ASTRANUM.Boss mercuryBoss = game.new Boss(true, 1);
            ASTRANUM.Boss venusBoss = game.new Boss(true, 2);
            check("Mercury's planet boss has 60 health", mercuryBoss.maxHp == 60);
            check("Venus's planet boss keeps its original 110 health", venusBoss.maxHp == 110);
        } finally {
            game.timer.stop();
        }

        System.out.println(passed + " Level 1 difficulty tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
