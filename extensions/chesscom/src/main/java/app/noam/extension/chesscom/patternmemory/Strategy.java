package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.lichesspuzzle.San;

/**
 * The reasons behind a move that a list of tactics does not name: the king left in the middle, castling given
 * up, the queen out too early. Read off the board with fixed rules, and only said when the engine's own move
 * does not do the same thing. Plain Java; squares as in {@link BoardUtil} (0 = a8, 63 = h1).
 */
final class Strategy {
    private Strategy() {}

    /** Everything a rule needs to know about one position and one move in it. */
    private static final class Move {
        final char[] before, after;
        final int from, to;
        final char piece, taken;
        /** Where the piece taken stood: beside {@link #to} for en passant. */
        final int square;
        final boolean white;

        Move(char[] board, String uci) {
            before = board;
            from = BoardUtil.square(uci, 0);
            to = BoardUtil.square(uci, 2);
            piece = from < 0 ? '.' : board[from];
            white = Character.isUpperCase(piece);
            boolean passing = from >= 0 && to >= 0 && is('p') && from % 8 != to % 8 && board[to] == '.';
            square = passing ? from / 8 * 8 + to % 8 : to;
            taken = square < 0 ? '.' : board[square];
            after = board.clone();
            if (valid()) BoardUtil.apply(after, uci);
        }

        boolean valid() {
            return from >= 0 && to >= 0 && piece != '.';
        }

        boolean is(char type) {
            return Character.toLowerCase(piece) == type;
        }

        boolean castles() {
            if (!is('k') || from / 8 != to / 8) return false;
            return Math.abs(from % 8 - to % 8) >= 2 || taken != '.' && Character.isUpperCase(taken) == white;
        }

        boolean captures() {
            return taken != '.' && Character.isUpperCase(taken) != white;
        }
    }

