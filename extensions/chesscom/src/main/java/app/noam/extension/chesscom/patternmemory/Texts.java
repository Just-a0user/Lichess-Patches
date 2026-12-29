package app.noam.extension.chesscom.patternmemory;

import java.util.Locale;

import app.noam.extension.chesscom.gamereview.BoardUtil;

/** The coach's wording. The explanations are filled from facts the checks found. */
final class Texts {
    private Texts() {}


    /**
     * What went wrong on the board, for the motifs that name something concrete: the point first, then what follows
     * from it, and one habit against it. {@code played} is the move as {@link #move} words it.
     */
    static String what(Motifs.Result why, String played) {
        String after = after(played), move = why.move.isEmpty() ? "" : move(why.fen, why.move);
        String yours = why.piece == '.' ? "" : piece("dein", why.piece, why.square);
        String taker = why.by == '.' ? "" : piece("der", why.by, why.bySquare);
        boolean check = !move.isEmpty() && checks(why.fen, why.move);
        switch (why.motif) {
            case STALEMATE:
                return why.moves == 3 ? after + " steht dieselbe Stellung zum dritten Mal auf dem Brett. Das ist Remis, obwohl du "
                    + "besser standest. Such einen anderen Weg, auch wenn er länger dauert."
                    : after + " hat dein Gegner keinen erlaubten Zug mehr und steht nicht im Schach. Das ist patt, also nur Remis. "
                    + "Wenn du klar vorne bist: Gib Schach oder lass dem König immer ein Feld.";
            case MISSED_MATE:
                return why.moves == 1 ? "Hier war es matt in einem Zug: " + move + ". Schau bei jedem Zug zuerst alle deine Schachs an."
                    : (why.moves > 1 && why.moves <= 3 ? "Hier gab es ein Matt in " + number(why.moves) + " Zügen, " + played + " lässt es aus."
                    : "Hier gab es ein erzwungenes Matt, " + played + " lässt es aus.")
                    + (check ? " Schau bei jedem Zug zuerst alle deine Schachs an." : "");
            case ALLOWED_MATE:
                return why.moves == 1 ? after + " bist du sofort matt: " + move + "." + backRank(why)
                    + " Prüf vor jedem Zug, welche Schachs der Gegner hat."
                    : after + (why.moves > 1 && why.moves <= 3 ? " setzt dich der Gegner in " + number(why.moves) + " Zügen matt."
                    : " kann der Gegner Matt erzwingen.") + (move.isEmpty() ? "" : " Er beginnt mit " + move + ".") + (check ? " Prüf vor jedem Zug, welche Schachs er hat." : "");
            default:
        }
        switch (why.how) {
            case MOVED_THERE:
                return after + " schlägt " + taker + " " + accusative(why.piece, "deinen") + ". " + back(why)
                    + " Schau vor jedem Zug: Greift der Gegner das Feld an?";
            case BAD_TRADE:
                return upper(played) + " ist ein schlechter Tausch: " + upper(taker) + " schlägt zurück. " + (over(why) ? "Du gibst "
                    + accusative(why.piece, "einen") + " und bekommst nur " + accusative(why.other, "einen") + "."
                    : "Am Ende gibst du mehr, als du bekommst.") + " Zähl vor dem Schlagen: Wer schlägt zurück, und was ist es wert?";
            case GUARD_LEFT:
                return after + " ist " + yours + " nicht mehr genug gedeckt, denn " + nominative(why.other, "dein") + " hat "
                    + him(why.piece) + " vorher geschützt. " + upper(taker) + " schlägt " + him(why.piece)
                    + ". Frag dich vor jedem Zug: Was deckt die Figur, die ich ziehe?";
            case GUARD_BLOCKED:
                return after + " ist " + yours + " nicht mehr genug gedeckt, denn dein Zug steht " + piece("deinem", why.other,
                    why.otherSquare) + " im Weg. " + upper(taker) + " schlägt " + him(why.piece) + ".";
            case LINE_OPENED:
                return upper(played) + " macht den Weg frei: " + upper(taker) + " schlägt jetzt " + piece("deinen", why.piece, why.square)
                    + ". Schau vor jedem Zug, was hinter der Figur steht.";
            case UNGUARDED:
                return after + " ist " + yours + " nicht genug gedeckt. " + upper(taker) + " schlägt " + him(why.piece)
                    + ". Frag dich vor jedem Zug: Ist danach alles gedeckt?";
            case COSTS:
                return after + " schlägt " + taker + " " + (played.endsWith(BoardUtil.squareName(why.square)) ? accusative(why.piece,
                    "deinen") : piece("deinen", why.piece, why.square)) + ". Zurückschlagen hilft hier nicht: Am Ende verlierst du mehr, "
                    + "als du bekommst.";
            case JUST_ATTACKED:
                return "Der letzte Zug des Gegners hat " + piece("deinen", why.piece, why.square) + " angegriffen, und " + played
                    + " hilft nicht dagegen. Frag dich nach jedem Zug des Gegners: Was droht er?";
            case LEFT_HANGING:
                return upper(yours) + " war schon angegriffen, und " + played + " hilft nicht dagegen. " + upper(taker) + " schlägt "
                    + him(why.piece) + ". Schau vor jedem Zug, welche deiner Figuren angegriffen sind.";
            case FREE:
                return "Du konntest " + piece("den", why.piece, why.square) + " umsonst nehmen: " + move + ". Geh vor jedem Zug alle Schlagzüge durch.";
            case TAKES_BACK:
                return "Der Gegner hat gerade auf " + BoardUtil.squareName(why.square) + " geschlagen, und du konntest zurückschlagen: "
                    + move + ". Hat der Gegner geschlagen, schau zuerst, ob du zurückschlagen kannst.";
            case WORTH_IT:
                return "Du konntest " + piece("den", why.piece, why.square) + " schlagen: " + move + ". Auch wenn der Gegner zurückschlägt, "
                    + "bekommst du am Ende mehr, als du gibst.";
            case PROMOTES:
                return why.missed ? "Dein Bauer auf " + BoardUtil.squareName(why.square) + " kommt durch: Mit " + move + " wird er "
                    + soon(why.moves) + " zur Dame."
                    : after + " hältst du den Bauern auf " + BoardUtil.squareName(why.square) + " nicht mehr auf. Er wird " + soon(why.moves)
                    + " zur Dame. Freibauern musst du früh aufhalten.";
            default:
                return tactic(why, after, move, check);
        }
    }

