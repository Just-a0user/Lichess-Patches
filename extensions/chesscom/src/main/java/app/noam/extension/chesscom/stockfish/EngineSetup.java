package app.noam.extension.chesscom.stockfish;

/**
 * How many engines search side by side on this phone, and with how much hash each. They get one thread each:
 * searching to a fixed depth, Stockfish 19 only gets slower and hotter with more (at depth 14, four threads look at
 * seven times the positions one does and still finish later), while engines on different positions do not disturb
 * each other. Plain Java, no Android types.
 */
public final class EngineSetup {
    /** What an engine takes besides its hash: on Android each holds its own copy of the network (110 MB). */
    private static final int ENGINE_MB = 150;
    /** Together they stay below this share of the phone's memory, and leave this share of it free. */
    private static final int MEMORY_SHARE = 7, FREE_SHARE = 10;
    /** Starting an engine takes about as long as searching this many nodes. */
    private static final long START_NODES = 1_000_000;
    /** Nodes a position takes on average, by depth from 10 in steps of two (measured on amateur games). */
    private static final long[] NODES = {3_000, 10_000, 40_000, 150_000, 400_000, 1_000_000, 2_700_000};

    public final int engines, hashMb;

    private EngineSetup(int engines, int hashMb) {
        this.engines = engines;
        this.hashMb = hashMb;
    }

    /** For a phone with nothing set by the user: {@code background} work takes every fast core, else one stays free for the app. */
    static int autoCores(Cores cores, boolean background) {
        // With only two or three fast cores the app gets by on the small ones.
        return background || cores.fast < 4 ? cores.fast : cores.fast - 1;
    }

    /** At most so many engines that each has more to search than it costs to start it. */
    public static int worth(int engines, int depth, int searches) {
        return depth == 0 || searches == 0 ? engines : (int) Math.min(engines, 1 + searches * nodes(depth) / START_NODES);
    }

    /**
     * @param engines how many are wanted
     * @param hashMb  hash for all of them together as the user set it; 0 sizes it for the depth
     * @param depth   how deep they search, 0 when a node budget ends the searches
     * @param totalMb the phone's memory, then what is free and where Android begins to end apps
     * @param low     Android says that memory is short right now
     */
    static EngineSetup plan(int engines, int hashMb, int depth, long totalMb, long freeMb, long thresholdMb, boolean low) {
        // Hash hardly matters for one thread and one position: at depth 18, 16 MB is as fast as 128.
        int auto = depth >= 20 ? 32 : 16;
        long room = Math.min(totalMb / MEMORY_SHARE, freeMb - thresholdMb - totalMb / FREE_SHARE) - hashMb;
        long fits = room / (ENGINE_MB + (hashMb > 0 ? 0 : auto));
        int count = low ? 1 : (int) Math.max(1, Math.min(engines, fits));
        return new EngineSetup(count, hashMb > 0 ? Math.max(16, hashMb / count) : auto);
    }

    /** About how many nodes a position takes to this depth. */
    static long nodes(int depth) {
        int step = Math.max(0, Math.min(NODES.length - 1, (depth - 10 + 1) / 2));
        return NODES[step];
    }

    /**
     * Where a search to this depth may end early. About one position in a thousand takes over a hundred times the
     * usual, mostly with the game long decided, and would hold up everything else.
     */
    public static long nodeLimit(int depth) {
        return Math.max(1_000_000, 20 * nodes(depth));
    }
}
