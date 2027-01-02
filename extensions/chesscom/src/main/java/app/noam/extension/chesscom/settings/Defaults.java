package app.noam.extension.chesscom.settings;

import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import app.noam.extension.chesscom.Features;

/**
 * What belongs to which page, to put a page back to how it came: a setting without a stored value is at its default.
 * Not in here: names, addresses, the token and everything the coach has learnt.
 */
final class Defaults {
    private static final Map<String, String[]> KEYS = new HashMap<>();

    static {
        KEYS.put(Features.PAGE_HOME, new String[]{"home_tile_order_v2", "home_hidden_tiles_v2", "home_hidden_sections_v2"});
        KEYS.put(Features.PAGE_TABS, new String[]{"tabs_order", "tabs_shown"});
        KEYS.put(Features.PAGE_BOARD_COLORS, new String[]{"board_dark", "board_light"});
        KEYS.put(Features.PAGE_ACCENT, new String[]{"accent_color"});
        KEYS.put(Features.PAGE_STOCKFISH, new String[]{"stockfish_depth", "stockfish_lines", "stockfish_arrows", "stockfish_bar"});
        KEYS.put(Features.PAGE_PUZZLES, new String[]{"lichess_puzzle_target"});
        KEYS.put(Features.PAGE_GAME_REVIEW, new String[]{"review_always", "review_depth", "review_engines", "lichess_review_method"});
        KEYS.put(Features.PAGE_COMPUTER_REVIEW, new String[]{"review_depth_laptop", "bridge_threads", "bridge_hash"});
        KEYS.put(Features.PAGE_NETWORK_SCAN, new String[]{"bridge_auto_scan"});
        KEYS.put(Features.PAGE_GREAT_MOVES, new String[]{"review_great"});
        KEYS.put(Features.PAGE_PATTERN_MEMORY, new String[]{"coach_auto", "coach_after_game", "coach_review_button",
            "coach_history_accuracy", "coach_app_board", "coach_wifi_only", "coach_charging_only"});
        KEYS.put(Features.PAGE_COACH_GAMES, new String[]{"coach_games", "coach_classes", "coach_rated", "coach_repeated_classes",
            "coach_repeated_times"});
        KEYS.put(Features.PAGE_COACH_ENGINE, new String[]{"coach_engine", "coach_depth", "coach_threads", "coach_hash",
            "coach_sensitivity"});
        KEYS.put(Features.PAGE_COACH_NIGHT, new String[]{"coach_night_on", "coach_night_limit", "coach_night_depth", "coach_night_heat",
            "coach_night_hours", "coach_night_charging", "coach_night_deeper", "coach_night_screensaver"});
        KEYS.put(Features.PAGE_COACH_PUZZLES, new String[]{"coach_puzzles", "coach_inaccuracy_puzzles", "coach_haptics", "coach_voice",
            "coach_voice_kinds", "pm_voice_person", "pm_voice_engine", "pm_voice_speed", "coach_reminder"});
        KEYS.put(Features.PAGE_COACH_REPORT, new String[]{"coach_patterns", "coach_trend", "pm_trainer"});
    }

    private Defaults() {}

    /** Whether anything on the page was set. */
    static boolean changed(String page) {
        SharedPreferences preferences = Features.preferences();
        String[] keys = KEYS.get(page);
        if (preferences == null || keys == null) return false;
        for (String key : keys) if (preferences.contains(key)) return true;
        return false;
    }

    static boolean needsRestart(String page) {
        return Features.PAGE_HOME.equals(page) || Features.PAGE_TABS.equals(page) || Features.PAGE_ACCENT.equals(page);
    }

    /** Puts the page back; applying what is returned undoes it. */
    @SuppressWarnings("unchecked")
    static SharedPreferences.Editor reset(String page) {
        SharedPreferences preferences = Features.preferences();
        SharedPreferences.Editor undo = preferences.edit(), clear = preferences.edit();
        Map<String, ?> all = preferences.getAll();
        for (String key : KEYS.get(page)) {
            Object value = all.get(key);
            if (value instanceof Boolean) undo.putBoolean(key, (Boolean) value);
            else if (value instanceof Integer) undo.putInt(key, (Integer) value);
            else if (value instanceof Long) undo.putLong(key, (Long) value);
            else if (value instanceof Float) undo.putFloat(key, (Float) value);
            else if (value instanceof String) undo.putString(key, (String) value);
            else if (value instanceof Set) undo.putStringSet(key, new java.util.HashSet<>((Set<String>) value));
            clear.remove(key);
        }
        clear.apply();
        return undo;
    }
}
