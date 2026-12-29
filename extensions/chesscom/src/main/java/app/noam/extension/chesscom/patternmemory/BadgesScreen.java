package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Set;

import app.noam.extension.chesscom.Utils;

/** Your goals: what is done, and how far the next step of each is. */
final class BadgesScreen extends CoachUi {
    /** Bronze, silver, gold; the first is for none yet. */
    private static final int[] METAL = {0xFF55524E, 0xFFC98B5A, 0xFFC6CCD2, 0xFFF1C644};
    private static final String[] NAMES = {"", "Bronze", "Silber", "Gold"};

    private BadgesScreen(Activity activity) {
        super(activity);
    }

    static Badges count(List<CoachGame> games) {
        String user = CoachSettings.username();
        if (user.isEmpty()) user = PatternMiner.detectUser(games);
        return Badges.of(games, user, Practice.today().best(), CoachSettings.donePuzzles().size() + CoachSettings.repetition().once(), CoachSettings.guessed());
    }

    static void show(Activity activity, List<CoachGame> games) {
        Badges badges = count(games);
        BadgesScreen screen = new BadgesScreen(activity);
        LinearLayout root = screen.page("Abzeichen");
        screen.fill(badges);
        screen.showFullScreen(root);
        CoachSettings.setBadgesShown(badges.keys());
    }

    /** Says once that a badge is new. What was already reached when this was added is only taken down. */
    static synchronized void announce(List<CoachGame> games) {
        Badges badges = count(games);
        Set<String> shown = CoachSettings.badgesShown();
        List<Badges.Badge> fresh = shown == null ? java.util.Collections.emptyList() : badges.fresh(shown);
        CoachSettings.setBadgesShown(badges.keys());
        if (fresh.isEmpty()) return;
        Badges.Badge first = fresh.get(0);
        Utils.toast("Neues Abzeichen: " + first.title + " in " + NAMES[first.level()]
            + (fresh.size() > 1 ? " und " + (fresh.size() - 1) + " weitere" : ""));
    }

    private void fill(Badges badges) {
        Badges.Badge next = badges.next();
        row(card(), badges.done() + " von " + badges.total() + " geschafft",
            next == null ? "Alles in Gold. Unglaublich!" : "Am nächsten dran: " + next.title, null);
        header("Deine Ziele");
        LinearLayout list = card();
        for (int i = 0; i < badges.all.size(); i++) {
            if (i > 0) divider(list);
            add(list, badges.all.get(i));
        }
        note("Gezählt werden deine analysierten Partien. Mit einer Nacht-Analyse kommen auch ältere dazu.");
    }

    private void add(LinearLayout into, Badges.Badge badge) {
        int level = badge.level();
        LinearLayout row = row(into, badge.title + (level == 0 ? "" : " · " + NAMES[level]), badge.describe(), null);
        TextView medal = text(level == 0 ? "–" : String.valueOf(level), 17, level == 0 ? SOFT : 0xFF262421);
        medal.setTypeface(Typeface.DEFAULT_BOLD);
        medal.setGravity(Gravity.CENTER);
        medal.setBackground(CoachStyle.fill(METAL[level], dp(20)));
        medal.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams medalParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        medalParams.setMarginEnd(dp(14));
        row.addView(medal, 0, medalParams);
        TextView count = text(badge.complete() ? "✓" : badge.have + " / " + badge.need(), 15, badge.complete() ? 0xFF81B64C : TEXT);
        count.setTypeface(Typeface.DEFAULT_BOLD);
        count.setPadding(dp(10), 0, dp(4), 0);
        row.addView(count);

        LinearLayout track = new LinearLayout(getContext());
        track.setBackground(CoachStyle.fill(TEXT & 0xFFFFFF | 0x22000000, dp(3)));
        float part = badge.complete() ? 1f : Math.min(1f, (float) badge.have / badge.need());
        View bar = new View(getContext());
        bar.setBackground(CoachStyle.fill(accent, dp(3)));
        track.addView(bar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, part));
        track.addView(new View(getContext()), new LinearLayout.LayoutParams(0, 1, 1f - part));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        params.topMargin = dp(8);
        ((LinearLayout) row.getChildAt(1)).addView(track, params);
    }
}
