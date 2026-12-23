package app.noam.extension.chesscom.settings;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.patternmemory.CoachDialog;
import app.noam.extension.chesscom.patternmemory.CoachIcon;
import app.noam.extension.chesscom.patternmemory.CoachStyle;
import app.noam.extension.chesscom.patternmemory.DayReminder;
import app.noam.extension.chesscom.patternmemory.SelfTestScreen;

/**
 * The Sigma Patches screens, built in code in chess.com's own settings style: the window around the pages, the main
 * list with its search, and the bars. Features with options open their own page. The screen is a plain view tree, so a
 * host can be either a window of its own ({@link MorpheSettingsActivity}) or a dialog ({@link SettingsDialog}): a root
 * mount only gets the stock app's manifest, and a new activity cannot be started from there.
 */
public final class SettingsScreen extends SetupPages {
    /** Wider than this a page only gets margins, on a tablet or an unfolded phone. */
    static final int WIDEST = 640;
    private static final int MOST_FOUND = 30;
    private static final long MESSAGE_MS = 4_000, MARK_MS = 700;
    /** Features that take effect when the app starts. */
    private static final List<String> NEED_RESTART = Arrays.asList(
        Features.AMOLED, Features.ACCENT, Features.NO_ADS, Features.CUSTOM_TABS, Features.LOGS);
    private static final String[] COACH_PAGES = {Features.PAGE_COACH_GAMES, Features.PAGE_COACH_ENGINE,
        Features.PAGE_COACH_NIGHT, Features.PAGE_COACH_PUZZLES, Features.PAGE_COACH_REPORT};

    /** A change waits for the app to restart; kept across these screens until it does. */
    private static boolean restartPending;

    /** Another page of this screen: a new window on a normal install, the same screen in a dialog. */
    interface Pages {
        void open(String page, String mark);
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    /** The host's window, for the system bar colours; null while there is none. */
    private Window window;
    /** What the host does on the last back: the activity finishes, the dialog dismisses. */
    private Runnable close;
    /** Told whether back has something to do in here, so the system can otherwise show where it leads. */
    private Runnable backChanged;
    private Pages pages;
    private Activity owner;
    private boolean closed, reading;

    private String page;
    /** The pages under the one that is open, in a dialog's one window. */
    private final List<String> trail = new ArrayList<>();
    /** A row to scroll to and light up once its page stands. */
    private String mark;
    private FrameLayout frame, corner;
    private ScrollView scroll;
    private TextView titleView, restartText, restartButton;
    private ImageView back;
    private View restartBar;
    private LinearLayout messageBar;

    /** The main list's search: its field stays while the list below it changes with every letter. */
    private EditText search;
    private LinearLayout below;
    private String query = "";
    private List<Found> index;

    /** A setting the search knows: where it is and what it says. */
    private static final class Found {
        final String page, title, words;
        /** The title in both languages, which counts for more than what else is said there. */
        final String name;

        Found(String page, String title, String detail, String heading) {
            this.page = page;
            this.title = title;
            name = fold(title + ' ' + German.english(title));
            // In English too: who has read "depth" somewhere finds it here.
            words = fold(title + ' ' + detail + ' ' + heading + ' ' + German.text(title(page)) + ' ' + title(page) + ' '
                + German.english(title) + ' ' + German.english(heading));
        }
    }

    SettingsScreen(Context base) {
        super(base);
        if (base instanceof Activity) owner = (Activity) base;
    }

    /** The activity a dialog lies on, when the context is not one itself. */
    void owner(Activity owner) {
        this.owner = owner;
    }

    /** The window the screen is drawn in, for the status and navigation bar colours. */
    void window(Window window) {
        this.window = window;
    }

    /** What the host closes when the last back is pressed. */
    void onClose(Runnable close) {
        this.close = close;
    }

    void onBackChanged(Runnable changed) {
        backChanged = changed;
    }

