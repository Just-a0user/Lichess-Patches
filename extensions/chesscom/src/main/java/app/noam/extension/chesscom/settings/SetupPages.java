package app.noam.extension.chesscom.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.board.BoardColors;
import app.noam.extension.chesscom.gamereview.ReviewChooser;
import app.noam.extension.chesscom.lichesspuzzle.LichessPuzzles;
import app.noam.extension.chesscom.patternmemory.CoachDialog;
import app.noam.extension.chesscom.patternmemory.CoachIcon;
import app.noam.extension.chesscom.patternmemory.CoachSettings;
import app.noam.extension.chesscom.patternmemory.CoachStyle;
import app.noam.extension.chesscom.patternmemory.CoachUser;
import app.noam.extension.chesscom.patternmemory.CoachVoice;
import app.noam.extension.chesscom.patternmemory.SelfTestScreen;
import app.noam.extension.chesscom.theme.Accent;

/**
 * The setup: one page for each part that was patched in. Every page starts from what is set already, so going
 * through it without a tap changes nothing, and leaving it half way keeps what was chosen.
 */
abstract class SetupPages extends SettingsPages {
    static final String HELLO = "hello", NAME = "name", GAMES = "games", REVIEW = "review", VOICE = "voice", NIGHT = "night",
        LOOK = "look", PUZZLES = "puzzles", DONE = "done";
    /** Where the setup was left; gone once it is finished or put away. */
    private static final String STEP = "setup_step";
    private static final long SLIDE_MS = 180;

    /** A name typed but not taken yet, kept while the phone is turned. */
    private static String draft;

    /** The setup's own bars: how far it is, and its buttons. */
    LinearLayout progress, footer;
    private String step = HELLO;
    /** The page was opened from the summary, so its button leads back there. */
    private boolean fromSummary;
    private TextView nameProblem;

    SetupPages(Context base) {
        super(base);
    }

    abstract void close();

    abstract void restartApp();

    abstract boolean restartPending();

    /** Back to the top, for a new page in the same window. */
    abstract void toTop();

    static List<String> steps() {
        boolean coach = Features.patternMemoryPatched() && Features.isEnabled(Features.PATTERN_MEMORY);
        List<String> steps = new ArrayList<>();
        steps.add(HELLO);
        if (coach) {
            steps.add(NAME);
            steps.add(GAMES);
        }
        if (Features.gameReviewPatched() && Features.isEnabled(Features.GAME_REVIEW)) steps.add(REVIEW);
        if (coach) {
            steps.add(VOICE);
            steps.add(NIGHT);
        }
        if (Features.amoledPatched() || Features.accentPatched() || Features.boardColorsPatched()) steps.add(LOOK);
        if (Features.lichessPuzzlesPatched() && Features.isEnabled(Features.LICHESS_PUZZLES)) steps.add(PUZZLES);
        steps.add(DONE);
        return steps;
    }

    /** Whether the setup was begun and not finished. */
    static boolean unfinished() {
        SharedPreferences preferences = Features.preferences();
        return preferences != null && preferences.contains(STEP);
    }

    static void forget() {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().remove(STEP).apply();
        draft = null;
    }

    final String step() {
        return step;
    }

    /** Starts at a page (after turning the phone), or where the setup was left. */
    final void startSetup(String at, boolean fromSummary) {
        SharedPreferences preferences = Features.preferences();
        String kept = preferences == null ? null : preferences.getString(STEP, null);
        step = at != null ? at : kept != null ? kept : HELLO;
        if (!steps().contains(step)) step = HELLO;
        this.fromSummary = fromSummary && !DONE.equals(step);
        keep();
    }

    final boolean fromSummary() {
        return fromSummary;
    }

    private void keep() {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putString(STEP, step).apply();
    }

    /** One page back; false on the first one, which closes the setup. */
    final boolean setupBack() {
        leaveName();
        if (fromSummary) {
            go(DONE, -1);
            return true;
        }
        int at = steps().indexOf(step);
        if (at <= 0) return false;
        go(steps().get(at - 1), -1);
        return true;
    }