    /** "im nächsten Zug" counts from the move itself. */
    private static String soon(int moves) {
        return moves <= 1 ? "sofort" : moves == 2 ? "im Zug danach" : "in " + number(moves) + " Zügen";
    }

    /** What the opponent's answer does, or what the better move would have done. */
    private static String tactic(Motifs.Result why, String after, String move, boolean check) {
        boolean missed = why.motif == Motif.MISSED_TACTIC;
        String start = missed ? "Stark war " + move : after + " kommt " + move, dative = missed ? "der" : "dein";
        String one = piece(missed ? "den" : "deinen", why.piece, why.square), nominative = piece(dative, why.piece, why.square);
        String other = why.other == '.' ? "" : piece(missed ? "den" : "deinen", why.other, why.otherSquare);
        switch (why.how) {
            case FORK:
                return start + ": Das greift gleichzeitig " + other + " und " + one + " an (Gabel). "
                    + (missed ? "Der Gegner kann nur eins davon retten." : "Du kannst nur eins davon retten.");
            case PIN:
                return start + ": Das fesselt " + one + ", weil dahinter " + (missed ? "der König" : "dein König") + " steht. "
                    + upper(he(why.piece)) + " darf nicht weg und geht verloren.";
            case SKEWER:
                return start + ": Das ist ein Spieß" + (check ? " mit Schach" : "") + ". Geht " + piece(dative, why.other, why.otherSquare)
                    + " weg, fällt dahinter " + nominative + ".";
            case DISCOVERED:
                return start + ": Das macht die Linie frei, und " + piece(missed ? "dein" : "der", why.other, why.otherSquare)
                    + " greift " + one + " an (Abzug).";
            case TRAPPED:
                return start + ": Das greift " + one + " an, und " + he(why.piece) + " hat kein sicheres Feld mehr.";
            case ATTACKED:
                return start + ": Das greift " + one + " an, und " + (missed ? "der Gegner kann " : "du kannst ") + him(why.piece)
                    + " nicht mehr halten.";
            case GUARD_TAKEN:
                return start + ": Damit ist der Schutz für " + one + " weg, und " + he(why.piece) + " fällt.";
            case LURED:
                return start + ": " + (missed ? "Schlägt der Gegner zurück" : "Schlägst du zurück") + ", fehlt die Deckung für " + one + ".";
            case CHECK_FIRST:
                return start + ": Das ist Schach, und " + (why.moves <= 2 ? "danach" : "kurz darauf") + " fällt " + nominative + ".";
            case LATER:
                return start + (why.moves > 3 ? ", und in den nächsten Zügen geht " + nominative + " verloren."
                    : ". " + (why.moves <= 2 ? "Im Zug danach" : "Zwei Züge später") + " fällt " + nominative + ".");
            default:
                return "";
        }
    }

