package app.noam.extension.chesscom.patternmemory;

import android.content.SharedPreferences;

import app.noam.extension.chesscom.Features;

/** Every option of the Pattern Memory Coach, kept in the bundle's own preferences. */
public final class CoachSettings {
    public static final int ENGINE_AUTO = 0, ENGINE_PHONE = 1, ENGINE_COMPUTER = 2;

    public static final int MIN_GAMES = 1, MAX_GAMES = 500;
    public static final int[] DEPTHS = {10, 12, 14, 16, 18};
    public static final int[] THREADS = {0, 1, 2, 3, 4, 6};
    public static final int[] HASHES = {0, 32, 64, 128, 256};
    public static final int[] PATTERN_COUNTS = {5, 8, 12};
    public static final int[] PUZZLE_COUNTS = {10, 25, 50, 100};
    public static final int[] TREND_WINDOWS = {5, 10, 20};
    /** How far a drop in winning chances has to go before a move counts: strict, normal, loose. */
    public static final double[] SENSITIVITY = {0.8, 1.0, 1.4};

    /** Time classes as bits. */
    public static final int BULLET = Repeated.BULLET, BLITZ = Repeated.BLITZ, RAPID = Repeated.RAPID,
        DAILY = Repeated.DAILY;

    private static final String USER = "coach_user";
    private static final String AUTO = "coach_auto";
    private static final String GAMES = "coach_games";
    private static final String CLASSES = "coach_classes";
    private static final String RATED = "coach_rated";
    private static final String ENGINE = "coach_engine";
    private static final String DEPTH = "coach_depth";
    private static final String THREAD = "coach_threads";
    private static final String HASH = "coach_hash";
    private static final String SENS = "coach_sensitivity";
    private static final String PATTERNS = "coach_patterns";
    private static final String PUZZLES = "coach_puzzles";
    private static final String TREND = "coach_trend";
    private static final String INACCURACY_PUZZLES = "coach_inaccuracy_puzzles";
    private static final String WIFI = "coach_wifi_only";
    private static final String CHARGING = "coach_charging_only";
    private static final String STORED = "coach_stored";
    private static final String VOICE = "coach_voice";
    private static final String VOICE_KINDS = "coach_voice_kinds";
    private static final String DONE = "coach_puzzles_done";
    private static final String REPEAT = "coach_puzzles_repeat";
    private static final String NIGHT_GAMES = "coach_night_limit";
    private static final String NIGHT_DEPTH = "coach_night_depth";
    private static final String NIGHT_HEAT = "coach_night_heat";
    private static final String NIGHT_HOURS = "coach_night_hours";
    private static final String NIGHT_CHARGING = "coach_night_charging";
    private static final String NIGHT_AGAIN = "coach_night_deeper";
    private static final String NIGHT_SAVER = "coach_night_screensaver";

    /** The overnight analysis: depth, the battery temperature it pauses at, and its longest run (0: none). */
    public static final int[] NIGHT_DEPTHS = {14, 16, 18, 20, 22};
    public static final int[] NIGHT_HEATS = {36, 38, 40, 42};
    public static final int[] NIGHT_HOURS_CHOICES = {4, 6, 8, 0};

    /** The kinds of move the voice explains, as bits. */
    public static final int INACCURACY = 1, MISTAKE = 2, BLUNDER = 4;

    private CoachSettings() {}

    /** The name typed in, else the one the app is signed in with. */
    public static String username() {
        String typed = typedName();
        return typed.isEmpty() ? CoachUser.found() : typed;
    }

    /** The name typed in by hand, or an empty text while the app's own is used. */
    public static String typedName() {
        return string(USER, "").trim();
    }

    public static void setUsername(String name) {
        putString(USER, name == null ? "" : name.trim());
    }

    public static boolean autoAnalyze() {
        return bool(AUTO, true);
    }

    public static void setAutoAnalyze(boolean on) {
        putBool(AUTO, on);
    }

    /** How many new games one analysis takes, typed in; the newest first. */
    public static int gameCount() {
        return Math.max(MIN_GAMES, Math.min(MAX_GAMES, integer(GAMES, 20)));
    }

    public static void setGameCount(int count) {
        putInt(GAMES, Math.max(MIN_GAMES, Math.min(MAX_GAMES, count)));
    }