    /** The principles the played move breaks, the weightiest first; empty when none of the rules fits. */
    static List<String> reasons(CoachPly ply) {
        List<String> out = new ArrayList<>();
        char[] board = BoardUtil.parseBoard(ply.fenBefore);
        Move played = new Move(board, ply.uci);
        Move best = new Move(board, ply.bestMove);
        if (!played.valid()) return out;
        boolean white = ply.white;
        Phase phase = Motifs.phase(board, ply.index);
        boolean endgame = phase == Phase.ENDGAME;
        String rights = rights(ply.fenBefore, white);
        int home = white ? 7 : 0, king = king(board, white);
        boolean kingAtHome = king == home * 8 + 4;
        int undeveloped = undeveloped(board, white);

        if (!endgame) {
            if (played.is('k') && !played.castles() && !(best.is('k') && !best.castles())) {
                if (!rights.isEmpty()) {
                    out.add("Wenn der König selbst zieht, darf er in dieser Partie nicht mehr rochieren. Er bleibt in der "
                        + "Mitte stehen, wo sich die Linien zuerst öffnen, und deine Türme finden schwer ins Spiel.");
                } else if (steps(played.to, home) > steps(played.from, home)) {
                    out.add("Dein König läuft nach vorne, obwohl noch viele Figuren auf dem Brett sind. Dort gibt ihm der "
                        + "Gegner Schach und gewinnt dabei Zeit. Bis zum Endspiel gehört der König hinter seine Bauern.");
                } else if (centre(played.to) && !centre(played.from)) {
                    out.add("Dein König geht zurück in die Mitte. Dort ist er am leichtesten anzugreifen, solange Damen und "
                        + "Türme auf dem Brett sind.");
                }
            }
            if (best.valid() && best.castles() && !played.castles() && !played.is('k')) {
                out.add("Dein König steht noch in der Mitte. Dort öffnen sich die Linien zuerst, und er wird zum Ziel. Die "
                    + "Rochade bringt ihn in Sicherheit und holt gleichzeitig den Turm ins Spiel.");
            }
            if (played.is('r') && kingAtHome && losesCastling(rights, played.from, white)) {
                out.add("Nach diesem Turmzug darfst du auf dieser Seite nicht mehr rochieren, und dein König steht noch in "
                    + "der Mitte.");
            }
            if (opensKingFile(played, white, king)) {
                out.add("Der Zug öffnet die " + file(king) + "-Linie, auf der dein König steht. Dame und Türme des Gegners "
                    + "schauen jetzt direkt auf ihn.");
            }
            if (played.is('p') && !sameFrom(played, best)) {
                boolean castled = king / 8 == home && (king % 8 >= 6 || king % 8 <= 2);
                if (castled && Math.abs(played.from % 8 - king % 8) <= 1 && steps(played.from, home) == 1) {
                    out.add("Dieser Bauer gehört zum Schutz vor deinem König. Bauern können nicht zurück: Die Felder, die er "
                        + "gedeckt hat, bleiben für den Gegner offen.");
                } else if (kingAtHome && played.from == (white ? 53 : 13)) {
                    out.add("Der f-Bauer deckt deinen König in der Mitte. Ohne ihn ist die Diagonale zu deinem König offen"
                        + (has(played.after, white ? 'q' : 'Q') ? ", zum Beispiel für ein Schach der Dame." : "."));
                }
            }
        }

        if (phase == Phase.OPENING) {
            if (played.is('q') && !played.captures() && !best.is('q') && undeveloped >= 3) {
                out.add("Die Dame kommt zu früh heraus. Der Gegner greift sie mit kleinen Figuren an und entwickelt sich "
                    + "dabei, während du nur ausweichst. Erst Springer und Läufer, dann die Dame.");
            }
            boolean minor = played.is('n') || played.is('b');
            if (minor && played.from / 8 != home && !played.captures() && undeveloped >= 2 && !sameFrom(played, best)
                && develops(best, home) && !BoardUtil.attacked(board, played.from, !white)) {
                out.add("Du ziehst dieselbe Figur noch einmal, obwohl " + undeveloped + " andere noch auf der Grundreihe "
                    + "warten. In der Eröffnung soll jeder Zug eine neue Figur ins Spiel bringen.");
            }
            if (played.is('b') && blocksCentrePawn(played, white)) {
                out.add("Der Läufer steht deinem eigenen " + file(played.to) + "-Bauern im Weg. Der kann nicht mehr vor, und "
                    + "der andere Läufer bleibt dahinter eingesperrt.");
            }
            if (played.is('p') && !played.captures() && (played.from % 8 == 0 || played.from % 8 == 7) && undeveloped >= 3
                && !best.is('p')) {
                out.add("Ein Zug mit dem Randbauern bringt keine Figur ins Spiel und kämpft nicht um die Mitte. Der Gegner "
                    + "entwickelt sich in der Zeit weiter.");
            }
            if (minor && played.to / 8 == home && played.from / 8 != home && !BoardUtil.attacked(board, played.from, !white)) {
                out.add("Die Figur geht zurück auf die Grundreihe, obwohl sie niemand angreift. So verlierst du Züge, die der "
                    + "Gegner für seine Figuren nutzt.");
            }
            boolean centrePawn = best.is('p') && (best.from % 8 == 3 || best.from % 8 == 4) && best.to / 8 == (white ? 4 : 3);
            if (centrePawn && !best.captures() && !(played.is('p') && (played.to % 8 == 3 || played.to % 8 == 4))) {
                out.add("In der Eröffnung geht es um die Mitte. Ein Bauer auf " + BoardUtil.squareName(best.to) + " nimmt dem "
                    + "Gegner dort Felder und macht den Weg für deine Figuren frei.");
            }
            if (undeveloped >= 2 && develops(best, home) && !best.castles() && !develops(played, home)
                && !(played.is('p') && (played.from % 8 == 3 || played.from % 8 == 4)) && out.isEmpty()) {
                out.add("Auf der Grundreihe warten noch " + undeveloped + " deiner Springer und Läufer. Bring erst sie ins "
                    + "Spiel, dann kommt der Rest.");
            }
        }

        if (played.captures() && best.captures() && played.square == best.square && !played.is('k')
            && BoardUtil.pieceValue(best.piece) < BoardUtil.pieceValue(played.piece) && !best.is('k')) {
            out.add("Können mehrere Figuren schlagen, nimm meist die, die am wenigsten wert ist: Schlägt der Gegner zurück, "
                + "verlierst du weniger.");
        }
        int rim = played.valid() ? played.to % 8 : 3;
        if (played.is('n') && !played.captures() && (rim == 0 || rim == 7) && !sameTo(played, best)) {
            out.add("Am Rand hat ein Springer höchstens 4 Felder, in der Mitte bis zu 8. Dort steht er meist abseits.");
        }
        if (played.is('p') && played.captures() && doubles(played) && !best.captures()) {
            out.add("Danach stehen zwei deiner Bauern hintereinander auf der " + file(played.to) + "-Linie. Sie können sich "
                + "nicht gegenseitig decken und werden leicht zum Ziel.");
        }
        int balance = Exchange.balance(board, white);
        if (balance <= -2 && trades(played) && !best.captures()) {
            out.add("Du hast weniger Material. Mit jedem Abtausch wird der Vorsprung des Gegners größer, also lass die "
                + "Figuren lieber auf dem Brett und such Drohungen.");
        }
        if (balance >= 3 && trades(best) && !played.captures()) {
            out.add("Du hast mehr Material. Dann hilft dir jeder Tausch von gleich viel wert: Je weniger Figuren der Gegner "
                + "hat, desto sicherer gewinnst du.");
        }
        if (ply.uci.length() > 4 && Character.toLowerCase(ply.uci.charAt(4)) != 'q' && ply.bestMove != null
            && ply.bestMove.toLowerCase(java.util.Locale.ROOT).endsWith("q") && sameTo(played, best)) {
            out.add("Nimm bei der Umwandlung die Dame, sie ist die stärkste Figur.");
        }
        if (!played.captures() && Exchange.check(played.after, !white) && best.valid() && !Exchange.check(best.after, !white)) {
            out.add("Ein Schach allein bringt nichts: Der Gegner wehrt es ab, und du hast einen Zug verbraucht. Gib Schach, wenn "
                + "du damit etwas gewinnst.");
        }
        if (endgame && best.valid() && best.is('k') && !played.is('k')) {
            out.add("Im Endspiel ist der König eine starke Figur. " + (has(board, white ? 'q' : 'Q') ? "Er" : "Es droht kaum "
                + "noch Matt, also") + " soll " + (has(board, white ? 'q' : 'Q') ? "" : "er ") + "mitspielen: in die Mitte und zu den "
                + "Bauern.");
        }
        if (endgame && best.valid() && best.is('p') && !best.captures() && passed(best, white) && !sameFrom(played, best)) {
            out.add("Du hast einen Freibauern, den kein gegnerischer Bauer mehr aufhält. Jeder Schritt bindet Figuren des "
                + "Gegners, deshalb muss er laufen.");
        }
        if (!out.isEmpty() || !best.valid()) return out;
        String better = idea(ply.fenBefore, ply.bestMove);
        if (better.contains("offene Linie") && !played.is('r')) {
            out.add("Türme gehören auf Linien ohne Bauern: Von dort reichen sie bis ins Lager des Gegners.");
        } else if (better.contains("greift") && !forcing(idea(ply.fenBefore, ply.uci))) {
            out.add("Ein Zug mit einer Drohung ist oft stärker als ein ruhiger: Der Gegner muss zuerst darauf antworten.");
        }
        return out;
    }

