package app.noam.extension.chesscom.settings;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

import app.noam.extension.chesscom.patternmemory.CoachDialog;
import app.noam.extension.chesscom.patternmemory.CoachIcon;
import app.noam.extension.chesscom.patternmemory.CoachStyle;

/**
 * What the settings and the setup are built from: headings, cards and rows as chess.com draws them. Every text goes
 * through {@link German}, so a page is written once, in English.
 */
abstract class SettingsViews extends ContextWrapper {
    /** Two taps this close together are one: the second would open the same screen again. */
    private static final long DOUBLE_TAP_MS = 400;
    private static long lastTap;

    /** The colours of this moment; {@link #recolour} reads them again. */
    CoachStyle.Look look;

    /** What a row says, so the search can find it. A null title belongs to the heading above. */
    static final class Entry {
        final String title, detail;

        Entry(String title, String detail) {
            this.title = title;
            this.detail = detail;
        }
    }

    interface OnChecked {
        void onChecked(boolean checked);
    }

    interface OnIndex {
        void onIndex(int index);
    }

    // java.util.function needs API 24; the extension supports 23.

    interface OnTick {
        /** Takes the change, or refuses it with false. */
        boolean onTick(int index, boolean on);
    }

    interface Says {
        String say(int value);
    }

    SettingsViews(Context base) {
        super(base);
        recolour();
    }

    final void recolour() {
        look = CoachStyle.look(this);
    }

    /** The English text, or the German one on a German phone: for texts with a value in them. */
    static String t(String english, String german) {
        return German.on() ? german : english;
    }

    /** Runs a tap that opens something, once. */
    static View.OnClickListener once(Runnable action) {
        return view -> {
            long now = SystemClock.uptimeMillis();
            if (now - lastTap < DOUBLE_TAP_MS && now >= lastTap) return;
            lastTap = now;
            action.run();
        };
    }

    /** A phone lying on its side has no height to give away. */
    final boolean low() {
        return getResources().getConfiguration().screenHeightDp < 480;
    }

    /** With a font this large the words need the room of the pictures beside them. */
    final boolean huge() {
        return getResources().getConfiguration().fontScale > 1.6f;
    }

    final int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    final TextView text(String value, float sp, int color) {
        TextView text = new TextView(this);
        text.setText(German.text(value));
        text.setTextColor(color);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        CoachStyle.hyphens(text);
        return text;
    }

    final TextView bold(String value, float sp, int color) {
        TextView text = text(value, sp, color);
        text.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return text;
    }

    final TextView header(String value) {
        TextView header = bold(value, 19, look.text);
        header.setPadding(dp(16), dp(24), dp(16), dp(10));
        if (android.os.Build.VERSION.SDK_INT >= 28) header.setAccessibilityHeading(true);
        header.setTag(new Entry(header.getText().toString(), null));
        return header;
    }

    final TextView caption(String value) {
        TextView caption = text(value, 13.5f, look.soft);
        caption.setPadding(dp(20), dp(10), dp(20), dp(6));
        caption.setLineSpacing(0, 1.08f);
        return caption;
    }

