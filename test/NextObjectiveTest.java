import astranum.story.StoryCollectionPanel;
import astranum.story.StoryPlanet;
import astranum.story.StoryProgress;

/** The Story Collection tells the pilot which planet to explore next. */
public class NextObjectiveTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    /** A pilot whose recovered memories are kept in a simple array. */
    static StoryProgress progressWith(boolean[] collected) {
        StoryProgress p = new StoryProgress();
        p.bind(new StoryProgress.FragmentStore() {
            public boolean has(int i) { return collected[i]; }
            public boolean add(int i) { boolean was = collected[i]; collected[i] = true; return !was; }
            public void persist() { }
        });
        return p;
    }

    public static void main(String[] args) {
        StoryProgress none = progressWith(new boolean[8]);
        check("a new pilot is sent to Mercury first", none.nextObjective() == StoryPlanet.MERCURY);
        check("the companion names Mercury", StoryCollectionPanel.objectiveText(none).contains("explore Mercury"));

        boolean[] afterMercury = new boolean[8];
        afterMercury[0] = true;
        StoryProgress one = progressWith(afterMercury);
        check("after Mercury the next planet is Venus", one.nextObjective() == StoryPlanet.VENUS);
        check("the companion names Venus", StoryCollectionPanel.objectiveText(one).contains("explore Venus"));

        boolean[] threeDone = new boolean[8];
        threeDone[0] = threeDone[1] = threeDone[2] = true;
        check("with three memories the next planet is Mars",
            progressWith(threeDone).nextObjective() == StoryPlanet.MARS);

        boolean[] all = new boolean[8];
        java.util.Arrays.fill(all, true);
        StoryProgress complete = progressWith(all);
        check("once all eight are recovered there is no next planet", complete.nextObjective() == null);
        check("the companion shows the ending message", StoryCollectionPanel.objectiveText(complete).contains("All 8 memories"));

        System.out.println(passed + " next objective tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