    /** What a move does, as the end of a sentence ("greift die Dame an und gibt Schach"); empty when nothing stands out. */
    static String idea(String fen, String uci) {
        return idea(fen, uci, 0);
    }

    /** @param owed the value of the piece the other side has just taken on the square this move goes to, or 0 */
    static String idea(String fen, String uci, int owed) {
        char[] board = BoardUtil.parseBoard(fen);
        Move move = new Move(board, uci);
        if (!move.valid()) return "";
        boolean white = move.white;
        if (move.castles()) return "bringt den König in Sicherheit und den Turm ins Spiel";
        List<String> does = new ArrayList<>();
        int home = white ? 7 : 0;

        boolean check = Exchange.check(move.after, !white);
        if (check && San.checkmate(Repertoire.after(fen, uci))) return "ist matt";
        int risk = Exchange.wins(move.after, move.to, !white);
        boolean queens = move.is('p') && move.to / 8 == (white ? 0 : 7) && risk == 0;
        if (queens) does.add("macht aus dem Bauern " + indefinite(move.after[move.to]));
        if (move.captures()) {
            String target = accusative(move.taken) + " auf " + BoardUtil.squareName(move.square);
            int gain = BoardUtil.pieceValue(move.taken) - risk;
            does.add(gain > owed ? "gewinnt " + target : owed > 0 ? "schlägt auf " + BoardUtil.squareName(move.to) + " zurück"
                : gain != 0 || move.is('k') ? "schlägt " + target
                : Character.toLowerCase(move.taken) == Character.toLowerCase(move.piece) ? "tauscht " + target + " ab"
                : "tauscht " + accusative(move.piece) + " gegen " + target);
        }
        if (check) does.add("gibt Schach");

        if (!move.is('k') && !move.captures() && risk == 0 && Exchange.wins(board, move.from, !white) > 0) {
            does.add("bringt " + accusative(move.piece) + " in Sicherheit");
        }
        for (int sq = 0; sq < 64 && does.size() < 3; sq++) {
            char p = board[sq];
            if (p == '.' || sq == move.from || Character.isUpperCase(p) != white || Character.toLowerCase(p) == 'k') continue;
            // Only what this move itself protects: a check or a pin may hold the attacker off for a moment.
            if (move.after[sq] == p && Geo.attacks(move.after, move.to, sq) && !Geo.attacks(board, move.from, sq)
                && Exchange.wins(board, sq, !white) > 0 && Exchange.wins(move.after, sq, !white) == 0) {
                does.add("deckt " + accusative(p) + " auf " + BoardUtil.squareName(sq));
                break;
            }
        }
        if (risk == 0) {
            int target = -1;
            for (int sq : Motifs.targets(move.after, move.to, white)) {
                if (Character.toLowerCase(move.after[sq]) != 'k' && (target < 0
                    || BoardUtil.pieceValue(move.after[sq]) > BoardUtil.pieceValue(move.after[target]))) target = sq;
            }
            if (target >= 0) does.add("greift " + accusative(move.after[target]) + " auf " + BoardUtil.squareName(target) + " an");
        }

        if (does.isEmpty()) {
            boolean endgame = Motifs.phase(board, 40) == Phase.ENDGAME;
            if ((move.is('n') || move.is('b')) && move.from / 8 == home) {
                does.add("bringt " + accusative(move.piece) + " ins Spiel");
            } else if (move.is('p') && passed(move, white)) {
                does.add("bringt den Freibauern näher zur Umwandlung");
            } else if (move.is('p') && move.to % 8 >= 2 && move.to % 8 <= 4 && (move.to / 8 == 3 || move.to / 8 == 4)) {
                does.add("nimmt sich Platz in der Mitte");
            } else if (move.is('r') && move.from % 8 != move.to % 8 && openFile(move.after, move.to % 8)) {
                does.add("stellt den Turm auf eine offene Linie");
            } else if (move.is('k') && endgame && middle(move.to) < middle(move.from)) {
                does.add("bringt den König näher zur Mitte");
            }
        }
        if (does.isEmpty()) return "";
        if (does.size() == 1) return does.get(0);
        return does.get(0) + " und " + does.get(1);
    }