    private void go(String target, int direction) {
        // A sample that is still being said belongs to the page that is left.
        if (VOICE.equals(step)) CoachVoice.stop();
        fromSummary = DONE.equals(step) && direction > 0;
        step = target;
        keep();
        render();
        toTop();
        if (android.os.Build.VERSION.SDK_INT >= 26 && !android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        list.setTranslationX(direction * dp(28));
        list.animate().translationX(0).setDuration(SLIDE_MS);
    }

    private void next() {
        if (NAME.equals(step) && !takeName()) return;
        List<String> steps = steps();
        if (fromSummary) go(DONE, -1);
        else go(steps.get(Math.min(steps.size() - 1, steps.indexOf(step) + 1)), 1);
    }

    /** Leaving the name's page any other way keeps the name too, if it can be one. */
    private void leaveName() {
        if (NAME.equals(step)) takeName();
        draft = null;
    }

    /** To the summary at once; what is set stays. */
    final void skipSetup() {
        leaveName();
        go(DONE, -1);
    }

    private void finish(boolean analyse) {
        forget();
        if (analyse) Welcome.analyseNext(restartPending());
        if (analyse && restartPending()) {
            restartApp();
            return;
        }
        close();
        if (analyse) list.post(Welcome::analyseNow);
    }

    final void renderSetup() {
        List<String> steps = steps();
        int at = Math.max(0, steps.indexOf(step));
        progress.removeAllViews();
        progress.setVisibility(at == 0 ? View.GONE : View.VISIBLE);
        for (int i = 1; i < steps.size(); i++) {
            View part = new View(this);
            part.setBackground(CoachStyle.fill(i <= at ? look.accent : look.raised, dp(2)));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(4), 1f);
            params.setMargins(dp(2), 0, dp(2), 0);
            progress.addView(part, params);
        }
        progress.setContentDescription(t("Step " + at + " of " + (steps.size() - 1), "Schritt " + at + " von " + (steps.size() - 1)));
        progress.setFocusable(true);

        footer.removeAllViews();
        switch (step) {
            case HELLO: hello(); break;
            case NAME: name(); break;
            case GAMES: games(); break;
            case REVIEW: review(); break;
            case VOICE: voice(); break;
            case NIGHT: night(); break;
            case LOOK: look(); break;
            case PUZZLES: offline(); break;
            default: done(); break;
        }
        if (footer.getChildCount() == 0) button(fromSummary ? t("Done", "Übernehmen") : t("Next", "Weiter"), true, this::next);
    }

    private void button(String label, boolean main, Runnable click) {
        TextView button = raised(label, main, click);
        if (footer.getChildCount() == 1 && low() && !huge()) {
            View first = footer.getChildAt(0);
            footer.removeAllViews();
            footer.addView(pair(button, (TextView) first), wide());
            return;
        }
        footer.addView(button, wide(footer.getChildCount() == 0 ? 0 : 8));
    }

