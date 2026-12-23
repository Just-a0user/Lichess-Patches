package app.noam.extension.chesscom.patternmemory;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.Locale;

/** One line over the weeks. A finger on it shows the value of the week under it; weeks without games leave a gap. */
final class LineChart extends View {
    private final float[] values;
    private final String[] labels;
    private final String unit;
    private final int color, surface, decimals;
    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float low, high;
    private int picked;

    LineChart(Context context, float[] values, String[] labels, String unit, int decimals, boolean fromZero, int color, int surface) {
        super(context);
        this.values = values;
        this.labels = labels;
        this.unit = unit;
        this.decimals = decimals;
        this.color = color;
        this.surface = surface;
        density = context.getResources().getDisplayMetrics().density;
        low = Float.MAX_VALUE;
        high = -Float.MAX_VALUE;
        for (int i = 0; i < values.length; i++) {
            if (Float.isNaN(values[i])) continue;
            low = Math.min(low, values[i]);
            high = Math.max(high, values[i]);
            picked = i;
        }
        // Round grid values with room around the line.
        float step = step((high - (fromZero ? 0 : low)) / 2);
        low = fromZero ? 0 : (float) Math.floor(low / step) * step;
        high = Math.max(low + step, (float) Math.ceil(high / step) * step);
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (!Float.isNaN(values[i])) text.append("Woche ab ").append(labels[i]).append(' ').append(value(i)).append(". ");
        }
        setContentDescription(text);
    }

    private static float step(float rough) {
        float[] steps = {0.5f, 1, 2, 5, 10, 20, 25, 50};
        for (float step : steps) if (rough <= step) return step;
        return (float) Math.ceil(rough / 50) * 50;
    }

    private String value(int i) {
        return String.format(Locale.GERMAN, "%." + decimals + "f", values[i]) + unit;
    }

    private float dp(float value) {
        return value * density;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), Math.round(dp(176)));
    }

    private float x(int i) {
        float left = dp(40), right = getWidth() - dp(20);
        return values.length < 2 ? (left + right) / 2 : left + (right - left) * i / (values.length - 1);
    }

    private float y(float value) {
        float top = dp(40), bottom = getHeight() - dp(28);
        return bottom - (bottom - top) * (value - low) / (high - low);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        paint.setTextSize(dp(11.5f));
        paint.setTypeface(Typeface.DEFAULT);
        for (int i = 0; i <= 2; i++) {
            float at = low + (high - low) * i / 2;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(CoachUi.TEXT & 0xFFFFFF | 0x1F000000);
            canvas.drawRect(dp(40), y(at) - dp(0.5f), getWidth() - dp(20), y(at) + dp(0.5f), paint);
            paint.setColor(CoachUi.SOFT);
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(at == Math.round(at) ? String.valueOf(Math.round(at)) : String.format(Locale.GERMAN, "%.1f", at),
                dp(34), y(at) + dp(4), paint);
        }
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(labels[0], dp(40), getHeight() - dp(8), paint);
        if (labels.length > 1) {
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(labels[labels.length - 1], getWidth() - dp(20), getHeight() - dp(8), paint);
        }

        Path line = new Path();
        boolean open = false;
        for (int i = 0; i < values.length; i++) {
            if (Float.isNaN(values[i])) {
                open = false;
            } else if (open) {
                line.lineTo(x(i), y(values[i]));
            } else {
                line.moveTo(x(i), y(values[i]));
                open = true;
            }
        }
        if (!Float.isNaN(values[picked])) {
            paint.setColor(CoachUi.TEXT & 0xFFFFFF | 0x40000000);
            canvas.drawRect(x(picked) - dp(0.5f), dp(30), x(picked) + dp(0.5f), getHeight() - dp(28), paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2));
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
        canvas.drawPath(line, paint);
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < values.length; i++) {
            if (Float.isNaN(values[i])) continue;
            // A ring in the card's colour keeps the dot apart from the line.
            paint.setColor(surface);
            canvas.drawCircle(x(i), y(values[i]), dp(i == picked ? 7 : 6), paint);
            paint.setColor(color);
            canvas.drawCircle(x(i), y(values[i]), dp(i == picked ? 5 : 4), paint);
        }
        if (!Float.isNaN(values[picked])) {
            String text = value(picked) + " · Woche ab " + labels[picked];
            paint.setTextSize(dp(13));
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextAlign(Paint.Align.LEFT);
            float width = paint.measureText(text);
            paint.setColor(CoachUi.TEXT);
            canvas.drawText(text, Math.max(dp(12), Math.min(x(picked) - width / 2, getWidth() - width - dp(12))), dp(22), paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            float nearest = Float.MAX_VALUE;
            for (int i = 0; i < values.length; i++) {
                float away = Math.abs(x(i) - event.getX());
                if (Float.isNaN(values[i]) || away >= nearest) continue;
                nearest = away;
                picked = i;
            }
            invalidate();
        }
        return true;
    }
}
