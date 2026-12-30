package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Worked examples for each stage of the learning plan: the first is shown from start to end, in the second the last
 * move is yours, the third you find alone. Plain Java; a test plays every line through and asks Stockfish about it.
 */
final class Lessons {
    /** One move of an example and what it is good for; {@code also} are moves that do the same job. */
    static final class Step {
        final String uci, text;
        final List<String> also;

        Step(String moves, String text) {
            List<String> all = Arrays.asList(moves.split(","));
            uci = all.get(0);
            also = all.subList(1, all.size());
            this.text = text;
        }

        boolean right(String move) {
            return uci.equals(move) || also.contains(move);
        }
    }

    static final class Example {
        final String fen, ask;
        final List<Step> steps = new ArrayList<>();
        /** The first step you find yourself; as many as there are steps when all is shown. */
        int yours;

        /** {@code steps}: the moves and their texts by turns. */
        Example(String fen, String ask, String... steps) {
            this.fen = fen;
            this.ask = ask;
            for (int i = 0; i + 1 < steps.length; i += 2) this.steps.add(new Step(steps[i], steps[i + 1]));
        }

        boolean white() {
            return fen.contains(" w ");
        }

        /** Whether you have to find this step: only moves of your own side, from {@link #yours} on. */
        boolean asks(int step) {
            return step >= yours && step % 2 == 0;
        }
    }

    private static final Map<LearnPlan.Stage, List<Example>> ALL = new EnumMap<>(LearnPlan.Stage.class);

    private Lessons() {}

    private static void add(LearnPlan.Stage stage, Example... examples) {
        for (int i = 0; i < examples.length; i++) {
            int last = examples[i].steps.size() - 1;
            examples[i].yours = i == 0 ? last + 1 : i == 1 ? last : 0;
        }
        ALL.put(stage, Collections.unmodifiableList(Arrays.asList(examples)));
    }

