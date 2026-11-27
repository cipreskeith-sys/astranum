import astranum.story.DialogueBox.Line;
import java.util.List;

/** The ending: its beats, its choices, and that it fits the dialogue box. */
public class FinalRevelationTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else    { failed++; System.out.println("FAIL  " + name); }
    }

    public static void main(String[] args) {
        List<Line> script = FinalRevelation.script();
        String all = String.join(" ", script.stream().map(Line::text).toList());

        check("the ending has five beats", script.size() == 5);
        check("it opens on all eight fragments", script.get(0).text().contains("all eight fragments"));
        check("it names ASTRANUM and V.O.I.D.", all.contains("ASTRANUM") && all.contains("V.O.I.D."));
        check("it says the crew survived", script.get(3).text().contains("did not die"));
        check("it ends with two choices", script.get(4).choices().size() == 2);
        check("the second choice opens the archive", script.get(4).choices().get(1).equals("Let me review the archive first."));
        boolean fits = true;
        for (Line line : script) if (line.text().length() > 260) fits = false;
        check("every beat fits the dialogue box", fits);

        System.out.println(passed + " final revelation tests passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