    /** What the opponent's mistake costs him, said to you; empty when nothing concrete is known. */
    static String theirs(Motifs.Result why) {
        switch (why.motif) {
            case STALEMATE: return "Damit gibt er seinen Vorteil her: Die Partie ist Remis.";
            case MISSED_MATE: return why.moves == 1 ? "Er hat ein Matt in einem Zug übersehen." : "Er hat ein Matt übersehen.";
            case ALLOWED_MATE: return why.moves == 1 ? "Du kannst ihn sofort mattsetzen." : "Du kannst jetzt Matt erzwingen.";
            default:
        }
        if (why.how == Motifs.How.NONE) return "";
        if (why.how == Motifs.How.PROMOTES) {
            return why.missed ? "Sein Bauer auf " + BoardUtil.squareName(why.square) + " wäre durchgekommen."
                : "Dein Bauer auf " + BoardUtil.squareName(why.square) + " kommt jetzt durch.";
        }
        return why.motif == Motif.MISSED_CAPTURE || why.motif == Motif.MISSED_TACTIC
            ? "Er konnte " + piece("deinen", why.piece, why.square) + " gewinnen."
            : "Damit verliert er " + piece("den", why.piece, why.square) + ".";
    }

    /** Whether a bad trade ends with the opponent taking back. */
    private static boolean over(Motifs.Result why) {
        char[] board = Exchange.take(BoardUtil.parseBoard(why.fen), why.bySquare, why.square);
        return BoardUtil.pieceValue(why.other) < BoardUtil.pieceValue(why.piece)
            && Exchange.taker(board, why.square, Character.isUpperCase(why.piece)) < 0;
    }

    /** Whether you can take back, and why that does not help. */
    private static String back(Motifs.Result why) {
        char[] board = Exchange.take(BoardUtil.parseBoard(why.fen), why.bySquare, why.square);
        boolean white = Character.isUpperCase(why.piece);
        if (Exchange.taker(board, why.square, white) >= 0) {
            return BoardUtil.pieceValue(why.piece) > BoardUtil.pieceValue(why.by) ? "Du kannst zurückschlagen, aber "
                + nominative(why.piece, "ein") + " ist mehr wert als " + nominative(why.by, "ein") + "."
                : "Der Gegner greift das Feld öfter an, als du es deckst.";
        }
        for (int from = 0; from < 64; from++) {
            char p = board[from];
            if (p == '.' || Character.isUpperCase(p) != white || !Geo.attacks(board, from, why.square)) continue;
            return Character.toLowerCase(p) == 'k' ? "Dein König darf nicht zurückschlagen, denn das Feld ist gedeckt."
                : upper(piece("dein", p, from)) + " darf nicht zurückschlagen, sonst steht dein König im Schach.";
        }
        return "Du kannst nicht zurückschlagen.";
    }

