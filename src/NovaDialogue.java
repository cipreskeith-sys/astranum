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

    /** NOVA's first words after sign-in. Heard once per account. */
    static List<Line> introduction() {
        return List.of(
            new Line(Expression.EXCITED,
                "Captain? Oh, thank goodness. Your systems are finally waking up. I am NOVA, the ship AI of ASTRANUM-1."),
            new Line(Expression.WORRIED,
                "The ship is badly damaged, and you have lost your memory. I could only recover fragments of who you are."),
            new Line(Expression.HAPPY,
                "I believe your name is Eli Reyes, a Filipino astronaut. The rest of your past is scattered across the eight planets of this system."),
            new Line(Expression.CONFUSED,
                "Every memory we recover brings back a little more of you, and of this ship. Something called V.O.I.D. took our energy source, and it is still out there. Let's begin with Mercury, Captain."));
    }

    private static final String[] BRIEFINGS = {
        "Mission: Mercury. The first fragment is somewhere on this world. Collect the stars, avoid the asteroids, and defeat the guardian to recover it.",
        "Mission: Venus. This is where our original mission began. Reach the planet goal and defeat the guardian to recover the next memory.",
        "Mission: Earth. This memory is the closest to home. Keep your shields up, and bring back that signal.",
        "Mission: Mars. Be careful here. This is where the accident happened, and the hazards are worse than before.",
        "Mission: Jupiter. The mysterious signal came from this system. Follow it, collect what you can, and defeat the guardian.",
        "Mission: Saturn. Your crew was here. Search the ring shadow, and watch for the guardian.",
        "Mission: Uranus. This is where our course was changed. Stay sharp, and defeat the guardian.",
        "Mission: Neptune. The final memory is waiting, and everything we learned leads here. Finish it, Captain.",
    };

    /** A short mission line shown before a planet's first attempt. */
    static List<Line> briefing(StoryPlanet planet) {
        return List.of(new Line(Expression.CONFUSED, BRIEFINGS[planet.ordinal()]));
    }
}