    /** The top of a page: its icon, what it is about, and one or two sentences. */
    private void top(String icon, String title, String lead) {
        if (low()) {
            words(title, lead);
            return;
        }
        ImageView picture = CoachIcon.view(this, icon, look.accentText);
        picture.setPadding(dp(14), dp(14), dp(14), dp(14));
        picture.setBackground(CoachStyle.fill(look.card, dp(16)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(60), dp(60));
        params.setMargins(dp(20), dp(16), 0, 0);
        list.addView(picture, params);
        words(title, lead);
    }

    private void words(String title, String lead) {
        TextView headline = bold(title, 26, look.text);
        headline.setPadding(dp(20), dp(16), dp(20), 0);
        if (android.os.Build.VERSION.SDK_INT >= 28) headline.setAccessibilityHeading(true);
        list.addView(headline);
        TextView words = text(lead, 16, look.soft);
        words.setPadding(dp(20), dp(6), dp(20), dp(16));
        words.setLineSpacing(0, 1.12f);
        list.addView(words);
    }

    private void hello() {
        if (!low()) try {
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(getPackageManager().getApplicationIcon(getApplicationInfo()));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(72), dp(72));
            params.setMargins(dp(20), dp(8), 0, 0);
            list.addView(icon, params);
        } catch (Throwable ignored) {
            // No icon to show.
        }
        words(t("Welcome!", "Willkommen!"), t("Sigma Patches is part of your Chess.com app now. Set it up the way you like it, it takes "
                + "about two minutes. You can skip every step and change everything later.",
            "Sigma Patches steckt jetzt in deiner Chess.com-App. Stell es so ein, wie du es magst, das dauert etwa zwei Minuten. "
                + "Du kannst jeden Schritt überspringen und alles später ändern."));
        LinearLayout parts = card();
        List<String> steps = steps();
        boolean coach = steps.contains(NAME), engine = coach || steps.contains(REVIEW) || Features.stockfishPatched();
        if (coach) add(parts, infoRow("coach", t("Your coach", "Dein Coach"), t("Finds the mistakes you keep making and turns them into puzzles.",
            "Findet die Fehler, die du immer wieder machst, und macht Puzzles daraus.")));
        if (steps.contains(REVIEW)) add(parts, infoRow("star", t("Game Review without a limit", "Partieanalyse ohne Limit"), Features.stockfishPatched()
            ? t("With Stockfish on your phone or with Lichess.", "Mit Stockfish auf dem Handy oder mit Lichess.")
            : t("With Lichess, as often as you like.", "Mit Lichess, so oft du willst.")));
        if (steps.contains(PUZZLES)) add(parts, infoRow("puzzle", t("Lichess puzzles", "Lichess-Puzzles"),
            t("Offline, with a rating of their own.", "Ohne Internet, mit eigener Wertung.")));
        if (steps.contains(LOOK)) add(parts, infoRow("palette", t("Your look", "Dein Aussehen"),
            t("Your own colours for the app and the board.", "Eigene Farben für die App und das Brett.")));
        if (engine) add(parts, infoRow("shield", t("Always fair", "Immer fair"),
            t("Only finished games. During a game nothing helps you.", "Nur fertige Partien. Während einer Partie hilft dir nichts.")));
        if (parts.getChildCount() > 0) list.addView(parts, cardParams());
        button(t("Let's go", "Los geht's"), true, this::next);
        button(t("Later", "Später"), false, this::close);
    }

