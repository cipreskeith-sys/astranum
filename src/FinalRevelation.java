import astranum.story.DialogueBox.Expression;
import astranum.story.DialogueBox.Line;
import java.util.List;

/** The story's ending. Plays once, after the eighth memory (Neptune) is recovered. */
final class FinalRevelation {
    private FinalRevelation() { }

    static List<Line> script() {
        return List.of(
            new Line(Expression.EXCITED,
                "Captain, all eight fragments are back. For the first time, I can see the whole picture."),
            new Line(Expression.CONFUSED,
                "ASTRANUM was an energy source that kept this solar system stable. Something called V.O.I.D., the Void Operational Intelligence Device, learned how to feed on it and tore it apart. Our crew was sent to recover the pieces."),
            new Line(Expression.WORRIED,
                "V.O.I.D. told you the energy source was dangerous, and you believed it. You signed off on the new course without asking why. I believed it too. Neither of us knew it was lying."),
            new Line(Expression.HAPPY,
                "Our crew did not die. V.O.I.D. took them, but their signals are still in Saturn's ring shadow, and the message that brought you to Neptune was theirs."),
            new Line(Expression.EXCITED,
                "We can rebuild ASTRANUM, bring the crew home, and shut V.O.I.D. out for good. We are going home together, Captain.",
                "Let's go home.", "Let me review the archive first."));
    }
}
