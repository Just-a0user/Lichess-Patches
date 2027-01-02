package app.noam.extension.chesscom.settings;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.board.AppBoard;
import app.noam.extension.chesscom.arcade.ArcadePreview;
import app.noam.extension.chesscom.board.BoardColors;
import app.noam.extension.chesscom.discord.DiscordAuth;
import app.noam.extension.chesscom.discord.DiscordPresence;
import app.noam.extension.chesscom.discord.DiscordSettings;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.gamereview.ReviewChooser;
import app.noam.extension.chesscom.home.HomeLayout;
import app.noam.extension.chesscom.home.HomeTabs;
import app.noam.extension.chesscom.lichesspuzzle.LichessPuzzles;
import app.noam.extension.chesscom.logs.AppLog;
import app.noam.extension.chesscom.logs.LogsActivity;
import app.noam.extension.chesscom.patternmemory.Accuracies;
import app.noam.extension.chesscom.patternmemory.Backup;
import app.noam.extension.chesscom.patternmemory.CoachDialog;
import app.noam.extension.chesscom.patternmemory.CoachIcon;
import app.noam.extension.chesscom.patternmemory.CoachSettings;
import app.noam.extension.chesscom.patternmemory.CoachStore;
import app.noam.extension.chesscom.patternmemory.CoachStyle;
import app.noam.extension.chesscom.patternmemory.CoachUser;
import app.noam.extension.chesscom.patternmemory.CoachVoice;
import app.noam.extension.chesscom.patternmemory.DayReminder;
import app.noam.extension.chesscom.patternmemory.Overnight;
import app.noam.extension.chesscom.patternmemory.PatternMemoryScreen;
import app.noam.extension.chesscom.stockfish.Analysis;
import app.noam.extension.chesscom.stockfish.BridgeBenchmark;
import app.noam.extension.chesscom.stockfish.BridgeDiscovery;
import app.noam.extension.chesscom.stockfish.BridgeSettings;
import app.noam.extension.chesscom.stockfish.EngineTest;
import app.noam.extension.chesscom.stockfish.NetEngine;
import app.noam.extension.chesscom.theme.Accent;

/** What stands on each page of the settings. {@link SettingsScreen} is the window around it. */
abstract class SettingsPages extends SettingsViews {
    /** Where a wrong Brilliant mark is reported: the game, the move, and what chess.com says. */
    private static final String REPORT_BRILLIANT =
        "https://github.com/Just-a0user/Lichess-Patches/issues/new"
            + "?title=Wrong%20Brilliant%20mark&body=Game%3A%20%0AMove%3A%20%0AWhat%20chess.com%20says%3A%20%0A";
    private static final int[] CLASS_BITS = {CoachSettings.BULLET, CoachSettings.BLITZ, CoachSettings.RAPID, CoachSettings.DAILY};
    private static final String[] CLASS_NAMES = {"Bullet", "Blitz", "Rapid", "Daily"};
    private static final String[] CLASS_ICONS = {"bolt", "flame", "timer", "calendar"};
    private static final long POLL_MS = 500;

    /** The page's content; the host shows it. */
    LinearLayout list;
    /** Something the computer is being asked; a second question waits until it is answered. */
    private boolean asking;
    private Runnable poll;

    SettingsPages(Context base) {
        super(base);
    }

    /** Builds the page anew, where it stands. */
    abstract void render();

    abstract void open(String page);

    /** A short word at the bottom of the screen. */
    abstract void message(String text);

    abstract void restartNeeded();

    /** The activity the screen is in; null once it is gone. */
    abstract Activity activity();

    /** False once the screen has closed: a worker may outlive it. */
    abstract boolean alive();

    /** The search only reads the pages, so nothing may start while it does. */
    abstract boolean reading();

    abstract void browse(String url);

    final void renderPage(String page) {
        if (poll != null) list.removeCallbacks(poll);
        switch (page) {
            case Features.PAGE_HOME: home(); break;
            case Features.PAGE_TABS: tabs(); break;
            case Features.PAGE_BOARD_COLORS: boardColors(); break;
            case Features.PAGE_ARCADE: arcade(); break;
            case Features.PAGE_ACCENT: accent(); break;
            case Features.PAGE_STOCKFISH: stockfish(); break;
            case Features.PAGE_PUZZLES: puzzles(); break;
            case Features.PAGE_GAME_REVIEW: gameReview(); break;
            case Features.PAGE_COMPUTER_REVIEW: computerReview(); break;
            case Features.PAGE_NETWORK_SCAN: networkScan(); break;
            case Features.PAGE_GREAT_MOVES: greatMoves(); break;
            case Features.PAGE_PATTERN_MEMORY: coach(); break;
            case Features.PAGE_COACH_GAMES: coachGames(); break;
            case Features.PAGE_COACH_ENGINE: coachEngine(); break;
            case Features.PAGE_COACH_NIGHT: coachNight(); break;
            case Features.PAGE_COACH_PUZZLES: coachPuzzles(); break;
            case Features.PAGE_COACH_REPORT: coachReport(); break;
            case Features.PAGE_DISCORD: discord(); break;
            case Features.PAGE_LOGS: logs(); break;
            default: break;
        }
    }

    static String title(String page) {
        if (page == null) return "Sigma Patches";
        switch (page) {
            case Features.PAGE_HOME: return "Home screen";
            case Features.PAGE_TABS: return "Bottom bar";
            case Features.PAGE_BOARD_COLORS: return "Board colors";
            case Features.PAGE_ARCADE: return "Arcade animations";
            case Features.PAGE_ACCENT: return "Accent color";
            case Features.PAGE_STOCKFISH: return "Stockfish analysis";
            case Features.PAGE_PUZZLES: return "Lichess Puzzles";
            case Features.PAGE_GAME_REVIEW: return "Game Review";
            case Features.PAGE_COMPUTER_REVIEW: return "Your computer";
            case Features.PAGE_NETWORK_SCAN: return "Find the computer";
            case Features.PAGE_GREAT_MOVES: return "Great and Brilliant moves";
            case Features.PAGE_PATTERN_MEMORY: return "Coach";
            case Features.PAGE_COACH_GAMES: return "Welche Partien";
            case Features.PAGE_COACH_ENGINE: return "Engine und Tiefe";
            case Features.PAGE_COACH_NIGHT: return "Nacht-Analyse";
            case Features.PAGE_COACH_PUZZLES: return "Puzzles und Stimme";
            case Features.PAGE_COACH_REPORT: return "Bericht";
            case Features.PAGE_DISCORD: return "Discord Rich Presence";
            case Features.PAGE_LOGS: return "App logs";
            default: return "Sigma Patches";
        }
    }

    /** What a feature is set to now, for its row; null when there is nothing to say beyond on and off. */
    static String value(String feature) {
        switch (feature) {
            case Features.PATTERN_MEMORY:
                int stored = CoachSettings.storedGames();
                return stored == 0 ? null : t(stored == 1 ? "1 game analysed" : stored + " games analysed", games(stored) + " analysiert");
            case Features.GAME_REVIEW:
                return reviewerName(ReviewChooser.favourite());
            case Features.STOCKFISH:
                int lines = Analysis.lines();
                return t(lines == 1 ? "1 line" : lines + " lines", lines == 1 ? "1 Linie" : lines + " Linien") + " · "
                    + German.text("Depth") + " " + Analysis.DEPTHS[Analysis.depthIndex()];
            case Features.COMPUTER_REVIEW:
                return BridgeSettings.configured() ? BridgeSettings.address() : "Not set up yet";
            case Features.BOARD_COLORS:
                return presetName(BoardColors.PRESETS, 1, BoardColors.dark(), BoardColors.light());
            case Features.ACCENT:
                return presetName(Accent.PRESETS, 1, Accent.color(), 0);
            case Features.CUSTOM_HOME:
                int hidden = HomeLayout.hiddenTiles().size() + HomeLayout.hiddenSections().size();
                return hidden == 0 ? "Everything is shown" : t(hidden + " hidden", hidden + " ausgeblendet");
            case Features.CUSTOM_TABS:
                StringBuilder tabs = new StringBuilder();
                for (String tab : HomeTabs.shownTabs()) tabs.append(tabs.length() == 0 ? "" : ", ").append(German.text(tabTitle(tab)));
                return tabs.length() == 0 ? "Only Home and More" : tabs.toString();
            case Features.LICHESS_PUZZLES:
                return t("Your rating: ", "Deine Wertung: ") + LichessPuzzles.ratingText();
            default:
                return null;
        }
    }

    private static String presetName(String[][] presets, int at, int color, int second) {
        for (String[] preset : presets) {
            if (Color.parseColor(preset[at]) != (color | 0xFF000000)) continue;
            if (preset.length <= at + 1 || Color.parseColor(preset[at + 1]) == (second | 0xFF000000)) return preset[0];
        }
        return presets == Accent.PRESETS ? hex(color) : "Your own";
    }