    /** Bullet, blitz and rapid by default; daily games are slow and rarely what people want to study. */
    public static int timeClasses() {
        return integer(CLASSES, BULLET | BLITZ | RAPID);
    }

    public static void setTimeClass(int bit, boolean on) {
        int now = timeClasses();
        putInt(CLASSES, on ? now | bit : now & ~bit);
    }

    /** The time controls in which a mistake only counts when you repeat it; in bullet everybody slips. */
    public static int repeatedClasses() {
        return integer("coach_repeated_classes", BULLET);
    }

    public static void setRepeatedClass(int bit, boolean on) {
        int now = repeatedClasses();
        putInt("coach_repeated_classes", on ? now | bit : now & ~bit);
    }

    /** In how many of the latest games a kind of mistake has to be to count as repeated. */
    public static final int[] REPEATED_TIMES = {2, 3, 5};

    public static int repeatedTimesIndex() {
        return indexOf(REPEATED_TIMES, integer("coach_repeated_times", 3), 1);
    }

    public static void setRepeatedTimesIndex(int index) {
        putInt("coach_repeated_times", REPEATED_TIMES[clamp(index, REPEATED_TIMES.length)]);
    }

    public static boolean ratedOnly() {
        return bool(RATED, false);
    }

    public static void setRatedOnly(boolean on) {
        putBool(RATED, on);
    }

    public static int engine() {
        int value = integer(ENGINE, ENGINE_AUTO);
        return value >= ENGINE_AUTO && value <= ENGINE_COMPUTER ? value : ENGINE_AUTO;
    }

    public static void setEngine(int engine) {
        putInt(ENGINE, engine);
    }

    public static int depthIndex() {
        return indexOf(DEPTHS, integer(DEPTH, 12), 1);
    }

    public static int depth() {
        return DEPTHS[depthIndex()];
    }

    public static void setDepthIndex(int index) {
        putInt(DEPTH, DEPTHS[clamp(index, DEPTHS.length)]);
    }

    /** Cores for the analysis on the phone, with one engine on each; 0 sizes it for the phone. */
    public static int threadsIndex() {
        return indexOf(THREADS, integer(THREAD, 0), 0);
    }

    public static int threads() {
        return THREADS[threadsIndex()];
    }

    public static void setThreadsIndex(int index) {
        putInt(THREAD, THREADS[clamp(index, THREADS.length)]);
    }

    /** Hash in MB for the phone's engine; 0 sizes it from the phone's memory. */
    public static int hashIndex() {
        return indexOf(HASHES, integer(HASH, 0), 0);
    }

    public static int hashMb() {
        return HASHES[hashIndex()];
    }

    public static void setHashIndex(int index) {
        putInt(HASH, HASHES[clamp(index, HASHES.length)]);
    }

    public static int sensitivityIndex() {
        return clamp(integer(SENS, 1), SENSITIVITY.length);
    }

    public static double sensitivity() {
        return SENSITIVITY[sensitivityIndex()];
    }

    public static void setSensitivityIndex(int index) {
        putInt(SENS, clamp(index, SENSITIVITY.length));
    }

    public static int patternCountIndex() {
        return indexOf(PATTERN_COUNTS, integer(PATTERNS, 8), 1);
    }

    public static int patternCount() {
        return PATTERN_COUNTS[patternCountIndex()];
    }

    public static void setPatternCountIndex(int index) {
        putInt(PATTERNS, PATTERN_COUNTS[clamp(index, PATTERN_COUNTS.length)]);
    }

    public static int puzzleCountIndex() {
        return indexOf(PUZZLE_COUNTS, integer(PUZZLES, 10), 0);
    }

    public static int puzzleCount() {
        return PUZZLE_COUNTS[puzzleCountIndex()];
    }

    public static void setPuzzleCountIndex(int index) {
        putInt(PUZZLES, PUZZLE_COUNTS[clamp(index, PUZZLE_COUNTS.length)]);
    }

    public static int trendWindowIndex() {
        return indexOf(TREND_WINDOWS, integer(TREND, 10), 1);
    }

    public static int trendWindow() {
        return TREND_WINDOWS[trendWindowIndex()];
    }

    public static void setTrendWindowIndex(int index) {
        putInt(TREND, TREND_WINDOWS[clamp(index, TREND_WINDOWS.length)]);
    }

    public static boolean inaccuracyPuzzles() {
        return bool(INACCURACY_PUZZLES, false);
    }

