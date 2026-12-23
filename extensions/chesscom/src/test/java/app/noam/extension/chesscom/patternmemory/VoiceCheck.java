package app.noam.extension.chesscom.patternmemory;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Map;

/** What the coach says, and how the app's shortened classes are read. Without a test framework. */
public final class VoiceCheck {
    private static int failures;

    public static void main(String[] args) throws Exception {
        moves();
        answers();
        sound();
        layouts();
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static void moves() {
        for (String[] pair : new String[][]{{"O-O", "kurze Rochade"}, {"O-O-O+", "lange Rochade Schach"}, {"Kd2", "König d2"},
                {"Qxf7#", "Dame schlägt f7 Matt"}, {"Dh5", "Dame h5"}, {"Ta1", "Turm a1"}, {"Rfe1", "Turm f nach e1"},
                {"R1e2", "Turm 1 nach e2"}, {"Lb5+", "Läufer b5 Schach"}, {"Bb5", "Läufer b5"}, {"e4", "e4"},
                {"exd5", "e schlägt d5"}, {"exd8=N+", "e schlägt d8 wird Springer Schach"}, {"Qa1b2", "Dame a1 nach b2"},
                {"Nbxd2", "Springer b schlägt d2"}, {null, ""}}) {
            String got = CoachSpeech.move(pair[0]);
            check(pair[0] + " -> " + got, got.equals(pair[1]));
        }
        said("Nach Sf3 steht dein Läufer auf c4 gut.", "Nach Springer f3 steht dein Läufer auf c4 gut.");
        said("Dxf7# / Txe8+", "Dame schlägt f7 Matt und Turm schlägt e8 Schach");
        said("Die Seite A-B und das Feld e4.", "Die Seite A-B und das Feld e4.");
        said("Spiel e8=D.", "Spiel e8 wird Dame.");
        check("squares", CoachSpeech.squares("a1 h8 i3 e9 be4").equals("A eins H acht i3 e9 be4"));
        check("kinds", CoachSpeech.kind("blunder").equals("ein Patzer") && CoachSpeech.kind("mistake").equals("ein Fehler")
            && CoachSpeech.kind("inaccuracy").equals("eine Ungenauigkeit"));
        check("short sentences stay together", CoachSpeech.sentences(" Gut. Schau dir jetzt den König an. Er steht frei. ")
            .equals(Arrays.asList("Gut. Schau dir jetzt den König an.", "Er steht frei.")) && CoachSpeech.sentences(" ").equals(Arrays.asList()));
        check("just long enough", CoachSpeech.sentences("Dein Turm steht sehr gut. Ja.").size() == 2
            && CoachSpeech.sentences("Dein Turm steht ganz gut. Ja.").size() == 2 && CoachSpeech.sentences("Dein Turm steht so gut. Ja.").size() == 1);
    }

    private static void said(String text, String expected) {
        String got = CoachSpeech.spoken(text);
        check(text + " -> " + got, got.equals(expected));
    }

    private static void answers() {
        Puzzle puzzle = new Puzzle();
        puzzle.solutionText = "Springer f3";
        puzzle.playedText = "a3";
        puzzle.judgment = "mistake";
        puzzle.explanation = "Dxf7# setzt matt.";
        String wrong = CoachSpeech.afterPuzzle(puzzle, false), right = CoachSpeech.afterPuzzle(puzzle, true);
        check(wrong, wrong.equals("Das war es nicht. Der beste Zug war Springer f3. In deiner Partie hast du hier a3 gespielt. "
            + "Das war ein Fehler. Dame schlägt f7 Matt setzt matt."));
        check(right, right.startsWith("Richtig. In deiner Partie"));
        puzzle.mate = 1;
        check("a mate puzzle speaks of no game", CoachSpeech.afterPuzzle(puzzle, true).equals("Richtig. Dame schlägt f7 Matt setzt matt."));
        puzzle.mate = 0;
        puzzle.threat = true;
        puzzle.explanation = null;
        check("a threat puzzle neither", CoachSpeech.afterPuzzle(puzzle, false).equals("Das war es nicht. "));
    }

    private static void sound() {
        check("one second is left of two", CoachSpeech.leftMs(44_100, 22_050, 22_050) == 1_250);
        check("everything was played", CoachSpeech.leftMs(22_050, 22_050, 22_050) == 250);
        check("the counter ran ahead", CoachSpeech.leftMs(10, 22_050, 22_050) == 250);
        check("never longer than three seconds", CoachSpeech.leftMs(Integer.MAX_VALUE, 0, 8_000) == 3_000);
        check("no rate, no wait", CoachSpeech.leftMs(100, 0, 0) == 0);
    }

    /** As the app's classes look after shrinking: names count a, b ... Z, the printed ones stay. */
    static final class Shrunk {
        final long a = 5;
        final String b = "x, y";
        final Object c = null;

        @Override
        public String toString() {
            return "Game(id=5, name=x, y, accuracy=null)";
        }
    }

    static final class Shuffled {
        static final int UNPRINTED = 9;
        final int A = 3;
        final int b = 2;
        final int aa = 4;
        final int a = 1;

        @Override
        public String toString() {
            return "Row(one=1, two=2, three=3, four=4)";
        }
    }

    static final class Lying {
        final int a = 1;
        final int b = 2;

        @Override
        public String toString() {
            return "Row(one=2, two=1)";
        }
    }

    private static void layouts() throws Exception {
        Map<String, String> parts = Printed.parts("A(x=[1, 2], y={a=(3, 4)}, z=)");
        check("nested values " + parts, parts.toString().equals("{x=[1, 2], y={a=(3, 4)}, z=}"));
        check("no data class", Printed.parts("(a=1)").isEmpty() && Printed.parts("A(1)").isEmpty() && Printed.parts("A(a=1").isEmpty()
            && Printed.parts("A(=1)").isEmpty() && Printed.parts("").isEmpty());
        check("a text with a comma proves nothing", Printed.fields(new Shrunk()) == null);
        Map<String, Field> fields = Printed.fields(new Shuffled());
        check("names in the order they were given", fields != null && fields.get("one").getName().equals("a")
            && fields.get("two").getName().equals("b") && fields.get("three").getName().equals("A") && fields.get("four").getName().equals("aa"));
        check("a value that does not fit", Printed.fields(new Lying()) == null);
        String name = Shrunk.class.getName();
        Printed.layouts("nonsense|" + name + ":id=a,name=b,accuracy=c|" + Lying.class.getName() + ":one=x");
        fields = Printed.fields(new Shrunk());
        check("a layout the patch has read", fields != null && fields.size() == 3 && fields.get("id").getName().equals("a")
            && fields.get("accuracy").getName().equals("c") && fields.get("name").get(new Shrunk()).equals("x, y"));
        check("a layout of another version", Printed.fields(new Lying()) == null);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + name);
        if (!ok) failures++;
    }
}