    /** A rook or queen that mates on the first row, with the king behind his own pawns. */
    private static String backRank(Motifs.Result why) {
        char[] board = BoardUtil.parseBoard(why.fen);
        int from = BoardUtil.square(why.move, 0), to = BoardUtil.square(why.move, 2);
        boolean white = why.fen.contains(" b ");
        int king = Exchange.king(board, white), home = white ? 7 : 0;
        if (from < 0 || king < 0 || king / 8 != home || to / 8 != home || "rq".indexOf(Character.toLowerCase(board[from])) < 0) return "";
        for (int file = Math.max(0, king % 8 - 1); file <= Math.min(7, king % 8 + 1); file++) {
            if (board[(white ? 6 : 1) * 8 + file] != (white ? 'P' : 'p')) return "";
        }
        return " Dein König ist hinter seinen eigenen Bauern eingesperrt (Grundreihenmatt). Ein Bauernzug davor gibt ihm rechtzeitig Luft.";
    }

    private static boolean checks(String fen, String uci) {
        char[] board = BoardUtil.parseBoard(fen);
        int from = BoardUtil.square(uci, 0);
        if (from < 0 || board[from] == '.') return false;
        boolean white = Character.isUpperCase(board[from]);
        BoardUtil.apply(board, uci);
        return Exchange.check(board, !white);
    }

    /** "Nach Springer f3", "Nach der kurzen Rochade". */
    static String after(String played) {
        return "Nach " + dative(played);
    }

    /** A move after "nach" or "mit". */
    static String dative(String move) {
        return move.endsWith("Rochade") ? move.replace("die ", "der ").replace("e Rochade", "en Rochade") : move;
    }

