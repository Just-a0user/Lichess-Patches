package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Switch;
import android.widget.TextView;

import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.theme.Accent;
import app.noam.extension.chesscom.theme.Amoled;

/**
 * How the bundle's own screens look: chess.com's colours (its own where the app has them, black with AMOLED,
 * light when the app is light, green or your accent) and the shapes it draws cards, buttons and switches with.
 */
public final class CoachStyle {
    /** One set of colours. */
    public static final class Look {
        public final boolean light;
        public final int background, card, raised, field, line, text, soft, faint, accent, onAccent;
        /** The accent for words and icons on a card: darker on a light page, where the green is too pale to read. */
        public final int accentText;

        Look(boolean light, int background, int card, int raised, int field, int accent) {
            this.light = light;
            this.background = background;
            this.card = card;
            this.raised = raised;
            this.field = field;
            this.accent = accent | 0xFF000000;
            onAccent = contrast(accent);
            accentText = !light || luminance(accent) < 0.4 ? this.accent
                : this.accent == Accent.CHESS_GREEN ? INKS[0][1] : mix(this.accent, 0xFF000000, 0.42f);
            line = light ? 0x1A000000 : 0x14FFFFFF;
            text = light ? 0xFF312E2B : 0xFFFFFFFF;
            soft = light ? 0xFF5C5A57 : 0xFFC3C2C1;
            faint = light ? 0xFF716F6C : 0xFF9B9997;
        }

        /** The same page with another accent, to show what one would look like. */
        public Look(Look page, int accent) {
            this(page.light, page.background, page.card, page.raised, page.field, accent);
        }
    }

    /** The marks' colours are made for a dark page; these are the same ones for a light page. */
    private static final int[][] INKS = {
        {0xFF81B64C, 0xFF4B7A2B}, {0xFFFA6A5E, 0xFFC0392B}, {0xFFFFA459, 0xFFA85A12}, {0xFFF7C631, 0xFF826400},
    };

    private static final int CHESS_EDGE = 0xFF45753C;
    /** The app's own dark greys: the page and what lies on it. */
    private static int page, card;
    /** Whether chess.com itself was light when one of its screens was last in front. */
    private static boolean appLight;

    private CoachStyle() {}

    /** The colours for now. */
    public static Look look(Context context) {
        int accent = Accent.current();
        if (Amoled.enabled()) return new Look(false, 0xFF000000, 0xFF161616, 0xFF2A2A2A, 0xFF262626, accent);
        if (appLight) return new Look(true, 0xFFF1F1F0, 0xFFFFFFFF, 0xFFE4E3E1, 0xFFF1F1F0, accent);
        if (page == 0) {
            page = grey(context, "windowBackground", 0xFF302E2B);
            card = grey(context, "gray900", 0xFF262522);
        }
        return new Look(false, page, card, 0xFF3C3A37, 0xFF1F1E1B, accent);
    }

    /** One of the app's dark greys, or the one it has today when that is gone or is not dark. */
    private static int grey(Context context, String name, int fallback) {
        try {
            int id = Utils.resourceId(name, "color");
            int color = id == 0 ? fallback : context.getColor(id);
            return color >>> 24 == 0xFF && luminance(color) < 0.25 ? color : fallback;
        } catch (Throwable t) {
            return fallback;
        }
    }

    /**
     * Notes whether chess.com is light. Only when its own screen says so with its background and its text: a
     * light phone alone is no reason, the app can be dark on it.
     */
    public static void notice(Activity activity) {
        if (activity == null || !activity.getClass().getName().startsWith("com.chess.")) return;
        try {
            int night = activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            appLight = night != Configuration.UI_MODE_NIGHT_YES
                && luminance(themed(activity, android.R.attr.windowBackground, 0xFF000000)) > 0.7
                && luminance(themed(activity, android.R.attr.textColorPrimary, 0xFFFFFFFF)) < 0.5;
        } catch (Throwable t) {
            appLight = false;
        }
    }

    private static int themed(Activity activity, int attribute, int fallback) {
        TypedArray values = activity.getTheme().obtainStyledAttributes(new int[]{attribute});
        try {
            TypedValue value = values.peekValue(0);
            // A picture says nothing, so it counts as dark.
            if (value == null || value.type == TypedValue.TYPE_STRING && !String.valueOf(value.string).contains("color")) {
                return fallback;
            }
            return values.getColor(0, fallback);
        } catch (RuntimeException e) {
            return fallback;
        } finally {
            values.recycle();
        }
    }

    /** A mark's colour, readable on the page as it is now. */
    public static int ink(int color) {
        if (appLight && !Amoled.enabled()) for (int[] ink : INKS) if (ink[0] == color) return ink[1];
        return color;
    }

    public static GradientDrawable fill(int color, float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return shape;
    }

    /** A card, with a thin line of light along its edge so it stands out on black too. */
    public static Drawable card(int color, float radius, int line) {
        GradientDrawable shape = fill(color, radius);
        shape.setStroke(Math.max(1, line), luminance(color) > 0.5 ? 0x14000000 : 0x0FFFFFFF);
        return shape;
    }

    /** A raised button: its face over a darker edge that shows below it. */
    public static Drawable button(int color, float radius, int depth) {
        int edge = color == Accent.CHESS_GREEN ? CHESS_EDGE : mix(color, 0xFF000000, luminance(color) > 0.8 ? 0.16f : 0.36f);
        LayerDrawable raised = new LayerDrawable(new Drawable[]{fill(edge, radius), fill(color, radius)});
        raised.setLayerInset(1, 0, 0, 0, depth);
        return new RippleDrawable(ColorStateList.valueOf(rippleOn(color)), raised, fill(0xFFFFFFFF, radius));
    }

