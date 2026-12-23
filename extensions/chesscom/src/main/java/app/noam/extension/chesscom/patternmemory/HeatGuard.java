package app.noam.extension.chesscom.patternmemory;

/**
 * Decides how hard the overnight analysis may work: full power, half power or a break, from the battery's
 * temperature, Android's own thermal status and the charge. It resumes only once things are clearly
 * better than the limit, so it does not flip back and forth. Plain Java, no Android types.
 */
public final class HeatGuard {
    public enum Mode { FULL, SLOW, PAUSE }

    public enum Reason { NONE, HEAT, NOT_CHARGING, BATTERY }

    /** Whatever the setting says, nothing runs at or above this. */
    public static final float HARD_LIMIT = 45f;
    /** Android's PowerManager.THERMAL_STATUS_* values. */
    private static final int LIGHT = 1, MODERATE = 2, SEVERE = 3;
    /** Android's forecast, where 1 is the heat at which it slows the phone down itself: half power from the first on. */
    private static final float HEADROOM_SLOW = 0.95f, HEADROOM_COOL = 0.85f;
    /** How far below the limit it slows down, and how far it has to cool before full power is back. */
    private static final float SLOW_BELOW = 2f, COOL_BELOW = 4f;
    private static final int LOW_UNPLUGGED = 20, OK_UNPLUGGED = 30, LOW_PLUGGED = 10, OK_PLUGGED = 20;

    private final float limit;
    private final boolean chargingOnly;
    private Mode heat = Mode.FULL;
    private boolean batteryLow;
    private Reason reason = Reason.NONE;

    public HeatGuard(float limit, boolean chargingOnly) {
        this.limit = Math.min(limit, HARD_LIMIT);
        this.chargingOnly = chargingOnly;
    }

    public Mode update(float celsius, int thermal, boolean plugged, int level) {
        return update(celsius, thermal, Float.NaN, plugged, level);
    }

    /**
     * @param celsius  the battery's temperature, NaN when the phone does not say
     * @param thermal  Android's thermal status, -1 when it does not say
     * @param headroom Android's thermal headroom a few seconds ahead, NaN or 0 when it does not say
     * @param plugged  on a charger
     * @param level    the charge in percent, -1 when unknown
     */
    public Mode update(float celsius, int thermal, float headroom, boolean plugged, int level) {
        heat = heat(celsius, thermal, Float.isNaN(headroom) ? 0f : headroom);

        if (level >= 0) {
            int low = plugged ? LOW_PLUGGED : LOW_UNPLUGGED, ok = plugged ? OK_PLUGGED : OK_UNPLUGGED;
            batteryLow = batteryLow ? level < ok : level < low;
        }

        if (heat == Mode.PAUSE) reason = Reason.HEAT;
        else if (chargingOnly && !plugged) reason = Reason.NOT_CHARGING;
        else if (batteryLow) reason = Reason.BATTERY;
        else {
            reason = heat == Mode.SLOW ? Reason.HEAT : Reason.NONE;
            return heat;
        }
        return Mode.PAUSE;
    }

    private Mode heat(float celsius, int thermal, float headroom) {
        boolean known = !Float.isNaN(celsius);
        // A phone that reports neither is never pushed to full power.
        if (!known && thermal < 0) return Mode.SLOW;
        if (known && celsius >= limit || thermal >= SEVERE) return Mode.PAUSE;
        boolean cool = (!known || celsius <= limit - COOL_BELOW) && thermal <= LIGHT && headroom < HEADROOM_COOL;
        if (cool) return Mode.FULL;
        if (heat != Mode.FULL) return heat;
        boolean warm = known && celsius >= limit - SLOW_BELOW || thermal >= MODERATE || headroom >= HEADROOM_SLOW;
        return warm ? Mode.SLOW : Mode.FULL;
    }

    /** Why it is not at full power. */
    public Reason reason() {
        return reason;
    }
}
