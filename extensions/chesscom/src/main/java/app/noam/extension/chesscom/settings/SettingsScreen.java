package app.noam.extension.chesscom.settings;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.arcade.ArcadePreview;
import app.noam.extension.chesscom.board.BoardColors;
import app.noam.extension.chesscom.discord.DiscordAuth;
import app.noam.extension.chesscom.discord.DiscordPresence;
import app.noam.extension.chesscom.discord.DiscordSettings;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.patternmemory.Accuracies;
import app.noam.extension.chesscom.patternmemory.Backup;
import app.noam.extension.chesscom.patternmemory.CoachSettings;
import app.noam.extension.chesscom.patternmemory.CoachVoice;
import app.noam.extension.chesscom.patternmemory.DayReminder;
import app.noam.extension.chesscom.patternmemory.CoachStore;
import app.noam.extension.chesscom.patternmemory.Overnight;
import app.noam.extension.chesscom.patternmemory.CoachStyle;
import app.noam.extension.chesscom.patternmemory.CoachUser;
import app.noam.extension.chesscom.patternmemory.PatternMemoryScreen;
import app.noam.extension.chesscom.home.HomeLayout;
import app.noam.extension.chesscom.home.HomeTabs;
import app.noam.extension.chesscom.lichesspuzzle.LichessPuzzles;
import app.noam.extension.chesscom.logs.AppLog;
import app.noam.extension.chesscom.logs.LogsActivity;
import app.noam.extension.chesscom.stockfish.Analysis;
import app.noam.extension.chesscom.stockfish.BridgeBenchmark;
import app.noam.extension.chesscom.stockfish.BridgeDiscovery;
import app.noam.extension.chesscom.stockfish.BridgeSettings;
import app.noam.extension.chesscom.stockfish.NetEngine;
import app.noam.extension.chesscom.theme.Accent;
import app.noam.extension.chesscom.theme.Amoled;

/**
 * The Sigma Patches screens, built in code in chess.com's dark settings style. Features with
 * options open their own page. The screen is a plain view tree, so a host can be either a window
 * of its own ({@link MorpheSettingsActivity}) or a dialog ({@link SettingsDialog}): a root mount
 * only gets the stock app's manifest, and a new activity cannot be started from there.
 */
public final class SettingsScreen extends ContextWrapper {
    private static final String TITLE = "Sigma Patches";
    /** Where a wrong Brilliant mark is reported: the game, the move, and what chess.com says. */
    private static final String REPORT_BRILLIANT =
        "https://github.com/Just-a0user/Lichess-Patches/issues/new"
            + "?title=Wrong%20Brilliant%20mark&body=Game%3A%20%0AMove%3A%20%0AWhat%20chess.com%20says%3A%20%0A";
    private static final int TEXT = 0xFFFFFFFF;
    private static final int TEXT_SECONDARY = 0xFFB4B2B0;
    /** Features that take effect when the app starts. */
    private static final List<String> NEED_RESTART = Arrays.asList(
        Features.AMOLED, Features.ACCENT, Features.NO_ADS, Features.CUSTOM_TABS, Features.LOGS);

    /** A change waits for the app to restart; kept across these screens until it does. */
    private static boolean restartPending;

    private final Handler main = new Handler(Looper.getMainLooper());
    /** The host's window, for the system bar colours; null while there is none. */
    private Window window;
    /** What the host does on the last back: the activity finishes, the dialog dismisses. */
    private Runnable close;
    private boolean closed;

    private int backgroundColor, cardColor, lineColor, accent;
    private String page, startPage;
    private LinearLayout root, bar, list;
    private TextView titleView;
    private View restartBar;
    private TextView restartButton;
    private ValueAnimator glow;
    /** The welcome screens: which one is showing, and the button that goes on. */
    private int welcomeStep;
    private LinearLayout welcomeBar;
    private TextView welcomeButton;
    private static final String WELCOME_THANKS = "thanks", WELCOME_REVIEWS = "reviews", WELCOME_PUZZLES = "puzzles";

    SettingsScreen(Context base) {
        super(base);
    }

    /** The window the screen is drawn in, for the status and navigation bar colours. */
    void window(Window window) {
        this.window = window;
    }

    /** What the host closes when the last back is pressed. */
    void onClose(Runnable close) {
        this.close = close;
    }

    int welcomeStep() {
        return welcomeStep;
    }

    void resume() {
        render();
        if (glow != null) glow.resume();
    }

    void pause() {
        if (glow != null) glow.pause();
    }

    void destroy() {
        closed = true;
        if (glow != null) glow.cancel();
    }

    /** Builds the screen for a page (null for the main list); the host adds the view to its window. */
    View create(String startPage, int startWelcomeStep) {
        page = startPage;
        this.startPage = startPage;
        welcomeStep = startWelcomeStep;

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        bar = toolbar(title());
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, dp(16));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        welcomeBar = new LinearLayout(this);
        welcomeBar.setPadding(dp(16), dp(10), dp(16), dp(14));
        welcomeButton = text("", 16, TEXT);
        welcomeButton.setTypeface(Typeface.DEFAULT_BOLD);
        welcomeButton.setGravity(Gravity.CENTER);
        welcomeButton.setPadding(0, dp(13), 0, dp(17));
        welcomeBar.addView(welcomeButton, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(welcomeBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));

