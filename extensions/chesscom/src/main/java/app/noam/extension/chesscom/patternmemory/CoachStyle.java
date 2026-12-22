package app.noam.extension.chesscom.patternmemory;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;

/** The shapes chess.com draws its cards and buttons with, for the bundle's own screens. */
public final class CoachStyle {
    private CoachStyle() {}

    public static GradientDrawable fill(int color, float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return shape;
    }

    /** A card: slightly lighter at the top, with a thin line of light along its edge. */
    public static Drawable card(int color, float radius, int line) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{mix(color, 0xFFFFFFFF, 0.035f), color});
        shape.setCornerRadius(radius);
        shape.setStroke(Math.max(1, line), 0x12FFFFFF);
        return shape;
    }

    /** A raised button: its face over a darker edge that shows below it. */
    public static Drawable button(int color, float radius, int depth) {
        LayerDrawable raised = new LayerDrawable(new Drawable[]{fill(mix(color, 0xFF000000, 0.32f), radius), fill(color, radius)});
        raised.setLayerInset(1, 0, 0, 0, depth);
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), raised, fill(0xFFFFFFFF, radius));
    }

    public static int lighter(int color) {
        return mix(color, 0xFFFFFFFF, 0.08f);
    }

    /** White, or near black on a light colour. */
    public static int contrast(int color) {
        double luminance = (0.299 * (color >> 16 & 255) + 0.587 * (color >> 8 & 255) + 0.114 * (color & 255)) / 255;
        return luminance > 0.66 ? 0xFF262421 : 0xFFFFFFFF;
    }

    private static int mix(int color, int other, float amount) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = color >> shift & 255, b = other >> shift & 255;
            out = out << 8 | Math.round(a + (b - a) * amount);
        }
        return out;
    }
}