    static String number(int count) {
        String[] words = {"null", "einem", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun", "zehn"};
        return count >= 0 && count < words.length ? words[count] : String.valueOf(count);
    }

    /**
     * A piece and its square with an article: "dein Springer auf g5", "die Dame auf d8". The article is given for a
     * masculine word; it tells the case.
     */
    static String piece(String article, char piece, int square) {
        boolean ends = !article.equals("der") && !article.endsWith("in");
        return article(article, piece) + " " + name(piece) + (ends && Character.toLowerCase(piece) == 'p' ? "n" : "") + " auf "
            + BoardUtil.squareName(square);
    }

    private static String article(String masculine, char piece) {
        if (Character.toLowerCase(piece) != 'q') return masculine;
        switch (masculine) {
            case "der":
            case "den": return "die";
            case "dem": return "der";
            case "dein":
            case "deinen": return "deine";
            case "deinem": return "deiner";
            default: return "eine";
        }
    }

    private static String nominative(char piece, String article) {
        return article(article, piece) + " " + name(piece);
    }

    private static String accusative(char piece, String article) {
        return article(article, piece) + " " + name(piece) + (Character.toLowerCase(piece) == 'p' ? "n" : "");
    }

    static String name(char piece) {
        return Motifs.name(piece).trim();
    }

    private static String him(char piece) {
        return Character.toLowerCase(piece) == 'q' ? "sie" : "ihn";
    }

    private static String he(char piece) {
        return Character.toLowerCase(piece) == 'q' ? "sie" : "er";
    }

    static String upper(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** When no rule names a reason: say so instead of inventing one. */
    static String nothingSharp(Motifs.Result why, String played, float loss) {
        if (why.losing) return "Hier geht in jedem Fall Material verloren, aber mit dem besten Zug stehst du danach besser.";
        if (why.costs) return after(played) + " verlierst du in den nächsten Zügen Material.";
        if (why.wins) return "Mit dem besten Zug gewinnst du hier in den nächsten Zügen Material.";
        String where = why.motif == Motif.OPENING_MISTAKE ? "in der Eröffnung" : why.motif == Motif.ENDGAME_MISTAKE ? "im Endspiel" : "hier";
        if (loss >= 1.5f) {
            return after(played) + " wird deine Stellung deutlich schlechter. Der Schaden zeigt sich erst ein paar Züge später.";
        }
        return upper(played) + " verliert nichts sofort, aber " + where + " war klar mehr drin.";
    }

    /** The price in pieces; empty for mates, where it means nothing, and for next to nothing. */
    static String cost(float loss) {
        if (loss < 0.7f || loss > 15f) return "";
        return "Das macht etwa so viel aus wie " + (loss < 1.5f ? "ein Bauer" : loss < 2.5f ? "zwei Bauern"
            : loss < 4f ? "ein Springer oder Läufer" : loss < 7f ? "ein Turm" : "eine Dame") + ".";
    }

    /**
     * A move in words, from the position it is played in: "Springer f3", "die kurze Rochade", "Bauer a8 (wird Dame)".
     * For the start of a sentence see {@link #upper}, after "nach" and "mit" {@link #dative}. The square it comes
     * from is only named when two pieces could go there: "Springer e5 nach f3", where notation writes "Sef3".
     */
    static String move(String fen, String uci) {
        char[] board = BoardUtil.parseBoard(fen);
        int from = BoardUtil.square(uci, 0), to = BoardUtil.square(uci, 2);
        if (from < 0 || to < 0 || board[from] == '.') return uci == null ? "" : uci;
        String san = PatternMiner.san(fen, uci);
        if (san.startsWith("O-O-O")) return "die lange Rochade";
        if (san.startsWith("O-O")) return "die kurze Rochade";
        boolean takes = san.contains("x");
        String target = BoardUtil.squareName(to);
        if (Character.toLowerCase(board[from]) == 'p') {
            String text = takes ? uci.charAt(0) + "-Bauer schlägt " + target : "Bauer " + target;
            return uci.length() > 4 ? text + " (wird " + name(uci.charAt(4)) + ")" : text;
        }
        // Piece letter and target are three characters; anything more tells two pieces apart.
        boolean two = san.replaceAll("[x+#]", "").length() > 3;
        return Motifs.name(board[from]) + (two ? BoardUtil.squareName(from) + " " : "")
            + (takes ? "schlägt " : two ? "nach " : "") + target;
    }

    /** A move in German letters: Nf3 is Sf3, and a promotion to =Q is =D. */
    static String san(String san) {
        if (san == null || san.isEmpty() || san.startsWith("O-O")) return san;
        StringBuilder out = new StringBuilder(san);
        for (int i = 0; i < out.length(); i++) {
            if (i > 0 && out.charAt(i - 1) != '=') continue;
            int at = "QRBN".indexOf(out.charAt(i));
            if (at >= 0) out.setCharAt(i, "DTLS".charAt(at));
        }
        return out.toString();
    }

    /** A whole line, "1. e4 e5 2. Nf3", in German letters. */
    static String line(String moves) {
        StringBuilder out = new StringBuilder();
        for (String word : moves.split(" ")) out.append(out.length() > 0 ? " " : "").append(san(word));
        return out.toString();
    }

    /** The PGN's "2026.12.05" as "5.12.2026"; anything else as it is. */
    static String date(String date) {
        if (date == null || !date.matches("\\d{4}\\.\\d\\d\\.\\d\\d")) return date == null ? "" : date;
        return Integer.parseInt(date.substring(8)) + "." + Integer.parseInt(date.substring(5, 7)) + "." + date.substring(0, 4);
    }

    /** Whether something comes up more or less often per move than before; empty while that could be luck. */
    static String trend(int recent, int recentMoves, int earlier, int earlierMoves) {
        int change = Rates.change(recent, recentMoves, earlier, earlierMoves, Rates.ONE);
        return change > 0 ? "wird öfter" : change < 0 ? "wird seltener" : "";
    }
}