    /** Whether an {@link #idea} is something the other side has to react to. */
    static boolean forcing(String idea) {
        return idea.contains("gewinnt") || idea.contains("Schach") || idea.contains("matt") || idea.contains("greift")
            || idea.contains("macht aus");
    }

    static String accusative(char piece) {
        return (Character.toLowerCase(piece) == 'q' ? "die " : "den ") + Motifs.name(piece).trim()
            + (Character.toLowerCase(piece) == 'p' ? "n" : "");
    }

    private static String indefinite(char piece) {
        return (Character.toLowerCase(piece) == 'q' ? "eine " : "einen ") + Texts.name(piece);
    }

    /**
     * The opponent's mate in one that a move prevents, in words; empty when there is none. Only what he threatens
     * already counts, so the side to move must not be in check.
     */
    static String prevents(String fen, String uci) {
        String[] fields = fen.trim().split(" +");
        char[] board = BoardUtil.parseBoard(fen);
        if (fields.length < 4 || Exchange.check(board, fields[1].equals("w"))) return "";
        fields[1] = fields[1].equals("w") ? "b" : "w";
        fields[3] = "-";
        String passed = String.join(" ", fields), after = Repertoire.after(fen, uci);
        List<String> mates = Mates.inOne(passed);
        if (mates.isEmpty() || after == null || !Mates.inOne(after).isEmpty()) return "";
        return Texts.move(passed, mates.get(0));
    }