        restartBar = restartBar();
        root.addView(restartBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));

        // The app targets an SDK where activities draw edge to edge: keep content off the bars.
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            bar.setPadding(bar.getPaddingLeft(), top, bar.getPaddingRight(), 0);
            root.setPadding(0, 0, 0, bottom);
            return insets;
        });
        render();
        return root;
    }

    /**
     * Back: a step back on the welcome screens, otherwise the host closes the screen. A page is
     * its own window on a normal install, so back from one closes it, as it always did.
     */
    boolean goBack() {
        if (Features.PAGE_WELCOME.equals(page) && welcomeStep > 0) {
            welcomeStep--;
            render();
            return true;
        }
        // In a dialog the pages share one window, so back leads to the page above.
        if (pages == null && page != null && !page.equals(startPage) && !Features.PAGE_WELCOME.equals(page)) {
            showPage(page.startsWith("coach_") ? Features.PAGE_PATTERN_MEMORY : null);
            return true;
        }
        return false;
    }

    private String title() {
        return German.text(englishTitle());
    }

    private String englishTitle() {
        if (Features.PAGE_HOME.equals(page)) return "Home screen";
        if (Features.PAGE_TABS.equals(page)) return "Bottom bar";
        if (Features.PAGE_BOARD_COLORS.equals(page)) return "Board colors";
        if (Features.PAGE_ARCADE.equals(page)) return "Arcade animations";
        if (Features.PAGE_ACCENT.equals(page)) return "Accent color";
        if (Features.PAGE_STOCKFISH.equals(page)) return "Stockfish analysis";
        if (Features.PAGE_PUZZLES.equals(page)) return "Lichess Puzzles";
        if (Features.PAGE_GAME_REVIEW.equals(page)) return "Game Review";
        if (Features.PAGE_COMPUTER_REVIEW.equals(page)) return "Game Review on your computer";
        if (Features.PAGE_NETWORK_SCAN.equals(page)) return "Find the computer";
        if (Features.PAGE_GREAT_MOVES.equals(page)) return "Great and Brilliant moves";
        if (Features.PAGE_PATTERN_MEMORY.equals(page)) return "Pattern Memory Coach";
        if (Features.PAGE_COACH_GAMES.equals(page)) return "Welche Partien";
        if (Features.PAGE_COACH_ENGINE.equals(page)) return "Engine und Tiefe";
        if (Features.PAGE_COACH_NIGHT.equals(page)) return "Nacht-Analyse";
        if (Features.PAGE_COACH_PUZZLES.equals(page)) return "Puzzles und Stimme";
        if (Features.PAGE_COACH_REPORT.equals(page)) return "Bericht";
        if (Features.PAGE_DISCORD.equals(page)) return "Discord Rich Presence";
        if (Features.PAGE_LOGS.equals(page)) return "App logs";
        if (Features.PAGE_WELCOME.equals(page)) return "Welcome";
        return TITLE;
    }

    private void render() {
        if (list == null) return;
        boolean amoled = Amoled.enabled();
        backgroundColor = amoled ? 0xFF000000 : 0xFF262421;
        cardColor = amoled ? 0xFF161616 : 0xFF312E2B;
        lineColor = amoled ? 0xFF262626 : 0xFF3C3A37;
        accent = Accent.current();
        root.setBackgroundColor(backgroundColor);
        bar.setBackgroundColor(backgroundColor);
        restartBar.setBackgroundColor(cardColor);
        restartBar.setVisibility(restartPending ? View.VISIBLE : View.GONE);
        welcomeBar.setBackgroundColor(backgroundColor);
        welcomeBar.setVisibility(Features.PAGE_WELCOME.equals(page) ? View.VISIBLE : View.GONE);
        welcomeButton.setBackground(CoachStyle.button(accent | 0xFF000000, dp(10), dp(4)));
        welcomeButton.setTextColor(contrast(accent));
        restartButton.setBackground(CoachStyle.button(accent | 0xFF000000, dp(8), dp(3)));
        restartButton.setTextColor(contrast(accent));
        if (window != null) {
            window.setStatusBarColor(backgroundColor);
            window.setNavigationBarColor(restartPending ? cardColor : backgroundColor);
        }
        if (titleView != null) titleView.setText(title());

        list.removeAllViews();
        if (Features.PAGE_HOME.equals(page)) renderHome();
        else if (Features.PAGE_TABS.equals(page)) renderTabs();
        else if (Features.PAGE_BOARD_COLORS.equals(page)) renderBoardColors();
        else if (Features.PAGE_ARCADE.equals(page)) renderArcade();
        else if (Features.PAGE_ACCENT.equals(page)) renderAccent();
        else if (Features.PAGE_STOCKFISH.equals(page)) renderStockfish();
        else if (Features.PAGE_PUZZLES.equals(page)) renderPuzzles();
        else if (Features.PAGE_GAME_REVIEW.equals(page)) renderGameReview();
        else if (Features.PAGE_COMPUTER_REVIEW.equals(page)) renderComputerReview();
        else if (Features.PAGE_NETWORK_SCAN.equals(page)) renderNetworkScan();
        else if (Features.PAGE_GREAT_MOVES.equals(page)) renderGreatMoves();
        else if (Features.PAGE_PATTERN_MEMORY.equals(page)) renderPatternMemory();
        else if (Features.PAGE_COACH_GAMES.equals(page)) renderCoachGames();
        else if (Features.PAGE_COACH_ENGINE.equals(page)) renderCoachEngine();
        else if (Features.PAGE_COACH_NIGHT.equals(page)) renderCoachNight();
        else if (Features.PAGE_COACH_PUZZLES.equals(page)) renderCoachPuzzles();
        else if (Features.PAGE_COACH_REPORT.equals(page)) renderCoachReport();
        else if (Features.PAGE_DISCORD.equals(page)) renderDiscord();
        else if (Features.PAGE_LOGS.equals(page)) renderLogs();
        else if (Features.PAGE_WELCOME.equals(page)) renderWelcome();
        else renderMain();
    }

    /** Another page of this screen: a new window on a normal install, the same screen in a dialog. */
    interface Pages {
        void open(String page);
    }

    private Pages pages;

    void pages(Pages pages) {
        this.pages = pages;
    }

    /** Another page: its own window when the host has one, in place when it does not. */
    private void open(String target) {
        if (pages != null) pages.open(target);
        else showPage(target);
    }

    /** Another page in this same window. */
    void showPage(String target) {
        page = target;
        render();
    }

    /** A result from a worker, back on the main thread. */
    private void runOnUiThread(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) action.run();
        else main.post(action);
    }

    /** Closes the host: the activity finishes, the dialog dismisses. */
    private void close() {
        if (close != null) close.run();
    }

    /** The activity the screen is drawn in: both hosts are built on one. */
    private Activity activity() {
        Context base = getBaseContext();
        return base instanceof Activity ? (Activity) base : Utils.topActivity();
    }

    /** Opens a web address in whatever the phone has for it (the chess.com app, a browser). */
    private void browse(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            Utils.logError("Could not open " + url, t);
            Utils.toast("No app on this phone can open that link.");
        }
    }

    private void restartNeeded() {
        restartPending = true;
        render();
    }

    /** Starts the app afresh, as Settings would after a force stop. */
    private void restartApp() {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launch == null || launch.getComponent() == null) return;
            Intent restart = Intent.makeRestartActivityTask(launch.getComponent());
            restart.setPackage(getPackageName());
            startActivity(restart);
            Runtime.getRuntime().exit(0);
        } catch (Throwable throwable) {
            Utils.logError("Restart failed", throwable);
        }
    }

    private void renderMain() {
        List<Features.Feature> features = Features.patched();
        if (features.isEmpty()) {
            list.addView(caption("No features were selected when this app was patched."));
            return;
        }
        if (Features.patternMemoryPatched() && Features.isEnabled(Features.PATTERN_MEMORY)) coachCard();
        for (String section : Features.SECTIONS) {
            LinearLayout group = null;
            for (Features.Feature feature : features) {
                if (!section.equals(feature.section)) continue;
                if (group == null) {
                    list.addView(header(German.text(section)));
                    group = card();
                    list.addView(group, cardParams());
                } else {
                    group.addView(divider(56));
                }
                group.addView(featureRow(feature));
            }
        }
        list.addView(caption(German.text("Only the features selected when the app was patched are listed.")));
    }

    private void renderHome() {
        list.addView(header("Tiles"));
        LinearLayout tiles = card();
        list.addView(tiles, cardParams());
        List<String> order = HomeLayout.tileOrder();
        Set<String> hidden = HomeLayout.hiddenTiles();
        for (int i = 0; i < order.size(); i++) {
            String id = order.get(i);
            int index = i;
            if (i > 0) tiles.addView(divider(16));
            tiles.addView(reorderRow(HomeLayout.tileTitle(id), !hidden.contains(id),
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
            if (i > 0) sections.addView(divider(16));
            sections.addView(switchRow(HomeLayout.SECTION_TITLES[i], null, !hiddenSections.contains(id),
                checked -> {
                    HomeLayout.setSectionHidden(id, !checked);
                    restartNeeded();
                }));
        }
        list.addView(caption("Restart the app to apply your changes."));
    }

    private void moveTile(List<String> order, int index, int delta) {
        List<String> moved = new ArrayList<>(order);
        String id = moved.remove(index);
        moved.add(index + delta, id);
        HomeLayout.setTileOrder(moved);
        restartNeeded();
    }

    private void renderTabs() {
        list.addView(header("Between Home and More"));
        LinearLayout tabs = card();
        list.addView(tabs, cardParams());
        List<String> order = HomeTabs.order();
        List<String> shown = HomeTabs.shownTabs();
        for (int i = 0; i < order.size(); i++) {
            String name = order.get(i);
            int index = i;
            if (i > 0) tabs.addView(divider(16));
            tabs.addView(reorderRow(tabTitle(name), shown.contains(name),
                checked -> toggleTab(name, checked),
                index > 0 ? () -> moveTab(order, index, -1) : null,
                index < order.size() - 1 ? () -> moveTab(order, index, 1) : null));
        }
        list.addView(caption("Up to " + HomeTabs.MAX_MIDDLE_TABS + " tabs. The new bar shows after a restart."));
    }

    private String tabTitle(String name) {
        int index = Arrays.asList(HomeTabs.TABS).indexOf(name);
        return index < 0 ? name : HomeTabs.TAB_TITLES[index];
    }

    private void toggleTab(String name, boolean checked) {
        List<String> order = HomeTabs.order();
        List<String> shown = new ArrayList<>(HomeTabs.shownTabs());
        if (checked && !shown.contains(name)) {
            if (shown.size() >= HomeTabs.MAX_MIDDLE_TABS) {
                Toast.makeText(this, "Up to " + HomeTabs.MAX_MIDDLE_TABS + " tabs", Toast.LENGTH_SHORT).show();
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
        restartNeeded();
    }

    /** Shown tabs follow the order of the full list. */
    private void saveTabs(List<String> order, List<String> shown) {
        List<String> ordered = new ArrayList<>();
        for (String name : order) if (shown.contains(name)) ordered.add(name);
        HomeTabs.save(order, ordered);
    }

    private void renderBoardColors() {
        int dark = BoardColors.dark(), light = BoardColors.light();
        LinearLayout preview = card();
        preview.setPadding(dp(12), dp(12), dp(12), dp(12));
        preview.addView(boardPreview(dark, light), new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(84)));
        list.addView(preview, cardParams(16));

        list.addView(header("chess.com colors"));
        List<View> presets = new ArrayList<>();
        for (String[] preset : BoardColors.PRESETS) {
            int presetDark = Color.parseColor(preset[1]), presetLight = Color.parseColor(preset[2]);
            boolean selected = presetDark == dark && presetLight == light;
            presets.add(choice(miniBoard(presetDark, presetLight, selected), 56, preset[0], selected, () -> {
                BoardColors.set(presetDark, presetLight);
                render();
            }));
        }
        list.addView(grid(4, presets), cardParams());

        list.addView(header("Your own"));
        LinearLayout custom = card();
        list.addView(custom, cardParams());
        custom.addView(colorRow("Light squares", light, color -> BoardColors.set(BoardColors.dark(), color)));
        custom.addView(divider(56));
        custom.addView(colorRow("Dark squares", dark, color -> BoardColors.set(color, BoardColors.light())));
        list.addView(caption("Every board uses these colours while Board colors is on."));
    }

    private void renderArcade() {
        LinearLayout preview = card();
        preview.setPadding(dp(12), dp(12), dp(12), dp(12));
        preview.addView(new ArcadePreview(this), new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(156)));
        list.addView(preview, cardParams(16));
        list.addView(caption("The effects are chess.com's own Arcade images from its website."));
    }

    private void renderAccent() {
        int chosen = Accent.color();
        LinearLayout preview = card();
        preview.setPadding(dp(16), dp(16), dp(16), dp(16));
        preview.addView(accentPreview(chosen));
        list.addView(preview, cardParams(16));

        list.addView(header("Colors"));
        List<View> presets = new ArrayList<>();
        for (String[] preset : Accent.PRESETS) {
            int color = Color.parseColor(preset[1]);
            boolean selected = (color | 0xFF000000) == (chosen | 0xFF000000);
            presets.add(choice(dot(color, selected), 44, preset[0], selected, () -> setAccent(color)));
        }
        list.addView(grid(5, presets), cardParams());

        list.addView(header("Your own"));
        LinearLayout custom = card();
        list.addView(custom, cardParams());
        custom.addView(colorRow("Accent color", chosen, this::setAccent));

        String note = "chess.com's green becomes this colour. Restart the app to apply it.";
        if (!Features.isEnabled(Features.ACCENT)) note = "Accent color is switched off on the main page. " + note;
        list.addView(caption(note));
    }

    private void setAccent(int color) {
        Accent.setColor(color);
        restartNeeded();
    }

    private void renderStockfish() {
        list.addView(header("Show"));
        LinearLayout show = card();
        list.addView(show, cardParams());
        show.addView(switchRow("Best-move arrows", "Blue arrows for Stockfish's best lines.", Analysis.arrows(),
            Analysis::setArrows));
        show.addView(divider(16));
        show.addView(switchRow("Eval bar", "Who's better, and by how much, on the board's left edge.", Analysis.bar(),
            Analysis::setBar));

        list.addView(header("Lines"));
        list.addView(segments(new String[]{"1", "2", "3"}, Analysis.lines() - 1, index -> Analysis.setLines(index + 1)),
            cardParams());

        list.addView(header("Depth"));
        String[] depths = new String[Analysis.DEPTHS.length];
        for (int i = 0; i < depths.length; i++) depths[i] = Analysis.DEPTH_NAMES[i] + " (" + Analysis.DEPTHS[i] + ")";
        list.addView(segments(depths, Analysis.depthIndex(), Analysis::setDepthIndex), cardParams());

        list.addView(caption("Never during a game or in puzzles; deeper takes longer."));
    }

    private void renderGameReview() {
        lichessMethodChoice();
        // Local Stockfish needs the engine, which comes with the Stockfish analysis patch. Great and
        // Brilliant marks have a patch and a page of their own.
        boolean stockfish = Features.stockfishPatched();
        if (stockfish) reviewDepthChoice();
        if (stockfish) {
            list.addView(header("Local Stockfish engines"));
            list.addView(segments(new String[]{"Auto", "1", "2", "3", "4"}, GameReview.reviewEnginesSetting(),
                GameReview::setReviewEngines), cardParams());
            list.addView(caption("More engines finish sooner but use more memory. Auto runs "
                + GameReview.reviewEngines(this) + " here."));
        }

        list.addView(header("Saved reviews"));
        int saved = GameReview.savedReviews();
        if (saved > 0) {
            LinearLayout reviews = card();
            list.addView(reviews, cardParams());
            reviews.addView(actionRow("Delete saved reviews", saved == 1 ? "1 game" : saved + " games", () -> {
                GameReview.deleteSavedReviews();
                render();
            }));
        }

        list.addView(caption("Reviews are saved on this phone and open straight away next time."));
    }

    /**
     * The coach on top of the main list: what most people come for, one tap away.
     */
    private void coachCard() {
        LinearLayout card = card();
        card.setPadding(dp(16), dp(16), dp(16), dp(14));
        list.addView(card, cardParams(8));
        TextView title = text("Dein Coach", 20, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);
        int stored = CoachSettings.storedGames();
        TextView state = text(Overnight.isRunning() ? Overnight.status : stored == 0
            ? "Findet die Fehler, die du immer wieder machst." : stored == 1 ? "1 Partie analysiert"
            : stored + " Partien analysiert", 14, TEXT_SECONDARY);
        state.setPadding(0, dp(2), 0, dp(12));
        card.addView(state);
        card.addView(raised("Öffnen", true, () -> PatternMemoryScreen.show(Utils.resumedActivity())),
            new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout row = new LinearLayout(this);
        View puzzles = raised("Fehler-Puzzles", false, () -> PatternMemoryScreen.puzzles(Utils.resumedActivity(), null));
        View night = raised("Nacht-Analyse", false, () -> Overnight.open(Utils.resumedActivity()));
        LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        left.setMarginEnd(dp(8));
        row.addView(puzzles, left);
        row.addView(night, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(8);
        card.addView(row, rowParams);
    }

    /** A raised button as the app draws them. */
    private TextView raised(String label, boolean main, Runnable click) {
        TextView button = text(label, main ? 18 : 15, main ? CoachStyle.contrast(accent) : TEXT);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setSingleLine(true);
        button.setBackground(CoachStyle.button(main ? accent | 0xFF000000 : CoachStyle.lighter(cardColor), dp(10), dp(4)));
        button.setPadding(dp(8), dp(12), dp(8), dp(16));
        button.setOnClickListener(view -> click.run());
        return button;
    }

    /** The coach's main page: open it, your name, and one page for each kind of setting. */
    private void renderPatternMemory() {
        CoachUser.refresh(this);
        int stored = CoachSettings.storedGames();
        coachCard();

        list.addView(header("Einstellungen"));
        LinearLayout main = card();
        list.addView(main, cardParams());
        String user = CoachSettings.username();
        main.addView(pageRow("Dein Chess.com-Name", user.isEmpty() ? "Nicht gefunden, bitte eintippen"
            : CoachSettings.typedName().isEmpty() ? user + " (automatisch)" : user, this::askCoachName));
        main.addView(divider(16));
        main.addView(switchRow("Automatisch analysieren", "Beim Öffnen kommen neue Partien dazu.",
            CoachSettings.autoAnalyze(), CoachSettings::setAutoAnalyze));
        String[][] targets = {
            {"Welche Partien", "Anzahl, Zeitkontrollen, nur wiederholte Fehler", Features.PAGE_COACH_GAMES},
            {"Engine und Tiefe", "Handy oder Computer, wie gründlich, wie streng", Features.PAGE_COACH_ENGINE},
            {"Nacht-Analyse", "Temperatur, Ladekabel, Bildschirmschoner", Features.PAGE_COACH_NIGHT},
            {"Puzzles und Stimme", "Wie viele, welche, und was der Coach erklärt", Features.PAGE_COACH_PUZZLES},
            {"Bericht", "Fehlermuster, Trend, Trainer", Features.PAGE_COACH_REPORT},
        };
        for (String[] target : targets) {
            main.addView(divider(16));
            main.addView(pageRow(target[0], target[1], () -> open(target[2])));
        }

        list.addView(header("In der App"));
        LinearLayout app = card();
        list.addView(app, cardParams());
        app.addView(switchRow("Fazit nach der Partie",
            "Nach einer Partie analysiert der Coach sie kurz und bietet dir dein Fazit an.",
            CoachSettings.afterGame(), CoachSettings::setAfterGame));
        app.addView(divider(16));
        app.addView(switchRow("Warum? in der Partieanalyse",
            "Ein Knopf unten in der Leiste liest die Erklärung zum Zug vor. Sie steht in der Sprechblase von Chess.com.",
            CoachSettings.reviewButton(), CoachSettings::setReviewButton));
        app.addView(divider(16));
        app.addView(switchRow("Genauigkeit im Spielverlauf",
            "Von Stockfish, wo Chess.com keinen eigenen Wert hat.",
            CoachSettings.historyAccuracy(), CoachSettings::setHistoryAccuracy));
        app.addView(divider(16));
        app.addView(actionRow("Genauigkeit fehlt? Diagnose kopieren",
            "Öffne erst die Startseite, dann tipp hier. Ohne Namen und Partien.", () -> {
                android.content.ClipboardManager clipboard =
                    (android.content.ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Coach", Accuracies.diagnosis()));
                Utils.toast("Kopiert. Schick den Text an den Entwickler.");
            }));

        list.addView(header("Akku und Daten"));
        LinearLayout saving = card();
        list.addView(saving, cardParams());
        saving.addView(switchRow("Nur im WLAN", "Die automatische Analyse wartet im Mobilfunknetz.",
            CoachSettings.wifiOnly(), CoachSettings::setWifiOnly));
        saving.addView(divider(16));
        saving.addView(switchRow("Nur beim Laden", "Die automatische Analyse wartet, bis das Handy lädt.",
            CoachSettings.chargingOnly(), CoachSettings::setChargingOnly));
        if (stored > 0) {
            saving.addView(divider(16));
            saving.addView(actionRow("Analysierte Partien löschen", stored == 1 ? "1 Partie" : stored + " Partien",
                () -> new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Alle Analysen löschen?")
                    .setMessage("Der Coach muss die Partien dann neu berechnen.")
                    .setPositiveButton("Löschen", (dialog, which) -> {
                        CoachStore.clear(this);
                        render();
                    })
                    .setNegativeButton("Abbrechen", null).show()));
        }
        list.addView(header("Sicherung"));
        LinearLayout backup = card();
        list.addView(backup, cardParams());
        backup.addView(actionRow("Exportieren", "Coach-Einstellungen, Übungsstand und "
            + (stored == 1 ? "1 analysierte Partie" : stored + " analysierte Partien") + " in eine Datei",
            () -> Backup.exportFrom(activity())));
        backup.addView(divider(16));
        backup.addView(actionRow("Importieren", "Partien nur, wenn sie von " + (user.isEmpty() ? "dir" : user) + " sind; die "
            + "tiefere Analyse gewinnt", () -> Backup.importTo(activity())));
        list.addView(caption("Nur fertige Partien. Sie kommen von der öffentlichen Chess.com-Schnittstelle, gesendet "
            + "wird nur dein Name. Die Analyse läuft auf dem Handy oder deinem Computer."));
    }

    private void renderCoachNight() {
        LinearLayout night = card();
        list.addView(night, cardParams());
        night.addView(actionRow(Overnight.isRunning() ? "Nacht-Analyse läuft" : "Nacht-Analyse starten",
            Overnight.isRunning() ? "Antippen für den Fortschritt"
                : "Alle Kerne, tiefer, auch im Hintergrund. Am besten am Ladekabel.",
            () -> Overnight.open(Utils.resumedActivity())));
        night.addView(divider(16));
        night.addView(pageRow("Partien pro Nacht", CoachSettings.nightGames() == 0 ? "Alle, ohne Limit"
                : "Höchstens " + CoachSettings.nightGames(),
            () -> askNumber("Wie viele Partien pro Nacht?", "0 = alle, ohne Limit", CoachSettings.nightGames(),
                CoachSettings::setNightGames)));
        night.addView(divider(16));
        night.addView(switchRow("Ältere Partien gründlicher nachrechnen",
            "Nach den neuen Partien kommen die dran, die bisher weniger tief analysiert sind.",
            CoachSettings.nightAgain(), CoachSettings::setNightAgain));
        night.addView(divider(16));
        night.addView(switchRow("Nur am Ladekabel", "Ohne Kabel macht sie Pause.",
            CoachSettings.nightChargingOnly(), CoachSettings::setNightChargingOnly));
        night.addView(divider(16));
        night.addView(switchRow("Bildschirmschoner", "Bei offener App: fast schwarz, Uhr und Fortschritt fliegen umher.",
            CoachSettings.nightScreensaver(), CoachSettings::setNightScreensaver));
        list.addView(header("Tiefe"));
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

    private void renderCoachGames() {
        LinearLayout count = card();
        list.addView(count, cardParams());
        count.addView(pageRow("Partien pro Analyse", CoachSettings.gameCount() + " neue Partien, die neuesten zuerst",
            () -> askNumber("Wie viele Partien pro Analyse?", "1 bis " + CoachSettings.MAX_GAMES, CoachSettings.gameCount(),
                CoachSettings::setGameCount)));
        list.addView(caption("Du tippst die Zahl selbst ein, von 1 bis 500. Auf dem Handy dauert eine Partie etwa "
            + "eine halbe Minute, der Computer ist viel schneller. Für alle Partien auf einmal nimm die Nacht-Analyse."));
        LinearLayout classes = card();
        list.addView(classes, cardParams(8));
        int[] bits = {CoachSettings.BULLET, CoachSettings.BLITZ, CoachSettings.RAPID, CoachSettings.DAILY};
        String[] names = {"Bullet", "Blitz", "Rapid", "Tägliche Partien"};
        for (int i = 0; i < bits.length; i++) {
            int bit = bits[i];
            if (i > 0) classes.addView(divider(16));
            classes.addView(switchRow(names[i], null, (CoachSettings.timeClasses() & bit) != 0,
                checked -> CoachSettings.setTimeClass(bit, checked)));
        }
        classes.addView(divider(16));
        classes.addView(switchRow("Nur gewertete Partien", null, CoachSettings.ratedOnly(),
            CoachSettings::setRatedOnly));

        list.addView(header("Nur wiederholte Fehler zeigen"));
        LinearLayout repeated = card();
        list.addView(repeated, cardParams());
        for (int i = 0; i < bits.length; i++) {
            int bit = bits[i];
            if (i > 0) repeated.addView(divider(16));
            repeated.addView(switchRow(names[i], null, (CoachSettings.repeatedClasses() & bit) != 0,
                checked -> CoachSettings.setRepeatedClass(bit, checked)));
        }
        list.addView(caption("Wo das an ist, lässt der Coach einmalige Ausrutscher weg: bei Fehlermustern, Puzzles und "
            + "Drohungen. Es zählt nur, was du immer wieder falsch machst."));
        list.addView(header("Ab wann gilt ein Fehler als wiederholt?"));
        list.addView(segments(new String[]{"2 Partien", "3 Partien", "5 Partien"}, CoachSettings.repeatedTimesIndex(),
            CoachSettings::setRepeatedTimesIndex), cardParams());
        list.addView(caption("Die gleiche Fehlerart in so vielen deiner letzten 30 Partien. Der gleiche Fehler in genau der "
            + "gleichen Stellung zählt schon ab zwei Partien."));
    }

    private void renderCoachEngine() {
        list.addView(header("Engine"));
        list.addView(segments(new String[]{"Auto", "Handy", "Computer"}, CoachSettings.engine(),
            CoachSettings::setEngine), cardParams());
        list.addView(caption("Auto nimmt deinen Computer, wenn er eingerichtet ist und antwortet, sonst das Handy."));

        list.addView(header("Tiefe"));
        String[] depths = new String[CoachSettings.DEPTHS.length];
        for (int i = 0; i < depths.length; i++) depths[i] = String.valueOf(CoachSettings.DEPTHS[i]);
        list.addView(segments(depths, CoachSettings.depthIndex(), CoachSettings::setDepthIndex), cardParams());
        list.addView(caption("Tiefer ist genauer, aber langsamer. 12 reicht für die Muster; auf dem Handy dauert "
            + "eine Partie dann etwa eine halbe Minute."));

        list.addView(header("Threads (Handy)"));
        String[] threads = new String[CoachSettings.THREADS.length];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = CoachSettings.THREADS[i] == 0 ? "Auto" : String.valueOf(CoachSettings.THREADS[i]);
        }
        list.addView(segments(threads, CoachSettings.threadsIndex(), CoachSettings::setThreadsIndex), cardParams());
        list.addView(header("Hash in MB (Handy)"));
        String[] hashes = new String[CoachSettings.HASHES.length];
        for (int i = 0; i < hashes.length; i++) {
            hashes[i] = CoachSettings.HASHES[i] == 0 ? "Auto" : String.valueOf(CoachSettings.HASHES[i]);
        }
        list.addView(segments(hashes, CoachSettings.hashIndex(), CoachSettings::setHashIndex), cardParams());
        list.addView(caption("Auto richtet beides nach dem Handy aus. Für den Computer gelten die Werte unter "
            + "Analyse auf deinem Computer."));

        list.addView(header("Wie streng"));
        list.addView(segments(new String[]{"Streng", "Normal", "Locker"}, CoachSettings.sensitivityIndex(),
            CoachSettings::setSensitivityIndex), cardParams());
        list.addView(caption("Normal ist die Grenze, die Lichess für Ungenauigkeit, Fehler und Patzer benutzt. "
            + "Streng zählt mehr Züge, Locker weniger. Gilt für neu analysierte Partien."));
    }

    private void renderCoachPuzzles() {
        list.addView(header("Puzzles pro Runde"));
        list.addView(segments(new String[]{"10", "25", "50", "100"}, CoachSettings.puzzleCountIndex(),
            CoachSettings::setPuzzleCountIndex), cardParams());
        list.addView(caption("So viele auf einmal: fällige Wiederholungen zuerst, dann die teuersten Fehler."));
        LinearLayout puzzles = card();
        list.addView(puzzles, cardParams());
        puzzles.addView(switchRow("Auch Ungenauigkeiten als Puzzle", null, CoachSettings.inaccuracyPuzzles(),
            CoachSettings::setInaccuracyPuzzles));

        list.addView(header("Stimme"));
        if (Features.coachVoicePatched()) {
            list.addView(segments(new String[]{"Coach-Stimme", "Handy-Stimme"}, CoachSettings.voiceEngine(), engine -> {
                CoachSettings.setVoiceEngine(engine);
                CoachVoice.sample(activity());
                render();
            }), cardParams());
            if (CoachSettings.voiceEngine() == 0) {
                int person = CoachSettings.voicePerson();
                list.addView(segments(new String[]{"Frau", "Mann"}, person / 5, group -> {
                    CoachSettings.setVoicePerson(group * 5 + CoachSettings.voicePerson() % 5);
                    CoachVoice.sample(activity());
                }), cardParams());
                list.addView(segments(new String[]{"1", "2", "3", "4", "5"}, person % 5, number -> {
                    CoachSettings.setVoicePerson(CoachSettings.voicePerson() / 5 * 5 + number);
                    CoachVoice.sample(activity());
                }), cardParams());
            }
            String problem = CoachVoice.ownProblem();
            list.addView(caption((CoachSettings.voiceEngine() == 0 ? "Tipp eine Stimme an, um sie zu hören. Beim ersten Mal lädt "
                + "sie ein paar Sekunden. Alle laufen ohne Internet." : "Das ist die Sprachausgabe von Android.")
                + (problem == null ? "" : " Die Coach-Stimme ist zuletzt ausgefallen: " + problem)));
            list.addView(segments(new String[]{"Langsam", "Normal", "Schnell"}, CoachSettings.voiceSpeedIndex(),
                CoachSettings::setVoiceSpeedIndex), cardParams());
        }
        LinearLayout voice = card();
        list.addView(voice, cardParams(8));
        voice.addView(switchRow("Coach erklärt mit Stimme",
            "Nach jedem Fehler-Puzzle und bei Warum? in der Partieanalyse.",
            CoachSettings.voice(), CoachSettings::setVoice));
        int[] kindBits = {CoachSettings.INACCURACY, CoachSettings.MISTAKE, CoachSettings.BLUNDER};
        String[] kindNames = {"Ungenauigkeiten erklären", "Fehler erklären", "Patzer erklären"};
        for (int i = 0; i < kindBits.length; i++) {
            int bit = kindBits[i];
            voice.addView(divider(16));
            voice.addView(switchRow(kindNames[i], null, (CoachSettings.voiceKinds() & bit) != 0,
                checked -> CoachSettings.setVoiceKind(bit, checked)));
        }
        voice.addView(divider(16));
        voice.addView(actionRow("Gelöste Fehler-Puzzles zurücksetzen",
            CoachSettings.donePuzzles().size() + " gelöst, " + CoachSettings.repetition().size() + " in Wiederholung", () -> {
                CoachSettings.resetDonePuzzles();
                render();
            }));
        list.addView(header("Tägliche Erinnerung"));
        String[] hours = new String[CoachSettings.REMINDER_HOURS.length];
        for (int i = 0; i < hours.length; i++) {
            hours[i] = CoachSettings.REMINDER_HOURS[i] == 0 ? "Aus" : CoachSettings.REMINDER_HOURS[i] + " Uhr";
        }
        list.addView(segments(hours, CoachSettings.reminderIndex(), index -> {
            CoachSettings.setReminderIndex(index);
            DayReminder.changed(activity());
        }), cardParams());
        list.addView(caption("Nur wenn dein Tagesplan noch offen ist. Nach einem Neustart des Handys erst wieder, wenn du die "
            + "App geöffnet hast."));
        list.addView(caption("Du findest die Puzzles unter Taktikaufgaben, Kachel \"Meine Fehler-Puzzles\". Falsch "
            + "gelöste kommen nach 1, 3 und 7 Tagen wieder."));
    }

    private void renderCoachReport() {
        list.addView(header("Fehlermuster"));
        list.addView(segments(new String[]{"5", "8", "12"}, CoachSettings.patternCountIndex(),
            CoachSettings::setPatternCountIndex), cardParams());
        list.addView(caption("So viele Fehlermuster stehen oben im Bericht."));
        list.addView(header("Trend"));
        list.addView(segments(new String[]{"5", "10", "20"}, CoachSettings.trendWindowIndex(),
            CoachSettings::setTrendWindowIndex), cardParams());
        list.addView(caption("Der Trend vergleicht diese letzten Partien mit den davor."));
        list.addView(header("Trainer"));
        list.addView(segments(new String[]{"Alles", "Eröffnungen", "Fehler"}, CoachSettings.trainer(),
            CoachSettings::setTrainer), cardParams());
        list.addView(caption("Eröffnungen: nur Fehler aus den ersten 10 Zügen, also dein Repertoire. "
            + "Fehler: alles danach. Das gilt für den Bericht und für die Puzzles im Puzzle-Tab."));
    }

    private static String[] labels(int[] values, String unit) {
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) labels[i] = values[i] + unit;
        return labels;
    }

    private void askNumber(String title, String hint, int now, java.util.function.IntConsumer save) {
        EditText field = dialogField(String.valueOf(now));
        field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        field.setHint(hint);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(title)
            .setMessage(hint)
            .setView(inset(field))
            .setPositiveButton("Speichern", (dialog, which) -> {
                try {
                    save.accept(Integer.parseInt(field.getText().toString().trim()));
                } catch (NumberFormatException ignored) {
                    Utils.toast("Bitte eine Zahl eintippen");
                }
                render();
            })
            .setNegativeButton("Abbrechen", null)
            .show();
    }

    private void askCoachName() {
        EditText field = dialogField(CoachSettings.typedName());
        field.setHint("Leer lassen: automatisch aus der App");
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Chess.com-Name")
            .setView(inset(field))
            .setPositiveButton("Speichern", (dialog, which) -> {
                CoachSettings.setUsername(field.getText().toString());
                render();
            })
            .setNegativeButton("Abbrechen", null)
            .show();
    }

    /** Great and Brilliant marks: the switch that asks for Great, and the brilliant moves reviews found. */
    private void renderGreatMoves() {
        boolean stockfish = Features.stockfishPatched();
        boolean computer = GameReview.computerReview();
        boolean marks = GameReview.marksMoves();

        list.addView(header("Marks"));
        if (stockfish || computer) {
            list.addView(switchRow("Great moves", "chess.com's \"!\" for the only good move.",
                GameReview.greatMoves(), GameReview::setGreatMoves));
            list.addView(caption("Brilliant is marked either way; Great needs a second line."));
        } else {
            list.addView(caption("Needs Local Stockfish or Stockfish on your computer."));
        }

        if (marks) {
            // What chess.com sells as Insights is counted on its own servers; these are the brilliant
            // moves the reviews on this phone actually found.
            GameReview.Brilliants brilliants = GameReview.savedBrilliants();
            list.addView(header("Brilliant moves"));
            if (brilliants.games > 0) {
                LinearLayout found = card();
                list.addView(found, cardParams());
                String moves = brilliants.moves.size() == 1 ? "1 move" : brilliants.moves.size() + " moves";
                String games = brilliants.games == 1 ? "1 game" : brilliants.games + " games";
                found.addView(infoRow("Found by your reviews", moves + " in " + games));
                int shown = Math.min(brilliants.moves.size(), 20);
                for (int i = 0; i < shown; i++) {
                    GameReview.Brilliants.Move move = brilliants.moves.get(i);
                    if (move.url != null) {
                        found.addView(actionRow(move.label, move.game, () -> browse(move.url)));
                    } else {
                        found.addView(infoRow(move.label, move.game));
                    }
                }
                if (brilliants.moves.size() > shown) {
                    found.addView(caption("And " + (brilliants.moves.size() - shown) + " more."));
                }
            }
            LinearLayout report = card();
            list.addView(report, cardParams());
            report.addView(actionRow("Report a wrong mark",
                "Opens a GitHub issue with the game and the move.",
                () -> browse(REPORT_BRILLIANT)));
            list.addView(caption(brilliants.games > 0
                ? "Read from the reviews saved on this phone."
                : "None yet: a reviewed game can show one here."));
        }
    }

    /**
     * Discord Rich Presence: the account, the switch, and the status the session asks for. The
     * browser does the login; nothing here ever sees a password.
     */
    private void renderDiscord() {
        if (!DiscordAuth.configured(this)) {
            list.addView(header("Discord"));
            list.addView(caption("This build has no Discord application, so an account cannot be "
                + "connected yet. Nothing is sent anywhere while that is so."));
            return;
        }

        boolean linked = DiscordAuth.linked();
        list.addView(header("Account"));
        LinearLayout account = card();
        list.addView(account, cardParams());
        if (linked) {
            String name = DiscordPresence.userName();
            account.addView(infoRow("Connected", name.isEmpty() ? "Discord account" : name));
            account.addView(divider(16));
            account.addView(actionRow("Disconnect", "Forgets the Discord link on this phone.", () -> {
                DiscordAuth.signOut();
                DiscordPresence.refresh();
                render();
            }));
        } else {
            account.addView(actionRow("Connect Discord",
                "Discord opens in your browser; no password is typed here.", this::connectDiscord));
            list.addView(caption("Friends see your activity while this phone is connected. Discord "
                + "shows it under this bundle's own Discord application name, not chess.com."));
            return;
        }

        list.addView(header("What friends see"));
        LinearLayout rows = card();
        list.addView(rows, cardParams());
        rows.addView(switchRow("Show my chess.com activity",
            "A game, a review, a puzzle: whatever is open on this phone.",
            Features.isEnabled(Features.DISCORD), checked -> {
                Features.setEnabled(Features.DISCORD, checked);
                DiscordPresence.refresh();
            }));
        rows.addView(divider(16));
        rows.addView(infoRow("Connection", DiscordPresence.state()));

        list.addView(header("Status while connected"));
        String[] names = {"Online", "Idle", "Do not disturb"};
        String[] values = {DiscordSettings.ONLINE, DiscordSettings.IDLE, DiscordSettings.DND};
        int selected = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(DiscordSettings.status())) selected = i;
        }
        list.addView(segments(names, selected, index -> {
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
    private void renderLogs() {
        list.addView(header("What is kept"));
        LinearLayout keep = card();
        list.addView(keep, cardParams());
        keep.addView(switchRow("Keep logs on this phone",
            "This app's own entries; other apps and games do not appear.",
            Features.isEnabled(Features.LOGS), checked -> {
                Features.setEnabled(Features.LOGS, checked);
                restartNeeded();
            }));
        keep.addView(divider(16));
        keep.addView(infoRow("On this phone", AppLog.describe()));

        list.addView(header("The log"));
        LinearLayout actions = card();
        list.addView(actions, cardParams());
        actions.addView(actionRow("Open the log",
            "The newest entries, oldest first.", () ->
            Utils.startScreen(this, new Intent(this, LogsActivity.class))));
        actions.addView(divider(16));
        actions.addView(actionRow("Clear", "Deletes what is kept on this phone.", () -> {
            AppLog.clear();
            render();
        }));

        list.addView(caption("Logs stay on this phone and are sent nowhere unless you copy or share "
            + "them. Android hides the logs of other apps, so the system's own messages are not here."));
    }

    private void connectDiscord() {
        try {
            browse(DiscordAuth.begin(this));
        } catch (Throwable failure) {
            Utils.logError("Discord login could not start", failure);
            Utils.toast("Could not open Discord's login.");
        }
    }

    private void lichessMethodChoice() {
        list.addView(header("Analyze with Lichess"));
        boolean board = GameReview.LICHESS_BOARD.equals(GameReview.lichessMethod());
        list.addView(segments(new String[]{"Lichess's servers", "Analysis board"}, board ? 1 : 0,
            index -> GameReview.setLichessMethod(index == 1 ? GameReview.LICHESS_BOARD : GameReview.LICHESS_SERVERS)),
            cardParams());
        list.addView(caption(board
            ? "Opens on Lichess's analysis board; no account needed."
            : "Lichess analyses for your account; 40 a day. Log in once."));
    }

    /** How hard Local Stockfish looks: each depth is a budget Lichess's own servers use. */
    private void reviewDepthChoice() {
        list.addView(header("Local Stockfish depth"));
        int depth = GameReview.reviewDepthIndex();
        list.addView(segments(GameReview.REVIEW_DEPTH_NAMES, depth, GameReview::setReviewDepthIndex), cardParams());
        String[] meaning = {
            "The quickest: 100,000 positions a move.",
            "300,000 positions a move, as Lichess's own automatic analysis.",
            "1,000,000 positions a move, what Lichess spends when you ask it to analyse, so the numbers "
                + "match Analyze with Lichess. About three times as long as Standard.",
            "5,000,000 positions a move, the most. About five times as long as Deep.",
        };
        list.addView(caption(meaning[depth] + " Works offline on this phone."));
    }

    /**
     * Stockfish on the computer: sf-bridge's address and token, its own depth and thread count, a
     * connection test and a benchmark.
     */
    private void renderComputerReview() {
        list.addView(header("Connection"));
        String host = BridgeSettings.host();
        String token = BridgeSettings.token();
        LinearLayout rows = card();
        list.addView(rows, cardParams());
        rows.addView(actionRow("Computer address",
            host.isEmpty() ? "Not set" : BridgeSettings.address(), this::askComputerAddress));
        rows.addView(divider(16));
        rows.addView(actionRow("Token",
            token.isEmpty() ? "Not set" : "…" + token.substring(Math.max(0, token.length() - 4)),
            this::askComputerToken));
        rows.addView(divider(16));
        rows.addView(actionRow("Test the connection",
            "Asks the computer's Stockfish to say hello.", this::testComputerBridge));
        rows.addView(divider(16));
        rows.addView(actionRow("Benchmark your computer",
            "Times the four depths on the computer.", this::benchmarkComputer));

        list.addView(header("Computer Stockfish depth"));
        list.addView(segments(GameReview.REVIEW_DEPTH_NAMES, GameReview.computerDepthIndex(),
            GameReview::setComputerDepthIndex), cardParams());
        list.addView(caption("A phone budget is seconds here; Standard or Deep is enough."));

        int[] threadChoices = {0, 2, 4, 6, 8, 12};
        String[] threadNames = {"Auto", "2", "4", "6", "8", "12"};
        int selected = 0;
        for (int i = 1; i < threadChoices.length; i++) {
            if (threadChoices[i] == BridgeSettings.threads()) selected = i;
        }
        list.addView(header("Computer Stockfish threads"));
        list.addView(segments(threadNames, selected, index -> BridgeSettings.setThreads(threadChoices[index])),
            cardParams());
        list.addView(caption("Auto uses every core the computer has, 32 MB of hash each."));
    }

    /** Find the computer on the network: sweeps this Wi-Fi and keeps the addresses that answered. */
    private void renderNetworkScan() {
        String host = BridgeSettings.host();
        list.addView(header("This network"));
        LinearLayout rows = card();
        list.addView(rows, cardParams());
        rows.addView(infoRow("Computer address", host.isEmpty() ? "Not set" : BridgeSettings.address()));
        rows.addView(divider(16));
        rows.addView(actionRow("Find on the network",
            "Sweeps this Wi-Fi on port " + BridgeSettings.port() + " and fills in what answers.",
            this::findComputerBridge));
        rows.addView(divider(16));
        rows.addView(actionRow("Saved addresses", savedAddressesText(), this::showSavedAddresses));
        rows.addView(divider(16));
        rows.addView(switchRow("Find the computer automatically",
            "When no address answers, a review sweeps the Wi-Fi once.",
            BridgeSettings.autoScan(), BridgeSettings::setAutoScan));
        list.addView(caption("Keep only an address your router does not hand out by lease."));
    }

    /** "2 addresses", or the note that nothing has worked yet. */
    private static String savedAddressesText() {
        int count = BridgeSettings.saved().size();
        if (count == 0) return "None yet: saved after a review connects.";
        return count == 1 ? "1 address" : count + " addresses";
    }

    /** The addresses that worked, to pick one from or to throw away. */
    private void showSavedAddresses() {
        final List<String> saved = BridgeSettings.saved();
        if (saved.isEmpty()) {
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Saved addresses")
                .setMessage("Addresses are kept after a review connects through them. Keep only addresses "
                    + "your router does not hand out by lease.")
                .setPositiveButton("OK", null)
                .show();
            return;
        }
        final String[] addresses = saved.toArray(new String[0]);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Saved addresses")
            .setItems(addresses, (dialog, which) -> {
                BridgeSettings.use(addresses[which]);
                render();
                Toast.makeText(this, "Address set to " + addresses[which], Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Forget all", (dialog, which) -> {
                BridgeSettings.forgetAll();
                render();
            })
            .show();
    }

    private void askComputerAddress() {
        String host = BridgeSettings.host();
        EditText field = dialogField(host.isEmpty() ? "" : host + ":" + BridgeSettings.port());
        field.setHint("192.168.1.10:7892");
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Computer address")
            .setView(inset(field))
            .setPositiveButton("Save", (dialog, which) -> {
                BridgeSettings.setHost(field.getText().toString());
                render();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void askComputerToken() {
        EditText field = dialogField(BridgeSettings.token());
        field.setHint("the token sf-bridge printed");
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Bridge token")
            .setView(inset(field))
            .setPositiveButton("Save", (dialog, which) -> {
                BridgeSettings.setToken(field.getText().toString());
                render();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    /**
     * Sweeps the phone's own subnet for sf-bridge on a worker thread, then fills in what answered, so
     * the address never has to be read off ipconfig and does not go stale when the router changes it.
     */
    private void findComputerBridge() {
        final int port = BridgeSettings.port();
        Toast.makeText(this, "Looking for sf-bridge on this network…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            BridgeDiscovery.Result result;
            try {
                result = BridgeDiscovery.find(port);
            } catch (RuntimeException e) {
                result = BridgeDiscovery.Result.NONE;
            }
            final BridgeDiscovery.Result found = result;
            runOnUiThread(() -> showFoundBridges(found, port));
        }, "MorpheBridgeDiscovery").start();
    }

    private void showFoundBridges(BridgeDiscovery.Result result, int port) {
        if (result.devices.isEmpty()) {
            showDialog(new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("No sf-bridge found")
                .setMessage("Nothing answered on port " + port + " in the " + result.scanned
                    + " addresses of this network.\n\nThis phone and your computer have to be on the same "
                    + "Wi-Fi. Guest and office networks often keep devices from reaching each other at all, "
                    + "and Windows blocks the bridge on a network it calls public until the sf-bridge rule "
                    + "is allowed there too.")
                .setPositiveButton("OK", null));
            return;
        }
        if (result.devices.size() == 1) {
            useBridge(result.devices.get(0));
            return;
        }
        final String[] labels = new String[result.devices.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = result.devices.get(i).label();
        showDialog(new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("sf-bridge on this network")
            .setItems(labels, (dialog, which) -> useBridge(result.devices.get(which)))
            .setNegativeButton("Cancel", null));
    }

    private void useBridge(BridgeDiscovery.Device device) {
        BridgeSettings.setPort(device.port);
        BridgeSettings.setHost(device.host);
        BridgeSettings.remember(device.host, device.port);
        render();
        Toast.makeText(this, "Address set to " + device.host + ":" + device.port,
            Toast.LENGTH_SHORT).show();
    }

    /** Asks the computer from a worker thread: a sleeping computer would otherwise freeze this screen. */
    private void testComputerBridge() {
        Toast.makeText(this, "Asking the computer…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String problem = NetEngine.ping();
            runOnUiThread(() -> {
                if (!alive()) return;
                Toast.makeText(this,
                    problem == null ? "The computer answered: its Stockfish is ready" : problem,
                    Toast.LENGTH_LONG).show();
            });
        }, "MorpheBridgeTest").start();
    }

    /**
     * Times the computer on the review's four budgets: one connection, one Stockfish, the start-up
     * measured apart because a review pays it once and not for every move.
     */
    private void benchmarkComputer() {
        Toast.makeText(this, "Benchmarking your computer…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String message;
            try {
                message = benchmarkText(BridgeBenchmark.run());
            } catch (IOException e) {
                message = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            String result = message;
            runOnUiThread(() -> showDialog(new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Computer Stockfish")
                .setMessage(result)
                .setPositiveButton("OK", null)));
        }, "MorpheBridgeBenchmark").start();
    }

    /** Whether this screen is still there to show a result on: the worker may outlive it. */
    private boolean alive() {
        return !closed;
    }

    /** A dialog from a worker's result, dropped when the screen closed while the work ran. */
    private void showDialog(AlertDialog.Builder builder) {
        if (alive()) builder.show();
    }

    private static String benchmarkText(BridgeBenchmark.Report report) {
        StringBuilder text = new StringBuilder();
        text.append(String.format(Locale.ROOT, "Starting Stockfish once: %.2f s%n", report.startupMillis / 1000f));
        text.append(String.format(Locale.ROOT, "threads %d, hash %d MB%n%n", report.threads, report.hashMb));
        for (int i = 0; i < BridgeBenchmark.BUDGETS.length; i++) {
            long nodes = BridgeBenchmark.BUDGETS[i];
            String label = nodes >= 1_000_000 ? (nodes / 1_000_000) + "M" : (nodes / 1_000) + "k";
            text.append(String.format(Locale.ROOT, "%-3s nodes a move: %.2f s%n", label, report.millis[i] / 1000f));
        }
        text.append("\nThe searches are timed on their own: the start above is paid once for a whole "
            + "review, not for every move.");
        return text.toString();
    }

    /** A text field that stays readable on the dialog's own theme. */
    private EditText dialogField(String value) {
        EditText field = new EditText(this);
        field.setText(value);
        field.setSingleLine(true);
        field.setTextColor(TEXT);
        field.setHintTextColor(TEXT_SECONDARY);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(cardColor);
        shape.setCornerRadius(dp(10));
        field.setBackground(shape);
        field.setPadding(dp(14), dp(12), dp(14), dp(12));
        return field;
    }

    private View inset(View view) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(20), dp(8), dp(20), 0);
        wrap.addView(view, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private void renderPuzzles() {
        list.addView(header("Your rating"));
        LinearLayout rating = card();
        list.addView(rating, cardParams());
        TextView value = text(LichessPuzzles.ratingText(), 34, TEXT);
        value.setTypeface(Typeface.DEFAULT_BOLD);
        value.setPadding(dp(16), dp(14), dp(16), 0);
        rating.addView(value);
        TextView record = text(LichessPuzzles.solvedCount() + " solved, " + LichessPuzzles.failedCount() + " failed",
            13, TEXT_SECONDARY);
        record.setPadding(dp(16), dp(2), dp(16), dp(12));
        rating.addView(record);
        rating.addView(divider(16));
        rating.addView(actionRow("Reset rating", "Start over from 1500; it settles again.",
            () -> {
                LichessPuzzles.resetRating();
                render();
            }));

        list.addView(header("Puzzles"));
        int target = LichessPuzzles.targetRating();
        list.addView(segments(new String[]{"Match my rating", "Choose a rating"}, target > 0 ? 1 : 0,
            index -> LichessPuzzles.setTargetRating(index == 1 ? Math.max(target, LichessPuzzles.rating()) : 0)),
            cardParams());
        if (target > 0) list.addView(ratingSlider(target), cardParams(8));

        list.addView(header("Offline puzzles"));
        list.addView(offlinePuzzles(), cardParams());
        list.addView(caption("Lichess's puzzles, solved offline and rated on this phone."));
    }

    /** What is on the phone, a download's progress, or the packs to download. */
    private LinearLayout offlinePuzzles() {
        LinearLayout offline = card();
        Integer progress = LichessPuzzles.downloadProgress();
        boolean deleting = LichessPuzzles.deleting();
        if (deleting) progress = -1;
        // Counted in the background: the page shows again once they are.
        int[] counts = progress == null ? LichessPuzzles.counts(this::render) : null;
        String status = deleting ? "Deleting…"
            : progress != null ? "Downloading…" + (progress >= 0 ? " " + progress + "%" : "")
            : counts == null ? "Counting the puzzles on this phone…"
            : counts[0] == 0 ? "None on this phone yet"
            : String.format(Locale.ROOT, "%,d puzzles on this phone, %,d solved", counts[0], counts[1]);
        TextView statusText = text(status, 15, TEXT);
        statusText.setPadding(dp(16), dp(14), dp(16), dp(14));
        offline.addView(statusText);
        if (progress != null) {
            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setIndeterminate(progress < 0);
            bar.setMax(100);
            bar.setProgress(Math.max(0, progress));
            bar.setProgressTintList(ColorStateList.valueOf(accent | 0xFF000000));
            bar.setIndeterminateTintList(ColorStateList.valueOf(accent | 0xFF000000));
            LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            barParams.setMargins(dp(16), 0, dp(16), dp(14));
            offline.addView(bar, barParams);
            list.postDelayed(this::render, 500);
        } else {
            String[] names = LichessPuzzles.packNames();
            String[] sizes = LichessPuzzles.packSizes();
            for (int i = 0; i < names.length; i++) {
                int pack = i;
                offline.addView(divider(16));
                offline.addView(actionRow("Download " + names[i] + " puzzles", sizes[i], () -> {
                    LichessPuzzles.download(pack);
                    render();
                }));
            }
            if (counts != null && counts[0] > 0) {
                offline.addView(divider(16));
                offline.addView(actionRow("Delete puzzles", "Frees the space; your rating stays.", () -> {
                    LichessPuzzles.deletePuzzles(this::render);
                    render();
                }));
            }
        }
        return offline;
    }

    /** The welcome screens' steps, for the features this app was patched with. */
    private List<String> welcomeSteps() {
        List<String> steps = new ArrayList<>();
        steps.add(WELCOME_THANKS);
        if (Features.gameReviewPatched()) steps.add(WELCOME_REVIEWS);
        if (Features.lichessPuzzlesPatched()) steps.add(WELCOME_PUZZLES);
        return steps;
    }

    private void renderWelcome() {
        List<String> steps = welcomeSteps();
        welcomeStep = Math.max(0, Math.min(welcomeStep, steps.size() - 1));
        String step = steps.get(welcomeStep);
        if (steps.size() > 1) list.addView(stepDots(steps.size(), welcomeStep));
        if (WELCOME_THANKS.equals(step)) {
            try {
                ImageView appIcon = new ImageView(this);
                appIcon.setImageDrawable(getPackageManager().getApplicationIcon(getApplicationInfo()));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(72), dp(72));
                params.setMargins(dp(28), dp(24), 0, 0);
                list.addView(appIcon, params);
            } catch (Throwable ignored) {
                // No icon to show.
            }
            list.addView(headline("Thanks for patching!"));
            list.addView(lead("Sigma Patches is ready. Everything it adds is in More → Sigma Patches, "
                + "where each part can be turned on or off and set up."));
            if (steps.size() > 1) list.addView(lead("First, a couple of quick choices."));
        } else if (WELCOME_REVIEWS.equals(step)) {
            // What these screens show is what is used, so the Lichess method is set from the start.
            if (GameReview.lichessMethod() == null) GameReview.setLichessMethod(GameReview.LICHESS_SERVERS);
            list.addView(headline("Game reviews"));
            boolean localReview = Features.stockfishPatched();
            boolean computerReview = GameReview.computerReview();
            if (localReview || computerReview) {
                list.addView(lead("Game Review asks who reviews each game: chess.com"
                    + (localReview ? ", Local Stockfish on this phone (offline)" : "")
                    + (computerReview ? ", Stockfish on your computer" : "")
                    + " or Lichess (online). The engines and Lichess judge moves the Lichess way."));
                if (localReview) reviewDepthChoice();
            } else {
                list.addView(lead("Game Review asks who reviews each game: chess.com or Lichess (online). Lichess's "
                    + "reviews show in chess.com's own screen, with Lichess's marks."));
            }
            lichessMethodChoice();
            list.addView(caption("You can change these any time in More → Sigma Patches → Game Review."));
        } else {
            list.addView(headline("Lichess puzzles"));
            list.addView(lead("Puzzles from Lichess are solved offline in chess.com's own puzzle screen, with "
                + "a rating worked out on this phone. Download some now? You can also skip this."));
            list.addView(header("Offline puzzles"));
            list.addView(offlinePuzzles(), cardParams());
            list.addView(caption("You can download more or delete them any time in More → Sigma "
                + "Patches → Lichess Puzzles."));
        }
        boolean last = welcomeStep == steps.size() - 1;
        welcomeButton.setText(last ? "Done" : "Next");
        welcomeButton.setOnClickListener(view -> {
            if (last) {
                close();
            } else {
                welcomeStep++;
                render();
            }
        });
    }

    /** Where the welcome screens are: a dot for each, the current one in the accent colour. */
    private View stepDots(int count, int current) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, dp(8), 0, 0);
        for (int i = 0; i < count; i++) {
            View dot = new View(this);
            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            shape.setColor(i == current ? accent | 0xFF000000 : lineColor);
            dot.setBackground(shape);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(8), dp(8));
            params.setMargins(dp(4), 0, dp(4), 0);
            row.addView(dot, params);
        }
        return row;
    }

    private TextView headline(String value) {
        TextView headline = text(value, 28, TEXT);
        headline.setTypeface(Typeface.DEFAULT_BOLD);
        headline.setPadding(dp(28), dp(20), dp(28), dp(6));
        return headline;
    }

    private TextView lead(String value) {
        TextView lead = text(value, 16, TEXT_SECONDARY);
        lead.setPadding(dp(28), dp(8), dp(28), dp(4));
        lead.setLineSpacing(dp(2), 1f);
        return lead;
    }

    /** A rating picker for the puzzles, 400 to 3000 in steps of 25. */
    private View ratingSlider(int rating) {
        LinearLayout row = card();
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        TextView label = text("Puzzles near " + rating, 15, TEXT);
        row.addView(label);
        SeekBar slider = new SeekBar(this);
        slider.setMax((3000 - 400) / 25);
        slider.setProgress((Math.max(400, Math.min(3000, rating)) - 400) / 25);
        slider.setProgressTintList(ColorStateList.valueOf(accent | 0xFF000000));
        slider.setThumbTintList(ColorStateList.valueOf(accent | 0xFF000000));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                label.setText("Puzzles near " + (400 + value * 25));
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                LichessPuzzles.setTargetRating(400 + bar.getProgress() * 25);
            }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        row.addView(slider, params);
        return row;
    }

    /** A list row that only says something: no click, no ripple. */
    private View infoRow(String title, String summary) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(10), dp(16), dp(10));
        row.addView(texts(title, summary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View actionRow(String title, String summary, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        row.setMinimumHeight(dp(56));
        row.setBackground(ripple());
        TextView titleText = text(title, 16, accent);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(titleText);
        if (summary != null) {
            TextView detail = text(summary, 13, TEXT_SECONDARY);
            detail.setPadding(0, dp(2), 0, 0);
            texts.addView(detail);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(view -> action.run());
        return row;
    }

    /** Two ranks of a board in the given colours. */
    private View boardPreview(int dark, int light) {
        return new View(this) {
            private final Paint paint = new Paint();
            private final Path clip = new Path();
            private final RectF bounds = new RectF();

            @Override
            protected void onDraw(Canvas canvas) {
                float size = Math.min(getWidth() / 8f, getHeight() / 2f);
                float left = (getWidth() - size * 8) / 2;
                bounds.set(left, 0, left + size * 8, size * 2);
                clip.reset();
                clip.addRoundRect(bounds, dp(6), dp(6), Path.Direction.CW);
                canvas.save();
                canvas.clipPath(clip);
                for (int row = 0; row < 2; row++) {
                    for (int column = 0; column < 8; column++) {
                        paint.setColor((row + column) % 2 == 0 ? light : dark);
                        canvas.drawRect(left + column * size, row * size, left + (column + 1) * size,
                            (row + 1) * size, paint);
                    }
                }
                canvas.restore();
            }
        };
    }

    /** A 3×3 corner of a board, ringed in the accent colour when chosen. */
    private View miniBoard(int dark, int light, boolean selected) {
        return new View(this) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path clip = new Path();
            private final RectF bounds = new RectF();

            @Override
            protected void onDraw(Canvas canvas) {
                float side = Math.min(getWidth(), getHeight());
                float ring = dp(3);
                float left = (getWidth() - side) / 2 + ring * 1.5f, top = (getHeight() - side) / 2 + ring * 1.5f;
                float inner = side - ring * 3, square = inner / 3;
                bounds.set(left, top, left + inner, top + inner);
                clip.reset();
                clip.addRoundRect(bounds, dp(6), dp(6), Path.Direction.CW);
                canvas.save();
                canvas.clipPath(clip);
                paint.setStyle(Paint.Style.FILL);
                for (int row = 0; row < 3; row++) {
                    for (int column = 0; column < 3; column++) {
                        paint.setColor((row + column) % 2 == 0 ? light : dark);
                        canvas.drawRect(left + column * square, top + row * square,
                            left + (column + 1) * square, top + (row + 1) * square, paint);
                    }
                }
                canvas.restore();
                if (selected) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(ring);
                    paint.setColor(accent);
                    bounds.inset(-ring, -ring);
                    canvas.drawRoundRect(bounds, dp(8), dp(8), paint);
                }
            }
        };
    }

    /** A round swatch, with a ring and a check when chosen. */
    private View dot(int color, boolean selected) {
        return new View(this) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path check = new Path();

            @Override
            protected void onDraw(Canvas canvas) {
                float cx = getWidth() / 2f, cy = getHeight() / 2f;
                float radius = Math.min(getWidth(), getHeight()) / 2f - dp(3);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(color | 0xFF000000);
                canvas.drawCircle(cx, cy, selected ? radius - dp(4) : radius, paint);
                if (!selected) return;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2.5f));
                paint.setColor(TEXT);
                canvas.drawCircle(cx, cy, radius, paint);
                float s = radius * 0.32f;
                check.reset();
                check.moveTo(cx - s, cy);
                check.lineTo(cx - s * 0.25f, cy + s * 0.75f);
                check.lineTo(cx + s * 1.1f, cy - s * 0.7f);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setColor(contrast(color));
                canvas.drawPath(check, paint);
            }
        };
    }

    /** What the accent looks like: a chess.com button, a switch, a link and the shades. */
    private View accentPreview(int color) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int[] ladder = Accent.ladder(color);

        TextView button = text("Play", 17, contrast(color));
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        GradientDrawable edge = new GradientDrawable();
        edge.setColor(ladder[7]);
        edge.setCornerRadius(dp(10));
        GradientDrawable face = new GradientDrawable();
        face.setColor(color | 0xFF000000);
        face.setCornerRadius(dp(10));
        LayerDrawable shape = new LayerDrawable(new Drawable[] {edge, face});
        shape.setLayerInset(1, 0, 0, 0, dp(4));
        button.setBackground(shape);
        button.setPadding(dp(28), dp(10), dp(28), dp(14));
        row.addView(button);

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.END);
        Switch sample = new Switch(this);
        tint(sample, color);
        sample.setChecked(true);
        sample.setClickable(false);
        sample.setFocusable(false);
        side.addView(sample, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView link = text("Best move", 15, color | 0xFF000000);
        link.setTypeface(Typeface.DEFAULT_BOLD);
        link.setPadding(0, dp(6), 0, 0);
        side.addView(link, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(side, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        column.addView(row);

        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable rounded = new GradientDrawable();
        rounded.setCornerRadius(dp(8));
        rounded.setColor(Color.TRANSPARENT);
        strip.setBackground(rounded);
        strip.setClipToOutline(true);
        for (int shade : ladder) {
            View swatch = new View(this);
            swatch.setBackgroundColor(shade);
            strip.addView(swatch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        LinearLayout.LayoutParams stripParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(20));
        stripParams.topMargin = dp(16);
        column.addView(strip, stripParams);
        return column;
    }

    /** Black or white, whichever reads better on the colour. */
    private static int contrast(int color) {
        double luminance = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255;
        return luminance > 0.62 ? 0xFF262421 : TEXT;
    }

    private interface OnChecked {
        void onChecked(boolean checked);
    }

    private interface OnIndex {
        void onIndex(int index);
    }

    /** One of a few choices, as a row of pills. */
    private View segments(String[] names, int selected, OnIndex onIndex) {
        LinearLayout row = card();
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(6), dp(6), dp(6), dp(6));
        for (int i = 0; i < names.length; i++) {
            int index = i;
            boolean chosen = i == selected;
            TextView pill = text(names[i], 14, chosen ? contrast(accent) : TEXT);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(dp(8), dp(10), dp(8), dp(10));
            if (chosen) {
                GradientDrawable shape = new GradientDrawable();
                shape.setColor(accent | 0xFF000000);
                shape.setCornerRadius(dp(10));
                pill.setBackground(shape);
            } else {
                pill.setBackground(ripple());
            }
            pill.setOnClickListener(view -> {
                onIndex.onIndex(index);
                render();
            });
            row.addView(pill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return row;
    }

    private View featureRow(Features.Feature feature) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(64));

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.HORIZONTAL);
        main.setGravity(Gravity.CENTER_VERTICAL);
        main.setPadding(dp(16), dp(12), dp(8), dp(12));
        main.setMinimumHeight(dp(64));
        main.setBackground(ripple());
        View icon = icon(feature.icon, accent);
        if (icon != null) main.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textParams.setMarginStart(icon != null ? dp(16) : 0);
        main.addView(texts(German.text(feature.title), German.text(feature.summary)), textParams);
        if (feature.page != null) {
            View chevron = icon("glyph_arrow_chevron_right", TEXT_SECONDARY);
            if (chevron == null) chevron = text("›", 22, TEXT_SECONDARY);
            LinearLayout.LayoutParams chevronParams = new LinearLayout.LayoutParams(dp(20), dp(20));
            chevronParams.setMarginStart(dp(8));
            main.addView(chevron, chevronParams);
        }
        row.addView(main, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch toggle = toggle(Features.isEnabled(feature.id), checked -> {
            Features.setEnabled(feature.id, checked);
            if (NEED_RESTART.contains(feature.id)) restartNeeded();
        });
        if (feature.page != null) {
            View separator = new View(this);
            separator.setBackgroundColor(lineColor);
            row.addView(separator, new LinearLayout.LayoutParams(Math.max(1, dp(1)), dp(36)));
            main.setOnClickListener(view -> open(feature.page));
        } else {
            main.setOnClickListener(view -> toggle.toggle());
        }
        LinearLayout.LayoutParams switchParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        switchParams.setMarginStart(dp(12));
        switchParams.setMarginEnd(dp(12));
        row.addView(toggle, switchParams);
        return row;
    }

    private LinearLayout texts(String title, String summary) {
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = text(title, 16, TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        texts.addView(name);
        if (summary != null) {
            TextView detail = text(summary, 13, TEXT_SECONDARY);
            detail.setPadding(0, dp(2), 0, 0);
            texts.addView(detail);
        }
        return texts;
    }

    /** Something to open or change: white with a chevron, as in the app's own settings. */
    private View pageRow(String title, String summary, Runnable click) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(12), dp(12), dp(12));
        row.setMinimumHeight(dp(56));
        row.setBackground(ripple());
        row.addView(texts(title, summary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        View chevron = icon("glyph_arrow_chevron_right", TEXT_SECONDARY);
        if (chevron == null) chevron = text("›", 22, TEXT_SECONDARY);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMarginStart(dp(12));
        row.addView(chevron, params);
        row.setOnClickListener(view -> click.run());
        return row;
    }

    private View switchRow(String title, String summary, boolean checked, OnChecked onChecked) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(12), dp(12), dp(12));
        row.setMinimumHeight(dp(56));
        row.setBackground(ripple());
        row.addView(texts(title, summary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch toggle = toggle(checked, onChecked);
        LinearLayout.LayoutParams switchParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        switchParams.setMarginStart(dp(12));
        row.addView(toggle, switchParams);
        row.setOnClickListener(view -> toggle.toggle());
        return row;
    }

    private View reorderRow(String title, boolean checked, OnChecked onChecked, Runnable up, Runnable down) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(4), dp(8), dp(4));
        row.setMinimumHeight(dp(52));

        TextView label = text(title, 16, checked ? TEXT : TEXT_SECONDARY);
        Switch toggle = toggle(checked, isChecked -> {
            label.setTextColor(isChecked ? TEXT : TEXT_SECONDARY);
            onChecked.onChecked(isChecked);
        });
        row.addView(toggle);

        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.setMarginStart(dp(12));
        row.addView(label, labelParams);
        label.setOnClickListener(view -> toggle.toggle());

        row.addView(arrow(true, up));
        row.addView(arrow(false, down));
        return row;
    }

    /** A colour with its hex value; tapping it opens the colour picker. */
    private View colorRow(String title, int color, ColorPicker.Listener onColor) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(8), dp(16), dp(8));
        row.setMinimumHeight(dp(56));
        row.setBackground(ripple());
        GradientDrawable swatch = new GradientDrawable();
        swatch.setColor(color | 0xFF000000);
        swatch.setCornerRadius(dp(6));
        swatch.setStroke(Math.max(1, dp(1)), 0x33FFFFFF);
        View box = new View(this);
        box.setBackground(swatch);
        row.addView(box, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView label = text(title, 16, TEXT);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.setMarginStart(dp(16));
        row.addView(label, labelParams);
        row.addView(text(String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF), 15, TEXT_SECONDARY));
        row.setOnClickListener(view -> {
            Activity owner = activity();
            if (owner == null) return;
            ColorPicker.show(owner, title, color, picked -> {
                onColor.onColor(picked);
                render();
            });
        });
        return row;
    }

    /** A tappable swatch with its name below. */
    private View choice(View swatch, int sizeDp, String name, boolean selected, Runnable onClick) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(4), dp(10), dp(4), dp(8));
        cell.setBackground(ripple());
        cell.addView(swatch, new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        TextView label = text(name, 12, selected ? accent : TEXT_SECONDARY);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setPadding(0, dp(4), 0, 0);
        cell.addView(label, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));
        cell.setOnClickListener(view -> onClick.run());
        return cell;
    }

    /** Cells in rows of {@code columns}, on a card. */
    private LinearLayout grid(int columns, List<View> cells) {
        LinearLayout grid = card();
        grid.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout row = null;
        for (int i = 0; i < cells.size(); i++) {
            if (i % columns == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row);
            }
            row.addView(cells.get(i), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        // Keep the last row's cells the same width as the others.
        for (int i = cells.size() % columns; i > 0 && i < columns; i++) {
            row.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1f));
        }
        return grid;
    }

    private Switch toggle(boolean checked, OnChecked onChecked) {
        Switch toggle = new Switch(this);
        tint(toggle, accent);
        toggle.setChecked(checked);
        toggle.setOnCheckedChangeListener((button, isChecked) -> onChecked.onChecked(isChecked));
        return toggle;
    }

    private static void tint(Switch toggle, int color) {
        int[][] states = {new int[] {android.R.attr.state_checked}, new int[] {}};
        toggle.setThumbTintList(new ColorStateList(states, new int[] {color | 0xFF000000, 0xFFD0CFCD}));
        toggle.setTrackTintList(new ColorStateList(states, new int[] {(color & 0xFFFFFF) | 0x80000000, 0x55FFFFFF}));
    }

    private View arrow(boolean up, Runnable action) {
        int color = action == null ? 0x33FFFFFF : TEXT;
        View arrow = icon(up ? "glyph_arrow_chevron_top" : "glyph_arrow_chevron_bottom", color);
        if (arrow != null) {
            ((ImageView) arrow).setScaleType(ImageView.ScaleType.CENTER);
        } else {
            TextView text = text(up ? "▲" : "▼", 16, color);
            text.setGravity(Gravity.CENTER);
            arrow = text;
        }
        arrow.setContentDescription(up ? "Move up" : "Move down");
        arrow.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        if (action != null) {
            arrow.setBackground(ripple());
            arrow.setOnClickListener(view -> action.run());
        }
        return arrow;
    }

    private View restartBar() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(10), dp(12), dp(10));
        row.addView(text(German.text("Restart the app to apply your changes"), 14, TEXT),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        restartButton = text(German.text("Restart"), 15, TEXT);
        restartButton.setTypeface(Typeface.DEFAULT_BOLD);
        restartButton.setPadding(dp(18), dp(8), dp(18), dp(11));
        restartButton.setOnClickListener(view -> restartApp());
        row.addView(restartButton);
        return row;
    }

    private LinearLayout toolbar(String titleText) {
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout content = new LinearLayout(this);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setMinimumHeight(dp(56));

        View back = backButton();
        back.setOnClickListener(view -> {
            if (!goBack()) close();
        });
        content.addView(back, new LinearLayout.LayoutParams(dp(56), dp(56)));

        titleView = text(titleText, 20, TEXT);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setSingleLine(true);
        titleView.setGravity(Gravity.CENTER);
        if (page == null) glow(titleView);
        content.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // As wide as the back button, so the title sits in the middle as in the app.
        content.addView(new View(this), new LinearLayout.LayoutParams(dp(56), dp(56)));

        toolbar.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));
        return toolbar;
    }

    /** The main title glows in the accent colour, softly pulsing. */
    private void glow(TextView title) {
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        // Room around the text so the glow isn't cut off at the view's edges.
        title.setPadding(dp(12), dp(12), dp(12), dp(12));
        float low = dp(3), high = dp(13);
        title.setShadowLayer(high, 0, 0, 0xFF000000 | (Accent.current() & 0xFFFFFF));
        glow = ValueAnimator.ofFloat(0f, 1f);
        glow.setDuration(1600);
        glow.setRepeatMode(ValueAnimator.REVERSE);
        glow.setRepeatCount(ValueAnimator.INFINITE);
        glow.setInterpolator(new AccelerateDecelerateInterpolator());
        glow.addUpdateListener(animation -> {
            float amount = (float) animation.getAnimatedValue();
            int alpha = Math.round(150 + 105 * amount);
            title.setShadowLayer(low + (high - low) * amount, 0, 0, (alpha << 24) | (accent & 0xFFFFFF));
        });
        glow.start();
    }

    private View backButton() {
        View icon = icon("glyph_arrow_chevron_left", TEXT);
        if (icon instanceof ImageView) {
            ((ImageView) icon).setScaleType(ImageView.ScaleType.CENTER);
            icon.setContentDescription("Back");
            icon.setBackground(ripple());
            return icon;
        }
        TextView text = text("‹", 28, TEXT);
        text.setGravity(Gravity.CENTER);
        text.setContentDescription("Back");
        return text;
    }

    /** One of the app's own glyphs, tinted; null if the app doesn't have it. */
    private ImageView icon(String name, int tint) {
        int id = Utils.resourceId(name, "drawable");
        if (id == 0) return null;
        try {
            Drawable drawable = getDrawable(id);
            if (drawable == null) return null;
            drawable = drawable.mutate();
            drawable.setTint(tint);
            ImageView image = new ImageView(this);
            image.setImageDrawable(drawable);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            return image;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(CoachStyle.card(cardColor, dp(10), dp(1)));
        card.setClipToOutline(true);
        return card;
    }

    private LinearLayout.LayoutParams cardParams() {
        return cardParams(0);
    }

    private LinearLayout.LayoutParams cardParams(int topDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(12), dp(topDp), dp(12), 0);
        return params;
    }

    private Drawable ripple() {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, new ColorDrawable(Color.WHITE));
    }

    private TextView header(String value) {
        TextView header = text(value, 19, TEXT);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setPadding(dp(16), dp(24), dp(16), dp(10));
        return header;
    }

    private View divider(int startDp) {
        View divider = new View(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2));
        params.setMarginStart(dp(startDp));
        divider.setLayoutParams(params);
        divider.setBackgroundColor(lineColor);
        return divider;
    }

    private TextView caption(String value) {
        TextView caption = text(value, 13, TEXT_SECONDARY);
        caption.setPadding(dp(20), dp(10), dp(20), dp(6));
        return caption;
    }

    private TextView text(String value, int sp, int color) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextColor(color);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        return text;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
