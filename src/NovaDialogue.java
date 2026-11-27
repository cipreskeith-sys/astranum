import astranum.story.DialogueBox;
import astranum.story.DialogueBox.Expression;
import astranum.story.DialogueBox.Line;
import astranum.story.StoryPlanet;
import java.util.List;

/**
 * NOVA's lines after a memory is recovered. The opening depends on how many memories the pilot has,
 * and each planet has its own reflection, so no two memories sound the same.
 */
final class NovaDialogue {
    private NovaDialogue() { }

    /** Reflections, in the same order as StoryPlanet (Mercury first). */
    private static final String[] REFLECTIONS = {
        "Your name is Eli Reyes. I am sure of it now. You don't need to remember everything at once.",
        "The original mission was to chart this atmosphere for the crews that came after you. Remembering that matters.",
        "That voice was real. Someone at home was waiting for you, and that is a reason to keep going.",
        "The accident was not your fault. The breach started somewhere the logs cannot explain, and I intend to find out where.",
        "That signal repeated the same pattern. I have been analyzing it, and I believe it is a sequence of coordinates.",
        "Your crew was in the ring shadow. Their last signals are still in my archive, and we can search for them.",
        "Someone changed our course, and you approved it. I know that is hard to hear. Whatever happened, we will face it together.",
        "The signal was a message from your past self. Your crew is out there, and we are going home together.",
    };

    static List<Line> forMemory(StoryPlanet planet, int recovered) {
        StoryPlanet[] all = StoryPlanet.values();
        boolean last = planet.ordinal() == all.length - 1;
        String name = planet.displayName();
        String opening;
        if (last && recovered >= all.length) {
            opening = "Captain, the final fragment is from " + name + ". That makes all eight memories.";
        } else if (recovered <= 1) {
            opening = "Captain, a memory fragment just stabilized. It came from " + name + ", the first world you explored.";
        } else {
            opening = "Another fragment stabilized, from " + name + ". That makes " + recovered + " of 8 memories.";
        }
        Line recovery = new Line(Expression.EXCITED, opening);
        Line memory = new Line(Expression.HAPPY, planet.theme() + ": " + planet.memory());
        Line reflection = new Line(Expression.HAPPY, REFLECTIONS[planet.ordinal()]);
        if (last) {
            return List.of(recovery, memory, reflection,
                new Line(Expression.CONFUSED,
                    "That is the last of the eight fragments. Shall we review the archive?",
                    "Not yet", "Let me view the collection"));
        }
        StoryPlanet next = all[planet.ordinal() + 1];
        return List.of(recovery, memory, reflection,
            new Line(Expression.CONFUSED,
                "Our next destination is " + next.displayName() + ". Should we continue the journey?",
                "Yes, keep exploring!", "Let me view the collection"));
    }
}