    void pages(Pages pages) {
        this.pages = pages;
    }

    String page() {
        return page;
    }

    /** Whether the first-run setup is what is open; the coach must not start over it. */
    boolean settingUp() {
        return inSetup();
    }

    void resume() {
        render();
    }

    void closed() {
        closed = true;
        main.removeCallbacksAndMessages(null);
    }

    @Override
    boolean alive() {
        return !closed;
    }

    @Override
    boolean reading() {
        return reading;
    }

    @Override
    boolean restartPending() {
        return restartPending;
    }

    /** Builds the screen for a page (null for the main list); the host adds the view to its window. */
    View create(String startPage, String mark, Bundle saved) {
        page = startPage;
        this.mark = mark;
        if (saved != null) {
            query = saved.getString("query", "");
            List<String> above = saved.getStringArrayList("trail");
            if (above != null) trail.addAll(above);
            this.mark = null;
        }
        if (inSetup()) startSetup(saved == null ? null : saved.getString("setup"), saved != null && saved.getBoolean("summary"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(toolbar(), wide());
        progress = new LinearLayout(this);
        progress.setPadding(dp(18), 0, dp(18), dp(8));
        root.addView(centred(progress), wide());

        scroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, dp(24));
        scroll.addView(centred(list));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(dp(16), dp(10), dp(16), dp(12));
        root.addView(centred(footer), wide());
        restartBar = restartBar();
        root.addView(restartBar, wide());

        frame = new FrameLayout(this);
        frame.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // Takes the first focus, so the search and its keyboard only open with a tap.
        frame.setFocusableInTouchMode(true);
        frame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        CoachStyle.fit(frame);
        if (window != null) CoachStyle.edgeToEdge(window, look);
        render();
        int y = saved == null ? 0 : saved.getInt("scroll");
        if (y > 0) scroll.post(() -> scroll.scrollTo(0, y));
        return frame;
    }

    /** What a turned phone needs to show the same again; {@link #create} takes it. */
    void save(Bundle state) {
        state.putString("query", query);
        state.putStringArrayList("trail", new ArrayList<>(trail));
        state.putInt("scroll", scroll.getScrollY());
        state.putString("setup", step());
        state.putBoolean("summary", fromSummary());
    }

    /** The view in the middle, no wider than reads well. */
    private FrameLayout centred(View view) {
        FrameLayout box = new FrameLayout(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int width = View.MeasureSpec.getSize(widthSpec), most = dp(WIDEST);
                int side = Math.max(0, (width - most) / 2);
                setPadding(side, 0, side, 0);
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        box.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private LinearLayout toolbar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(dp(56));
        back = new ImageView(this);
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        back.setContentDescription(t("Back", "Zurück"));
        role(back, android.widget.Button.class);
        back.setOnClickListener(once(() -> {
            if (!goBack()) close();
        }));
        bar.addView(back, new LinearLayout.LayoutParams(dp(56), dp(56)));
        titleView = bold("", 20, look.text);
        titleView.setGravity(Gravity.CENTER);
        CoachStyle.fitLine(titleView, 14, 20);
        if (android.os.Build.VERSION.SDK_INT >= 28) titleView.setAccessibilityHeading(true);
        bar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // As wide as the back button, so the title sits in the middle as in the app.
        corner = new FrameLayout(this);
        corner.setMinimumWidth(dp(56));
        bar.addView(corner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(56)));
        return bar;
    }

    private View restartBar() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(8), dp(12), dp(8));
        restartText = text("Restart the app to apply your changes", 14, look.text);
        row.addView(restartText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        restartButton = raised("Restart", true, this::restartApp);
        restartButton.setTextSize(15);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMarginStart(dp(12));
        row.addView(restartButton, params);
        return row;
    }

    // Moving between pages

    private boolean inSetup() {
        return Features.PAGE_WELCOME.equals(page);
    }

