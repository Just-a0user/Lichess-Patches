package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Fragment;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import app.noam.extension.chesscom.Utils;

/**
 * Saves the coach's games and the saved reviews to a zip file and reads them back. Settings and
 * logins are left out on purpose. Restoring only adds; nothing already on the phone is replaced.
 */
public final class DataBackup {
    private static final String GAMES = "pattern_memory_games.json";
    private static final String REVIEWS = "morphe_reviews";
    private static final int MAX_ENTRY = 64 * 1024 * 1024;
    private static final int SAVE = 7301, RESTORE = 7302;

    private DataBackup() {}

    static void show(Activity activity) {
        new AlertDialog.Builder(activity).setTitle("Sicherung")
            .setMessage("Coach-Partien und gespeicherte Reviews in eine Datei sichern oder daraus laden.")
            .setPositiveButton("Sichern", (d, w) -> pick(activity, SAVE))
            .setNeutralButton("Laden", (d, w) -> pick(activity, RESTORE))
            .setNegativeButton("Schließen", null).show();
    }

    private static void pick(Activity activity, int request) {
        try {
            Picker picker = new Picker();
            activity.getFragmentManager().beginTransaction().add(picker, "morphe_backup").commit();
            activity.getFragmentManager().executePendingTransactions();
            Intent intent = new Intent(request == SAVE ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/zip");
            if (request == SAVE) intent.putExtra(Intent.EXTRA_TITLE, "chess-coach-backup.zip");
            picker.startActivityForResult(intent, request);
        } catch (RuntimeException e) {
            Utils.logError("The file picker could not be opened", e);
            Utils.toast("Der Dateidialog lässt sich nicht öffnen.");
        }
    }

    /** An invisible fragment, only there to receive the file picker's answer. */
    public static final class Picker extends Fragment {
        @Override
        public void onActivityResult(int request, int result, Intent data) {
            Activity activity = getActivity();
            if (activity == null) return;
            Context app = activity.getApplicationContext();
            getFragmentManager().beginTransaction().remove(this).commitAllowingStateLoss();
            if (result != Activity.RESULT_OK || data == null || data.getData() == null) return;
            Uri uri = data.getData();
            new Thread(() -> {
                try {
                    if (request == SAVE) {
                        save(app, uri);
                        Utils.toast("Sicherung gespeichert.");
                    } else {
                        restore(app, uri);
                        Utils.toast("Sicherung geladen.");
                    }
                } catch (Exception e) {
                    Utils.logError("Backup or restore failed", e);
                    Utils.toast("Das hat nicht geklappt. Details stehen im App-Log.");
                }
            }, "coach-backup").start();
        }
    }

    private static void save(Context context, Uri uri) throws IOException {
        OutputStream target = context.getContentResolver().openOutputStream(uri, "wt");
        if (target == null) throw new IOException("could not open the file");
        try (ZipOutputStream zip = new ZipOutputStream(target)) {
            synchronized (CoachStore.class) {
                put(zip, new File(context.getFilesDir(), GAMES), GAMES);
            }
            File[] reviews = new File(context.getFilesDir(), REVIEWS).listFiles((dir, name) -> name.endsWith(".json"));
            if (reviews != null) for (File file : reviews) put(zip, file, REVIEWS + "/" + file.getName());
        }
    }

    private static void put(ZipOutputStream zip, File file, String name) throws IOException {
        if (!file.isFile()) return;
        zip.putNextEntry(new ZipEntry(name));
        try (InputStream in = new FileInputStream(file)) {
            zip.write(readAll(in));
        }
        zip.closeEntry();
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[1 << 16];
        int n;
        while ((n = in.read(buffer)) > 0) {
            if (out.size() + n > MAX_ENTRY) throw new IOException("file too large");
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    private static void restore(Context context, Uri uri) throws IOException, JSONException {
        InputStream source = context.getContentResolver().openInputStream(uri);
        if (source == null) throw new IOException("could not open the file");
        int known = 0;
        try (ZipInputStream zip = new ZipInputStream(source)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                // Only these two shapes are written, so an odd zip cannot reach other files.
                if (name.equals(GAMES)) {
                    mergeGames(context, readAll(zip));
                    known++;
                } else if (name.matches(REVIEWS + "/[a-z0-9_-]+(\\.meta)?\\.json")) {
                    File target = new File(context.getFilesDir(), name);
                    File directory = target.getParentFile();
                    if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("no review folder");
                    if (!target.exists()) {
                        byte[] bytes = readAll(zip);
                        new JSONObject(new String(bytes, StandardCharsets.UTF_8));
                        write(target, bytes);
                    }
                    known++;
                }
            }
        }
        if (known == 0) throw new IOException("not a coach backup");
    }

    private static void mergeGames(Context context, byte[] bytes) throws IOException, JSONException {
        JSONArray added = new JSONArray(new String(bytes, StandardCharsets.UTF_8));
        synchronized (CoachStore.class) {
            File file = new File(context.getFilesDir(), GAMES);
            JSONArray all = new JSONArray();
            if (file.isFile()) {
                try (InputStream in = new FileInputStream(file)) {
                    all = new JSONArray(new String(readAll(in), StandardCharsets.UTF_8));
                }
            }
            Set<String> keys = new HashSet<>();
            for (int i = 0; i < all.length(); i++) keys.add(identity(all.getJSONObject(i)));
            for (int i = 0; i < added.length(); i++) {
                JSONObject game = added.getJSONObject(i);
                if (keys.add(identity(game))) all.put(game);
            }
            write(file, all.toString().getBytes(StandardCharsets.UTF_8));
            CoachSettings.setStoredGames(all.length());
        }
    }

    private static String identity(JSONObject game) throws JSONException {
        String link = game.optString("link", "");
        if (!link.isEmpty()) return link;
        StringBuilder moves = new StringBuilder();
        JSONArray plies = game.getJSONArray("plies");
        for (int i = 0; i < plies.length(); i++) moves.append(plies.getJSONObject(i).getString("m")).append(' ');
        return moves.toString();
    }

    private static void write(File target, byte[] bytes) throws IOException {
        File temporary = new File(target.getPath() + ".restore");
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            out.write(bytes);
            out.getFD().sync();
        }
        if (!temporary.renameTo(target)) throw new IOException("could not save " + target.getName());
    }
}
