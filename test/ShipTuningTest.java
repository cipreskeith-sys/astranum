import java.nio.file.*;

/** A4 tests: garage stats change gameplay; the starter ship at level 0 changes nothing. */
public class ShipTuningTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    static boolean near(double a, double b) { return Math.abs(a - b) < 1e-9; }

    public static void main(String[] args) throws Exception {
        String oldHome = System.getProperty("user.home");
        System.setProperty("user.home", Files.createTempDirectory("astranum-tune-home").toString());
        ASTRANUM game = null;
        try {
            int[] starter = SpaceshipGarage.CATALOG.get(0).base.clone();

            ShipTuning atStart = ShipTuning.fromStats(starter);
            check("starter ship at level 0 matches standard gameplay",
                near(atStart.speedFactor(), 1) && near(atStart.shieldFactor(), 1)
                    && near(atStart.accelerationFactor(), 1) && near(atStart.durabilityFactor(), 1));
            check("a brand-new pilot's garage stats equal the starter ship",
                java.util.Arrays.equals(SpaceshipGarage.getEquippedStats("tune_new_pilot", false), starter));

            int[] maxed = {starter[0] + 75, starter[1] + 75, starter[2] + 75, starter[3] + 75};
            ShipTuning max = ShipTuning.fromStats(maxed);
            check("five upgrade levels add 15% to each stat (+3% per level)",
                near(max.speedFactor(), 1.15) && near(max.durabilityFactor(), 1.15));
            check("speed raises the top vertical speed", near(max.speedCap(9), 10.35));
            check("acceleration raises thrust per press", near(max.thrust(0.75), 0.8625));
            check("durability lengthens hit invulnerability", max.hitInvulnerability(120) == 138);
            check("shield lengthens the shield power-up", max.shieldFrames(600) == 690);

            ShipTuning huge = ShipTuning.fromStats(new int[]{9999, 9999, 9999, 9999});
            ShipTuning tiny = ShipTuning.fromStats(new int[]{-9999, -9999, -9999, -9999});
            check("very strong stats are capped at +30%", near(huge.speedFactor(), 1.3));
            check("very weak stats are capped at -20%", near(tiny.speedFactor(), 0.8));

            // The real movement code: Player 1 with maxed speed/acceleration climbs faster than standard
            game = new ASTRANUM(null);
            game.mode = ASTRANUM.Mode.SOLO;
            game.p1Up = true;
            game.p1Alive = true;
            double standardFastest = fastestClimb(game, ShipTuning.STANDARD);
            double tunedFastest = fastestClimb(game, max);
            check("standard Player 1 climbs exactly as before (-6.0 after 30 frames)", near(standardFastest, -6.0));
            check("tuned Player 1 climbs faster than standard", tunedFastest < standardFastest - 2.0);

            game.p1Up = false;
            game.p1Y = ASTRANUM.GH / 2;
            game.tune1 = ShipTuning.STANDARD;
            game.v1Y = -20;
            game.updatePlayer();
            check("standard top speed is clamped to 9", near(game.v1Y, -9.0));
            game.p1Y = ASTRANUM.GH / 2;
            game.tune1 = max;
            game.v1Y = -20;
            game.updatePlayer();
            check("tuned top speed is clamped to 10.35", near(game.v1Y, -10.35));
        } finally {
            if (game != null) game.timer.stop();
            if (oldHome == null) System.clearProperty("user.home");
            else System.setProperty("user.home", oldHome);
        }

        System.out.println(passed + " ship tuning tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    /** Presses up for 30 frames and returns the fastest (most negative) vertical velocity seen. */
    static double fastestClimb(ASTRANUM game, ShipTuning tune) {
        game.tune1 = tune;
        game.p1Y = ASTRANUM.GH / 2;
        game.v1Y = 0;
        double fastest = 0;
        for (int i = 0; i < 30; i++) {
            game.updatePlayer();
            fastest = Math.min(fastest, game.v1Y);
        }
        return fastest;
    }
}