    public static void setInaccuracyPuzzles(boolean on) {
        putBool(INACCURACY_PUZZLES, on);
    }

    public static boolean wifiOnly() {
        return bool(WIFI, true);
    }

    public static void setWifiOnly(boolean on) {
        putBool(WIFI, on);
    }

    public static boolean chargingOnly() {
        return bool(CHARGING, false);
    }

    public static void setChargingOnly(boolean on) {
        putBool(CHARGING, on);
    }

    /** How many analysed games the coach holds on this phone, for the settings page. */
    public static int storedGames() {
        return integer(STORED, 0);
    }

    static void setStoredGames(int count) {
        putInt(STORED, count);
    }

    /** The coach explains a mistake out loud when you play its puzzle. */
    public static boolean voice() {
        return bool(VOICE, true);
    }

    public static void setVoice(boolean on) {
        putBool(VOICE, on);
    }

    public static int voiceKinds() {
        return integer(VOICE_KINDS, INACCURACY | MISTAKE | BLUNDER);
    }

    public static void setVoiceKind(int bit, boolean on) {
        int now = voiceKinds();
        putInt(VOICE_KINDS, on ? now | bit : now & ~bit);
    }

    /** Whether the voice explains a move of this judgment ("inaccuracy", "mistake", "blunder"). */
    public static boolean voiceExplains(String judgment) {
        if ("inaccuracy".equals(judgment)) return (voiceKinds() & INACCURACY) != 0;
        if ("mistake".equals(judgment)) return (voiceKinds() & MISTAKE) != 0;
        if ("blunder".equals(judgment)) return (voiceKinds() & BLUNDER) != 0;
        return false;
    }

    /** Puzzle keys that are finished: solved again after every wait. */
    public static java.util.Set<String> donePuzzles() {
        SharedPreferences preferences = Features.preferences();
        java.util.Set<String> done = preferences == null ? null : preferences.getStringSet(DONE, null);
        return done == null ? new java.util.HashSet<>() : new java.util.HashSet<>(done);
    }

    /** Puzzles you got wrong and when they come back. */
    public static Repetition repetition() {
        return Repetition.decode(string(REPEAT, ""));
    }

    /** Today as a day number in the phone's time zone. */
    public static long today() {
        long now = System.currentTimeMillis();
        return Math.floorDiv(now + java.util.TimeZone.getDefault().getOffset(now), 86_400_000L);
    }

    /** The first answer to one of your puzzles, wherever it was given: for the day's plan, your level and its next date. */
    public static synchronized void answered(Puzzle puzzle, boolean correct) {
        // A quiet position is only there so that nobody knows whether there is something to find.
        if (puzzle.calm) return;
        Practice.answered(puzzle, correct);
        Daily daily = daily();
        if (daily.answered(puzzle.key, today())) setDaily(daily);
        CoachWidget.refresh(app.noam.extension.chesscom.Utils.context());
        if (puzzle.extra) return;
        answered(puzzle.key, correct);
    }

    /** Keeps the first answer to a puzzle in a session: wrong ones come back after 1, 3, 7, 21 and 60 days, others once. */
    public static synchronized void answered(String key, boolean correct) {
        SharedPreferences preferences = Features.preferences();
        if (preferences == null || key == null) return;
        java.util.Set<String> done = donePuzzles();
        Repetition repetition = repetition();
        boolean finished = repetition.answer(key, correct, today());
        if (finished) done.add(key);
        else if (!correct) done.remove(key);
        preferences.edit().putStringSet(DONE, done).putString(REPEAT, repetition.encode()).apply();
    }

    public static void resetDonePuzzles() {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().remove(DONE).remove(REPEAT).apply();
    }

    /** Which of the coach's own voices: 0 to 4 are women, 5 to 9 men. */
    public static int voicePerson() {
        return clamp(integer("pm_voice_person", 1), 10);
    }

