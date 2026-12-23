package app.noam.extension.chesscom.lichesspuzzle;

import app.noam.extension.chesscom.patternmemory.FenReplay;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.zip.CRC32;

/**
 * The chess rules and the puzzle rating, without a test framework. The checksums are what python-chess says
 * about the same games: tools/chess_oracle.py prints them.
 */
public final class RulesCheck {
    public static final String[] STARTS = {
        FenReplay.START,
        "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
        "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
        "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1",
        "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8",
        "7k/8/8/Q6Q/8/8/8/Q5K1 w - - 0 1",
        "4k3/1P6/8/2N1N3/8/2N1N3/6p1/4K3 b - - 3 40",
        "8/8/8/K2pP2q/8/8/8/7k w - d6 0 1",
        "r3k2r/8/8/8/1b6/8/8/R3K2R w KQkq - 0 1",
        "8/8/1k6/8/8/5bn1/1p6/K7 b - - 0 1",
    };
    private static int failures;

    public static void main(String[] args) {
        sans();
        castling();
        material();
        broken();
        rating();
        firstTwoMoves();
        games();
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    /** The same steps as rand() in chess_oracle.py. */
    public static final class Rand {
        private int seed;

        public Rand(int seed) {
            this.seed = seed;
        }

        public int next(int n) {
            seed = (int) ((seed * 1103515245L + 12345) & 0x7FFFFFFF);
            return (seed >> 8) % n;
        }
    }

    /** A random game: its positions, one more than its moves, which are added to {@code played}. */
    public static List<String> walk(String start, int seed, int plies, List<String> played) {
        List<String> fens = new ArrayList<>(Collections.singletonList(start));
        Rand rand = new Rand(seed);
        while (played.size() < plies) {
            String fen = fens.get(fens.size() - 1);
            List<String> legal = moves(fen);
            if (legal.isEmpty()) break;
            played.add(legal.get(rand.next(legal.size())));
            fens.add(after(fen, played.get(played.size() - 1)));
        }
        return fens;
    }

    public static String crc(List<String> lines) {
        CRC32 crc = new CRC32();
        crc.update(String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
        return String.format("%08x", crc.getValue());
    }

    private static String after(String fen, String move) {
        return FenReplay.fens(fen, Arrays.asList(move, "")).get(1);
    }

    /** The legal moves in alphabetical order, each promotion on its own. */
    private static List<String> moves(String fen) {
        List<String> out = new ArrayList<>();
        for (String move : San.legal(fen)) {
            boolean pawn = "Pp".indexOf(piece(fen, move)) >= 0;
            if (pawn && "18".indexOf(move.charAt(3)) >= 0) for (char to : "bnqr".toCharArray()) out.add(move + to);
            else out.add(move);
        }
        Collections.sort(out);
        return out;
    }

    private static char piece(String fen, String move) {
        String rank = fen.split(" ")[0].split("/")['8' - move.charAt(1)];
        int file = 0;
        for (char c : rank.toCharArray()) {
            if (Character.isDigit(c)) file += c - '0';
            else if (file++ == move.charAt(0) - 'a') return c;
        }
        return ' ';
    }

    private static void games() {
        List<String> lines = new ArrayList<>();
        boolean back = true;
        for (int at = 0; at < STARTS.length; at++) {
            for (int seed = 0; seed < 3; seed++) {
                List<String> played = new ArrayList<>();
                List<String> fens = walk(STARTS[at], 100 * at + seed, 160, played);
                String text = San.movetext(STARTS[at], String.join(" ", played));
                lines.add(text);
                back &= text != null && San.uci(STARTS[at], names(text)).equals(played);
                for (String fen : fens.subList(1, fens.size())) {
                    lines.add(fen.split(" ")[0] + (San.checkmate(fen) ? "#" : "") + (San.stalemate(fen) ? "=" : "")
                        + (San.insufficientMaterial(fen) ? "0" : ""));
                }
            }
        }
        check("30 random games are written as python-chess writes them, " + crc(lines), crc(lines).equals("55a07fd8"));
        check("and are read back", back);
    }

    private static void firstTwoMoves() {
        List<String> lines = new ArrayList<>();
        for (String start : STARTS) {
            for (String first : moves(start)) {
                List<String> replies = moves(after(start, first));
                if (replies.isEmpty()) replies.add("");
                for (String second : replies) lines.add(San.movetext(start, (first + " " + second).trim()));
            }
        }
        check(lines.size() + " pairs of first moves, " + crc(lines), crc(lines).equals("04289fc5"));
    }

    /** "12. Nf3 e5" as its moves. */
    private static List<String> names(String movetext) {
        return Arrays.asList(movetext.replaceAll("\\d+\\.+ ?", "").trim().split(" +"));
    }

    private static void sans() {
        String knights = "4k3/8/8/8/8/8/3P4/1N2K1N1 w - - 0 1";
        read("over-exact knight", knights, "Ng1f3", "g1f3");
        read("over-exact pawn", knights, "d2d4", "d2d4");
        read("marks at the end", knights, "Nf3!?", "g1f3");
        String two = "4k3/8/8/8/8/5N2/8/1N2K3 w - - 0 1";
        read("two knights, none named", two, "Nd2", null);
        read("two knights, one named", two, "Nbd2", "b1d2");
        String capture = "4k3/8/8/3p4/4P3/8/8/4K3 w - - 0 1";
        read("a pawn that takes names its file", capture, "exd5", "e4d5");
        read("the push is not the capture", capture, "d5", null);
        read("castling with zeros", "4k3/8/8/8/8/8/8/4K2R w K - 0 1", "0-0", "e1g1");
        read("long castling with zeros", "r3k3/8/8/8/8/8/8/4K3 b q - 0 1", "0-0-0", "e8c8");
        read("castling is not a king's move", "4k3/8/8/8/8/8/8/4K2R w K - 0 1", "Kg1", null);
        read("a promotion without =", "8/P6k/8/8/8/8/8/K7 w - - 0 1", "a8N", "a7a8n");
        read("a promotion says to what", "8/P6k/8/8/8/8/8/K7 w - - 0 1", "a8", null);
        read("only a pawn promotes", knights, "Nf3=Q", null);
        read("not a move", knights, "Hf3", null);
        read("nothing", knights, null, null);
        List<String> line = San.uci(FenReplay.START, Arrays.asList("e4", "e5", "Ke3", "Nf6"));
        check("reading stops at the first wrong move", line.equals(Arrays.asList("e2e4", "e7e5")));
    }

    private static void read(String name, String fen, String san, String uci) {
        List<String> got = San.uci(fen, Collections.singletonList(san));
        check(name + ": " + san + " -> " + got, got.equals(uci == null ? Collections.emptyList() : Collections.singletonList(uci)));
    }

    private static void castling() {
        String home = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1", short1 = "1. O-O", long1 = "1. O-O-O";
        check("both sides, both ways", "1. O-O O-O-O".equals(San.movetext(home, "e1g1 e8c8")) && "1. O-O-O O-O".equals(San.movetext(home, "e1c1 e8g8")));
        check("not over the rook's file", San.movetext(home, "e1g1 e8g8") == null && San.movetext(home, "e1c1 e8c8") == null);
        for (String away : new String[]{"e1f1 a8b8 f1e1 b8a8", "e1d1 e8d8 d1e1 d8e8"}) {
            check("the king was away: " + away, San.movetext(home, away) != null && San.movetext(home, away + " e1g1") == null
                && San.movetext(home, away + " e1c1") == null);
        }
        check("the rook on h1 was away", San.movetext(home, "h1g1 a8b8 g1h1 b8a8 e1g1") == null
            && San.movetext(home, "h1g1 a8b8 g1h1 b8a8 e1c1") != null);
        check("the rook on a1 was away", San.movetext(home, "a1b1 h8g8 b1a1 g8h8 e1c1") == null
            && San.movetext(home, "a1b1 h8g8 b1a1 g8h8 e1g1") != null);
        check("black's king was away", San.movetext(home, "a1b1 e8f8 b1a1 f8e8 a1b1 e8g8") == null);
        check("black's rooks were away", San.movetext(home, "a1b1 h8g8 b1a1 g8h8 a1b1 e8g8") == null
            && San.movetext(home, "a1b1 a8b8 b1a1 b8a8 h1g1 e8c8") == null);
        check("a rook taken at home", San.movetext(home, "h1h8 e8e7 h8a8 e7e6 a8h8 e6e5 h8h1") != null
            && San.movetext(home, "h1h8 e8d7 h8h1 d7e8 a1b1 e8g8") == null);
        check("no rights, no castling", San.movetext("4k3/8/8/8/8/8/8/R3K2R w", "e1g1") == null
            && short1.equals(San.movetext("4k3/8/8/8/8/8/8/R3K2R w K", "e1g1")) && long1.equals(San.movetext("4k3/8/8/8/8/8/8/R3K2R w Q", "e1c1")));
        check("b1 may be attacked, not d1", San.movetext("1r2k3/8/8/8/8/8/8/R3K3 w Q - 0 1", "e1c1") != null
            && San.movetext("3rk3/8/8/8/8/8/8/R3K3 w Q - 0 1", "e1c1") == null);
    }

    /** Who can still mate, as python-chess and Lichess have it. */
    private static void material() {
        String[][] positions = {{"4k3/8/8/8/8/8/8/4K3", "0"}, {"4k3/8/8/8/8/8/8/3NK3", "0"}, {"4k3/8/8/8/8/8/8/3BK3", "0"},
            {"4k3/8/8/8/8/8/8/2NNK3", ""}, {"3nk3/8/8/8/8/8/8/3NK3", ""}, {"3qk3/8/8/8/8/8/8/3NK3", ""}, {"3bk3/8/8/8/8/8/8/3NK3", ""},
            {"2b1k3/8/8/8/8/8/8/3BK3", "0"}, {"3bk3/8/8/8/8/8/8/3BK3", ""}, {"4k3/8/8/8/8/8/8/1B1BK3", "0"}, {"4k3/8/8/8/8/8/8/2BBK3", ""},
            {"4k3/8/8/8/8/8/B7/3BK3", "0"}, {"4k3/8/8/8/8/8/3B4/2B1K3", "0"}, {"4k3/8/8/8/8/8/2B5/2B1K3", ""}, {"4k3/p7/8/8/8/8/8/3BK3", ""}, {"3nk3/8/8/8/8/8/8/3BK3", ""},
            {"4k3/8/8/8/8/8/8/3RK3", ""}, {"4k3/8/8/8/8/8/P7/4K3", ""}, {"3qk3/8/8/8/8/8/8/3BK3", ""}, {"4k3/8/8/8/8/8/8/NB2K3", ""}};
        for (String[] position : positions) {
            check("mating material " + position[0], San.insufficientMaterial(position[0] + " w - - 0 1") == position[1].equals("0")
                && San.insufficientMaterial(position[0] + " b - - 0 1") == position[1].equals("0"));
        }
    }

    private static void broken() {
        for (String fen : new String[]{"", " ", "8/8", "9/8/8/8/8/8/8/8 w - - 0 1", "xxxxxxxxx/8/8/8/8/8/8/8 w", "8/8/8/8/8/8/8/8 w - - 0 x"}) {
            check("broken position \"" + fen + "\"", San.movetext(fen, "e2e4") == null && San.uci(fen, Arrays.asList("e4")).isEmpty()
                && San.legal(fen).isEmpty() && !San.checkmate(fen)
                && !San.stalemate(fen) && !San.insufficientMaterial(fen));
        }
        for (String move : new String[]{"", "e2", "e2e5", "z9z9", "e7e5", "e4e5", "e2e4 e2e4"}) {
            check("not legal: \"" + move + "\"", San.movetext(FenReplay.START, move) == null);
        }
        check("a position without a move number", "1. e4".equals(San.movetext("4k3/8/8/8/8/8/4P3/4K3 w", "e2e4")));
        check("a position without a side", "1. e4".equals(San.movetext("4k3/8/8/8/8/8/4P3/4K3", "e2e4")));
        check("taking en passant must not open the king to the queen",
            !San.legal("8/8/8/8/k2Pp2Q/8/8/3K4 b - d3 0 1").contains("e4d3"));
    }

    /** Glickman's Glicko-2 with Lichess's numbers; the expected ones come from a separate calculation by bisection. */
    private static void rating() {
        Glicko start = Glicko.start();
        check("a new player", start.rating == 1500 && start.deviation == 500 && start.volatility == 0.09);
        rated("solved at the same rating", start.after(1500, 1), 1736.5644, 290.6668, 0.089995);
        rated("failed at the same rating", start.after(1500, 0), 1263.4356, 290.6668, 0.089995);
        rated("a new player fails an easy one", start.after(600, 0), 174.1354, 488.1536, 0.090086);
        rated("a settled player solves a hard one", new Glicko(1500, 45, 0.09).after(1900, 1), 1511.4174, 47.4959, 0.09007);
        rated("and a much too hard one", new Glicko(1500, 60, 0.09).after(2600, 1), 1521.4810, 61.9999, 0.090097);
        rated("a restless player fails", new Glicko(620, 80, 0.2).after(900, 0), 612.8947, 85.7629, 0.199883);
        rated("the smallest deviation", new Glicko(1500, 45, 0.0001).after(1500, 1), 1505.5814, 45, 0.0001);
        Glicko steady = new Glicko(600, 60, 0.09);
        for (int i = 0; i < 200; i++) steady = steady.after(600, i % 2);
        check("half solved keeps the rating, " + steady.rating, Math.abs(steady.rating - 600) < 40);
        check("the deviation stays between 45 and 500, " + steady.deviation, steady.deviation >= 45 && steady.deviation < 100);
    }

    private static void rated(String name, Glicko got, double rating, double deviation, double volatility) {
        check(name + ": " + got.rating + " +-" + got.deviation + " " + got.volatility, Math.abs(got.rating - rating) < 0.01
            && Math.abs(got.deviation - deviation) < 0.01 && Math.abs(got.volatility - volatility) < 0.000002);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + name);
        if (!ok) failures++;
    }
}
