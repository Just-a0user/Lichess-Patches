package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.app.Fragment;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.CoachBridge;

/**
 * The coach's settings, practice and analysed games in one file you keep, and back again. A compressed text:
 * the first line holds the settings, every further line one game. Only the coach's own settings are in it, so
 * no login of anything ever is.
 */
public final class Backup {
    private static final String FORMAT = "chess-coach-backup";
    private static final int VERSION = 1;
    /** What only describes this phone and is worked out again. */
    private static final Set<String> LOCAL = new HashSet<>(java.util.Arrays.asList("coach_stored", "coach_widget"));
    /** A line longer than this is no game of ours. */
    private static final int LONGEST_LINE = 4_000_000;

    private Backup() {}

    private static boolean ours(String key) {
        return (key.startsWith("coach_") || key.startsWith("pm_")) && !LOCAL.contains(key);
    }

    /** Returns how many games were written. */
    static int write(Context context, OutputStream target) throws IOException, JSONException {
        JSONObject head = new JSONObject();
        head.put("format", FORMAT);
        head.put("version", VERSION);
        head.put("user", CoachSettings.username());
        JSONObject settings = new JSONObject();
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) {
            for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
                if (!ours(entry.getKey())) continue;
                Object value = entry.getValue();
                settings.put(entry.getKey(), value instanceof Set ? new JSONArray((Set<?>) value) : value);
            }
        }
        head.put("settings", settings);
        List<CoachGame> games = CoachBridge.allGames(context);
        try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(target), StandardCharsets.UTF_8))) {
            out.write(head.toString());
            out.newLine();
            for (CoachGame game : games) {
                out.write(CoachStore.toJson(game).toString());
                out.newLine();
            }
        }
        return games.size();
    }

    /** What an import did. */
    static final class Result {
        int added, better, known, foreign;

        String describe() {
            StringBuilder text = new StringBuilder("Einstellungen übernommen. ").append(added).append(" Partien neu");
            if (better > 0) text.append(", ").append(better).append(" genauer als bisher");
            if (known > 0) text.append(", ").append(known).append(" schon da");
            if (foreign > 0) text.append(", ").append(foreign).append(" von einem anderen Spieler ausgelassen");
            return text.append('.').toString();
        }
    }

    /**
     * Reads a backup: games only when they are yours, and an analysis only when the phone has none of that game
     * or a less deep one.
     */
    static Result read(Context context, InputStream source) throws IOException, JSONException {
        Result result = new Result();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new GZIPInputStream(source), StandardCharsets.UTF_8))) {
            JSONObject head = new JSONObject(line(in));
            if (!FORMAT.equals(head.optString("format"))) throw new JSONException("not a coach backup");
            if (head.optInt("version") > VERSION) throw new JSONException("a newer backup");
            String user = CoachSettings.username();
            String theirs = head.optString("user", "");
            if (user.isEmpty()) user = theirs;
            settings(head.getJSONObject("settings"), user.equalsIgnoreCase(theirs));

            Map<String, CoachGame> kept = new HashMap<>();
            for (CoachGame game : CoachStore.load(context)) kept.put(game.id, game);
            List<CoachGame> added = new ArrayList<>();
            for (String line = line(in); line != null; line = line(in)) {
                if (line.isEmpty()) continue;
                CoachGame game;
                try {
                    game = CoachStore.fromJson(new JSONObject(line));
                } catch (JSONException | RuntimeException e) {
                    // One damaged game does not lose the others.
                    continue;
                }
                if (game == null) continue;
                if (PatternMiner.sideOf(game, user) == null) {
                    result.foreign++;
                    continue;
                }
                CoachGame here = kept.get(game.id);
                if (here != null && here.depth >= game.depth) {
                    result.known++;
                    continue;
                }
                if (here == null) result.added++; else result.better++;
                kept.put(game.id, game);
                added.add(game);
            }
            CoachStore.add(context, added);
            for (CoachGame game : added) Accuracies.record(game);
        }
        return result;
    }

    private static String line(BufferedReader in) throws IOException {
        String line = in.readLine();
        if (line != null && line.length() > LONGEST_LINE) throw new IOException("a line is too long");
        return line;
    }

    /** Practice (solved puzzles, the plan) belongs to a player, so it only comes along for the same one. */
    private static void settings(JSONObject settings, boolean samePlayer) throws JSONException {
        SharedPreferences preferences = Features.preferences();
        if (preferences == null) return;
        SharedPreferences.Editor editor = preferences.edit();
        Map<String, ?> now = preferences.getAll();
        for (java.util.Iterator<String> keys = settings.keys(); keys.hasNext(); ) {
            String key = keys.next();
            if (!ours(key)) continue;
            if (!samePlayer && (key.equals("coach_user") || key.equals("coach_day") || key.equals("coach_games_seen")
                || key.equals("coach_stages") || key.equals("coach_theme") || key.equals("coach_answers") || key.equals("coach_kept") || key.equals("coach_notes")
                || key.equals("coach_place") || key.equals("coach_guessed") || key.equals("coach_lessons") || key.equals("coach_squares_best") || key.equals("coach_badges_shown") || key.startsWith("coach_puzzles_"))) continue;
            Object value = settings.get(key);
            // What you wrote since then stays.
            if (key.equals("coach_kept") || key.equals("coach_notes")) {
                String text = String.valueOf(value);
                CoachSettings.addWritten(key.equals("coach_kept") ? text : null, key.equals("coach_notes") ? text : null);
                continue;
            }
            Object old = now.get(key);
            if (value instanceof Boolean && (old == null || old instanceof Boolean)) {
                editor.putBoolean(key, (Boolean) value);
            } else if (value instanceof Number && (old == null || old instanceof Integer)) {
                editor.putInt(key, ((Number) value).intValue());
            } else if (value instanceof String && (old == null || old instanceof String)) {
                editor.putString(key, (String) value);
            } else if (value instanceof JSONArray && (old == null || old instanceof Set)) {
                Set<String> set = new HashSet<>();
                for (int i = 0; i < ((JSONArray) value).length(); i++) set.add(((JSONArray) value).getString(i));
                editor.putStringSet(key, set);
            }
        }
        editor.apply();
    }

    public static void exportFrom(Activity activity) {
        start(activity, true);
    }

    public static void importTo(Activity activity) {
        CoachDialog dialog = CoachDialog.of(activity, "Sicherung importieren?");
        if (dialog == null) return;
        dialog.message("Deine Coach-Einstellungen und dein Übungsstand werden durch die aus der Datei ersetzt. Analysierte Partien, "
            + "Notizen und gemerkte Stellungen bleiben und werden ergänzt.")
            .main("Datei wählen", () -> start(activity, false)).other("Abbrechen", null).open();
    }

    @SuppressWarnings("deprecation")
    private static void start(Activity activity, boolean export) {
        if (activity == null) return;
        try {
            Picker picker = new Picker();
            Bundle arguments = new Bundle();
            arguments.putBoolean("export", export);
            picker.setArguments(arguments);
            activity.getFragmentManager().beginTransaction().add(picker, "coach-backup").commitAllowingStateLoss();
        } catch (RuntimeException e) {
            Utils.logError("The file picker did not open", e);
            Utils.toast("Die Dateiauswahl ließ sich nicht öffnen.");
        }
    }

    /** Asks Android for the file; without a view, only because the answer needs somewhere to arrive. */
    @SuppressWarnings("deprecation")
    public static final class Picker extends Fragment {
        @Override
        public void onCreate(Bundle state) {
            super.onCreate(state);
            // Android brings the fragment back after a rotation; the question is still open then.
            if (state != null) return;
            boolean export = getArguments().getBoolean("export");
            Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType(export ? "application/gzip" : "*/*");
            if (export) {
                intent.putExtra(Intent.EXTRA_TITLE,
                    "Coach-" + new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()) + ".gz");
            }
            try {
                startActivityForResult(intent, 1);
            } catch (RuntimeException e) {
                Utils.logError("No app for choosing a file", e);
                Utils.toast("Auf dem Handy fehlt eine App zum Auswählen von Dateien.");
            }
        }

        @Override
        public void onActivityResult(int request, int result, Intent data) {
            Activity activity = getActivity();
            boolean export = getArguments().getBoolean("export");
            getFragmentManager().beginTransaction().remove(this).commitAllowingStateLoss();
            Uri uri = data == null ? null : data.getData();
            if (activity == null || result != Activity.RESULT_OK || uri == null) return;
            Context context = activity.getApplicationContext();
            Utils.toast(export ? "Wird gespeichert …" : "Wird gelesen …");
            new Thread(() -> Utils.toast(work(context, uri, export)), "coach-backup").start();
        }
    }

    private static String work(Context context, Uri uri, boolean export) {
        try {
            if (export) {
                try (OutputStream out = context.getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) throw new IOException("no stream");
                    return "Gespeichert: Einstellungen und " + write(context, out) + " Partien.";
                }
            }
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException("no stream");
                String text = read(context, in).describe();
                DayReminder.schedule(context);
                return text;
            }
        } catch (Exception e) {
            Utils.logError("The coach backup failed", e);
            return export ? "Die Datei ließ sich nicht speichern." : "Das ist keine Sicherung des Coaches, oder die Datei ist beschädigt.";
        }
    }
}