    /** Whether back stays in this screen: a page of the setup, a search, or a page in the dialog's one window. */
    boolean canGoBack() {
        return inSetup() && !HELLO.equals(step()) || page == null && !query.isEmpty() || !trail.isEmpty();
    }

    /** Back: one step in here, or false when the host should close the screen. */
    boolean goBack() {
        if (inSetup() && setupBack()) return true;
        if (page == null && !query.isEmpty()) {
            search.setText("");
            return true;
        }
        return up();
    }

    /** In a dialog the pages share one window, so back leads to the page before. */
    private boolean up() {
        if (trail.isEmpty()) return false;
        showPage(trail.remove(trail.size() - 1), null);
        return true;
    }

    @Override
    void open(String target) {
        open(target, null);
    }

    private void open(String target, String row) {
        if (pages != null) {
            pages.open(target, row);
            return;
        }
        trail.add(page);
        showPage(target, row);
    }

    /** Another page in this same window. */
    private void showPage(String target, String row) {
        hideKeyboard();
        page = target;
        mark = row;
        if (inSetup()) startSetup(null, false);
        render();
        toTop();
    }

    @Override
    void toTop() {
        scroll.scrollTo(0, 0);
    }

    @Override
    void close() {
        if (up()) return;
        if (close != null) close.run();
    }

    @Override
    Activity activity() {
        return owner != null ? owner : Utils.topActivity();
    }

    /** Opens a web address in whatever the phone has for it (the chess.com app, a browser). */
    @Override
    void browse(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            Utils.logError("Could not open " + url, t);
            message(t("No app on this phone can open that link.", "Keine App auf dem Handy kann diesen Link öffnen."));
        }
    }

    // Drawing

    @Override
    void render() {
        if (list == null || closed) return;
        recolour();
        frame.setBackgroundColor(look.background);
        titleView.setTextColor(look.text);
        titleView.setText(inSetup() ? "" : German.text(title(page)));
        back.setImageDrawable(CoachIcon.of("back", look.text));
        back.setBackground(ripple(28));
        restartText.setTextColor(look.text);
        restartBar.setBackgroundColor(look.card);
        restartButton.setBackground(CoachStyle.button(look.accent, dp(10), dp(4)));
        restartButton.setTextColor(look.onAccent);
        // The setup asks for the restart at its end.
        boolean restart = restartPending && !inSetup();
        restartBar.setVisibility(restart ? View.VISIBLE : View.GONE);
        if (window != null) CoachStyle.bars(window, look, restart ? look.card : look.background);
        footer.setVisibility(inSetup() ? View.VISIBLE : View.GONE);
        progress.setVisibility(View.GONE);
        corner.removeAllViews();

        if (page == null && !query.isEmpty() && search != null && search.getParent() != null) {
            // Someone is typing: the field stays as it is.
            fill();
        } else {
            list.removeAllViews();
            if (inSetup()) setup();
            else if (page == null) mainList();
            else {
                renderPage(page);
                reset();
            }
        }
        if (mark != null) list.post(this::showMark);
        if (backChanged != null) backChanged.run();
    }

