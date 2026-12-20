package app.noam.extension.chesscom.patternmemory;

/** Which piece attacks which square. Board: 0 = a8 .. 63 = h1, '.' empty, uppercase White. */
final class Geo {
    private Geo() {}

    static boolean attacks(char[] b, int from, int to) {
        char p = b[from];
        if (p == '.' || from == to) return false;
        int dr = to / 8 - from / 8, df = to % 8 - from % 8;
        boolean white = Character.isUpperCase(p);
        switch (Character.toLowerCase(p)) {
            case 'p': return Math.abs(df) == 1 && dr == (white ? -1 : 1);
            case 'n': return (Math.abs(dr) == 2 && Math.abs(df) == 1) || (Math.abs(dr) == 1 && Math.abs(df) == 2);
            case 'k': return Math.max(Math.abs(dr), Math.abs(df)) == 1;
            case 'b': return Math.abs(dr) == Math.abs(df) && clear(b, from, to);
            case 'r': return (dr == 0 || df == 0) && clear(b, from, to);
            case 'q': return (dr == 0 || df == 0 || Math.abs(dr) == Math.abs(df)) && clear(b, from, to);
            default: return false;
        }
    }

    private static boolean clear(char[] b, int from, int to) {
        int dr = Integer.signum(to / 8 - from / 8), df = Integer.signum(to % 8 - from % 8);
        int r = from / 8 + dr, f = from % 8 + df;
        while (r != to / 8 || f != to % 8) {
            if (b[r * 8 + f] != '.') return false;
            r += dr;
            f += df;
        }
        return true;
    }
}