    final LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(CoachStyle.card(look.card, dp(10), dp(1)));
        card.setClipToOutline(true);
        return card;
    }

    static LinearLayout.LayoutParams wide() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    final LinearLayout.LayoutParams wide(int topDp) {
        LinearLayout.LayoutParams params = wide();
        params.topMargin = dp(topDp);
        return params;
    }

    final LinearLayout.LayoutParams cardParams() {
        return cardParams(0);
    }

    final LinearLayout.LayoutParams cardParams(int topDp) {
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(12), dp(topDp), dp(12), 0);
        return params;
    }

    /** Adds a row to a card, with a line above it when it is not the first. */
    final <T extends View> T add(LinearLayout card, T row) {
        if (card.getChildCount() > 0) {
            View divider = new View(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
            params.setMarginStart(dp(16));
            divider.setBackgroundColor(look.line);
            card.addView(divider, params);
        }
        card.addView(row);
        return row;
    }

    final Drawable ripple() {
        return new RippleDrawable(ColorStateList.valueOf(CoachStyle.rippleOn(look.card)), null, CoachStyle.fill(0xFFFFFFFF, 0));
    }

    final Drawable ripple(float radius) {
        return new RippleDrawable(ColorStateList.valueOf(CoachStyle.rippleOn(look.card)), null, CoachStyle.fill(0xFFFFFFFF, dp(radius)));
    }

    final LinearLayout texts(String title, String detail, int titleColor) {
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(bold(title, 16, titleColor));
        if (detail != null && !detail.isEmpty()) {
            TextView small = text(detail, 13.5f, look.soft);
            small.setPadding(0, dp(2), 0, 0);
            texts.addView(small);
        }
        return texts;
    }

    /** Icon, title and detail; the callers add what is at the end. */
    private LinearLayout row(String icon, String title, String detail, int titleColor) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(12), dp(12), dp(12));
        row.setMinimumHeight(dp(56));
        if (icon != null && !huge()) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(24), dp(24));
            params.setMarginEnd(dp(16));
            row.addView(CoachIcon.view(this, icon, look.accentText), params);
        }
        row.addView(texts(title, detail, titleColor), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setTag(new Entry(German.text(title), detail == null ? null : German.text(detail)));
        return row;
    }

    final LinearLayout infoRow(String title, String detail) {
        return infoRow(null, title, detail);
    }

    /** A row that only says something: no click, no ripple. */
    final LinearLayout infoRow(String icon, String title, String detail) {
        LinearLayout row = row(icon, title, detail, look.text);
        row.setFocusable(true);
        return row;
    }

    final LinearLayout pageRow(String title, String detail, Runnable click) {
        return pageRow(null, title, detail, click);
    }

    /** Something to open or change, with what it is set to now and a chevron. */
    final LinearLayout pageRow(String icon, String title, String detail, Runnable click) {
        LinearLayout row = row(icon, title, detail, look.text);
        row.addView(CoachIcon.view(this, "open", look.faint), chevron());
        row.setBackground(ripple());
        role(row, android.widget.Button.class);
        row.setOnClickListener(once(click));
        return row;
    }

    private LinearLayout.LayoutParams chevron() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(20), dp(20));
        params.setMarginStart(dp(10));
        params.setMarginEnd(dp(2));
        return params;
    }

    final LinearLayout actionRow(String title, String detail, Runnable click) {
        return actionRow(null, title, detail, click);
    }

    /** Something that happens right here, in the accent colour. */
    final LinearLayout actionRow(String icon, String title, String detail, Runnable click) {
        LinearLayout row = row(icon, title, detail, look.accentText);
        row.setBackground(ripple());
        role(row, android.widget.Button.class);
        row.setOnClickListener(once(click));
        return row;
    }

    final LinearLayout switchRow(String title, String detail, boolean checked, OnChecked onChecked) {
        return switchRow(null, title, detail, checked, onChecked);
    }

    /** One switch, the whole row is its button. */
    final LinearLayout switchRow(String icon, String title, String detail, boolean checked, OnChecked onChecked) {
        LinearLayout row = row(icon, title, detail, look.text);
        Switch toggle = toggle(checked, onChecked);
        silent(toggle);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMarginStart(dp(12));
        row.addView(toggle, params);
        row.setBackground(ripple());
        CoachStyle.announce(row, Switch.class, toggle::isChecked);
        row.setOnClickListener(view -> toggle.toggle());
        return row;
    }

    /** Leaves taps and TalkBack to the row around it. */
    static void silent(View view) {
        view.setClickable(false);
        view.setFocusable(false);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    final Switch toggle(boolean checked, OnChecked onChecked) {
        Switch toggle = new Switch(this);
        CoachStyle.style(toggle, look, getResources().getDisplayMetrics().density);
        toggle.setChecked(checked);
        toggle.setOnCheckedChangeListener((button, isChecked) -> onChecked.onChecked(isChecked));
        return toggle;
    }

    static void role(View view, Class<?> kind) {
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(kind.getName());
            }
        });
    }

    /** A raised button as the app draws them. */
    final TextView raised(String label, boolean main, Runnable click) {
        TextView button = CoachDialog.button(this, look, German.text(label), main);
        button.setOnClickListener(once(click));
        return button;
    }

    /** Two buttons side by side, or under each other with the main one on top when the font is large. */
    final LinearLayout pair(TextView left, TextView right) {
        LinearLayout row = new LinearLayout(this);
        if (getResources().getConfiguration().fontScale > 1.35f) {
            row.setOrientation(LinearLayout.VERTICAL);
            row.addView(right, wide());
            row.addView(left, wide(8));
            return row;
        }
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        params.setMarginStart(dp(8));
        row.addView(right, params);
        return row;
    }

    /** One of a few choices, as a row of pills; the page stays as it is, so a caller that changes it renders. */
    final View segments(String[] names, int selected, OnIndex onIndex) {
        LinearLayout box = card();
        box.setPadding(dp(4), dp(4), dp(4), dp(4));
        // Long names, or many at a large font, get two rows instead of being cut off.
        float scale = getResources().getConfiguration().fontScale;
        int longest = 0;
        StringBuilder all = new StringBuilder();
        for (String name : names) {
            String shown = German.text(name);
            longest = Math.max(longest, shown.length());
            all.append(shown).append(", ");
        }
        float room = Math.min(getResources().getConfiguration().screenWidthDp, SettingsScreen.WIDEST) - 32;
        int columns = names.length;
        while (columns > 1 && room / columns < 16 + longest * 7.6f * scale) columns = (columns + 1) / 2;
        TextView[] pills = new TextView[names.length];
        int[] now = {selected};
        LinearLayout row = null;
        for (int i = 0; i < names.length; i++) {
            int index = i;
            TextView pill = bold(names[i], 14, look.text);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(dp(4), dp(6), dp(4), dp(6));
            pill.setMinHeight(dp(48));
            pill.setMaxLines(2);
            CoachStyle.announce(pill, RadioButton.class, () -> now[0] == index);
            pill.setOnClickListener(view -> {
                if (now[0] == index) {
                    // Tapped again: for a voice this means hearing it once more.
                    onIndex.onIndex(index);
                    return;
                }
                now[0] = index;
                for (int other = 0; other < pills.length; other++) pill(pills[other], other == index);
                onIndex.onIndex(index);
            });
            pills[i] = pill;
            pill(pill, i == selected);
            if (i % columns == 0) {
                row = new LinearLayout(this);
                box.addView(row, wide());
            }
            row.addView(pill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        for (int i = names.length % columns; i > 0 && i < columns; i++) {
            // As high as the others: a row only has their height while all of its children fill it.
            row.addView(new View(this), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        box.setTag(new Entry(null, all.toString()));
        return box;
    }

    private void pill(TextView pill, boolean chosen) {
        pill.setTextColor(chosen ? look.text : look.soft);
        pill.setBackground(CoachStyle.choice(look, chosen, dp(8), dp(2)));
        pill.setSelected(chosen);
    }

    /** Several things to tick, as tiles with an icon; {@code onTick} can refuse a change. */
    final LinearLayout ticks(String[] icons, String[] names, boolean[] on, OnTick onTick) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = null;
        int columns = getResources().getConfiguration().fontScale > 1.5f ? 1 : 2;
        for (int i = 0; i < names.length; i++) {
            int index = i;
            LinearLayout tile = new LinearLayout(this);
            tile.setGravity(Gravity.CENTER_VERTICAL);
            tile.setPadding(dp(14), dp(12), dp(6), dp(12));
            tile.setMinimumHeight(dp(60));
            ImageView picture = CoachIcon.view(this, icons[i], look.accentText);
            tile.addView(picture, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView name = bold(names[i], 16, look.text);
            name.setPadding(dp(10), 0, 0, 0);
            CoachStyle.fitLine(name, 11, 16);
            tile.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            CheckBox box1 = new CheckBox(this);
            box1.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{look.accentText, look.faint}));
            silent(box1);
            tile.addView(box1);
            Runnable show = () -> {
                box1.setChecked(on[index]);
                GradientDrawable face = CoachStyle.fill(look.card, dp(10));
                face.setStroke(on[index] ? dp(2) : Math.max(1, dp(1)), on[index] ? look.accent : look.line);
                tile.setBackground(new RippleDrawable(ColorStateList.valueOf(CoachStyle.rippleOn(look.card)), face,
                    CoachStyle.fill(0xFFFFFFFF, dp(10))));
            };
            show.run();
            CoachStyle.announce(tile, CheckBox.class, () -> on[index]);
            tile.setOnClickListener(view -> {
                if (!onTick.onTick(index, !on[index])) return;
                on[index] = !on[index];
                show.run();
            });
            if (i % columns == 0) {
                row = new LinearLayout(this);
                box.addView(row, wide(i == 0 ? 0 : 8));
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i % columns > 0) params.setMarginStart(dp(8));
            row.addView(tile, params);
        }
        return box;
    }

    final View reorderRow(String title, boolean checked, OnChecked onChecked, Runnable up, Runnable down) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 0, dp(4), 0);
        row.setMinimumHeight(dp(56));
        row.setTag(new Entry(German.text(title), null));

        LinearLayout main = new LinearLayout(this);
        main.setGravity(Gravity.CENTER_VERTICAL);
        main.setPadding(dp(16), dp(4), 0, dp(4));
        main.setMinimumHeight(dp(56));
        main.setBackground(ripple());
        TextView label = bold(title, 16, checked ? look.text : look.faint);
        Switch toggle = toggle(checked, isChecked -> {
            label.setTextColor(isChecked ? look.text : look.faint);
            onChecked.onChecked(isChecked);
        });
        silent(toggle);
        main.addView(toggle);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.setMarginStart(dp(14));
        main.addView(label, labelParams);
        CoachStyle.announce(main, Switch.class, toggle::isChecked);
        main.setOnClickListener(view -> toggle.toggle());
        row.addView(main, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String name = German.text(title);
        row.addView(arrow("up", t("Move " + name + " up", name + " nach oben"), up));
        row.addView(arrow("down", t("Move " + name + " down", name + " nach unten"), down));
        return row;
    }

    private View arrow(String icon, String label, Runnable action) {
        ImageView arrow = CoachIcon.view(this, icon, action == null ? look.line : look.text);
        arrow.setPadding(dp(12), dp(12), dp(12), dp(12));
        arrow.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        if (action != null) {
            arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            arrow.setContentDescription(label);
            role(arrow, android.widget.Button.class);
            arrow.setBackground(ripple(24));
            arrow.setOnClickListener(view -> action.run());
        }
        return arrow;
    }

    /** A colour with its hex value; tapping it opens the colour picker. */
    final View colorRow(String title, int color, Runnable pick) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(8), dp(12), dp(8));
        row.setMinimumHeight(dp(56));
        row.setBackground(ripple());
        row.setTag(new Entry(German.text(title), null));
        GradientDrawable swatch = CoachStyle.fill(color | 0xFF000000, dp(6));
        swatch.setStroke(Math.max(1, dp(1)), look.light ? 0x33000000 : 0x33FFFFFF);
        View box = new View(this);
        box.setBackground(swatch);
        row.addView(box, new LinearLayout.LayoutParams(dp(28), dp(28)));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.setMarginStart(dp(14));
        row.addView(huge() ? texts(title, hex(color), look.text) : bold(title, 16, look.text), labelParams);
        if (!huge()) row.addView(text(hex(color), 15, look.soft));
        row.addView(CoachIcon.view(this, "open", look.faint), chevron());
        role(row, android.widget.Button.class);
        row.setOnClickListener(once(pick));
        return row;
    }

    static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    /** A tappable swatch with its name below. */
    final View choice(View swatch, int sizeDp, String name, boolean selected, Runnable onClick) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(2), dp(10), dp(2), dp(8));
        cell.setBackground(ripple(8));
        cell.addView(swatch, new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        TextView label = text(name, 12, selected ? look.accentText : look.soft);
        if (selected) label.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setPadding(0, dp(4), 0, 0);
        cell.addView(label, wide());
        CoachStyle.announce(cell, RadioButton.class, () -> selected);
        cell.setOnClickListener(view -> onClick.run());
        return cell;
    }

    /** Cells in rows of {@code columns}, on a card; fewer to a row where a large font needs the room. */
    final LinearLayout grid(int columns, List<View> cells) {
        // A name of one word needs its room, on a small screen or with a large font too.
        Configuration screen = getResources().getConfiguration();
        columns = Math.max(2, Math.min(columns, (int) ((screen.screenWidthDp - 32) / (66 * Math.max(1f, screen.fontScale)))));
        LinearLayout grid = card();
        grid.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout row = null;
        for (int i = 0; i < cells.size(); i++) {
            if (i % columns == 0) {
                row = new LinearLayout(this);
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

    /** A piece of a board in the given colours, with a few pieces to judge the contrast by. */
    final View boardPreview(int dark, int light) {
        View board = new View(this) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path clip = new Path();
            private final String[] rows = {"r.bqkb.r", "pppp.ppp", "..n..n.."};

            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int width = MeasureSpec.getSize(widthSpec);
                setMeasuredDimension(width, width * rows.length / 8);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                float size = getWidth() / 8f;
                clip.reset();
                clip.addRoundRect(new RectF(0, 0, getWidth(), size * rows.length), dp(6), dp(6), Path.Direction.CW);
                canvas.clipPath(clip);
                for (int row = 0; row < rows.length; row++) {
                    for (int column = 0; column < 8; column++) {
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(((row + column) % 2 == 0 ? light : dark) | 0xFF000000);
                        canvas.drawRect(column * size, row * size, (column + 1) * size, (row + 1) * size, paint);
                        char piece = rows[row].charAt(column);
                        if (piece != '.') CoachStyle.piece(canvas, paint, piece, column * size, row * size, size);
                    }
                }
            }
        };
        board.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return board;
    }

    /** A 3×3 corner of a board, ringed in the accent colour when chosen. */
    final View miniBoard(int dark, int light, boolean selected) {
        int accent = look.accent;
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
    final View dot(int color, boolean selected) {
        int ring = look.text;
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
                paint.setColor(ring);
                canvas.drawCircle(cx, cy, radius, paint);
                float s = radius * 0.32f;
                check.reset();
                check.moveTo(cx - s, cy);
                check.lineTo(cx - s * 0.25f, cy + s * 0.75f);
                check.lineTo(cx + s * 1.1f, cy - s * 0.7f);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setColor(CoachStyle.contrast(color));
                canvas.drawPath(check, paint);
            }
        };
    }

    /** A slider over whole steps, with its value above it. */
    final View slider(int min, int max, int step, int value, Says says, OnIndex save) {
        LinearLayout row = card();
        row.setPadding(dp(16), dp(12), dp(16), dp(8));
        int start = Math.max(min, Math.min(max, value));
        TextView label = bold(says.say(start), 16, look.text);
        row.addView(label);
        SeekBar slider = new SeekBar(this);
        slider.setMax((max - min) / step);
        slider.setProgress((start - min) / step);
        slider.setMinimumHeight(dp(48));
        slider.setContentDescription(label.getText());
        slider.setProgressTintList(ColorStateList.valueOf(look.accent));
        slider.setThumbTintList(ColorStateList.valueOf(look.accent));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(look.faint));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            private boolean touching;

            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                label.setText(says.say(min + progress * step));
                bar.setContentDescription(label.getText());
                // TalkBack and a keyboard move it without a touch.
                if (fromUser && !touching) save.onIndex(min + progress * step);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                touching = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                touching = false;
                save.onIndex(min + bar.getProgress() * step);
            }
        });
        row.addView(slider, wide(4));
        return row;
    }
}