    /** Whether a side has such a piece; the letter tells which side. */
    private static boolean has(char[] board, char piece) {
        for (char p : board) if (p == piece) return true;
        return false;
    }

    /** A piece for one of the same worth, which is taken back; pawns do not count. */
    private static boolean trades(Move move) {
        return move.captures() && !move.is('p') && !move.is('k')
            && BoardUtil.pieceValue(move.piece) == BoardUtil.pieceValue(move.taken)
            && Exchange.wins(move.after, move.to, !move.white) == BoardUtil.pieceValue(move.piece);
    }

    /** A first move of a knight or bishop, or castling. */
    private static boolean develops(Move move, int home) {
        return move.valid() && (move.castles() || (move.is('n') || move.is('b')) && move.from / 8 == home);
    }

    private static String rights(String fen, boolean white) {
        String[] fields = fen.trim().split(" +");
        return fields.length < 3 ? "" : fields[2].replaceAll(white ? "[^KQ]" : "[^kq]", "");
    }

    private static boolean losesCastling(String rights, int from, boolean white) {
        if (from == (white ? 63 : 7)) return rights.contains(white ? "K" : "k");
        if (from == (white ? 56 : 0)) return rights.contains(white ? "Q" : "q");
        return false;
    }

    private static int king(char[] board, boolean white) {
        for (int i = 0; i < 64; i++) if (board[i] == (white ? 'K' : 'k')) return i;
        return -1;
    }

    /** How many rows a square is from its side's first one. */
    private static int steps(int square, int home) {
        return Math.abs(square / 8 - home);
    }

    /** On the d-, e- or f-file, where a king is not castled. */
    private static boolean centre(int square) {
        return square % 8 >= 3 && square % 8 <= 5;
    }

    private static int middle(int square) {
        return Math.max(Math.abs(2 * (square / 8) - 7), Math.abs(2 * (square % 8) - 7));
    }

    private static int undeveloped(char[] board, boolean white) {
        int row = white ? 56 : 0, count = 0;
        char knight = white ? 'N' : 'n', bishop = white ? 'B' : 'b';
        for (int file : new int[]{1, 6}) if (board[row + file] == knight) count++;
        for (int file : new int[]{2, 5}) if (board[row + file] == bishop) count++;
        return count;
    }

    private static boolean blocksCentrePawn(Move move, boolean white) {
        int file = move.to % 8, row = move.to / 8;
        if (file != 3 && file != 4 || row != (white ? 5 : 2)) return false;
        return move.after[(white ? 48 : 8) + file] == (white ? 'P' : 'p');
    }

    /** The king's own file loses its last pawn of yours while the enemy still has a queen or rook. */
    private static boolean opensKingFile(Move move, boolean white, int king) {
        if (king < 0 || !move.is('p') || king % 8 != move.from % 8 || move.to % 8 == move.from % 8) return false;
        boolean heavy = false;
        for (int i = 0; i < 64; i++) {
            char p = move.after[i];
            if (i % 8 == king % 8 && p == (white ? 'P' : 'p')) return false;
            if (p == (white ? 'q' : 'Q') || p == (white ? 'r' : 'R')) heavy = true;
        }
        return heavy;
    }

    private static boolean doubles(Move move) {
        char pawn = move.piece;
        int count = 0;
        for (int r = 0; r < 8; r++) if (move.after[r * 8 + move.to % 8] == pawn) count++;
        return count >= 2;
    }

    /** No enemy pawn on the file or beside it further up the board. */
    private static boolean passed(Move move, boolean white) {
        char enemy = white ? 'p' : 'P';
        for (int i = 0; i < 64; i++) {
            if (move.after[i] != enemy || Math.abs(i % 8 - move.to % 8) > 1) continue;
            if (white ? i / 8 < move.to / 8 : i / 8 > move.to / 8) return false;
        }
        return true;
    }

    private static boolean openFile(char[] board, int file) {
        for (int r = 0; r < 8; r++) if (Character.toLowerCase(board[r * 8 + file]) == 'p') return false;
        return true;
    }

    private static boolean sameFrom(Move a, Move b) {
        return b.valid() && a.from == b.from;
    }

    private static boolean sameTo(Move a, Move b) {
        return b.valid() && a.from == b.from && a.to == b.to;
    }

    private static String file(int square) {
        return String.valueOf((char) ('a' + square % 8));
    }
}