    static {
        add(LearnPlan.Stage.SAFE,
            new Example("4r1k1/5ppp/8/8/8/2N5/5PPP/R5K1 w - - 0 1",
                "Der Springer soll in die Mitte. Auf e4 sieht er gut aus. Aber was kann dort schlagen? Der Turm auf e8, und niemand deckt e4.",
                "c3d5", "Auf d5 kommt keine Figur von Schwarz hin. Der Springer steht genauso gut und ist sicher."),
            new Example("r4rk1/ppp2ppp/3p4/4N3/8/8/PPP2PPP/R4RK1 w - - 0 1",
                "Der Bauer d6 greift deinen Springer an. Geh mit ihm auf ein Feld, das Schwarz nicht angreift.",
                "e5f3,e5d3,e5c4,e5g4", "Dort greift ihn niemand an. Du behältst deine Figur."),
            new Example("3r3k/5ppp/5n2/3B4/8/8/5PPP/3R2K1 w - - 0 1",
                "Springer und Turm greifen deinen Läufer an, nur dein Turm deckt ihn. Wohin mit ihm? Denk auch an deinen Turm.",
                "d5f3,d5b3", "Der Läufer ist in Sicherheit und deckt dabei auch deinen Turm auf d1."));
        add(LearnPlan.Stage.LISTEN,
            new Example("r1bqkbnr/pppp1ppp/2n5/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR b KQkq - 3 3",
                "Was will Weiß? Dame und Läufer schauen beide auf f7. Dort droht sofort Matt.",
                "g7g6", "Der Bauer versperrt der Dame den Weg nach f7 und greift sie auch noch an.",
                "h5f3", "Die Dame geht weg und schaut schon wieder auf f7. Frag also noch mal: Was will sie?",
                "g8f6", "Der Springer versperrt die Linie nach f7. Schwarz hat eine Figur entwickelt, Weiß nur die Dame bewegt."),
            new Example("3r2k1/5ppp/8/8/8/8/1R3PPP/6K1 w - - 0 1",
                "Was will Schwarz? Der Turm will nach d1 und dort mattsetzen, weil deine Bauern den König einsperren.",
                "h2h3,h2h4,g2g3,g2g4,b2b1,g1f1", "Jetzt ist die Grundreihe kein Problem mehr. Die Drohung ist weg."),
            new Example("r4rk1/ppp2ppp/8/8/1n6/2N5/PPP2PPP/R3K2R w KQ - 0 1",
                "Was will der Springer auf b4? Schau, welche Felder er erreicht und was er dort alles angreift.",
                "e1c1", "Auf c2 hätte er König und Turm zugleich angegriffen. Nach der Rochade deckt dein König c2."));
        add(LearnPlan.Stage.TAKE,
            new Example("r4rk1/ppp2ppp/8/4n3/8/5N2/PPP2PPP/R3R1K1 w - - 0 1",
                "Geh alle Schlagzüge durch. Der Springer auf e5 wird von deinem Springer und deinem Turm angegriffen. Wer deckt ihn? Niemand.",
                "f3e5,e1e5", "Eine ganze Figur umsonst. Erst zählen, dann nehmen."),
            new Example("3r2k1/pp3ppp/8/3n4/8/2N5/PP3PPP/3R2K1 w - - 0 1",
                "Zähl nach: Zwei deiner Figuren greifen d5 an, nur ein Turm deckt. Dann lohnt sich das Schlagen.",
                "c3d5,d1d5", "Du nimmst den Springer. Nimm zuerst mit der billigeren Figur.",
                "d8d5", "Schwarz schlägt zurück, aber deine zweite Figur wartet schon.",
                "d1d5", "Du hast einen Springer und einen Turm bekommen und nur einen Springer gegeben."),
            new Example("r3k3/ppp2ppp/8/3N4/8/8/PPP2PPP/6K1 w q - 0 1",
                "Dein Springer kann etwas angreifen, das weglaufen muss, und zugleich noch etwas. Such eine Gabel.",
                "d5c7", "Schach! Und der Turm auf a8 ist auch angegriffen.",
                "e8d7", "Der König muss ziehen.",
                "c7a8", "Und der Turm gehört dir."));
        add(LearnPlan.Stage.MATE,
            new Example("6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1",
                "Schau zuerst alle Schachs an. Der König von Schwarz steht hinter seinen eigenen Bauern fest.",
                "e1e8", "Matt auf der Grundreihe. Der König kann nirgends hin, und niemand kann den Turm schlagen."),
            new Example("5rk1/5ppp/8/6N1/8/3Q4/5PPP/6K1 w - - 0 1",
                "Dame und Springer schauen auf dasselbe Feld neben dem König. Welches Schach ist Matt?",
                "d3h7", "Matt. Der Springer deckt die Dame, also darf der König sie nicht schlagen."),
            new Example("6k1/8/R7/8/8/8/1R6/6K1 w - - 0 1",
                "Matt in zwei Zügen. Ein Turm sperrt eine Reihe ab, der andere gibt Schach.",
                "b2b7,a6a7", "Dieser Turm sperrt die siebte Reihe. Der König bleibt auf der letzten.",
                "g8f8", "Er kann nur hin und her gehen.",
                "a6a8", "Matt. So geht die Treppe mit zwei Türmen immer."));
        add(LearnPlan.Stage.OPENING_PLAY,
            new Example(FenReplay.START,
                "So sieht ein guter Start aus: Mitte, Springer, Läufer, Rochade.",
                "e2e4", "Ein Bauer in die Mitte. Er macht auch Dame und Läufer den Weg frei.",
                "e7e5", "Schwarz macht dasselbe.",
                "g1f3", "Der Springer kommt heraus und greift gleich den Bauern auf e5 an.",
                "b8c6", "Schwarz deckt ihn und entwickelt dabei.",
                "f1c4", "Der Läufer kommt heraus und schaut auf f7.",
                "f8c5", "Schwarz entwickelt auch.",
                "e1g1", "Nach vier Zügen ist dein König sicher, und der Turm spielt mit."),
            new Example("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2",
                "Du hast Schwarz. Weiß greift deinen Bauern auf e5 an. Deck ihn und entwickle dabei eine Figur.",
                "b8c6", "Der Springer deckt e5 und steht gut.",
                "f1c4", "Weiß bringt den Läufer heraus.",
                "f8c5,g8f6", "Noch eine Figur heraus. Jetzt fehlt nicht mehr viel bis zur Rochade."),
            new Example("rnb1kbnr/ppp1pppp/8/3q4/8/8/PPPP1PPP/RNBQKBNR w KQkq - 0 3",
                "Die Dame von Schwarz steht früh draußen. Entwickle eine Figur, die sie dabei angreift.",
                "b1c3", "Der Springer kommt heraus, und die Dame muss schon wieder ziehen.",
                "d5a5", "Schwarz hat zweimal nur die Dame bewegt.",
                "g1f3,d2d4", "Du entwickelst einfach weiter. Dein Vorsprung wächst."));
        add(LearnPlan.Stage.WIN,
            new Example("3q1rk1/5pp1/7p/8/8/3Q3P/3R1PP1/3R2K1 w - - 0 1",
                "Du hast einen Turm mehr. Dann tausch Figuren: Je weniger übrig bleibt, desto mehr zählt dein Vorsprung.",
                "d3d8", "Dame gegen Dame. Damit ist auch die gefährlichste Figur von Schwarz weg.",
                "f8d8", "Schwarz schlägt zurück.",
                "d2d8", "Und jetzt fällt auch noch der Turm. Schwarz hat keine Figur mehr."),
            new Example("4rk2/5pp1/7p/8/8/7P/PP2RPP1/6K1 w - - 0 1",
                "Du hast zwei Bauern mehr. Tausch die Türme, dann laufen deine Bauern.",
                "e2e8", "Der Tausch hilft dir, nicht deinem Gegner.",
                "f8e8", "Schwarz muss zurückschlagen.",
                "b2b4,a2a4,g1f1", "Jetzt kommen die Bauern oder der König nach vorne. Schwarz kann nicht alles aufhalten."),
            new Example("7k/8/5K2/8/8/8/8/6Q1 w - - 0 1",
                "Achtung, Patt! Zieht die Dame nach g6, hat Schwarz keinen Zug mehr, und es ist nur Remis. Such das Matt.",
                "g1g7", "Matt. Dein König deckt die Dame. Schau vor jedem Zug: Ist es Schach, oder hat er noch ein Feld?"));
        add(LearnPlan.Stage.END,
            new Example("4k3/8/4K3/4P3/8/8/8/8 w - - 0 1",
                "Der König geht vor den Bauern und macht ihm den Weg frei. Der Bauer kommt erst danach.",
                "e6d6", "Zur Seite, damit der Bauer laufen kann.",
                "e8d8", "Schwarz bleibt gegenüber stehen.",
                "e5e6", "Jetzt geht der Bauer vor.",
                "d8e8", "Schwarz stellt sich davor.",
                "e6e7", "Der König muss weg.",
                "e8f7", "Etwas anderes hat er nicht.",
                "d6d7", "Dein König deckt das Umwandlungsfeld. Gleich hast du eine Dame."),
            new Example("6k1/2r2pp1/P6p/8/8/7P/5PP1/3R2K1 w - - 0 1",
                "Dein Freibauer steht auf a6. Wohin gehört der Turm?",
                "d1a1", "Hinter den Bauern. Mit jedem Schritt des Bauern bekommt der Turm mehr Platz."),
            new Example("8/8/8/P7/8/5k2/8/7K w - - 0 1",
                "Kann der König deinen Bauern noch einholen? Zähl die Schritte und lauf los.",
                "a5a6", "Der Bauer braucht noch zwei Züge.",
                "f3e4", "Der König ist zu weit weg.",
                "a6a7", "Noch einer.",
                "e4d5", "Zu spät.",
                "a7a8q", "Neue Dame! Zählen reicht oft, dein König musste gar nichts tun."));
    }

    static List<Example> of(LearnPlan.Stage stage) {
        return ALL.get(stage);
    }
}
