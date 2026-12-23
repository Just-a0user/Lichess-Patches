package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Build;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;


import app.noam.extension.chesscom.OverlayDialog;

/** A question, a choice or a wait in the look of the bundle's own screens instead of Android's grey boxes. */
public final class CoachDialog extends OverlayDialog {
    private static final int WIDEST = 420;
    private static final long LATER_MS = 350;

    /** Takes what was typed; returns what is wrong with it, or null when it is fine and the dialog may close. */
    public interface Typed {
        String take(String text);
    }

    private final Activity activity;
    private final CoachStyle.Look look;
    private final LinearLayout body;
    private TextView words, main, other, problem;
    private ProgressBar bar;
    private EditText field;
    private Runnable cancelled;
    private boolean answered;

    private CoachDialog(Activity activity, String title) {
        super(activity, android.R.style.Theme_Material_NoActionBar);
        this.activity = activity;
        look = CoachStyle.look(activity);
        setTitle(title);
        body = new LinearLayout(getContext());
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(20), dp(20), dp(8));
        TextView heading = CoachStyle.bold(text(title, 20, look.text));
        heading.setGravity(Gravity.CENTER);
        CoachStyle.heading(heading);
        body.addView(heading, wide(0));
    }

    /** A dialog over the activity; {@link #open} shows it. Null when there is no activity to show it on. */
    public static CoachDialog of(Activity activity, String title) {
        return activity == null || activity.isFinishing() || activity.isDestroyed() ? null : new CoachDialog(activity, title);
    }

    /** Something that takes a while. It cannot be tapped away; back and the button stop it. */
    public static CoachDialog loading(Activity activity, String title, String text, String stop, Runnable cancel) {
        CoachDialog dialog = of(activity, title);
        if (dialog == null) return null;
        dialog.message(text);
        dialog.bar = new ProgressBar(dialog.getContext(), null, android.R.attr.progressBarStyleHorizontal);
        dialog.bar.setMax(1000);
        dialog.bar.setIndeterminate(true);
        dialog.bar.setProgressTintList(ColorStateList.valueOf(dialog.look.accent));
        dialog.bar.setIndeterminateTintList(ColorStateList.valueOf(dialog.look.accent));
        dialog.body.addView(dialog.bar, dialog.wide(14));
        dialog.other(stop, cancel).onCancel(cancel);
        return dialog.open();
    }

    /** For a wait that is mostly over at once: shows nothing for a moment, so nothing flashes up. */
    public void later() {
        View root = getWindow().getDecorView();
        root.setAlpha(0f);
        getWindow().setDimAmount(0f);
        root.postDelayed(() -> {
            if (!isShowing()) return;
            root.setAlpha(1f);
            getWindow().setDimAmount(0.6f);
        }, LATER_MS);
    }

    public CoachDialog message(String text) {
        words = text(text, 16, look.soft);
        words.setLineSpacing(0, 1.12f);
        // Two or three short lines read better in the middle, a long text from the left.
        words.setGravity(text.length() < 90 && text.indexOf('\n') < 0 ? Gravity.CENTER_HORIZONTAL : Gravity.START);
        body.addView(words, wide(10));
        return this;
    }

    /** Changes the message of an open dialog. */
    public void say(String text) {
        if (words != null) words.setText(text);
    }

    /** How far a wait is, 0 to 1; less than 0 when nobody knows. */
    public void fraction(float done) {
        if (bar == null) return;
        bar.setIndeterminate(done < 0);
        if (done >= 0) bar.setProgress(Math.round(1000 * Math.min(1f, done)));
    }

    public CoachDialog view(View view) {
        body.addView(view, wide(14));
        return this;
    }

    /** One of the things to choose from: tapping it closes the dialog and goes on with it. */
    public CoachDialog choice(String icon, String title, String detail, String badge, Runnable pick) {
        LinearLayout row = optionRow(getContext(), look, icon, title, detail, badge, null);
        row.setOnClickListener(v -> answer(pick));
        body.addView(row, wide(8));
        return this;
    }

    /** A box to tick under the choices. */
    public CheckBox check(String label) {
        CheckBox box = new CheckBox(getContext());
        box.setText(label);
        box.setTextSize(15);
        box.setTextColor(look.soft);
        box.setButtonTintList(ColorStateList.valueOf(look.accent));
        box.setPadding(dp(8), 0, 0, 0);
        box.setMinHeight(dp(48));
        body.addView(box, wide(8));
        return box;
    }

    /** A line to type into; {@code save} is the main button. */
    public CoachDialog field(String value, String hint, boolean number, String save, Typed typed) {
        field = field(getContext(), look, value, hint);
        if (number) field.setInputType(InputType.TYPE_CLASS_NUMBER);
        body.addView(field, wide(14));
        problem = text("", 14, CoachStyle.ink(0xFFFA6A5E));
        problem.setVisibility(View.GONE);
        problem.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        body.addView(problem, wide(6));
        main(save, () -> { });
        Runnable take = () -> {
            String wrong = typed.take(field.getText().toString().trim());
            if (wrong == null) {
                answer(null);
                return;
            }
            problem.setText(wrong);
            problem.setVisibility(View.VISIBLE);
        };
        main.setOnClickListener(v -> take.run());
        field.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            take.run();
            return true;
        });
        return this;
    }

    /** The green button. */
    public CoachDialog main(String label, Runnable click) {
        main = button(label, true, click);
        return this;
    }

    /** The dark button beside it. */
    public CoachDialog other(String label, Runnable click) {
        other = button(label, false, click);
        return this;
    }

    /** What to do when it is closed without an answer: by back, a tap beside it, or because its screen went away. */
    public CoachDialog onCancel(Runnable cancel) {
        cancelled = cancel;
        return this;
    }

    public CoachDialog open() {
        if (main != null || other != null) body.addView(buttons(), wide(18));
        body.addView(new View(getContext()), new LinearLayout.LayoutParams(1, dp(12)));
        FrameLayout root = new FrameLayout(getContext());
        ScrollView card = new ScrollView(getContext()) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int width = Math.min(View.MeasureSpec.getSize(widthSpec), dp(WIDEST));
                super.onMeasure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), heightSpec);
            }
        };
        card.setBackground(CoachStyle.card(look.light ? look.card : CoachStyle.mix(look.card, 0xFFFFFFFF, 0.04f), dp(14), dp(1)));
        card.setClipToOutline(true);
        card.setVerticalScrollBarEnabled(false);
        // A tap on the card itself is not a tap beside it.
        card.setClickable(true);
        card.addView(body);
        if (Build.VERSION.SDK_INT >= 28) card.setAccessibilityPaneTitle(getWindow().getAttributes().getTitle());
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        params.setMargins(dp(20), dp(20), dp(20), dp(20));
        root.addView(card, params);
        root.setOnClickListener(v -> {
            if (bar == null) cancel();
        });
        CoachStyle.fit(root);
        setOnCancelListener(d -> {
            if (!answered && cancelled != null) {
                answered = true;
                cancelled.run();
            }
        });
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        showFullScreen(root);
        if (field != null) {
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
            field.requestFocus();
        }
        return this;
    }

    /** Side by side when both fit, else under each other with the main one on top. */
    private View buttons() {
        LinearLayout row = new LinearLayout(getContext());
        float scale = getContext().getResources().getConfiguration().fontScale;
        int longest = Math.max(main == null ? 0 : main.length(), other == null ? 0 : other.length());
        boolean stack = main != null && other != null && longest * scale > 13;
        row.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        TextView[] order = stack ? new TextView[]{main, other} : new TextView[]{other, main};
        for (TextView button : order) {
            if (button == null) continue;
            LinearLayout.LayoutParams params = stack ? wide(row.getChildCount() == 0 ? 0 : 10)
                : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (!stack && row.getChildCount() > 0) params.setMarginStart(dp(10));
            row.addView(button, params);
        }
        return row;
    }

    private void answer(Runnable then) {
        if (answered) return;
        answered = true;
        dismiss();
        if (then != null) then.run();
    }

    private TextView button(String label, boolean green, Runnable click) {
        TextView view = button(getContext(), look, label, green);
        view.setOnClickListener(v -> answer(click));
        return view;
    }

    @Override
    protected void ownerGone() {
        cancel();
        dismiss();
    }

    // The same parts, for the settings and the setup.

    /** A raised button, green for the main thing to do. */
    public static TextView button(Context context, CoachStyle.Look look, String label, boolean green) {
        float density = context.getResources().getDisplayMetrics().density;
        TextView view = new TextView(context);
        CoachStyle.hyphens(view);
        view.setText(label);
        view.setTextSize(green ? 17 : 16);
        view.setTextColor(green ? look.onAccent : look.text);
        CoachStyle.bold(view);
        view.setGravity(Gravity.CENTER);
        view.setBackground(CoachStyle.button(green ? look.accent : look.raised, Math.round(10 * density), Math.round(4 * density)));
        view.setPadding(Math.round(12 * density), Math.round(11 * density), Math.round(12 * density), Math.round(15 * density));
        view.setMinHeight(Math.round(48 * density));
        view.setAccessibilityDelegate(as(android.widget.Button.class));
        return view;
    }

    static View.AccessibilityDelegate as(Class<?> kind) {
        return new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(kind.getName());
            }
        };
    }

    /** A line to type into. */
    public static EditText field(Context context, CoachStyle.Look look, String value, String hint) {
        float density = context.getResources().getDisplayMetrics().density;
        EditText field = new EditText(context);
        field.setText(value);
        field.setSelection(field.length());
        field.setSingleLine(true);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE);
        field.setTextSize(17);
        field.setTextColor(look.text);
        field.setHint(hint);
        field.setHintTextColor(look.faint);
        android.graphics.drawable.GradientDrawable shape = CoachStyle.fill(look.field, 10 * density);
        shape.setStroke(Math.max(1, Math.round(density)), look.light ? 0x33000000 : 0x26FFFFFF);
        field.setBackground(shape);
        if (Build.VERSION.SDK_INT >= 29) {
            android.graphics.drawable.GradientDrawable cursor = CoachStyle.fill(look.accent, density);
            cursor.setSize(Math.round(2 * density), 0);
            field.setTextCursorDrawable(cursor);
        }
        field.setHighlightColor(look.accent & 0xFFFFFF | 0x66000000);
        int side = Math.round(14 * density), top = Math.round(12 * density);
        field.setPadding(side, top, side, top);
        field.setMinHeight(Math.round(50 * density));
        return field;
    }

    /** An icon, a title with a badge and a line under it, on a raised tile; {@code chosen} adds a radio button. */
    public static LinearLayout optionRow(Context context, CoachStyle.Look look, String icon, String title, String detail,
            String badge, Boolean chosen) {
        float density = context.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int side = Math.round(14 * density), top = Math.round(12 * density);
        row.setPadding(side, top, side, top);
        row.setMinimumHeight(Math.round(60 * density));
        android.graphics.drawable.GradientDrawable face = CoachStyle.fill(look.raised, 10 * density);
        if (Boolean.TRUE.equals(chosen)) face.setStroke(Math.round(2 * density), look.accent);
        row.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(CoachStyle.rippleOn(look.raised)),
            face, CoachStyle.fill(0xFFFFFFFF, 10 * density)));
        if (icon != null) {
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(Math.round(26 * density), Math.round(26 * density));
            iconParams.setMarginEnd(side);
            row.addView(CoachIcon.view(context, icon, look.accentText), iconParams);
        }
        LinearLayout lines = new LinearLayout(context);
        lines.setOrientation(LinearLayout.VERTICAL);
        if (badge != null) {
            TextView mark = new TextView(context);
            mark.setText(badge);
            mark.setTextSize(11.5f);
            mark.setTextColor(look.onAccent);
            CoachStyle.bold(mark);
            mark.setBackground(CoachStyle.fill(look.accent, 5 * density));
            mark.setPadding(Math.round(6 * density), Math.round(1 * density), Math.round(6 * density), Math.round(2 * density));
            LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
            markParams.bottomMargin = Math.round(4 * density);
            lines.addView(mark, markParams);
        }
        TextView name = new TextView(context);
        CoachStyle.hyphens(name);
        name.setText(title);
        name.setTextSize(16);
        name.setTextColor(look.text);
        CoachStyle.bold(name);
        lines.addView(name);
        if (detail != null) {
            TextView small = new TextView(context);
            CoachStyle.hyphens(small);
            small.setText(detail);
            small.setTextSize(13.5f);
            small.setTextColor(look.soft);
            small.setPadding(0, Math.round(2 * density), 0, 0);
            lines.addView(small);
        }
        row.addView(lines, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (chosen != null) {
            RadioButton dot = new RadioButton(context);
            dot.setChecked(chosen);
            dot.setClickable(false);
            dot.setFocusable(false);
            dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            dot.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{look.accent, look.faint}));
            row.addView(dot);
            CoachStyle.announce(row, RadioButton.class, () -> chosen);
        } else {
            row.setAccessibilityDelegate(as(android.widget.Button.class));
        }
        return row;
    }

    private TextView text(String value, float size, int color) {
        TextView view = new TextView(getContext());
        CoachStyle.hyphens(view);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(color);
        return view;
    }

    private LinearLayout.LayoutParams wide(int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(top);
        return params;
    }

    private int dp(float value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
