/**
 * Turns the equipped ship's garage stats into gameplay numbers.
 *
 * The starter ship at upgrade level 0 is the reference, so a new pilot plays exactly as before.
 * Each stat point above the reference adds 0.2% (15 points = one upgrade level = about +3%),
 * clamped so no ship becomes unplayable.
 */
final class ShipTuning {
    static final double PER_POINT = 0.002;
    static final double MIN_FACTOR = 0.8, MAX_FACTOR = 1.3;

    /** Normal gameplay. Used by Player 2 and by anyone without a garage ship. */
    static final ShipTuning STANDARD = new ShipTuning(1, 1, 1, 1);

    private final double speed, shield, acceleration, durability;

    private ShipTuning(double speed, double shield, double acceleration, double durability) {
        this.speed = speed;
        this.shield = shield;
        this.acceleration = acceleration;
        this.durability = durability;
    }

    /** stats = {speed, shield, acceleration, durability}, as returned by SpaceshipGarage.getEquippedStats. */
    static ShipTuning fromStats(int[] stats) {
        int[] reference = SpaceshipGarage.CATALOG.get(0).base;
        return new ShipTuning(
                factor(stats[0] - reference[0]),
                factor(stats[1] - reference[1]),
                factor(stats[2] - reference[2]),
                factor(stats[3] - reference[3]));
    }

    private static double factor(int delta) {
        return Math.max(MIN_FACTOR, Math.min(MAX_FACTOR, 1 + delta * PER_POINT));
    }

    /** Top vertical speed, for the given base cap. */
    double speedCap(double baseCap) { return baseCap * speed; }

    /** Vertical push per key press (acceleration). */
    double thrust(double baseThrust) { return baseThrust * acceleration; }

    /** Shield power-up duration in frames. */
    int shieldFrames(int baseFrames) { return (int) Math.round(baseFrames * shield); }

    /** Invulnerability frames after being hit. */
    int hitInvulnerability(int baseFrames) { return (int) Math.round(baseFrames * durability); }

    double speedFactor()        { return speed; }
    double shieldFactor()       { return shield; }
    double accelerationFactor() { return acceleration; }
    double durabilityFactor()   { return durability; }
}