    public static void setVoicePerson(int voice) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putInt("pm_voice_person", clamp(voice, 10)).apply();
    }

    /** 0: the coach's own voice (when the patch is in), 1: the phone's own speech engine. */
    public static int voiceEngine() {
        return clamp(integer("pm_voice_engine", 0), 2);
    }

    public static void setVoiceEngine(int engine) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putInt("pm_voice_engine", clamp(engine, 2)).apply();
    }

    public static final float[] VOICE_SPEEDS = {0.85f, 1.0f, 1.2f};

    public static int voiceSpeedIndex() {
        return clamp(integer("pm_voice_speed", 1), VOICE_SPEEDS.length);
    }

    public static float voiceSpeed() {
        return VOICE_SPEEDS[voiceSpeedIndex()];
    }

    public static void setVoiceSpeedIndex(int index) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putInt("pm_voice_speed", clamp(index, VOICE_SPEEDS.length)).apply();
    }

    /** Which trainer the puzzles come from: 0 all, 1 openings, 2 mistakes after the opening. */
    public static int trainer() {
        return clamp(integer("pm_trainer", 0), 3);
    }

    public static void setTrainer(int trainer) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putInt("pm_trainer", clamp(trainer, 3)).apply();
    }

    /** How many games one night takes: new ones first, then older ones analysed again. 0 is all of them. */
    public static int nightGames() {
        return Math.max(0, integer(NIGHT_GAMES, 0));
    }

    public static void setNightGames(int count) {
        putInt(NIGHT_GAMES, Math.max(0, count));
    }

    /** Local accuracy in the Home screen's game history, where chess.com has none. */
    public static boolean historyAccuracy() {
        return bool("coach_history_accuracy", true);
    }

    public static void setHistoryAccuracy(boolean on) {
        putBool("coach_history_accuracy", on);
    }

    /** The recap offered after a game. */
    public static boolean afterGame() {
        return bool("coach_after_game", true);
    }

    public static void setAfterGame(boolean on) {
        putBool("coach_after_game", on);
    }

    /** How many moves were found in "Rate den Zug". */
    static int guessed() {
        return integer("coach_guessed", 0);
    }

    static void addGuessed() {
        putInt("coach_guessed", guessed() + 1);
    }

    /** The badge steps already announced; null before the first count. */
    static java.util.Set<String> badgesShown() {
        SharedPreferences preferences = Features.preferences();
        return preferences == null ? null : preferences.getStringSet("coach_badges_shown", null);
    }

    static void setBadgesShown(java.util.Set<String> keys) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putStringSet("coach_badges_shown", keys).apply();
    }

    /** The coach's button in Game Review's bottom bar. */
    public static boolean reviewButton() {
        return bool("coach_review_button", true);
    }

    public static void setReviewButton(boolean on) {
        putBool("coach_review_button", on);
    }

    public static int nightDepthIndex() {
        return indexOf(NIGHT_DEPTHS, integer(NIGHT_DEPTH, 18), 2);
    }

    public static int nightDepth() {
        return NIGHT_DEPTHS[nightDepthIndex()];
    }

    public static void setNightDepthIndex(int index) {
        putInt(NIGHT_DEPTH, NIGHT_DEPTHS[clamp(index, NIGHT_DEPTHS.length)]);
    }

    public static int nightHeatIndex() {
        return indexOf(NIGHT_HEATS, integer(NIGHT_HEAT, 40), 2);
    }

    public static int nightHeat() {
        return NIGHT_HEATS[nightHeatIndex()];
    }

    public static void setNightHeatIndex(int index) {
        putInt(NIGHT_HEAT, NIGHT_HEATS[clamp(index, NIGHT_HEATS.length)]);
    }

    public static int nightHoursIndex() {
        return indexOf(NIGHT_HOURS_CHOICES, integer(NIGHT_HOURS, 8), 2);
    }

    public static int nightHours() {
        return NIGHT_HOURS_CHOICES[nightHoursIndex()];
    }

    public static void setNightHoursIndex(int index) {
        putInt(NIGHT_HOURS, NIGHT_HOURS_CHOICES[clamp(index, NIGHT_HOURS_CHOICES.length)]);
    }

    public static boolean nightChargingOnly() {
        return bool(NIGHT_CHARGING, true);
    }

    public static void setNightChargingOnly(boolean on) {
        putBool(NIGHT_CHARGING, on);
    }

    public static boolean nightAgain() {
        return bool(NIGHT_AGAIN, false);
    }

    public static void setNightAgain(boolean on) {
        putBool(NIGHT_AGAIN, on);
    }

    public static boolean nightScreensaver() {
        return bool(NIGHT_SAVER, true);
    }

    public static void setNightScreensaver(boolean on) {
        putBool(NIGHT_SAVER, on);
    }

    /** The stages whose worked examples were gone through. */
    static java.util.Set<String> lessons() {
        SharedPreferences preferences = Features.preferences();
        java.util.Set<String> done = preferences == null ? null : preferences.getStringSet("coach_lessons", null);
        return done == null ? new java.util.HashSet<>() : new java.util.HashSet<>(done);
    }

    static void addLesson(String stage) {
        SharedPreferences preferences = Features.preferences();
        java.util.Set<String> done = lessons();
        if (preferences != null && done.add(stage)) preferences.edit().putStringSet("coach_lessons", done).apply();
    }

    /** The widget's puzzles, as {@link Daily} writes them. */
    static Daily daily() {
        return Daily.decode(string("coach_widget", ""));
    }

    static void setDaily(Daily daily) {
        putString("coach_widget", daily.encode());
    }

    /** Seconds per square in the best round of {@link SquareDrill}; 0 before the first. */
    static float squaresBest() {
        return integer("coach_squares_best", 0) / 100f;
    }

    static void setSquaresBest(float seconds) {
        putInt("coach_squares_best", Math.max(1, Math.round(seconds * 100)));
    }

    /** Whether the squares are only said, not written. */
    static boolean onlyListen() {
        return bool("coach_squares_listen", false);
    }

    static void setOnlyListen(boolean only) {
        putBool("coach_squares_listen", only);
    }

    /** What was done today and the streak, as {@link DayPlan} writes it. */
    static String dayPlan() {
        return string("coach_day", "");
    }

    static void setDayPlan(String plan) {
        putString("coach_day", plan);
    }

    /** The keys of the games gone through move by move. */
    static java.util.Set<String> gamesSeen() {
        SharedPreferences preferences = Features.preferences();
        java.util.Set<String> seen = preferences == null ? null : preferences.getStringSet("coach_games_seen", null);
        return seen == null ? new java.util.HashSet<>() : new java.util.HashSet<>(seen);
    }

    static void addGameSeen(String key) {
        SharedPreferences preferences = Features.preferences();
        java.util.Set<String> seen = gamesSeen();
        if (preferences != null && seen.add(key)) preferences.edit().putStringSet("coach_games_seen", seen).apply();
    }

    /** The hour of the daily reminder; 0 is off. */
    public static final int[] REMINDER_HOURS = {0, 8, 12, 17, 20};

    public static int reminderIndex() {
        return indexOf(REMINDER_HOURS, integer("coach_reminder", 0), 0);
    }

    public static int reminderHour() {
        return REMINDER_HOURS[reminderIndex()];
    }

    public static void setReminderIndex(int index) {
        putInt("coach_reminder", REMINDER_HOURS[clamp(index, REMINDER_HOURS.length)]);
    }

    /** How strong Stockfish plays when a won position is played on; 0 is full strength. */
    static final int[] RIVALS = {-1, 1320, 1700, 0};

    static int rivalIndex() {
        // Up to 1.28 the list began one stronger.
        int old = integer("coach_rival", -1);
        return clamp(integer("coach_rival_level", old + 1), RIVALS.length);
    }

    static void setRivalIndex(int index) {
        putInt("coach_rival_level", clamp(index, RIVALS.length));
    }

    /** The thinking routine in the daily puzzles: first say what is going on, then move. */
    public static boolean think() {
        return bool("coach_think", true);
    }

    public static void setThink(boolean on) {
        putBool("coach_think", on);
    }

    /** The stage the coach works on with you, or null once all are done; kept from the last look at the plan. */
    static LearnPlan.Stage theme() {
        String name = string("coach_theme", LearnPlan.Stage.SAFE.name());
        for (LearnPlan.Stage stage : LearnPlan.Stage.values()) if (stage.name().equals(name)) return stage;
        return null;
    }

    static void setTheme(LearnPlan.Stage stage) {
        putString("coach_theme", stage == null ? "none" : stage.name());
    }

    /** The stages of the {@link LearnPlan} done so far. */
    static java.util.Set<String> stagesPassed() {
        SharedPreferences preferences = Features.preferences();
        java.util.Set<String> passed = preferences == null ? null : preferences.getStringSet("coach_stages", null);
        return passed == null ? new java.util.HashSet<>() : new java.util.HashSet<>(passed);
    }

    static boolean stagesKnown() {
        SharedPreferences preferences = Features.preferences();
        return preferences != null && preferences.contains("coach_stages");
    }

    static void setStagesPassed(java.util.Set<String> passed) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putStringSet("coach_stages", passed).apply();
    }

    /** Whether the overnight analysis is offered; it still only starts by hand. */
    public static boolean nightOn() {
        return bool("coach_night_on", true);
    }

    public static void setNightOn(boolean on) {
        putBool("coach_night_on", on);
    }

    /** How the puzzles went, as {@link Answers} keeps it. */
    static Answers answers() {
        return Answers.decode(string("coach_answers", ""));
    }

    static void setAnswers(Answers answers) {
        putString("coach_answers", answers.encode());
    }

    /** The positions you marked. */
    static Kept kept() {
        return Kept.decode(string("coach_kept", ""));
    }

    static void setKept(Kept kept) {
        putString("coach_kept", kept.encode());
    }

    /** Your notes on games, by {@link CoachGame#key}. */
    static java.util.Map<String, String> notes() {
        return Kept.notes(string("coach_notes", ""));
    }

    /** An empty note takes the old one away. */
    static void setNote(String game, String note) {
        java.util.Map<String, String> notes = notes();
        String text = Kept.clean(note);
        if (text.isEmpty()) notes.remove(game);
        else notes.put(game, text);
        putString("coach_notes", Kept.encode(notes));
    }

    /** Marks and notes from a backup, next to the ones that are here. */
    static void addWritten(String marks, String notes) {
        if (marks != null) {
            Kept kept = kept();
            kept.add(Kept.decode(marks));
            setKept(kept);
        }
        if (notes != null) {
            java.util.Map<String, String> all = Kept.notes(notes);
            all.putAll(notes());
            putString("coach_notes", Kept.encode(all));
        }
    }

    /** What the list of games shows, as {@link GameFilter} writes it. */
    static GameFilter gameFilter() {
        return GameFilter.decode(string("coach_games_filter", ""));
    }

    static void setGameFilter(GameFilter filter) {
        putString("coach_games_filter", filter.encode());
    }

    /** Where you stopped going through a game: the half-move, or 0. Only the last game is kept. */
    static int place(String game) {
        String[] place = string("coach_place", "").split("\t");
        return place.length == 2 && place[0].equals(game) && place[1].matches("\\d{1,5}") ? Integer.parseInt(place[1]) : 0;
    }

    static void setPlace(String game, int ply) {
        putString("coach_place", ply <= 0 ? "" : game + "\t" + ply);
    }

    /** A short buzz for right and wrong answers; the phone's own setting for touch feedback counts as well. */
    public static boolean haptics() {
        return bool("coach_haptics", true);
    }

    public static void setHaptics(boolean on) {
        putBool("coach_haptics", on);
    }

    /** The report's options, from these settings. */
    public static PatternMiner.Options options() {
        PatternMiner.Options options = new PatternMiner.Options();
        options.recentGames = trendWindow();
        options.puzzleLimit = puzzleCount();
        options.inaccuracyPuzzles = inaccuracyPuzzles();
        options.trainer = trainer();
        options.level = answers().level();
        options.repeatedClasses = repeatedClasses();
        options.repeatedTimes = REPEATED_TIMES[repeatedTimesIndex()];
        return options;
    }

    private static int indexOf(int[] values, int value, int fallback) {
        for (int i = 0; i < values.length; i++) if (values[i] == value) return i;
        return fallback;
    }

    private static int clamp(int index, int length) {
        return Math.max(0, Math.min(length - 1, index));
    }

    private static String string(String key, String fallback) {
        SharedPreferences preferences = Features.preferences();
        String value = preferences == null ? null : preferences.getString(key, fallback);
        return value == null ? fallback : value;
    }

    private static int integer(String key, int fallback) {
        SharedPreferences preferences = Features.preferences();
        return preferences == null ? fallback : preferences.getInt(key, fallback);
    }

    private static boolean bool(String key, boolean fallback) {
        SharedPreferences preferences = Features.preferences();
        return preferences == null ? fallback : preferences.getBoolean(key, fallback);
    }

    private static void putString(String key, String value) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putString(key, value).apply();
    }

    private static void putInt(String key, int value) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putInt(key, value).apply();
    }

    private static void putBool(String key, boolean value) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putBoolean(key, value).apply();
    }
}