    static String games(int count) {
        return count == 1 ? "1 Partie" : count + " Partien";
    }

    // Look

    private void home() {
        list.addView(header("Tiles"));
        LinearLayout tiles = card();
        list.addView(tiles, cardParams());
        List<String> order = HomeLayout.tileOrder();
        Set<String> hidden = HomeLayout.hiddenTiles();
        for (int i = 0; i < order.size(); i++) {
            String id = order.get(i);
            int index = i;
            add(tiles, reorderRow(HomeLayout.tileTitle(id), !hidden.contains(id),
                checked -> {
                    HomeLayout.setTileHidden(id, !checked);
                    restartNeeded();
                },
                index > 0 ? () -> moveTile(order, index, -1) : null,
                index < order.size() - 1 ? () -> moveTile(order, index, 1) : null));
        }
        list.addView(header("Sections"));
        LinearLayout sections = card();
        list.addView(sections, cardParams());
        Set<String> hiddenSections = HomeLayout.hiddenSections();
        for (int i = 0; i < HomeLayout.SECTIONS.length; i++) {
            String id = HomeLayout.SECTIONS[i];
            add(sections, switchRow(HomeLayout.SECTION_TITLES[i], null, !hiddenSections.contains(id), checked -> {
                HomeLayout.setSectionHidden(id, !checked);
                restartNeeded();
            }));
        }
        list.addView(caption("Your changes show after a restart of the app."));
    }

    private void moveTile(List<String> order, int index, int delta) {
        List<String> moved = new ArrayList<>(order);
        String id = moved.remove(index);
        moved.add(index + delta, id);
        HomeLayout.setTileOrder(moved);
        render();
        restartNeeded();
    }

    private void tabs() {
        list.addView(header("Between Home and More"));
        LinearLayout tabs = card();
        list.addView(tabs, cardParams());
        List<String> order = HomeTabs.order();
        List<String> shown = HomeTabs.shownTabs();
        for (int i = 0; i < order.size(); i++) {
            String name = order.get(i);
            int index = i;
            add(tabs, reorderRow(tabTitle(name), shown.contains(name),
                checked -> toggleTab(name, checked),
                index > 0 ? () -> moveTab(order, index, -1) : null,
                index < order.size() - 1 ? () -> moveTab(order, index, 1) : null));
        }
        list.addView(caption(t("Up to " + HomeTabs.MAX_MIDDLE_TABS + " tabs. The new bar shows after a restart.",
            "Höchstens " + HomeTabs.MAX_MIDDLE_TABS + " Tabs. Die neue Leiste siehst du nach einem Neustart der App.")));
    }

    static String tabTitle(String name) {
        int index = Arrays.asList(HomeTabs.TABS).indexOf(name);
        return index < 0 ? name : HomeTabs.TAB_TITLES[index];
    }

    private void toggleTab(String name, boolean checked) {
        List<String> order = HomeTabs.order();
        List<String> shown = new ArrayList<>(HomeTabs.shownTabs());
        if (checked && !shown.contains(name)) {
            if (shown.size() >= HomeTabs.MAX_MIDDLE_TABS) {
                message(t("Up to " + HomeTabs.MAX_MIDDLE_TABS + " tabs. Switch another one off first.",
                    "Höchstens " + HomeTabs.MAX_MIDDLE_TABS + " Tabs. Schalte erst einen anderen aus."));
                render();
                return;
            }
            shown.add(name);
        } else if (!checked) {
            shown.remove(name);
        }
        saveTabs(order, shown);
        restartNeeded();
    }

    private void moveTab(List<String> order, int index, int delta) {
        List<String> moved = new ArrayList<>(order);
        String name = moved.remove(index);
        moved.add(index + delta, name);
        saveTabs(moved, HomeTabs.shownTabs());
        render();
        restartNeeded();
    }

    /** Shown tabs follow the order of the full list. */
    private void saveTabs(List<String> order, List<String> shown) {
        List<String> ordered = new ArrayList<>();
        for (String name : order) if (shown.contains(name)) ordered.add(name);
        HomeTabs.save(order, ordered);
    }

    private void boardColors() {
        int dark = BoardColors.dark(), light = BoardColors.light();
        LinearLayout preview = card();
        preview.setPadding(dp(12), dp(12), dp(12), dp(12));
        preview.addView(boardPreview(dark, light), wide());
        list.addView(preview, cardParams(8));

        list.addView(header("chess.com colors"));
        list.addView(boardGrid(), cardParams());

        list.addView(header("Your own"));
        LinearLayout custom = card();
        list.addView(custom, cardParams());
        add(custom, colorRow("Light squares", light, () -> pickColor("Light squares", light,
            color -> BoardColors.set(BoardColors.dark(), color))));
        add(custom, colorRow("Dark squares", dark, () -> pickColor("Dark squares", dark,
            color -> BoardColors.set(color, BoardColors.light()))));
        list.addView(caption("Every board uses these colours while Board colors is on."));
    }

    final View boardGrid() {
        int dark = BoardColors.dark(), light = BoardColors.light();
        List<View> presets = new ArrayList<>();
        for (String[] preset : BoardColors.PRESETS) {
            int presetDark = Color.parseColor(preset[1]), presetLight = Color.parseColor(preset[2]);
            boolean selected = presetDark == dark && presetLight == light;
            presets.add(choice(miniBoard(presetDark, presetLight, selected), 56, preset[0], selected, () -> {
                BoardColors.set(presetDark, presetLight);
                render();
            }));
        }
        return grid(4, presets);
    }

    private void pickColor(String title, int color, ColorPicker.Listener save) {
        ColorPicker.show(activity(), German.text(title), color, picked -> {
            save.onColor(picked);
            render();
        });
    }