    /** One of a few choices: raised with a ring in the accent colour when it is the chosen one. */
    public static Drawable choice(Look look, boolean chosen, float radius, int ring) {
        GradientDrawable shape = fill(chosen ? look.raised : 0, radius);
        if (chosen) shape.setStroke(ring, look.accent);
        return new RippleDrawable(ColorStateList.valueOf(rippleOn(look.card)), shape, fill(0xFFFFFFFF, radius));
    }

    /** The answer to a touch on something flat of this colour. */
    public static int rippleOn(int color) {
        return luminance(color) > 0.5 ? 0x1F000000 : 0x29FFFFFF;
    }

    /** The app's switch: a white knob in a pill, green or your accent when it is on. */
    public static void style(Switch toggle, Look look, float density) {
        int knob = Math.round(28 * density), room = Math.round(3 * density);
        GradientDrawable thumb = fill(0xFFFFFFFF, knob);
        thumb.setSize(knob - 2 * room, knob - 2 * room);
        // Not an InsetDrawable: the switch would take its insets off the track, and white would lie on white.
        LayerDrawable inset = new LayerDrawable(new Drawable[]{thumb});
        inset.setLayerInset(0, room, room, room, room);
        toggle.setThumbDrawable(inset);
        StateListDrawable track = new StateListDrawable();
        GradientDrawable on = fill(look.accent, knob), off = fill(look.light ? 0xFFBDBBB8 : 0xFF6B6966, knob);
        on.setSize(Math.round(48 * density), knob);
        off.setSize(Math.round(48 * density), knob);
        track.addState(new int[]{android.R.attr.state_checked}, on);
        track.addState(new int[0], off);
        toggle.setTrackDrawable(track);
        toggle.setThumbTintList(null);
        toggle.setTrackTintList(null);
        toggle.setSwitchMinWidth(Math.round(48 * density));
        toggle.setSplitTrack(false);
        toggle.setShowText(false);
        // The round highlight behind the platform's knob does not fit the pill.
        toggle.setBackground(null);
    }

    /** Says a row with a switch or a choice as one thing: "Nur im WLAN, Schalter, an". */
    public static void announce(View row, Class<?> as, Checked checked) {
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(as.getName());
                info.setCheckable(true);
                info.setChecked(checked.on());
            }
        });
    }

    /** Whether something is on right now. */
    public interface Checked {
        boolean on();
    }

    static void heading(View view) {
        if (Build.VERSION.SDK_INT >= 28) view.setAccessibilityHeading(true);
    }

    /** Long German words break where they may, at a hyphen or a syllable; Android else cuts them anywhere. */
    public static void hyphens(TextView view) {
        view.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY);
        view.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NORMAL);
    }

    /** One line that gets smaller before it is cut off, for a label with a fixed width. */
    public static void fitLine(TextView view, int smallest, int size) {
        view.setMaxLines(1);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (Build.VERSION.SDK_INT >= 26) {
            view.setAutoSizeTextTypeUniformWithConfiguration(smallest, size, 1, TypedValue.COMPLEX_UNIT_SP);
        } else {
            view.setTextSize(size);
        }
    }

    static TextView bold(TextView view) {
        view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    /** Lets a window reach under the system bars and the keyboard; {@link #fit} keeps its content off them. */
    public static void edgeToEdge(Window window, Look look) {
        if (window == null) return;
        bars(window, look, look.background);
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false);
    }

    /** The system bars in the page's colours, with icons that can be seen on them. */
    @SuppressWarnings("deprecation")
    public static void bars(Window window, Look look, int bottom) {
        // Asking a window for its bars before it has this view throws.
        View decor = window.getDecorView();
        // Without an effect from Android 15 on, where the page itself shows through.
        window.setStatusBarColor(look.background);
        window.setNavigationBarColor(bottom);
        if (Build.VERSION.SDK_INT >= 29) window.setNavigationBarContrastEnforced(false);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController bars = window.getInsetsController();
            int both = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (bars != null) bars.setSystemBarsAppearance(look.light ? both : 0, both);
        } else {
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
            int now = decor.getSystemUiVisibility();
            decor.setSystemUiVisibility(look.light ? now | flags : now & ~flags);
        }
    }

    /** Keeps a page's content off the system bars, the camera's cutout and the keyboard. */
    @SuppressWarnings("deprecation")
    public static void fit(View root) {
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets keyboard = insets.getInsets(WindowInsets.Type.ime());
                view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard.bottom));
            } else {
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
    }

    /** One of the coach's pieces, for a picture of a board. */
    public static void piece(Canvas canvas, Paint paint, char piece, float left, float top, float size) {
        BoardView.drawPiece(canvas, paint, piece, left, top, size);
    }

    public static int lighter(int color) {
        return mix(color, 0xFFFFFFFF, 0.08f);
    }

    /** White, or near black on a light colour. */
    public static int contrast(int color) {
        return luminance(color) > 0.66 ? 0xFF262421 : 0xFFFFFFFF;
    }

    static double luminance(int color) {
        return (0.299 * (color >> 16 & 255) + 0.587 * (color >> 8 & 255) + 0.114 * (color & 255)) / 255;
    }

    static int mix(int color, int other, float amount) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = color >> shift & 255, b = other >> shift & 255;
            out = out << 8 | Math.round(a + (b - a) * amount);
        }
        return out;
    }
}