    private void name() {
        CoachUser.refresh(this);
        top("person", t("Who are you?", "Wer bist du?"), t("The coach loads your games by your Chess.com name.",
            "Mit deinem Chess.com-Namen lädt der Coach deine Partien."));
        String known = CoachSettings.username();
        boolean found = !known.isEmpty() && CoachSettings.typedName().isEmpty();
        EditText field = CoachDialog.field(this, look, draft != null ? draft : known, t("Your Chess.com name", "Dein Chess.com-Name"));
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            next();
            return true;
        });
        list.addView(field, cardParams());
        nameProblem = text("", 14, 0);
        nameProblem.setPadding(dp(20), dp(8), dp(20), 0);
        nameProblem.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        list.addView(nameProblem);
        Runnable state = () -> {
            boolean same = field.getText().toString().trim().equals(known);
            nameProblem.setTextColor(look.soft);
            nameProblem.setText(found && same ? t("Taken from the app.", "Aus der App übernommen.")
                : known.isEmpty() ? t("Not found in the app. Type it as it stands in your profile.",
                    "In der App nicht gefunden. Tipp ihn ein, so wie er in deinem Profil steht.") : "");
        };
        state.run();
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable editable) {
                draft = editable.toString();
                state.run();
            }
        });
        list.addView(caption(t("Only this name is sent, to Chess.com's public interface. Everything the coach learns about you stays on "
                + "this phone.",
            "Gesendet wird nur dieser Name, an die öffentliche Chess.com-Schnittstelle. Alles, was der Coach über dich lernt, "
                + "bleibt auf dem Handy.")));
    }

    /** Keeps the name; false when it cannot be one, which is then said under the field. */
    private boolean takeName() {
        if (draft == null) return true;
        String typed = draft.trim();
        String name = typed.isEmpty() ? "" : CoachUser.clean(typed);
        if (name == null) {
            nameProblem.setTextColor(CoachStyle.ink(0xFFFA6A5E));
            nameProblem.setText(t("That is not a Chess.com name. It has no spaces.", "Das ist kein Chess.com-Name. Er hat keine Leerzeichen."));
            return false;
        }
        // The name the app itself says needs no copy: it follows when you sign in as someone else.
        if (!name.equals(CoachSettings.username())) CoachSettings.setUsername(name);
        draft = null;
        return true;
    }

    private void games() {
        top("board", t("Which games?", "Welche Partien?"), t("The coach looks at your newest games and learns from them.",
            "Der Coach schaut sich deine neuesten Partien an und lernt daraus."));
        list.addView(timeClasses(), cardParams());
        list.addView(header(t("How many new games at once?", "Wie viele neue Partien auf einmal?")));
        int now = CoachSettings.gameCount();
        List<Integer> counts = new ArrayList<>(java.util.Arrays.asList(10, 20, 50, 100));
        if (!counts.contains(now)) {
            // A number typed in on the settings page keeps its place among them.
            counts.add(now);
            java.util.Collections.sort(counts);
        }
        String[] names = new String[counts.size()];
        for (int i = 0; i < names.length; i++) names[i] = String.valueOf(counts.get(i));
        TextView time = caption("");
        list.addView(segments(names, counts.indexOf(now), index -> {
            CoachSettings.setGameCount(counts.get(index));
            time.setText(duration(counts.get(index)));
        }), cardParams());
        time.setText(duration(now));
        list.addView(time);
        LinearLayout when = card();
        list.addView(when, cardParams(8));
        add(when, switchRow("restart", t("Look for new games", "Nach neuen Partien schauen"),
            t("When you open the coach. It analyses them when you say so.", "Beim Öffnen des Coaches. Analysiert wird erst, wenn du es sagst."),
            CoachSettings.autoAnalyze(), CoachSettings::setAutoAnalyze));
        add(when, switchRow("wifi", t("Only on Wi-Fi", "Nur im WLAN"), t("For the recap after a game. Saves mobile data.", "Für das Fazit nach der Partie. Spart mobile Daten."),
            CoachSettings.wifiOnly(), CoachSettings::setWifiOnly));
    }

    private static String duration(int games) {
        return games <= 20 ? t("On the phone that takes a few minutes.", "Auf dem Handy dauert das ein paar Minuten.")
            : t("On the phone that can take a while. The night analysis is made for many games.",
                "Auf dem Handy kann das dauern. Für viele Partien ist die Nacht-Analyse gedacht.");
    }

    private void review() {
        top("star", t("Who reviews your games?", "Wer analysiert deine Partien?"), t("Before each Game Review you are asked, and all of them "
                + "can be picked. Your favourite is on top.",
            "Vor jeder Partieanalyse wirst du gefragt und kannst jeden wählen. Dein Favorit steht oben."));
        reviewerChoice();
        String favourite = ReviewChooser.favourite();
        if (favourite.equals("STOCKFISH")) reviewDepthChoice();
        else if (favourite.equals("LICHESS")) lichessMethodChoice();
        else if (favourite.equals("LAPTOP") && !app.noam.extension.chesscom.stockfish.BridgeSettings.configured()) {
            LinearLayout computer = card();
            list.addView(computer, cardParams(8));
            add(computer, pageRow("computer", t("Set up the computer", "Computer einrichten"), t("Its address and the token of sf-bridge. "
                + "Until then Game Review asks.", "Adresse und Code von sf-bridge. Bis dahin fragt die Partieanalyse nach."),
                () -> open(Features.PAGE_COMPUTER_REVIEW)));
        }
    }

    private void voice() {
        top("voice", t("The coach's voice", "Die Stimme des Coaches"), t("The coach can explain your mistakes out loud. It speaks German, "
                + "without the internet.",
            "Der Coach kann dir deine Fehler laut erklären. Das geht ohne Internet."));
        LinearLayout use = card();
        list.addView(use, cardParams());
        add(use, switchRow("sound", t("Explain out loud", "Laut erklären"), t("After a mistake puzzle and in Game Review.",
            "Nach einem Fehler-Puzzle und in der Partieanalyse."), CoachSettings.voice(), checked -> {
                CoachSettings.setVoice(checked);
                if (!checked) CoachVoice.stop();
                render();
            }));
        // Also while it is off: hearing one is how to decide.
        list.addView(header(t("Listen to one", "Hör mal rein")));
        voiceChoice();
    }

    private void night() {
        top("night", t("While you sleep", "Während du schläfst"), t("At night, on the charger, the coach can analyse many games, and more "
                + "thoroughly. You start it yourself.",
            "Nachts am Ladekabel schafft der Coach viele Partien auf einmal, und gründlicher. Du startest das selbst."));
        LinearLayout use = card();
        list.addView(use, cardParams());
        add(use, switchRow("night", t("Overnight analysis", "Nacht-Analyse"), t("Shows its button in the coach.", "Zeigt den Knopf dafür im Coach."),
            CoachSettings.nightOn(), checked -> {
                CoachSettings.setNightOn(checked);
                render();
            }));
        if (CoachSettings.nightOn()) {
            add(use, switchRow("battery", t("Only on the charger", "Nur am Ladekabel"), t("Pauses without the cable.", "Ohne Kabel macht sie Pause."),
                CoachSettings.nightChargingOnly(), CoachSettings::setNightChargingOnly));
            add(use, switchRow("eye", t("Screensaver", "Bildschirmschoner"), t("Almost black, with the time and the progress.",
                "Fast schwarz, mit Uhr und Fortschritt."), CoachSettings.nightScreensaver(), CoachSettings::setNightScreensaver));
        }
        list.addView(header(t("Daily reminder", "Tägliche Erinnerung")));
        TextView why = text(t("The coach has a short plan for every day. Shall it remind you? Android then asks for your permission.",
            "Der Coach hat für jeden Tag einen kurzen Plan. Soll er dich erinnern? Android fragt dann, ob er das darf."), 14, look.soft);
        why.setPadding(dp(20), 0, dp(20), dp(10));
        list.addView(why);
        reminderChoice();
    }

    private void look() {
        top("palette", t("Your look", "Dein Aussehen"), t("How the app and the board should look.", "So sollen die App und das Brett aussehen."));
        LinearLayout sample = card();
        sample.setPadding(dp(12), dp(12), dp(12), dp(12));
        sample.addView(boardPreview(BoardColors.enabled() ? BoardColors.dark() : 0xFF739552,
            BoardColors.enabled() ? BoardColors.light() : 0xFFEBECD0), wide());
        TextView play = CoachDialog.button(this, look, t("Play", "Spielen"), true);
        silent(play);
        sample.addView(play, wide(10));
        list.addView(sample, cardParams());
        if (Features.amoledPatched()) {
            LinearLayout black = card();
            list.addView(black, cardParams(8));
            add(black, switchRow("contrast", "AMOLED black", "Pure black instead of dark grey.", Features.isEnabled(Features.AMOLED), checked -> {
                Features.setEnabled(Features.AMOLED, checked);
                render();
                restartNeeded();
            }));
        }
        if (Features.accentPatched()) {
            list.addView(header("Accent color"));
            list.addView(accentGrid(), cardParams());
        }
        if (Features.boardColorsPatched()) {
            list.addView(header("Board colors"));
            list.addView(boardGrid(), cardParams());
        }
    }

    private void offline() {
        top("puzzle", t("Lichess puzzles", "Lichess-Puzzles"), t("Load some onto your phone and solve them in Chess.com's own puzzle screen, "
                + "without the internet. 100,000 puzzles take 5 MB.",
            "Lade dir welche aufs Handy und löse sie im Puzzle-Bildschirm von Chess.com, ganz ohne Internet. 100.000 Puzzles brauchen 5 MB."));
        list.addView(offlinePuzzles(), cardParams());
        list.addView(caption(t("You can go on while they load. There is more in the settings, under Lichess Puzzles.",
            "Du kannst weitermachen, während sie laden. Mehr dazu in den Einstellungen unter Lichess-Puzzles.")));
    }

    private void done() {
        List<String> steps = steps();
        boolean coach = steps.contains(NAME);
        top("done", t("All set", "Alles bereit"), restartPending()
            ? t("This is what you chose. The app has to restart once for the new look.",
                "Das hast du gewählt. Für das neue Aussehen muss die App einmal neu starten.")
            : t("This is what you chose. Tap a line to change it.", "Das hast du gewählt. Tipp eine Zeile an, um sie zu ändern."));
        LinearLayout chosen = card();
        for (String step : steps) {
            String[] row = summary(step);
            if (row != null) add(chosen, pageRow(row[0], row[1], row[2], () -> go(step, 1)));
        }
        if (chosen.getChildCount() > 0) list.addView(chosen, cardParams());

        list.addView(header(t("Where to find it", "Hier findest du alles")));
        LinearLayout where = card();
        list.addView(where, cardParams());
        add(where, infoRow("settings", t("More, then Sigma Patches", "Mehr, dann Sigma Patches"),
            coach ? t("The coach and every setting.", "Der Coach und alle Einstellungen.") : t("Every setting.", "Alle Einstellungen.")));
        if (coach) {
            add(where, infoRow("puzzle", t("Puzzles, then Meine Fehler-Puzzles", "Taktikaufgaben, dann Meine Fehler-Puzzles"),
                t("Puzzles from your own games.", "Puzzles aus deinen eigenen Partien.")));
            if (CoachSettings.reviewButton()) add(where, infoRow("voice", t("Warum? in Game Review", "Warum? in der Partieanalyse"),
                t("The coach explains the move.", "Der Coach erklärt dir den Zug.")));
            add(where, pageRow("done", t("Self-test", "Selbsttest"), t("Checks whether everything works on this phone.",
                "Prüft, ob auf deinem Handy alles klappt."), () -> SelfTestScreen.show(activity())));
        }

        boolean named = coach && !CoachSettings.username().isEmpty();
        if (named) {
            button(restartPending() ? t("Restart and analyse", "Neu starten und analysieren")
                : t("Analyse my games now", "Partien jetzt analysieren"), true, () -> finish(true));
            button(t("Done", "Fertig"), false, () -> finish(false));
        } else if (restartPending()) {
            button("Restart", true, () -> {
                forget();
                restartApp();
            });
            button(t("Done", "Fertig"), false, () -> finish(false));
        } else {
            button(t("Done", "Fertig"), true, () -> finish(false));
        }
    }

    /** Icon, title and what was chosen on a page; null for a page without a choice. */
    private String[] summary(String step) {
        switch (step) {
            case NAME:
                String name = CoachSettings.username();
                return new String[]{"person", t("Your name", "Dein Name"), name.isEmpty() ? t("Still missing", "Fehlt noch") : name};
            case GAMES:
                return new String[]{"board", t("Games", "Partien"), classNames() + " · " + CoachSettings.gameCount() + t(" at once", " auf einmal")};
            case REVIEW:
                return new String[]{"star", "Game Review", reviewerName(ReviewChooser.favourite())};
            case VOICE:
                boolean own = Features.coachVoicePatched() && CoachSettings.voiceEngine() == 0;
                int person = CoachSettings.voicePerson();
                return new String[]{"voice", t("Voice", "Stimme"), !CoachSettings.voice() ? t("Off", "Aus") : !own ? t("Phone's voice", "Handy-Stimme")
                    : (person < 5 ? t("Woman ", "Frau ") : t("Man ", "Mann ")) + (person % 5 + 1)};
            case NIGHT:
                return new String[]{"night", t("Night and reminder", "Nacht und Erinnerung"), (CoachSettings.nightOn() ? t("Night on", "Nacht-Analyse an")
                    : t("Night off", "Nacht-Analyse aus")) + " · " + (CoachSettings.reminderHour() == 0 ? t("no reminder", "keine Erinnerung")
                    : t("reminder at " + CoachSettings.reminderHour() + ":00", "Erinnerung um " + CoachSettings.reminderHour() + " Uhr"))};
            case LOOK:
                StringBuilder look = new StringBuilder();
                if (Features.amoledPatched()) look.append(Features.isEnabled(Features.AMOLED) ? t("Black", "Schwarz") : t("Dark grey", "Dunkelgrau"));
                if (Features.accentPatched()) look.append(look.length() == 0 ? "" : " · ").append(German.text(value(Features.ACCENT)));
                if (Features.boardColorsPatched()) look.append(look.length() == 0 ? "" : " · ").append(t("board: ", "Brett: "))
                    .append(German.text(value(Features.BOARD_COLORS)));
                return new String[]{"palette", t("Look", "Aussehen"), look.toString()};
            case PUZZLES:
                int[] counts = LichessPuzzles.downloadProgress() != null ? null : LichessPuzzles.counts(this::refresh);
                return new String[]{"puzzle", t("Lichess puzzles", "Lichess-Puzzles"), LichessPuzzles.downloadProgress() != null ? "Downloading…"
                    : counts == null ? "…" : counts[0] == 0 ? t("None loaded", "Keine geladen")
                    : t(String.format(Locale.ROOT, "%,d on this phone", counts[0]), String.format(Locale.GERMAN, "%,d auf dem Handy", counts[0]))};
            default:
                return null;
        }
    }
}