    private void arcade() {
        LinearLayout preview = card();
        preview.setPadding(dp(12), dp(12), dp(12), dp(12));
        preview.addView(new ArcadePreview(this), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(156)));
        list.addView(preview, cardParams(8));
        list.addView(caption("The effects are chess.com's own Arcade images from its website."));
    }

    private void accent() {
        int chosen = Accent.color();
        LinearLayout preview = card();
        preview.setPadding(dp(16), dp(16), dp(16), dp(16));
        preview.addView(accentPreview(chosen));
        list.addView(preview, cardParams(8));

        list.addView(header("Colors"));
        list.addView(accentGrid(), cardParams());

        list.addView(header("Your own"));
        LinearLayout custom = card();
        list.addView(custom, cardParams());
        add(custom, colorRow("Accent color", chosen, () -> pickColor("Accent color", chosen, this::setAccent)));
        list.addView(caption(Features.isEnabled(Features.ACCENT)
            ? "chess.com's green becomes this colour after a restart of the app."
            : "Accent color is switched off on the main page. Switch it on there to see this colour."));
    }

    final View accentGrid() {
        int chosen = Accent.color();
        List<View> presets = new ArrayList<>();
        for (String[] preset : Accent.PRESETS) {
            int color = Color.parseColor(preset[1]);
            boolean selected = (color | 0xFF000000) == (chosen | 0xFF000000);
            presets.add(choice(dot(color, selected), 48, preset[0], selected, () -> {
                setAccent(color);
                render();
            }));
        }
        return grid(5, presets);
    }

    private void setAccent(int color) {
        if (color == Accent.color()) return;
        Accent.setColor(color);
        restartNeeded();
    }

    /** What the accent looks like: a chess.com button, a switch, a link and the shades. */
    private View accentPreview(int color) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView button = bold("Play", 17, CoachStyle.contrast(color));
        button.setGravity(Gravity.CENTER);
        button.setBackground(CoachStyle.button(color | 0xFF000000, dp(10), dp(4)));
        button.setPadding(dp(28), dp(10), dp(28), dp(14));
        row.addView(button);

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.END);
        Switch sample = new Switch(this);
        CoachStyle.style(sample, new CoachStyle.Look(look, color), getResources().getDisplayMetrics().density);
        sample.setChecked(true);
        silent(sample);
        side.addView(sample, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView link = bold("Best move", 15, color | 0xFF000000);
        link.setPadding(0, dp(6), 0, 0);
        side.addView(link, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(side, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        column.addView(row);

        LinearLayout strip = new LinearLayout(this);
        strip.setBackground(CoachStyle.fill(0, dp(8)));
        strip.setClipToOutline(true);
        for (int shade : Accent.ladder(color)) {
            View swatch = new View(this);
            swatch.setBackgroundColor(shade);
            strip.addView(swatch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        LinearLayout.LayoutParams stripParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(20));
        stripParams.topMargin = dp(16);
        column.addView(strip, stripParams);
        return column;
    }

    // Analysis

    private void stockfish() {
        list.addView(header("Show"));
        LinearLayout show = card();
        list.addView(show, cardParams());
        add(show, switchRow("Best-move arrows", "Blue arrows for Stockfish's best lines.", Analysis.arrows(), Analysis::setArrows));
        add(show, switchRow("Eval bar", "Who's better, and by how much, on the board's left edge.", Analysis.bar(), Analysis::setBar));

        list.addView(header("Lines"));
        list.addView(segments(new String[]{"1", "2", "3"}, Analysis.lines() - 1, index -> Analysis.setLines(index + 1)), cardParams());

        list.addView(header("Depth"));
        String[] depths = new String[Analysis.DEPTHS.length];
        for (int i = 0; i < depths.length; i++) depths[i] = German.text(Analysis.DEPTH_NAMES[i]) + " (" + Analysis.DEPTHS[i] + ")";
        list.addView(segments(depths, Analysis.depthIndex(), Analysis::setDepthIndex), cardParams());
        list.addView(caption("Never during a game or in puzzles; deeper takes longer."));
    }

    private void gameReview() {
        list.addView(header("Your favourite reviewer"));
        reviewerChoice();
        list.addView(caption(t("Game Review asks before each game, and you can pick any of them. In an open review, \"Reviewer\" at the "
            + "bottom changes it.", "Vor jeder Analyse wirst du gefragt und kannst jeden wählen. In einer offenen Analyse wechselst du "
            + "unten mit „Wechseln“.")));
        // Local Stockfish needs the engine, which comes with the Stockfish analysis patch.
        if (Features.stockfishPatched()) {
            reviewDepthChoice();
            list.addView(header("Engines at once"));
            list.addView(segments(new String[]{"Auto", "1", "2", "3", "4"}, GameReview.reviewEnginesSetting(),
                GameReview::setReviewEngines), cardParams());
            list.addView(caption(t("More engines finish sooner but use more memory. Auto runs " + GameReview.reviewEngines(this) + " here.",
                "Mehrere sind schneller fertig, brauchen aber mehr Speicher. Auto nimmt hier "
                    + GameReview.reviewEngines(this) + ".")));
        }
        lichessMethodChoice();

        list.addView(header("Saved reviews"));
        int saved = GameReview.savedReviews();
        if (saved > 0) {
            LinearLayout reviews = card();
            list.addView(reviews, cardParams());
            add(reviews, actionRow("Delete saved reviews", t(saved == 1 ? "1 game" : saved + " games", games(saved)), () ->
                confirm("Delete saved reviews?", "They are worked out again when you open the game.", "Delete", () -> {
                    GameReview.deleteSavedReviews();
                    render();
                })));
        }
        list.addView(caption("Reviews are saved on this phone and open straight away next time."));
    }

    static String reviewerName(String id) {
        for (ReviewChooser.Option option : ReviewChooser.options()) if (option.id.equals(id)) return option.title;
        return "No favourite";
    }

    /** The reviewer on top of the question before each review; all of them can be picked there. */
    final void reviewerChoice() {
        String favourite = ReviewChooser.favourite();
        List<ReviewChooser.Option> options = new ArrayList<>(ReviewChooser.options());
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        list.addView(box, cardParams());
        reviewer(box, "", "question", "No favourite", "The recommended one is on top.", null, favourite);
        for (ReviewChooser.Option option : options) {
            reviewer(box, option.id, option.icon, option.title, option.detail, option.recommended ? "Recommended" : null, favourite);
        }
    }

    private void reviewer(LinearLayout box, String id, String icon, String title, String detail, String badge, String favourite) {
        LinearLayout row = CoachDialog.optionRow(this, look, icon, German.text(title), German.text(detail),
            badge == null ? null : German.text(badge), id.equals(favourite));
        row.setTag(new Entry(German.text(title), German.text(detail)));
        row.setOnClickListener(view -> {
            ReviewChooser.setFavourite(id);
            render();
        });
        box.addView(row, wide(box.getChildCount() == 0 ? 0 : 8));
    }

    final void lichessMethodChoice() {
        list.addView(header("Analyze with Lichess"));
        boolean board = GameReview.LICHESS_BOARD.equals(GameReview.lichessMethod());
        list.addView(segments(new String[]{"Lichess's servers", "Analysis board"}, board ? 1 : 0, index -> {
            GameReview.setLichessMethod(index == 1 ? GameReview.LICHESS_BOARD : GameReview.LICHESS_SERVERS);
            render();
        }), cardParams());
        list.addView(caption(board ? "Opens on Lichess's analysis board; no account needed."
            : "Lichess analyses for your account; 40 a day. Log in once."));
    }

    /** How hard Local Stockfish looks: each depth is a budget Lichess's own servers use. */
    final void reviewDepthChoice() {
        list.addView(header("How thorough on this phone"));
        TextView meaning = caption("");
        String[] meanings = {
            "The quickest: 100,000 positions a move.",
            "300,000 positions a move, as Lichess's own automatic analysis.",
            "1,000,000 positions a move, what Lichess spends when you ask it to analyse. About three times as long as Standard.",
            "5,000,000 positions a move, the most. About five times as long as Deep.",
        };
        list.addView(segments(GameReview.REVIEW_DEPTH_NAMES, GameReview.reviewDepthIndex(), index -> {
            GameReview.setReviewDepthIndex(index);
            meaning.setText(German.text(meanings[index]));
        }), cardParams());
        meaning.setText(German.text(meanings[GameReview.reviewDepthIndex()]));
        list.addView(meaning);
    }

    /** Great and Brilliant marks: the switch that asks for Great, and the brilliant moves reviews found. */
    private void greatMoves() {
        list.addView(header("Marks"));
        if (Features.stockfishPatched() || GameReview.computerReview()) {
            LinearLayout marks = card();
            list.addView(marks, cardParams());
            add(marks, switchRow("Great and Tricky moves", "\"!\" for the only good move, \"!?\" for one with a single good reply.", GameReview.greatMoves(),
                GameReview::setGreatMoves));
            list.addView(caption("Brilliant is marked either way; Great and Tricky need a second line."));
        } else {
            list.addView(caption("Needs Local Stockfish or Stockfish on your computer."));
        }
        if (!GameReview.marksMoves()) return;

        // What chess.com sells as Insights is counted on its own servers; these are the brilliant
        // moves the reviews on this phone actually found.
        GameReview.Brilliants brilliants = GameReview.savedBrilliants();
        list.addView(header("Brilliant moves"));
        if (brilliants.games > 0) {
            LinearLayout found = card();
            list.addView(found, cardParams());
            int count = brilliants.moves.size();
            add(found, infoRow("star", "Found by your reviews", t((count == 1 ? "1 move" : count + " moves") + " in "
                + (brilliants.games == 1 ? "1 game" : brilliants.games + " games"),
                (count == 1 ? "1 Zug" : count + " Züge") + " in " + games(brilliants.games))));
            int shown = Math.min(count, 20);
            for (int i = 0; i < shown; i++) {
                GameReview.Brilliants.Move move = brilliants.moves.get(i);
                add(found, move.url != null ? pageRow(move.label, move.game, () -> browse(move.url)) : infoRow(move.label, move.game));
            }
            if (count > shown) list.addView(caption(t("And " + (count - shown) + " more.", "Und " + (count - shown) + " weitere.")));
        }
        list.addView(caption(brilliants.games > 0 ? "Read from the reviews saved on this phone."
            : "None yet: a reviewed game can show one here."));
        LinearLayout report = card();
        list.addView(report, cardParams(8));
        add(report, pageRow("bug", "Report a wrong mark", "Opens a GitHub issue with the game and the move.", () -> browse(REPORT_BRILLIANT)));
    }

    // The computer

    /** Stockfish on the computer: sf-bridge's address and token, its own depth and threads, a test and a benchmark. */
    private void computerReview() {
        list.addView(header("Connection"));
        String host = BridgeSettings.host(), token = BridgeSettings.token();
        LinearLayout rows = card();
        list.addView(rows, cardParams());
        add(rows, pageRow("computer", "Computer address", host.isEmpty() ? "Not set" : BridgeSettings.address(), this::askAddress));
        add(rows, pageRow("shield", "Token", token.isEmpty() ? "Not set" : "…" + token.substring(Math.max(0, token.length() - 4)),
            this::askToken));
        if (GameReview.networkScan()) {
            add(rows, pageRow("network", "Find the computer", "Looks for sf-bridge on your Wi-Fi.",
                () -> open(Features.PAGE_NETWORK_SCAN)));
        }
        LinearLayout tests = card();
        list.addView(tests, cardParams(8));
        add(tests, actionRow("Test the connection", "Asks the computer's Stockfish to say hello.", this::testBridge));
        add(tests, actionRow("Benchmark your computer", "Times the four depths on the computer.", this::benchmark));

        list.addView(header("How thorough on the computer"));
        list.addView(segments(GameReview.REVIEW_DEPTH_NAMES, GameReview.computerDepthIndex(), GameReview::setComputerDepthIndex),
            cardParams());
        list.addView(caption("A phone budget is seconds here; Standard or Deep is enough."));

        int[] threads = {0, 2, 4, 6, 8, 12};
        int selected = 0;
        for (int i = 1; i < threads.length; i++) if (threads[i] == BridgeSettings.threads()) selected = i;
        list.addView(header("Threads"));
        list.addView(segments(new String[]{"Auto", "2", "4", "6", "8", "12"}, selected,
            index -> BridgeSettings.setThreads(threads[index])), cardParams());
        list.addView(caption("Auto uses every core the computer has, 32 MB of hash each."));
    }

    /** Find the computer on the network: sweeps this Wi-Fi and keeps the addresses that answered. */
    private void networkScan() {
        String host = BridgeSettings.host();
        list.addView(header("This network"));
        LinearLayout rows = card();
        list.addView(rows, cardParams());
        add(rows, infoRow("computer", "Computer address", host.isEmpty() ? "Not set" : BridgeSettings.address()));
        int port = BridgeSettings.port();
        add(rows, actionRow("search", "Find on the network", t("Asks every device on this Wi-Fi on port " + port + ".",
            "Fragt jedes Gerät in diesem WLAN auf Port " + port + "."), this::findBridge));
        int saved = BridgeSettings.saved().size();
        add(rows, pageRow("list", "Saved addresses", saved == 0 ? "None yet: saved after a review connects."
            : t(saved == 1 ? "1 address" : saved + " addresses", saved == 1 ? "1 Adresse" : saved + " Adressen"), this::showSaved));
        add(rows, switchRow("restart", "Find the computer automatically", "When no address answers, a review sweeps the Wi-Fi once.",
            BridgeSettings.autoScan(), BridgeSettings::setAutoScan));
        list.addView(caption("Your router can give the computer a new address. Searching again finds it."));
    }

    private void askAddress() {
        String host = BridgeSettings.host();
        CoachDialog dialog = CoachDialog.of(activity(), German.text("Computer address"));
        if (dialog == null) return;
        dialog.message(German.text("sf-bridge shows it when it starts on your computer."))
            .field(host.isEmpty() ? "" : BridgeSettings.address(), "192.168.1.10:7892", false, German.text("Save"), typed -> {
                BridgeSettings.setHost(typed);
                render();
                return null;
            }).other(German.text("Cancel"), null).open();
    }

    private void askToken() {
        CoachDialog dialog = CoachDialog.of(activity(), "Token");
        if (dialog == null) return;
        dialog.message(German.text("sf-bridge shows it when it starts on your computer."))
            .field(BridgeSettings.token(), German.text("the token sf-bridge printed"), false, German.text("Save"), typed -> {
                BridgeSettings.setToken(typed);
                render();
                return null;
            }).other(German.text("Cancel"), null).open();
    }

    /** Saved addresses, to pick one from or to throw away. */
    private void showSaved() {
        List<String> saved = BridgeSettings.saved();
        CoachDialog dialog = CoachDialog.of(activity(), German.text("Saved addresses"));
        if (dialog == null) return;
        if (saved.isEmpty()) {
            dialog.message(German.text("An address is saved once a review has connected through it."))
                .main("OK", null).open();
            return;
        }
        for (String address : saved) dialog.choice("computer", address, null, null, () -> {
            BridgeSettings.use(address);
            render();
            message(t("Address set to " + address, "Adresse ist jetzt " + address));
        });
        dialog.other(German.text("Forget all"), () -> {
            BridgeSettings.forgetAll();
            render();
        }).open();
    }

    private interface Work {
        /** Runs on a worker; what it returns runs on the main thread. */
        Runnable run() throws Exception;
    }

    /** Asks the computer from a worker thread, one question at a time, with a wait on screen that can be stopped. */
    private void ask(String title, Work work) {
        if (asking) return;
        boolean[] stopped = {false};
        CoachDialog wait = CoachDialog.loading(activity(), German.text(title), German.text("This can take a moment."),
            German.text("Cancel"), () -> stopped[0] = true);
        if (wait == null) return;
        asking = true;
        new Thread(() -> {
            Runnable then;
            try {
                then = work.run();
            } catch (Throwable failure) {
                String why = failure.getMessage() == null ? failure.toString() : failure.getMessage();
                then = () -> say(title, German.problem(why));
            }
            Runnable result = then;
            list.post(() -> {
                asking = false;
                wait.dismiss();
                if (alive() && !stopped[0]) result.run();
            });
        }, "MorpheBridgeAsk").start();
    }

    private void say(String title, String text) {
        CoachDialog dialog = CoachDialog.of(activity(), German.text(title));
        if (dialog != null) dialog.message(text).main("OK", null).open();
    }

    final void confirm(String title, String text, String yes, Runnable then) {
        CoachDialog dialog = CoachDialog.of(activity(), German.text(title));
        if (dialog != null) dialog.message(German.text(text)).main(German.text(yes), then).other(German.text("Cancel"), null).open();
    }

    /** Sweeps the phone's own subnet for sf-bridge, so the address never has to be read off the computer. */
    private void findBridge() {
        int port = BridgeSettings.port();
        ask("Find on the network", () -> {
            BridgeDiscovery.Result found = BridgeDiscovery.find(port);
            return () -> showFound(found, port);
        });
    }

    private void showFound(BridgeDiscovery.Result result, int port) {
        if (result.devices.isEmpty()) {
            say("No sf-bridge found", t("None of the " + result.scanned + " addresses of this network answered on port " + port
                    + ".\n\nThis phone and your computer have to be on the same Wi-Fi. Guest networks often keep devices apart, "
                    + "and Windows blocks sf-bridge on a network it calls public.",
                "Keine der " + result.scanned + " Adressen in diesem Netzwerk hat auf Port " + port
                    + " geantwortet.\n\nHandy und Computer müssen im selben WLAN sein. In Gäste-Netzen sehen sich die Geräte oft "
                    + "nicht, und Windows blockiert sf-bridge in einem Netzwerk, das es öffentlich nennt."));
            return;
        }
        if (result.devices.size() == 1) {
            useBridge(result.devices.get(0));
            return;
        }
        CoachDialog dialog = CoachDialog.of(activity(), German.text("sf-bridge on this network"));
        if (dialog == null) return;
        for (BridgeDiscovery.Device device : result.devices) {
            dialog.choice("computer", device.label().replace(" cores", t(" cores", " Kerne")), null, null, () -> useBridge(device));
        }
        dialog.other(German.text("Cancel"), null).open();
    }

    private void useBridge(BridgeDiscovery.Device device) {
        BridgeSettings.setPort(device.port);
        BridgeSettings.setHost(device.host);
        BridgeSettings.remember(device.host, device.port);
        render();
        message(t("Address set to ", "Adresse ist jetzt ") + device.host + ":" + device.port);
    }

    private void testBridge() {
        ask("Test the connection", () -> {
            String problem = NetEngine.ping();
            return () -> say("Test the connection", problem == null
                ? German.text("The computer answered: its Stockfish is ready.") : German.problem(problem));
        });
    }

    /** Times the computer on the review's four budgets; the start is measured apart, a review pays it once. */
    private void benchmark() {
        ask("Benchmark your computer", () -> {
            BridgeBenchmark.Report report = BridgeBenchmark.run();
            return () -> say("Benchmark your computer", benchmarkText(report));
        });
    }

    private static String benchmarkText(BridgeBenchmark.Report report) {
        Locale locale = German.on() ? Locale.GERMAN : Locale.ROOT;
        StringBuilder text = new StringBuilder(String.format(locale, t("Start: %.2f s, once for a whole review\n%d threads, %d MB hash\n",
            "Start: %.2f s, einmal pro Analyse\n%d Threads, %d MB Hash\n"), report.startupMillis / 1000f, report.threads, report.hashMb));
        for (int i = 0; i < BridgeBenchmark.BUDGETS.length; i++) {
            text.append(String.format(locale, t("\n%s: %.2f s a move", "\n%s: %.2f s pro Zug"),
                German.text(i < GameReview.REVIEW_DEPTH_NAMES.length ? GameReview.REVIEW_DEPTH_NAMES[i] : String.valueOf(i + 1)),
                report.millis[i] / 1000f));
        }
        return text.toString();
    }

    // The coach. Its pages are German on every phone, as the coach itself.

    /** The coach on top of the list: what most people come for, one tap away. */
    final void coachCard(LinearLayout into) {
        LinearLayout card = card();
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        into.addView(card, cardParams(8));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams icon = new LinearLayout.LayoutParams(dp(32), dp(32));
        icon.setMarginEnd(dp(14));
        head.addView(CoachIcon.view(this, "coach", look.accentText), icon);
        int stored = CoachSettings.storedGames();
        head.addView(texts("Dein Coach", Overnight.isRunning() ? Overnight.status : stored == 0
            ? "Findet die Fehler, die du immer wieder machst." : games(stored) + " analysiert", look.text),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(head);
        card.addView(raised("Öffnen", true, () -> PatternMemoryScreen.show(activity())), wide(14));
        TextView puzzles = raised("Fehler-Puzzles", false, () -> PatternMemoryScreen.puzzles(activity(), null));
        CoachStyle.fitLine(puzzles, 11, 15);
        if (CoachSettings.nightOn() || Overnight.isRunning()) {
            TextView night = raised("Nacht-Analyse", false, () -> Overnight.open(activity()));
            CoachStyle.fitLine(night, 11, 15);
            card.addView(pair(puzzles, night), wide(8));
        } else {
            card.addView(puzzles, wide(8));
        }
    }

    private void coach() {
        if (!reading()) CoachUser.refresh(this);
        int stored = CoachSettings.storedGames();
        // From the coach's own gear it is open already.
        if (!app.noam.extension.chesscom.patternmemory.ReportScreen.isOpen()) coachCard(list);

        list.addView(header("Einstellungen"));
        LinearLayout main = card();
        list.addView(main, cardParams());
        String user = CoachSettings.username();
        add(main, pageRow("person", "Dein Chess.com-Name", user.isEmpty() ? "Nicht gefunden, bitte eintippen"
            : CoachSettings.typedName().isEmpty() ? user + " (automatisch)" : user, this::askCoachName));
        add(main, switchRow("restart", "Nach neuen Partien schauen", "Beim Öffnen sucht der Coach sie. Analysiert wird erst, wenn du es ihm sagst.",
            CoachSettings.autoAnalyze(), CoachSettings::setAutoAnalyze));
        add(main, pageRow("board", title(Features.PAGE_COACH_GAMES), classNames() + " · " + CoachSettings.gameCount() + " auf einmal",
            () -> open(Features.PAGE_COACH_GAMES)));
        String[] engines = {"Auto", "Handy", "Computer"};
        add(main, pageRow("chip", title(Features.PAGE_COACH_ENGINE), engines[CoachSettings.engine()] + " · Tiefe " + CoachSettings.depth(),
            () -> open(Features.PAGE_COACH_ENGINE)));
        add(main, pageRow("night", title(Features.PAGE_COACH_NIGHT), !CoachSettings.nightOn() ? "Aus"
            : "Tiefe " + CoachSettings.nightDepth() + (CoachSettings.nightChargingOnly() ? " · nur am Ladekabel" : ""),
            () -> open(Features.PAGE_COACH_NIGHT)));
        add(main, pageRow("puzzle", title(Features.PAGE_COACH_PUZZLES), CoachSettings.puzzleCount() + " pro Runde · Stimme "
            + (CoachSettings.voice() ? "an" : "aus") + " · Erinnerung " + (CoachSettings.reminderHour() == 0 ? "aus"
            : CoachSettings.reminderHour() + " Uhr"), () -> open(Features.PAGE_COACH_PUZZLES)));
        String[] trainers = {"alles", "Eröffnungen", "Fehler"};
        add(main, pageRow("chart", title(Features.PAGE_COACH_REPORT), CoachSettings.patternCount() + " Fehlermuster · Trainer: "
            + trainers[CoachSettings.trainer()], () -> open(Features.PAGE_COACH_REPORT)));

        list.addView(header("In der App"));
        LinearLayout app = card();
        list.addView(app, cardParams());
        add(app, switchRow("Fazit nach der Partie", "Nach einer Partie analysiert der Coach sie kurz und bietet dir dein Fazit an.",
            CoachSettings.afterGame(), CoachSettings::setAfterGame));
        add(app, switchRow("Warum? in der Partieanalyse",
            "Ein Knopf unten in der Leiste liest die Erklärung zum Zug vor. Sie steht in der Sprechblase von Chess.com.",
            CoachSettings.reviewButton(), CoachSettings::setReviewButton));
        add(app, switchRow("Genauigkeit im Spielverlauf", "Von Stockfish, wo Chess.com keinen eigenen Wert hat.",
            CoachSettings.historyAccuracy(), CoachSettings::setHistoryAccuracy));
        add(app, switchRow("Brett von Chess.com", "Der Coach spielt auf dem echten Brett. Klappt das nicht, nimmt er sein eigenes.",
            AppBoard.wanted(), AppBoard::setWanted));
        add(app, actionRow("Genauigkeit fehlt? Diagnose kopieren", "Öffne erst die Startseite, dann tipp hier. Ohne Namen und Partien.",
            () -> {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(ClipData.newPlainText("Coach", Accuracies.diagnosis()));
                message("Kopiert. Schick den Text an den Entwickler.");
            }));

        list.addView(header("Akku und Daten"));
        LinearLayout saving = card();
        list.addView(saving, cardParams());
        add(saving, switchRow("wifi", "Nur im WLAN", "Das Fazit nach der Partie gibt es nur im WLAN.",
            CoachSettings.wifiOnly(), CoachSettings::setWifiOnly));
        add(saving, switchRow("battery", "Nur beim Laden", "Das Fazit nach der Partie gibt es nur, wenn das Handy lädt.",
            CoachSettings.chargingOnly(), CoachSettings::setChargingOnly));
        if (stored > 0) {
            add(saving, actionRow("delete", "Analysierte Partien löschen", games(stored), () ->
                confirm("Alle Analysen löschen?", "Der Coach muss die Partien dann neu berechnen.", "Löschen", () -> {
                    CoachStore.clear(this);
                    render();
                })));
        }
        list.addView(header("Sicherung"));
        LinearLayout backup = card();
        list.addView(backup, cardParams());
        add(backup, actionRow("save", "Exportieren", "Coach-Einstellungen, Übungsstand und "
            + (stored == 1 ? "1 analysierte Partie" : stored + " analysierte Partien") + " in eine Datei",
            () -> Backup.exportFrom(activity())));
        add(backup, actionRow("load", "Importieren", "Partien nur, wenn sie von " + (user.isEmpty() ? "dir" : user)
            + " sind; die tiefere Analyse gewinnt", () -> Backup.importTo(activity())));
        list.addView(caption("Nur fertige Partien. Sie kommen von der öffentlichen Chess.com-Schnittstelle, gesendet "
            + "wird nur dein Name. Die Analyse läuft auf dem Handy oder deinem Computer."));
    }

    /** "Blitz, Rapid", the time controls the coach looks at. */
    static String classNames() {
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < CLASS_BITS.length; i++) {
            if ((CoachSettings.timeClasses() & CLASS_BITS[i]) == 0) continue;
            names.append(names.length() == 0 ? "" : ", ").append(German.text(CLASS_NAMES[i]));
        }
        return names.length() == 0 ? t("No games", "Keine Partien") : names.toString();
    }

    private void askCoachName() {
        CoachDialog dialog = CoachDialog.of(activity(), "Dein Chess.com-Name");
        if (dialog == null) return;
        dialog.message("Leer lassen: Der Coach nimmt den Namen aus der App.")
            .field(CoachSettings.typedName(), "Dein Chess.com-Name", false, "Speichern", typed -> {
                String name = typed.isEmpty() ? "" : CoachUser.clean(typed);
                if (name == null) return "Das ist kein Chess.com-Name. Er hat keine Leerzeichen.";
                CoachSettings.setUsername(name);
                render();
                return null;
            }).other("Abbrechen", null).open();
    }

    final void askNumber(String title, String hint, int now, int least, int most, OnIndex save) {
        CoachDialog dialog = CoachDialog.of(activity(), title);
        if (dialog == null) return;
        dialog.message(hint).field(String.valueOf(now), hint, true, "Speichern", typed -> {
            int number;
            try {
                number = Integer.parseInt(typed);
            } catch (NumberFormatException e) {
                return "Bitte eine Zahl eintippen";
            }
            if (number < least || number > most) return "Bitte eine Zahl von " + least + " bis " + most;
            save.onIndex(number);
            render();
            return null;
        }).other("Abbrechen", null).open();
    }

    private void coachGames() {
        LinearLayout count = card();
        list.addView(count, cardParams(8));
        add(count, pageRow("board", "Partien pro Analyse", CoachSettings.gameCount() + " neue Partien, die neuesten zuerst",
            () -> askNumber("Wie viele Partien pro Analyse?", CoachSettings.MIN_GAMES + " bis " + CoachSettings.MAX_GAMES,
                CoachSettings.gameCount(), CoachSettings.MIN_GAMES, CoachSettings.MAX_GAMES, CoachSettings::setGameCount)));
        list.addView(caption("Für alle Partien auf einmal nimm die Nacht-Analyse."));

        list.addView(header("Zeitkontrollen"));
        list.addView(timeClasses(), cardParams());
        LinearLayout rated = card();
        list.addView(rated, cardParams(8));
        add(rated, switchRow("Nur gewertete Partien", null, CoachSettings.ratedOnly(), CoachSettings::setRatedOnly));

        list.addView(header("Nur wiederholte Fehler zeigen"));
        LinearLayout repeated = card();
        list.addView(repeated, cardParams());
        for (int i = 0; i < CLASS_BITS.length; i++) {
            int bit = CLASS_BITS[i];
            add(repeated, switchRow(bit == CoachSettings.DAILY ? "Tägliche Partien" : CLASS_NAMES[i], null,
                (CoachSettings.repeatedClasses() & bit) != 0, checked -> CoachSettings.setRepeatedClass(bit, checked)));
        }
        list.addView(caption("Wo das an ist, lässt der Coach einmalige Ausrutscher weg: bei Fehlermustern, Puzzles und "
            + "Drohungen. Es zählt nur, was du immer wieder falsch machst."));
        list.addView(header("Ab wann gilt ein Fehler als wiederholt?"));
        list.addView(segments(new String[]{"2 Partien", "3 Partien", "5 Partien"}, CoachSettings.repeatedTimesIndex(),
            CoachSettings::setRepeatedTimesIndex), cardParams());
        list.addView(caption("Die gleiche Fehlerart in so vielen deiner letzten 30 Partien. Der gleiche Fehler in genau der "
            + "gleichen Stellung zählt schon ab zwei Partien."));
    }

    /** The time controls the coach looks at; the last one cannot be switched off, it would find no game then. */
    final View timeClasses() {
        boolean[] on = new boolean[CLASS_BITS.length];
        for (int i = 0; i < on.length; i++) on[i] = (CoachSettings.timeClasses() & CLASS_BITS[i]) != 0;
        LinearLayout ticks = ticks(CLASS_ICONS, CLASS_NAMES, on, (index, checked) -> {
            if (!checked && (CoachSettings.timeClasses() & ~CLASS_BITS[index]) == 0) {
                message(t("One time control has to stay.", "Eine Zeitkontrolle muss an bleiben."));
                return false;
            }
            CoachSettings.setTimeClass(CLASS_BITS[index], checked);
            return true;
        });
        ticks.setTag(new Entry(null, "Bullet, Blitz, Rapid, " + t("Daily", "Tägliche Partien")));
        return ticks;
    }

    private void coachEngine() {
        list.addView(header("Engine"));
        list.addView(segments(new String[]{"Auto", "Handy", "Computer"}, CoachSettings.engine(), CoachSettings::setEngine), cardParams());
        list.addView(caption("Auto nimmt deinen Computer, wenn er eingerichtet ist und antwortet, sonst das Handy."));

        list.addView(header("Tiefe"));
        list.addView(segments(labels(CoachSettings.DEPTHS, ""), CoachSettings.depthIndex(), CoachSettings::setDepthIndex), cardParams());
        list.addView(caption("Tiefer ist genauer, aber langsamer. 12 reicht für die Muster."));

        list.addView(header("Wie streng"));
        list.addView(segments(new String[]{"Streng", "Normal", "Locker"}, CoachSettings.sensitivityIndex(),
            CoachSettings::setSensitivityIndex), cardParams());
        list.addView(caption("Normal ist die Grenze, die Lichess für Ungenauigkeit, Fehler und Patzer benutzt. "
            + "Streng zählt mehr Züge, Locker weniger. Gilt für neu analysierte Partien."));

        list.addView(header("Stockfish auf deinem Handy"));
        EngineTest.Report tested = EngineTest.last();
        LinearLayout test = card();
        list.addView(test, cardParams());
        add(test, actionRow("play", "Stockfish-Test", tested == null
            ? "Misst etwa zehn Sekunden, wie viele Stockfish gleichzeitig auf deinem Handy am besten laufen. Auto richtet sich danach."
            : tested.text(), this::testEngine));
        if (tested != null) add(test, actionRow("restart", "Ergebnis vergessen", "Auto richtet sich wieder nach den Kernen.", () -> {
            EngineTest.forget();
            render();
        }));

        list.addView(header("Für Profis: Kerne (Handy)"));
        list.addView(segments(labels(CoachSettings.THREADS, ""), CoachSettings.threadsIndex(), CoachSettings::setThreadsIndex), cardParams());
        list.addView(caption("Auf jedem Kern läuft ein eigenes Stockfish. Auto nimmt die schnellen Kerne und lässt einen für die App frei."));
        list.addView(header("Für Profis: Hash in MB (Handy)"));
        list.addView(segments(labels(CoachSettings.HASHES, ""), CoachSettings.hashIndex(), CoachSettings::setHashIndex), cardParams());
        list.addView(caption("Alle Stockfish teilen sich das. Auto passt es an die Tiefe an. Für den Computer gelten die Werte unter "
            + "Analyse auf deinem Computer."));
    }

    private void testEngine() {
        String problem = EngineTest.problem();
        if (problem != null) {
            Utils.toast(problem);
            return;
        }
        Activity owner = activity();
        AtomicBoolean cancel = new AtomicBoolean();
        CoachDialog wait = CoachDialog.loading(owner, "Stockfish-Test", "Stockfish startet …", "Abbrechen", () -> cancel.set(true));
        if (wait == null) return;
        Context app = owner.getApplicationContext();
        new Thread(() -> {
            String wrong = null;
            boolean measured = false;
            try {
                measured = EngineTest.run(app, new EngineTest.Listener() {
                    @Override
                    public void step(int step, int steps, String text) {
                        owner.runOnUiThread(() -> {
                            wait.say(text);
                            wait.fraction((step - 1f) / steps);
                        });
                    }

                    @Override
                    public boolean cancelled() {
                        return cancel.get() || owner.isDestroyed();
                    }
                }) != null;
            } catch (Throwable t) {
                Utils.logError("The Stockfish test failed", t);
                wrong = t instanceof IOException && t.getMessage() != null ? t.getMessage() : "Der Test hat nicht geklappt.";
            }
            String told = wrong;
            boolean done = measured;
            owner.runOnUiThread(() -> {
                if (owner.isDestroyed()) return;
                try {
                    wait.dismiss();
                } catch (RuntimeException ignored) {
                    // The screen is gone already.
                }
                if (cancel.get()) return;
                if (told != null) Utils.toast(told);
                else if (done && alive()) render();
            });
        }, "coach-engine-test").start();
    }

    private void coachNight() {
        LinearLayout use = card();
        list.addView(use, cardParams(8));
        add(use, switchRow("night", "Nacht-Analyse", "Viele Partien auf einmal, tiefer als am Tag. Du startest sie selbst.",
            CoachSettings.nightOn(), checked -> {
                CoachSettings.setNightOn(checked);
                render();
            }));
        if (!CoachSettings.nightOn() && !Overnight.isRunning()) return;
        add(use, actionRow("play", Overnight.isRunning() ? "Nacht-Analyse läuft" : "Jetzt starten",
            Overnight.isRunning() ? "Antippen für den Fortschritt" : "Alle schnellen Kerne, auch im Hintergrund. Am besten am Ladekabel.",
            () -> Overnight.open(activity())));

        list.addView(header("Was sie macht"));
        LinearLayout night = card();
        list.addView(night, cardParams());
        add(night, pageRow("Partien pro Nacht", CoachSettings.nightGames() == 0 ? "Alle, ohne Limit" : "Höchstens " + CoachSettings.nightGames(),
            () -> askNumber("Wie viele Partien pro Nacht?", "0 = alle, ohne Limit", CoachSettings.nightGames(), 0, 100_000,
                CoachSettings::setNightGames)));
        add(night, switchRow("Schon analysierte Partien noch tiefer",
            "Aus: Jede Partie wird nur einmal analysiert. An: Danach kommen die dran, die weniger tief analysiert sind.",
            CoachSettings.nightAgain(), CoachSettings::setNightAgain));
        add(night, switchRow("Nur am Ladekabel", "Ohne Kabel macht sie Pause.",
            CoachSettings.nightChargingOnly(), CoachSettings::setNightChargingOnly));
        add(night, switchRow("Bildschirmschoner", "Bei offener App: fast schwarz, Uhr und Fortschritt fliegen umher.",
            CoachSettings.nightScreensaver(), CoachSettings::setNightScreensaver));
        list.addView(header("Tiefe in der Nacht"));
        list.addView(segments(labels(CoachSettings.NIGHT_DEPTHS, ""), CoachSettings.nightDepthIndex(),
            CoachSettings::setNightDepthIndex), cardParams());
        list.addView(header("Pause ab dieser Akku-Temperatur"));
        list.addView(segments(labels(CoachSettings.NIGHT_HEATS, "°"), CoachSettings.nightHeatIndex(),
            CoachSettings::setNightHeatIndex), cardParams());
        list.addView(caption("Kurz davor rechnet sie mit halber Kraft. Nach einer Pause geht es weiter, wenn der Akku "
            + "4 Grad kühler ist. Leg das Handy frei hin, nicht unters Kissen."));
        list.addView(header("Längstens"));
        String[] hours = labels(CoachSettings.NIGHT_HOURS_CHOICES, " h");
        hours[hours.length - 1] = "Egal";
        list.addView(segments(hours, CoachSettings.nightHoursIndex(), CoachSettings::setNightHoursIndex), cardParams());
    }

    private void coachPuzzles() {
        list.addView(header("Puzzles pro Runde"));
        list.addView(segments(labels(CoachSettings.PUZZLE_COUNTS, ""), CoachSettings.puzzleCountIndex(),
            CoachSettings::setPuzzleCountIndex), cardParams());
        list.addView(caption("So viele auf einmal: fällige Wiederholungen zuerst, dann die teuersten Fehler."));
        LinearLayout puzzles = card();
        list.addView(puzzles, cardParams());
        add(puzzles, switchRow("Auch Ungenauigkeiten als Puzzle", null, CoachSettings.inaccuracyPuzzles(),
            CoachSettings::setInaccuracyPuzzles));
        add(puzzles, switchRow("Erst denken, dann ziehen", "Im Tagesplan sagst du zuerst, was in der Stellung los ist.", CoachSettings.think(),
            CoachSettings::setThink));
        add(puzzles, switchRow("Vibration bei Antworten", "Ein kurzes Zeichen für richtig und falsch.", CoachSettings.haptics(),
            CoachSettings::setHaptics));
        int done = CoachSettings.donePuzzles().size(), waiting = CoachSettings.repetition().size();
        if (done + waiting > 0) {
            add(puzzles, actionRow("Gelöste Fehler-Puzzles zurücksetzen", done + " gelöst, " + waiting + " in Wiederholung", () ->
                confirm("Übungsstand löschen?", "Alle Fehler-Puzzles kommen dann noch einmal von vorn.", "Löschen", () -> {
                    CoachSettings.resetDonePuzzles();
                    render();
                })));
        }
        list.addView(caption("Du findest die Puzzles unter Taktikaufgaben, Kachel \"Meine Fehler-Puzzles\". Falsch "
            + "gelöste kommen nach 1, 3, 7, 21 und 60 Tagen wieder, richtig gelöste einmal nach einer Woche."));

        list.addView(header("Stimme"));
        LinearLayout voice = card();
        list.addView(voice, cardParams());
        add(voice, switchRow("voice", "Coach erklärt mit Stimme", "Nach jedem Fehler-Puzzle und bei Warum? in der Partieanalyse.",
            CoachSettings.voice(), checked -> {
                CoachSettings.setVoice(checked);
                if (!checked) CoachVoice.stop();
                render();
            }));
        if (CoachSettings.voice()) {
            int[] bits = {CoachSettings.INACCURACY, CoachSettings.MISTAKE, CoachSettings.BLUNDER};
            String[] names = {"Ungenauigkeiten erklären", "Fehler erklären", "Patzer erklären"};
            for (int i = 0; i < bits.length; i++) {
                int bit = bits[i];
                add(voice, switchRow(names[i], null, (CoachSettings.voiceKinds() & bit) != 0,
                    checked -> CoachSettings.setVoiceKind(bit, checked)));
            }
        }
        voiceChoice();

        list.addView(header("Tägliche Erinnerung"));
        reminderChoice();
    }

    /** Which voice speaks, how fast, and a way to hear it. */
    final void voiceChoice() {
        boolean own = Features.coachVoicePatched();
        if (own) {
            list.addView(segments(new String[]{t("Coach's voice", "Coach-Stimme"), t("Phone's voice", "Handy-Stimme")},
                CoachSettings.voiceEngine(), engine -> {
                    CoachSettings.setVoiceEngine(engine);
                    render();
                    CoachVoice.sample(activity());
                }), cardParams(8));
            if (CoachSettings.voiceEngine() == 0) {
                int person = CoachSettings.voicePerson();
                list.addView(segments(new String[]{t("Woman", "Frau"), t("Man", "Mann")}, person / 5, group -> {
                    CoachSettings.setVoicePerson(group * 5 + CoachSettings.voicePerson() % 5);
                    CoachVoice.sample(activity());
                }), cardParams(8));
                list.addView(segments(new String[]{"1", "2", "3", "4", "5"}, person % 5, number -> {
                    CoachSettings.setVoicePerson(CoachSettings.voicePerson() / 5 * 5 + number);
                    CoachVoice.sample(activity());
                }), cardParams(8));
            }
        }
        list.addView(segments(new String[]{t("Slow", "Langsam"), "Normal", t("Fast", "Schnell")}, CoachSettings.voiceSpeedIndex(),
            index -> {
                CoachSettings.setVoiceSpeedIndex(index);
                CoachVoice.sample(activity());
            }), cardParams(8));
        LinearLayout hear = card();
        list.addView(hear, cardParams(8));
        add(hear, actionRow("sound", t("Play a sample", "Anhören"), t("The coach says a sentence. It speaks German.",
            "Der Coach sagt einen Beispielsatz."), () -> CoachVoice.sample(activity())));
        String problem = own ? CoachVoice.ownProblem() : null;
        list.addView(caption((!own || CoachSettings.voiceEngine() == 1
            ? t("This is Android's own speech output.", "Das ist die Sprachausgabe von Android.")
            : t("Tap a voice to hear it. The first time takes a few seconds. All of them work offline.",
                "Tipp eine Stimme an, um sie zu hören. Beim ersten Mal lädt sie ein paar Sekunden. Alle laufen ohne Internet."))
            + (problem == null ? "" : t(" The coach's voice failed last time: ", " Die Coach-Stimme ist zuletzt ausgefallen: ") + problem)));
    }

    /** The hour of the reminder. Android's question comes only once an hour is picked. */
    final void reminderChoice() {
        String[] hours = new String[CoachSettings.REMINDER_HOURS.length];
        for (int i = 0; i < hours.length; i++) {
            int hour = CoachSettings.REMINDER_HOURS[i];
            hours[i] = hour == 0 ? t("Off", "Aus") : t(hour + ":00", hour + " Uhr");
        }
        list.addView(segments(hours, CoachSettings.reminderIndex(), index -> {
            CoachSettings.setReminderIndex(index);
            render();
            DayReminder.changed(activity());
        }), cardParams());
        if (CoachSettings.reminderHour() != 0 && !notificationsOn()) {
            LinearLayout off = card();
            list.addView(off, cardParams(8));
            add(off, pageRow("quiet", t("Notifications are off", "Benachrichtigungen sind aus"),
                t("Without them there is no reminder. Tap to allow them.", "Ohne sie kommt keine Erinnerung. Tipp hier, um sie zu erlauben."),
                this::openNotifications));
        }
        list.addView(caption(t("Only while the day's plan is still open. After the phone restarts, it comes again once you have opened the app.",
            "Nur wenn dein Tagesplan noch offen ist. Nach einem Neustart des Handys erst wieder, wenn du die App geöffnet hast.")));
    }

    private boolean notificationsOn() {
        if (Build.VERSION.SDK_INT < 24) return true;
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        return manager == null || manager.areNotificationsEnabled();
    }

    private void openNotifications() {
        try {
            startActivity(Build.VERSION.SDK_INT >= 26
                ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            Utils.logError("The notification settings did not open", t);
            message(t("Open the app in Android's settings.", "Öffne die App in den Android-Einstellungen."));
        }
    }

    private void coachReport() {
        list.addView(header("Fehlermuster"));
        list.addView(segments(labels(CoachSettings.PATTERN_COUNTS, ""), CoachSettings.patternCountIndex(),
            CoachSettings::setPatternCountIndex), cardParams());
        list.addView(caption("So viele Fehlermuster stehen unter Alle Fehlerarten."));
        list.addView(header("Trend"));
        list.addView(segments(labels(CoachSettings.TREND_WINDOWS, ""), CoachSettings.trendWindowIndex(),
            CoachSettings::setTrendWindowIndex), cardParams());
        list.addView(caption("Der Trend vergleicht diese letzten Partien mit den davor. Er steht nur da, wenn es kein Zufall sein kann."));
        list.addView(header("Trainer"));
        list.addView(segments(new String[]{"Alles", "Eröffnungen", "Fehler"}, CoachSettings.trainer(),
            CoachSettings::setTrainer), cardParams());
        list.addView(caption("Eröffnungen: nur Fehler aus den ersten 10 Zügen, also dein Repertoire. "
            + "Fehler: alles danach. Das gilt für den Bericht und für die Puzzles im Puzzle-Tab."));
    }

    /** The values with their unit; a zero is "Auto". */
    private static String[] labels(int[] values, String unit) {
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) labels[i] = values[i] == 0 ? "Auto" : values[i] + unit;
        return labels;
    }

    // Puzzles

    private void puzzles() {
        list.addView(header("Your rating"));
        LinearLayout rating = card();
        list.addView(rating, cardParams());
        LinearLayout numbers = new LinearLayout(this);
        numbers.setOrientation(LinearLayout.VERTICAL);
        numbers.setPadding(dp(16), dp(12), dp(16), dp(12));
        numbers.addView(bold(LichessPuzzles.ratingText(), 34, look.text));
        int solved = LichessPuzzles.solvedCount(), failed = LichessPuzzles.failedCount();
        numbers.addView(text(t(solved + " solved, " + failed + " failed", solved + " gelöst, " + failed + " falsch"), 14, look.soft));
        add(rating, numbers);
        if (solved + failed > 0) {
            add(rating, actionRow("Reset rating", "Start over from 1500; it settles again.", () ->
                confirm("Reset rating?", "Your puzzle rating and its history start over from 1500.", "Reset", () -> {
                    LichessPuzzles.resetRating();
                    render();
                })));
        }

        list.addView(header("How hard"));
        int target = LichessPuzzles.targetRating();
        list.addView(segments(new String[]{"Match my rating", "Choose a rating"}, target > 0 ? 1 : 0, index -> {
            LichessPuzzles.setTargetRating(index == 1 ? Math.max(LichessPuzzles.targetRating(), LichessPuzzles.rating()) : 0);
            render();
        }), cardParams());
        if (target > 0) {
            list.addView(slider(400, 3000, 25, target, rate -> t("Puzzles near " + rate, "Puzzles um " + rate),
                LichessPuzzles::setTargetRating), cardParams(8));
        }

        list.addView(header("Offline puzzles"));
        list.addView(offlinePuzzles(), cardParams());
        list.addView(caption("Lichess's puzzles, solved offline and rated on this phone."));
    }

    /** What is on the phone, a download's progress, or the packs to download. */
    final LinearLayout offlinePuzzles() {
        LinearLayout offline = card();
        Integer progress = LichessPuzzles.downloadProgress();
        boolean deleting = LichessPuzzles.deleting();
        // Counted in the background: the page shows again once they are.
        int[] counts = progress != null || deleting || reading() ? null : LichessPuzzles.counts(this::refresh);
        boolean busy = progress != null || deleting;
        LinearLayout status = infoRow("puzzle", deleting ? "Deleting…" : busy ? "Downloading…"
            : counts == null ? "Counting the puzzles on this phone…" : counts[0] == 0 ? "None on this phone yet"
            : t(String.format(Locale.ROOT, "%,d puzzles on this phone", counts[0]),
                String.format(Locale.GERMAN, "%,d Puzzles auf dem Handy", counts[0])),
            counts == null || counts[0] == 0 ? null : t(String.format(Locale.ROOT, "%,d solved", counts[1]),
                String.format(Locale.GERMAN, "%,d gelöst", counts[1])));
        add(offline, status);
        if (busy) {
            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgressTintList(ColorStateList.valueOf(look.accent));
            bar.setIndeterminateTintList(ColorStateList.valueOf(look.accent));
            LinearLayout.LayoutParams params = wide();
            params.setMargins(dp(16), 0, dp(16), dp(14));
            offline.addView(bar, params);
            // One watcher that moves the bar; the page itself is built again only when it is over.
            poll = () -> {
                Integer now = LichessPuzzles.downloadProgress();
                if (!alive()) return;
                if (now == null && !LichessPuzzles.deleting()) {
                    render();
                    return;
                }
                bar.setIndeterminate(now == null || now < 0);
                if (now != null && now >= 0) bar.setProgress(now);
                list.postDelayed(poll, POLL_MS);
            };
            if (!reading()) poll.run();
            return offline;
        }
        String[] names = LichessPuzzles.packNames(), sizes = LichessPuzzles.packSizes();
        for (int i = 0; i < names.length; i++) {
            int pack = i;
            String name = names[i].replace("k", t(",000", ".000"));
            add(offline, actionRow("load", names[i].equals("All") ? t("Download all puzzles", "Alle Puzzles laden")
                : t("Download " + name + " puzzles", name + " Puzzles laden"), sizes[i], () -> {
                    LichessPuzzles.download(pack);
                    render();
                }));
        }
        if (counts != null && counts[0] > 0) {
            add(offline, actionRow("delete", "Delete puzzles", "Frees the space; your rating stays.", () ->
                confirm("Delete the puzzles?", "You can download them again at any time.", "Delete", () -> {
                    LichessPuzzles.deletePuzzles(this::refresh);
                    render();
                })));
        }
        return offline;
    }

    /** For a worker that calls back: the page may be gone by then. */
    final void refresh() {
        if (alive()) render();
    }

    // Social and help

    /**
     * Discord Rich Presence: the account, the switch, and the status the session asks for. The
     * browser does the login; nothing here ever sees a password.
     */
    private void discord() {
        if (!DiscordAuth.configured(this)) {
            list.addView(header("Discord"));
            list.addView(caption("This build has no Discord application, so an account cannot be "
                + "connected yet. Nothing is sent anywhere while that is so."));
            return;
        }
        list.addView(header("Account"));
        LinearLayout account = card();
        list.addView(account, cardParams());
        if (!DiscordAuth.linked()) {
            add(account, pageRow("chat", "Connect Discord", "Discord opens in your browser; no password is typed here.", () -> {
                try {
                    browse(DiscordAuth.begin(this));
                } catch (Throwable failure) {
                    Utils.logError("Discord login could not start", failure);
                    message(German.text("Could not open Discord's login."));
                }
            }));
            list.addView(caption("Friends see your activity while this phone is connected. Discord "
                + "shows it under this bundle's own Discord application name, not chess.com."));
            return;
        }
        String name = DiscordPresence.userName();
        add(account, infoRow("person", "Connected", name.isEmpty() ? "Discord account" : name));
        add(account, actionRow("Disconnect", "Forgets the Discord link on this phone.", () -> {
            DiscordAuth.signOut();
            DiscordPresence.refresh();
            render();
        }));

        list.addView(header("What friends see"));
        LinearLayout rows = card();
        list.addView(rows, cardParams());
        add(rows, switchRow("Show my chess.com activity", "A game, a review, a puzzle: whatever is open on this phone.",
            Features.isEnabled(Features.DISCORD), checked -> {
                Features.setEnabled(Features.DISCORD, checked);
                DiscordPresence.refresh();
            }));
        add(rows, infoRow("Connection", DiscordPresence.state()));

        list.addView(header("Status while connected"));
        String[] values = {DiscordSettings.ONLINE, DiscordSettings.IDLE, DiscordSettings.DND};
        list.addView(segments(new String[]{"Online", "Idle", "Do not disturb"},
            Math.max(0, Arrays.asList(values).indexOf(DiscordSettings.status())), index -> {
                DiscordSettings.setStatus(values[index]);
                DiscordPresence.refresh();
            }), cardParams());
        list.addView(caption("While connected, Discord keeps this status on every device you use. "
            + "Invisible is not offered: it would hide the activity too. The link can be removed in "
            + "Discord under Settings - Authorized Apps."));
    }

    /**
     * App logs: the switch that keeps them, a way to open the screen and a way to clear what is
     * kept. Android gives the app only its own entries, so nothing else on the phone is read.
     */
    private void logs() {
        list.addView(header("What is kept"));
        LinearLayout keep = card();
        list.addView(keep, cardParams());
        add(keep, switchRow("Keep logs on this phone", "This app's own entries; other apps and games do not appear.",
            Features.isEnabled(Features.LOGS), checked -> {
                Features.setEnabled(Features.LOGS, checked);
                restartNeeded();
            }));
        add(keep, infoRow("On this phone", German.logs(AppLog.describe())));

        list.addView(header("The log"));
        LinearLayout actions = card();
        list.addView(actions, cardParams());
        add(actions, pageRow("list", "Open the log", "To read, copy or share it.",
            () -> Utils.startScreen(this, new Intent(this, LogsActivity.class))));
        add(actions, actionRow("delete", "Clear", "Deletes what is kept on this phone.", () -> {
            AppLog.clear();
            render();
        }));
        list.addView(caption("Logs stay on this phone and are sent nowhere unless you copy or share "
            + "them. Android hides the logs of other apps, so the system's own messages are not here."));
    }
}
