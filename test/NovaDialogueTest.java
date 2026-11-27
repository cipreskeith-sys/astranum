import astranum.story.DialogueBox.Line;
import astranum.story.StoryPlanet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** NOVA's memory script changes with the planet and with how many memories are recovered. */
public class NovaDialogueTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    public static void main(String[] args) {
        List<Line> first = NovaDialogue.forMemory(StoryPlanet.MERCURY, 1);
        check("the first memory is called out as the first world", first.get(0).text().contains("first world"));
        check("the first memory names Mercury", first.get(0).text().contains("Mercury"));
        check("Mercury's reflection names Eli Reyes", first.get(2).text().contains("Eli Reyes"));
        check("the script has four lines", first.size() == 4);
        check("Mercury points to Venus next",
            first.get(3).text().contains("Venus") && first.get(3).choices().size() == 2);

        List<Line> third = NovaDialogue.forMemory(StoryPlanet.EARTH, 3);
        check("a middle memory shows the count", third.get(0).text().contains("3 of 8"));

        List<Line> last = NovaDialogue.forMemory(StoryPlanet.NEPTUNE, 8);
        check("the final memory says all eight are recovered", last.get(0).text().contains("all eight"));
        check("the final memory asks to review the archive", last.get(3).text().contains("review the archive"));
        check("the collection is the second choice after the final memory",
            last.get(3).choices().get(1).equals("Let me view the collection"));

        Set<String> reflections = new HashSet<>();
        for (StoryPlanet p : StoryPlanet.values()) {
            reflections.add(NovaDialogue.forMemory(p, p.ordinal() + 1).get(2).text());
        }
        check("every planet has its own reflection", reflections.size() == StoryPlanet.values().length);

        boolean lengthsOk = true;
        for (StoryPlanet p : StoryPlanet.values()) {
            for (Line line : NovaDialogue.forMemory(p, p.ordinal() + 1)) {
                if (line.text().length() > 220) lengthsOk = false;
            }
        }
        check("no line is too long for the dialogue box", lengthsOk);

        System.out.println(passed + " NOVA dialogue tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
