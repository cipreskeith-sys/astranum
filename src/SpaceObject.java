
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Parent of every object that flies through space in a level.
 * Asteroid, Comet, SolarFlare (hazards) and Star, Crystal, PowerUp (collectibles)
 * all extend this and override the abstract methods (POLYMORPHISM), so the game
 * can update, sort and draw them all through one common type.
 */
public abstract class SpaceObject {
    protected int x, y;

    protected SpaceObject(int x, int y) { this.x = x; this.y = y; }

    public int getX() { return x; }
    public int getY() { return y; }

    abstract Rectangle bounds();
    abstract void draw(Graphics2D g);
    /** True if touching it hurts the player. */
    abstract boolean isHazard();
    /** Horizontal centre, used to depth-sort drawing. */
    abstract int centerX();
    /** Extra leftward speed on top of the level scroll speed. */
    int speedBonus() { return 0; }
    /** Furthest x (to the left) before the object can be removed. */
    abstract int offscreenX();

    void update(int scroll) { x -= scroll + speedBonus(); }
    boolean isOffscreen() { return x < offscreenX(); }
    boolean hits(Rectangle r) { return bounds().intersects(r); }
}