    private void setup() {
        renderSetup();
        if (HELLO.equals(step()) || DONE.equals(step())) return;
        TextView skip = bold(t("Skip", "Überspringen"), 15, look.soft);
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(dp(16), 0, dp(16), 0);
        skip.setBackground(ripple(10));
        role(skip, android.widget.Button.class);
        skip.setOnClickListener(once(this::skipSetup));
        corner.addView(skip, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void mainList() {
        if (Features.patched().isEmpty()) {
            list.addView(caption("No features were selected when this app was patched."));
            return;
        }
        list.addView(searchField());
        below = new LinearLayout(this);
        below.setOrientation(LinearLayout.VERTICAL);
        list.addView(below, wide());
        fill();
    }

    private View searchField() {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(14), 0, 0, 0);
        box.setBackground(CoachStyle.card(look.card, dp(10), dp(1)));
        box.addView(CoachIcon.view(this, "search", look.faint), new LinearLayout.LayoutParams(dp(22), dp(22)));
        search = CoachDialog.field(this, look, query, getResources().getConfiguration().fontScale > 1.4f
            ? t("Search", "Suchen") : t("Search the settings", "Einstellungen durchsuchen"));
        search.setBackground(null);
        search.setTextSize(16);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setOnEditorActionListener((view, action, event) -> {
            hideKeyboard();
            return true;
        });
        box.addView(search, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView clear = CoachIcon.view(this, "close", look.soft);
        clear.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        clear.setContentDescription(t("Clear the search", "Suche löschen"));
        role(clear, android.widget.Button.class);
        clear.setPadding(dp(14), dp(14), dp(14), dp(14));
        clear.setBackground(ripple(24));
        clear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
        clear.setOnClickListener(view -> search.setText(""));
        box.addView(clear, new LinearLayout.LayoutParams(dp(48), dp(48)));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable editable) {
                query = editable.toString().trim();
                clear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                fill();
                if (backChanged != null) backChanged.run();
            }
        });
        LinearLayout.LayoutParams params = cardParams(4);
        box.setLayoutParams(params);
        return box;
    }

    /** What is under the search field: every feature by its section, or what was found. */
    private void fill() {
        below.removeAllViews();
        if (!query.isEmpty()) {
            results();
            return;
        }
        // Read again for the next search: a feature may have been switched on or off since.
        index = null;
        LinearLayout page = list;
        list = below;
        try {
            if (unfinished()) continueCard();
            else if (News.unseen()) newsCard();
            if (Features.patternMemoryPatched() && Features.isEnabled(Features.PATTERN_MEMORY)) coachCard(below);
            for (String section : Features.SECTIONS) {
                LinearLayout group = null;
                for (Features.Feature feature : Features.patched()) {
                    if (!section.equals(feature.section)) continue;
                    if (group == null) {
                        below.addView(header(section));
                        group = card();
                        below.addView(group, cardParams());
                    }
                    add(group, featureRow(feature));
                }
                if ("Help".equals(section)) help(group);
            }
            below.addView(caption("Only the features selected when the app was patched are listed."));
        } finally {
            list = page;
        }
    }

    private void help(LinearLayout group) {
        if (group == null) {
            below.addView(header("Help"));
            group = card();
            below.addView(group, cardParams());
        }
        add(group, pageRow("tune", "Run the setup again", "Everything you chose stays until you change it.", () -> {
            forget();
            open(Features.PAGE_WELCOME);
        }));
        if (Features.patternMemoryPatched()) {
            add(group, pageRow("done", "Self-test", "Checks on this phone whether every part of the coach works.",
                () -> SelfTestScreen.show(activity())));
        }
        if (!News.lines().isEmpty()) {
            add(group, pageRow("party", "What's new", "The latest changes in a few lines.", () -> {
                CoachDialog dialog = CoachDialog.of(activity(), German.text("What's new"));
                if (dialog == null) return;
                LinearLayout lines = new LinearLayout(this);
                lines.setOrientation(LinearLayout.VERTICAL);
                newsLines(lines);
                dialog.view(lines).main("OK", null).open();
            }));
        }
    }

    /** The setup was left half way: on with it, or away with it. */
    private void continueCard() {
        LinearLayout card = card();
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        below.addView(card, cardParams(12));
        card.addView(texts("Finish the setup", "You left it half way. It goes on where you were.", look.text));
        card.addView(cardButtons("Go on", () -> open(Features.PAGE_WELCOME), "No, thanks", () -> {
            forget();
            render();
        }), wide(14));
    }

    /** Once after an update: what it brought, for people who have set everything up already. */
    private void newsCard() {
        LinearLayout card = card();
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        below.addView(card, cardParams(12));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams icon = new LinearLayout.LayoutParams(dp(24), dp(24));
        icon.setMarginEnd(dp(10));
        head.addView(CoachIcon.view(this, "party", look.accentText), icon);
        head.addView(bold("What's new", 17, look.text));
        card.addView(head);
        newsLines(card);
        card.addView(cardButtons("Got it", () -> {
            News.seen();
            render();
        }, "Open the setup", () -> {
            News.seen();
            open(Features.PAGE_WELCOME);
        }), wide(14));
    }

    private void newsLines(LinearLayout into) {
        for (String line : News.lines()) {
            LinearLayout row = new LinearLayout(this);
            row.setPadding(0, dp(8), 0, 0);
            float size = 18 * Math.min(1.5f, Math.max(1f, getResources().getConfiguration().fontScale));
            LinearLayout.LayoutParams icon = new LinearLayout.LayoutParams(dp(size), dp(size));
            icon.setMarginEnd(dp(10));
            icon.topMargin = dp(1);
            row.addView(CoachIcon.view(this, "check", look.accentText), icon);
            row.addView(text(line, 15, look.soft), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            into.addView(row, wide());
        }
    }

    private View cardButtons(String main, Runnable first, String other, Runnable second) {
        TextView left = raised(other, false, second), right = raised(main, true, first);
        for (TextView button : new TextView[]{left, right}) button.setTextSize(15);
        return pair(left, right);
    }

    private View featureRow(Features.Feature feature) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(64));
        LinearLayout main = new LinearLayout(this);
        main.setGravity(Gravity.CENTER_VERTICAL);
        main.setPadding(dp(16), dp(12), dp(8), dp(12));
        main.setMinimumHeight(dp(64));
        main.setBackground(ripple());
        LinearLayout.LayoutParams icon = new LinearLayout.LayoutParams(dp(24), dp(24));
        icon.setMarginEnd(dp(16));
        if (!huge()) main.addView(CoachIcon.view(this, feature.icon, look.accentText), icon);
        String now = value(feature.id);
        main.addView(texts(feature.title, now == null ? feature.summary : now, look.text),
            new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(main, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setTag(new Entry(German.text(feature.title), German.text(feature.summary)));

        Switch toggle = toggle(Features.isEnabled(feature.id), checked -> {
            Features.setEnabled(feature.id, checked);
            if (Features.AMOLED.equals(feature.id) || Features.ACCENT.equals(feature.id)) render();
            if (NEED_RESTART.contains(feature.id)) restartNeeded();
        });
        toggle.setMinHeight(dp(48));
        if (feature.page != null) {
            main.addView(CoachIcon.view(this, "open", look.faint), new LinearLayout.LayoutParams(dp(20), dp(20)));
            View separator = new View(this);
            separator.setBackgroundColor(look.line);
            row.addView(separator, new LinearLayout.LayoutParams(Math.max(1, dp(1)), dp(36)));
            role(main, android.widget.Button.class);
            main.setOnClickListener(once(() -> open(feature.page)));
            toggle.setContentDescription(German.text(feature.title));
        } else {
            silent(toggle);
            CoachStyle.announce(main, Switch.class, toggle::isChecked);
            main.setOnClickListener(view -> toggle.toggle());
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(12), 0, dp(12), 0);
        row.addView(toggle, params);
        return row;
    }

    // Search

    private void results() {
        String[] words = fold(query).split(" +");
        LinearLayout found = card();
        for (Features.Feature feature : Features.patched()) {
            if (matches(fold(feature.title + ' ' + German.text(feature.title) + ' ' + feature.summary + ' '
                + German.text(feature.summary) + ' ' + German.text(feature.section)), words)) add(found, featureRow(feature));
        }
        if (index == null) index = readPages();
        for (Found entry : index) if (matches(entry.name, words)) add(found, foundRow(entry));
        int rows = 0;
        for (Found entry : index) {
            if (!matches(entry.name, words) && matches(entry.words, words) && rows++ < MOST_FOUND) add(found, foundRow(entry));
        }
        if (found.getChildCount() > 0) {
            below.addView(found, cardParams(12));
            return;
        }
        LinearLayout none = new LinearLayout(this);
        none.setOrientation(LinearLayout.VERTICAL);
        none.setGravity(Gravity.CENTER_HORIZONTAL);
        none.setPadding(dp(24), dp(48), dp(24), dp(24));
        none.addView(CoachIcon.view(this, "search", look.faint), new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = bold("Nothing found", 18, look.text);
        title.setPadding(0, dp(12), 0, dp(4));
        none.addView(title);
        TextView hint = text("Try another word, such as voice or depth.", 15, look.soft);
        hint.setGravity(Gravity.CENTER);
        none.addView(hint);
        below.addView(none, wide());
    }

    private View foundRow(Found entry) {
        String page = German.text(title(entry.page));
        if (entry.page.startsWith("coach_")) page = "Coach › " + page;
        return pageRow(entry.title, page, () -> {
            hideKeyboard();
            open(entry.page, entry.title);
        });
    }

    private static boolean matches(String text, String[] words) {
        for (String word : words) if (!text.contains(word)) return false;
        return true;
    }

    /** Small letters without dots and accents, so "ubungen" finds "Übungen". */
    static String fold(String text) {
        return java.text.Normalizer.normalize(text.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").replace("ß", "ss");
    }

    /** Every setting on every page: the pages are built once, unseen, and what their rows say is noted. */
    private List<Found> readPages() {
        List<Found> found = new ArrayList<>();
        List<String> targets = new ArrayList<>();
        for (Features.Feature feature : Features.patched()) if (feature.page != null) targets.add(feature.page);
        if (targets.contains(Features.PAGE_PATTERN_MEMORY)) targets.addAll(Arrays.asList(COACH_PAGES));
        LinearLayout shown = list;
        reading = true;
        try {
            for (String target : targets) {
                list = new LinearLayout(this);
                renderPage(target);
                String[] heading = {""};
                read(list, target, heading, found);
            }
        } catch (Throwable t) {
            Utils.logError("The search could not read a page", t);
        } finally {
            reading = false;
            list = shown;
        }
        return found;
    }

    private static void read(ViewGroup from, String page, String[] heading, List<Found> found) {
        for (int i = 0; i < from.getChildCount(); i++) {
            View view = from.getChildAt(i);
            Entry entry = view.getTag() instanceof Entry ? (Entry) view.getTag() : null;
            if (entry != null && view instanceof TextView) heading[0] = entry.title;
            else if (entry != null && entry.title != null) {
                found.add(new Found(page, entry.title, entry.detail == null ? "" : entry.detail, heading[0]));
            } else if (entry != null && !heading[0].isEmpty()) found.add(new Found(page, heading[0], entry.detail, ""));
            else if (view instanceof ViewGroup) read((ViewGroup) view, page, heading, found);
        }
    }

    /** Brings the row the search found into view and lights it up for a moment. */
    private void showMark() {
        String wanted = mark;
        mark = null;
        View row = wanted == null || closed ? null : marked(list, wanted);
        if (row == null) return;
        int[] at = new int[2], top = new int[2];
        row.getLocationInWindow(at);
        list.getLocationInWindow(top);
        scroll.smoothScrollTo(0, Math.max(0, at[1] - top[1] - dp(90)));
        row.setPressed(true);
        main.postDelayed(() -> row.setPressed(false), MARK_MS);
    }

    private static View marked(ViewGroup from, String title) {
        for (int i = 0; i < from.getChildCount(); i++) {
            View view = from.getChildAt(i);
            if (view.getTag() instanceof Entry && title.equals(((Entry) view.getTag()).title)) return view;
            View inside = view instanceof ViewGroup ? marked((ViewGroup) view, title) : null;
            if (inside != null) return inside;
        }
        return null;
    }

    private void hideKeyboard() {
        InputMethodManager keyboard = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(frame.getWindowToken(), 0);
    }

    // Defaults

    /** A way back to how the page came, once something on it was changed; it can be taken back too. */
    private void reset() {
        String here = page;
        if (!Defaults.changed(here)) return;
        LinearLayout card = card();
        list.addView(card, cardParams(24));
        add(card, actionRow("restart", "Reset this page", "Puts everything on this page back to how it came.", () -> {
            SharedPreferences.Editor undo = Defaults.reset(here);
            render();
            if (Defaults.needsRestart(here)) restartNeeded();
            if (Features.PAGE_COACH_PUZZLES.equals(here)) DayReminder.changed(activity());
            message(t("Reset", "Zurückgesetzt"), t("Undo", "Rückgängig"), () -> {
                undo.apply();
                if (Features.PAGE_COACH_PUZZLES.equals(here)) DayReminder.changed(activity());
                render();
            });
        }));
    }

    // Restart and messages

    @Override
    void restartNeeded() {
        if (restartPending) return;
        restartPending = true;
        if (inSetup()) return;
        restartBar.setVisibility(View.VISIBLE);
        if (window != null) CoachStyle.bars(window, look, look.card);
    }

    /** Starts the app afresh, as Settings would after a force stop. */
    @Override
    void restartApp() {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launch == null || launch.getComponent() == null) {
                message(t("Close the app and open it again.", "Schließ die App und öffne sie wieder."));
                return;
            }
            // The process ends right away, so what is still on its way to the disk has to get there first.
            SharedPreferences preferences = Features.preferences();
            if (preferences != null) preferences.edit().commit();
            Intent restart = Intent.makeRestartActivityTask(launch.getComponent());
            restart.setPackage(getPackageName());
            startActivity(restart);
            exit();
        } catch (Throwable throwable) {
            Utils.logError("Restart failed", throwable);
        }
    }

    /** Replaced in a test, which would end with the app otherwise. */
    static Runnable exit = () -> Runtime.getRuntime().exit(0);

    private static void exit() {
        exit.run();
    }

    @Override
    void message(String text) {
        message(text, null, null);
    }

    /** A short word over the bottom of the screen, with something to do about it if there is. */
    private void message(String text, String action, Runnable run) {
        if (closed || frame == null) return;
        if (messageBar != null) frame.removeView(messageBar);
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(16), dp(4), dp(4), dp(4));
        box.setMinimumHeight(dp(52));
        box.setBackground(CoachStyle.card(look.light ? 0xFF312E2B : look.raised, dp(10), dp(1)));
        box.setElevation(dp(6));
        TextView words = text(text, 15, 0xFFFFFFFF);
        words.setPadding(0, dp(10), dp(12), dp(10));
        box.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action != null) {
            TextView button = bold(action, 15, look.accent);
            button.setGravity(Gravity.CENTER);
            button.setPadding(dp(12), 0, dp(12), 0);
            button.setMinHeight(dp(48));
            button.setBackground(ripple(8));
            role(button, android.widget.Button.class);
            button.setOnClickListener(once(() -> {
                frame.removeView(box);
                run.run();
            }));
            box.addView(button);
        }
        box.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        messageBar = box;
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        // Over the buttons at the bottom, not on them.
        View bottom = restartBar.getVisibility() == View.VISIBLE ? restartBar : (View) footer.getParent();
        params.setMargins(dp(12), 0, dp(12), dp(12) + (footer.getVisibility() == View.VISIBLE
            || bottom == restartBar ? bottom.getHeight() : 0));
        frame.addView(box, params);
        main.postDelayed(() -> frame.removeView(box), MESSAGE_MS + (action == null ? 0 : MESSAGE_MS / 2));
    }
}
