package app.noam.extension.chesscom.patternmemory;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import app.noam.extension.chesscom.board.AppBoard;
import app.noam.extension.chesscom.board.BoardColors;
import app.noam.extension.chesscom.gamereview.AppPositions;
import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.lichesspuzzle.San;

/**
 * A chessboard to play on: tap or drag a piece, only legal moves. The board itself is chess.com's own one, where the
 * app lets it be used ({@link AppBoard}); this view then only adds what belongs to the coach: arrows, rings and
 * the squares a piece can go to. Until that board has shown that it draws, and where it does not, this one draws.
 */
final class BoardView extends FrameLayout {
    interface OnMove {
        /** A legal move in UCI; a promotion comes without its piece ("a7a8"). */
        void moved(String uci);
    }

    interface OnSquare {
        /** A tapped square, 0 = a8. */
        void tapped(int square);
    }

    private static final String[] NAMES = {"König", "Dame", "Turm", "Läufer", "Springer", "Bauer"};
    static final int GREEN = 0xCC81B64C, RED = 0xCCE0443E, BLUE = 0xCC4A90D9;
    private static final int LIGHT = 0xFFEBECD0, DARK = 0xFF739552, LAST = 0x80FFFF33, OVER = 0x59FFFF33;

    private static final class Layer {
        final Path path = new Path();
        int fill, stroke;
        float width;
        Paint.Cap cap;
        Paint.Join join;
    }

    private static final class Arrow {
        int from, to, color;
    }

    private static final Map<Character, Layer[]> PIECES = new HashMap<>();

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrowPath = new Path();
    private final List<Arrow> arrows = new ArrayList<>();
    private final int light, dark;
    private char[] board = BoardUtil.parseBoard(FenReplay.START);
    private String fen = FenReplay.START;
    private List<String> legal = new ArrayList<>();
    private boolean whiteAtBottom = true, small, plain;
    private OnMove onMove;
    private OnSquare onSquare;
    /** Rings around squares, with their colours. */
    private final Map<Integer, Integer> marks = new HashMap<>();
    private int selected = -1, hint = -1, lastFrom = -1, lastTo = -1;
    /** The finger, while a piece is dragged; and whether this touch picked the piece up. */
    private float dragX, dragY;
    private boolean dragging, freshSelection;
    /** Where a tap on a {@link #tappable} board began. */
    private int pressed = -1;
    private ValueAnimator animator;
    private int animTo = -1, animFrom = -1;
    private float animProgress = 1f;

    /** Chess.com's board under this one; null while there is none. */
    private AppBoard app;

    BoardView(Context context) {
        super(context);
        setWillNotDraw(false);
        // For screen readers it is one board, not a group of views.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        light = BoardColors.enabled() ? BoardColors.light() : LIGHT;
        dark = BoardColors.enabled() ? BoardColors.dark() : DARK;
    }

    /** Shows a position; {@code moves} is who gets the moves made on it, null to only look. */
    void show(String fen, boolean whiteAtBottom, OnMove moves) {
        stopAnimation();
        this.fen = fen;
        this.whiteAtBottom = whiteAtBottom;
        board = BoardUtil.parseBoard(fen);
        onMove = moves;
        legal = moves == null ? new ArrayList<>() : San.legal(fen);
        selected = hint = lastFrom = lastTo = -1;
        dragging = false;
        arrows.clear();
        marks.clear();
        onSquare = null;
        describe();
        if (app != null) app.show(fen, whiteAtBottom);
        else if (isAttachedToWindow()) borrowApp();
        invalidate();
    }

    /** Another position to look at, from the side the board is turned to. */
    void position(String fen) {
        show(fen, whiteAtBottom, null);
    }

    /** Plays a move on the board, sliding the piece, then runs {@code then}. */
    void play(String uci, Runnable then) {
        int from = BoardUtil.square(uci, 0), to = BoardUtil.square(uci, 2);
        List<String> two = new ArrayList<>();
        two.add(uci);
        two.add(null);
        List<String> fens = FenReplay.fens(fen, two);
        if (from < 0 || to < 0 || fens.size() < 2) {
            if (then != null) then.run();
            return;
        }
        // The app's own object for the next position comes from its move.
        if (app != null) AppPositions.after(fen, uci, fens.get(1));
        boolean dropped = dragging;
        OnMove listener = onMove;
        show(fens.get(1), whiteAtBottom, null);
        onMove = listener;
        lastFrom = from;
        lastTo = to;
        if (dropped) {
            if (then != null) then.run();
            return;
        }
        animFrom = from;
        animTo = to;
        animProgress = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f).setDuration(220);
        animator.addUpdateListener(a -> {
            animProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                animTo = -1;
                invalidate();
                if (!cancelled && then != null) then.run();
            }
        });
        animator.start();
    }

    /** Marks the move that led here. */
    void lastMove(String uci) {
        lastFrom = BoardUtil.square(uci, 0);
        lastTo = BoardUtil.square(uci, 2);
        invalidate();
    }

    void arrow(String uci, int color) {
        Arrow arrow = new Arrow();
        arrow.from = BoardUtil.square(uci, 0);
        arrow.to = BoardUtil.square(uci, 2);
        arrow.color = color;
        if (arrow.from >= 0 && arrow.to >= 0) arrows.add(arrow);
        invalidate();
    }

    /** Rings the piece that has to move. */
    void hint(String uci) {
        hint = BoardUtil.square(uci, 0);
        invalidate();
    }

    /** Hands taps on squares over instead of moving pieces; null stops it. Call it after {@link #show}. */
    void tappable(OnSquare listener) {
        onSquare = listener;
    }

    /** Rings a square; colour 0 takes the ring away. */
    void mark(int square, int color) {
        if (color == 0) marks.remove(square);
        else marks.put(square, color);
        invalidate();
    }

    /** A small picture of a position: no coordinates, and touches go to what holds it. */
    void small() {
        small = true;
        leaveApp();
        invalidate();
    }

    /** Squares and nothing else, to find them by name: no letters, no figures, and never the app's board, which has them. */
    void plain() {
        plain = true;
        leaveApp();
        invalidate();
    }

    void flip() {
        whiteAtBottom = !whiteAtBottom;
        selected = -1;
        if (app != null) app.show(fen, whiteAtBottom);
        invalidate();
    }

    String fen() {
        return fen;
    }

    private void stopAnimation() {
        if (animator != null) animator.cancel();
        animator = null;
        animTo = -1;
    }

    private void describe() {
        // "Weiß: König e1, Dame d1. Schwarz: …", not the letters of the position's notation.
        StringBuilder white = new StringBuilder(), black = new StringBuilder();
        for (int s = 0; s < 64; s++) {
            int kind = "kqrbnp".indexOf(Character.toLowerCase(board[s]));
            if (kind < 0) continue;
            StringBuilder side = Character.isUpperCase(board[s]) ? white : black;
            side.append(side.length() == 0 ? "" : ", ").append(NAMES[kind]).append(' ').append(BoardUtil.squareName(s));
        }
        setContentDescription("Schachbrett. Weiß: " + white + ". Schwarz: " + black + ".");
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED ? width : MeasureSpec.getSize(heightSpec);
        int size = Math.min(width, height) / 8 * 8;
        setMeasuredDimension(size, size);
        int exactly = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
        try {
            measureChildren(exactly, exactly);
        } catch (RuntimeException e) {
            appFailed("measure", e);
        }
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        try {
            super.onLayout(changed, left, top, right, bottom);
        } catch (RuntimeException e) {
            appFailed("layout", e);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // Not while this view is being attached itself: what goes wrong then could not be caught.
        if (!small && !plain && app == null) post(this::borrowApp);
    }

    /** Puts chess.com's own board under the coach's marks. */
    private void borrowApp() {
        if (small || plain || app != null || !isAttachedToWindow()) return;
        app = AppBoard.under(this, fen, whiteAtBottom, this::invalidate);
    }

    private void leaveApp() {
        AppBoard old = app;
        app = null;
        if (old != null) old.leave();
    }

    private void appFailed(String what, Throwable t) {
        AppBoard old = app;
        if (old != null) old.failed(what, t);
    }

    /** Whether chess.com's board is what you see. */
    boolean real() {
        return app != null && app.visible();
    }

    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        int saved = canvas.save();
        try {
            return super.drawChild(canvas, child, drawingTime);
        } catch (RuntimeException e) {
            canvas.restoreToCount(saved);
            appFailed("draw", e);
            return false;
        }
    }

    /** Touches are the coach's: chess.com's board only shows. */
    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return true;
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        marks(canvas);
    }

    private float x(int square) {
        int file = square % 8;
        return (whiteAtBottom ? file : 7 - file) * getWidth() / 8f;
    }

    private float y(int square) {
        int row = square / 8;
        return (whiteAtBottom ? row : 7 - row) * getWidth() / 8f;
    }

    private int squareAt(float px, float py) {
        int col = (int) Math.floor(px * 8 / getWidth()), row = (int) Math.floor(py * 8 / getWidth());
        if (col < 0 || col > 7 || row < 0 || row > 7) return -1;
        return whiteAtBottom ? row * 8 + col : (7 - row) * 8 + 7 - col;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (real()) return;
        float cell = getWidth() / 8f;
        paint.setStyle(Paint.Style.FILL);
        for (int s = 0; s < 64; s++) {
            boolean isLight = (s / 8 + s % 8) % 2 == 0;
            float left = x(s), top = y(s);
            paint.setColor(isLight ? light : dark);
            canvas.drawRect(left, top, left + cell, top + cell, paint);
            if (s == lastFrom || s == lastTo || s == selected) {
                paint.setColor(LAST);
                canvas.drawRect(left, top, left + cell, top + cell, paint);
            }
        }
        if (!small && !plain) coordinates(canvas, cell);
        for (int s = 0; s < 64; s++) {
            if (board[s] == '.' || s == animTo || dragging && s == selected) continue;
            piece(canvas, board[s], x(s), y(s), cell);
        }
        if (animTo >= 0) {
            piece(canvas, board[animTo], x(animFrom) + (x(animTo) - x(animFrom)) * animProgress,
                y(animFrom) + (y(animTo) - y(animFrom)) * animProgress, cell);
        }
    }

    /** What the coach adds to the board, whoever drew it. */
    private void marks(Canvas canvas) {
        float cell = getWidth() / 8f;
        boolean real = real();
        if (real) {
            // Lies over the pieces here, so it is lighter than under them.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(OVER);
            for (int s : new int[]{lastFrom, lastTo, selected}) {
                if (s >= 0) canvas.drawRect(x(s), y(s), x(s) + cell, y(s) + cell, paint);
            }
        }
        if (hint >= 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(cell * 0.08f);
            paint.setColor(GREEN);
            canvas.drawCircle(x(hint) + cell / 2, y(hint) + cell / 2, cell * 0.45f, paint);
        }
        for (Map.Entry<Integer, Integer> mark : marks.entrySet()) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(cell * 0.09f);
            paint.setColor(mark.getValue());
            canvas.drawCircle(x(mark.getKey()) + cell / 2, y(mark.getKey()) + cell / 2, cell * 0.44f, paint);
        }
        if (selected >= 0) targets(canvas, cell);
        for (Arrow arrow : arrows) arrow(canvas, arrow, cell);
        if (dragging && selected >= 0 && real) {
            lifted(canvas, cell);
        } else if (dragging && selected >= 0) {
            float big = cell * 1.5f;
            piece(canvas, board[selected], dragX - big / 2, dragY - big * 0.8f, big);
        }
    }

    /** The dragged piece of chess.com's board: its square, larger, above the finger; and a frame where it would go. */
    private void lifted(Canvas canvas, float cell) {
        int over = squareAt(dragX, dragY);
        if (over >= 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(cell * 0.06f);
            paint.setColor(0xCCFFFFFF);
            canvas.drawRect(x(over), y(over), x(over) + cell, y(over) + cell, paint);
        }
        float radius = cell * 0.75f, cx = dragX, cy = dragY - cell * 0.9f;
        canvas.save();
        arrowPath.reset();
        arrowPath.addCircle(cx, cy, radius, Path.Direction.CW);
        canvas.clipPath(arrowPath);
        canvas.translate(cx, cy);
        canvas.scale(1.5f, 1.5f);
        canvas.translate(-x(selected) - cell / 2, -y(selected) - cell / 2);
        super.dispatchDraw(canvas);
        canvas.restore();
    }

    private void coordinates(Canvas canvas, float cell) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(cell * 0.2f);
        paint.setFakeBoldText(true);
        for (int i = 0; i < 8; i++) {
            // The label takes the other square's colour: the left column's ranks, the bottom row's files.
            paint.setColor(i % 2 == 0 ? dark : light);
            String rank = String.valueOf(whiteAtBottom ? 8 - i : i + 1);
            canvas.drawText(rank, cell * 0.05f, i * cell + cell * 0.22f, paint);
            paint.setColor(i % 2 == 0 ? light : dark);
            String file = String.valueOf((char) (whiteAtBottom ? 'a' + i : 'h' - i));
            canvas.drawText(file, (i + 1) * cell - paint.measureText(file) - cell * 0.05f, 8 * cell - cell * 0.06f, paint);
        }
        paint.setFakeBoldText(false);
    }

    private void targets(Canvas canvas, float cell) {
        String from = BoardUtil.squareName(selected);
        paint.setColor(0x40000000);
        for (String move : legal) {
            if (!move.startsWith(from)) continue;
            int to = BoardUtil.square(move, 2);
            float cx = x(to) + cell / 2, cy = y(to) + cell / 2;
            if (board[to] == '.') {
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, cell * 0.16f, paint);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(cell * 0.09f);
                canvas.drawCircle(cx, cy, cell * 0.44f, paint);
            }
        }
    }

    private void arrow(Canvas canvas, Arrow arrow, float cell) {
        float x1 = x(arrow.from) + cell / 2, y1 = y(arrow.from) + cell / 2;
        float x2 = x(arrow.to) + cell / 2, y2 = y(arrow.to) + cell / 2;
        float length = (float) Math.hypot(x2 - x1, y2 - y1);
        if (length == 0) return;
        float ux = (x2 - x1) / length, uy = (y2 - y1) / length, half = cell * 0.1f, head = cell * 0.36f;
        float sx = x1 + ux * cell * 0.3f, sy = y1 + uy * cell * 0.3f, hx = x2 - ux * head, hy = y2 - uy * head;
        arrowPath.reset();
        arrowPath.moveTo(sx - uy * half, sy + ux * half);
        arrowPath.lineTo(hx - uy * half, hy + ux * half);
        arrowPath.lineTo(hx - uy * half * 2.4f, hy + ux * half * 2.4f);
        arrowPath.lineTo(x2, y2);
        arrowPath.lineTo(hx + uy * half * 2.4f, hy - ux * half * 2.4f);
        arrowPath.lineTo(hx + uy * half, hy - ux * half);
        arrowPath.lineTo(sx + uy * half, sy - ux * half);
        arrowPath.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(arrow.color);
        canvas.drawPath(arrowPath, paint);
    }

    private void piece(Canvas canvas, char piece, float left, float top, float size) {
        drawPiece(canvas, paint, piece, left, top, size);
    }

    /** One piece in a square of the given size; also used by the screensaver. */
    static void drawPiece(Canvas canvas, Paint paint, char piece, float left, float top, float size) {
        Layer[] layers = PIECES.get(piece);
        if (layers == null) PIECES.put(piece, layers = load(piece));
        int alpha = paint.getAlpha();
        canvas.save();
        canvas.translate(left, top);
        canvas.scale(size / PieceArt.SIZE, size / PieceArt.SIZE);
        for (Layer layer : layers) {
            if (layer.fill != 0) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(layer.fill);
                canvas.drawPath(layer.path, paint);
            }
            if (layer.stroke != 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(layer.stroke);
                paint.setStrokeWidth(layer.width);
                paint.setStrokeCap(layer.cap);
                paint.setStrokeJoin(layer.join);
                canvas.drawPath(layer.path, paint);
            }
        }
        canvas.restore();
        paint.setAlpha(alpha);
    }

    private static Layer[] load(char piece) {
        String[] art = PieceArt.layers(piece);
        Layer[] layers = new Layer[art.length];
        for (int i = 0; i < art.length; i++) {
            int bar = art[i].indexOf('|');
            String[] style = art[i].substring(0, bar).split(" ");
            Layer layer = layers[i] = new Layer();
            layer.fill = color(style[0]);
            layer.stroke = color(style[1]);
            layer.width = Float.parseFloat(style[2]);
            layer.cap = style[3].equals("r") ? Paint.Cap.ROUND : Paint.Cap.BUTT;
            layer.join = style[4].equals("r") ? Paint.Join.ROUND : Paint.Join.MITER;
            layer.path.setFillType(Path.FillType.EVEN_ODD);
            String data = art[i].substring(bar + 1);
            for (int at = 0; at < data.length(); ) {
                char command = data.charAt(at++);
                int end = at;
                while (end < data.length() && !Character.isLetter(data.charAt(end))) end++;
                String numbers = data.substring(at, end).trim();
                at = end;
                float[] v = new float[6];
                if (!numbers.isEmpty()) {
                    String[] parts = numbers.split(" ");
                    for (int k = 0; k < parts.length; k++) v[k] = Float.parseFloat(parts[k]);
                }
                switch (command) {
                    case 'M': layer.path.moveTo(v[0], v[1]); break;
                    case 'L': layer.path.lineTo(v[0], v[1]); break;
                    case 'C': layer.path.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5]); break;
                    default: layer.path.close(); break;
                }
            }
        }
        return layers;
    }

    private static int color(String name) {
        switch (name) {
            case "w": return Color.WHITE;
            case "b": return 0xFF1B1B1B;
            case "g": return 0xFFECECEC;
            default: return 0;
        }
    }

    private boolean movable(int square) {
        if (square < 0) return false;
        String from = BoardUtil.squareName(square);
        for (String move : legal) if (move.startsWith(from)) return true;
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (onSquare != null) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                pressed = squareAt(event.getX(), event.getY());
            } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                // A tap, not the end of a swipe that began on another square.
                int tapped = squareAt(event.getX(), event.getY());
                if (tapped >= 0 && tapped == pressed) onSquare.tapped(tapped);
                performClick();
            }
            return true;
        }
        if (onMove == null || legal.isEmpty()) return false;
        float px = event.getX(), py = event.getY();
        int square = squareAt(px, py);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // The page around the board must not scroll while a piece is moved.
                getParent().requestDisallowInterceptTouchEvent(true);
                if (tryMove(square)) return true;
                freshSelection = square != selected;
                selected = movable(square) ? square : -1;
                dragX = px;
                dragY = py;
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (selected < 0) return true;
                if (!dragging && Math.hypot(px - dragX, py - dragY) > getWidth() / 32f) dragging = true;
                if (dragging) {
                    dragX = px;
                    dragY = py;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    if (!tryMove(square)) {
                        dragging = false;
                        invalidate();
                    }
                } else if (selected >= 0 && square == selected && !freshSelection) {
                    // A second tap on the same piece puts it down again.
                    selected = -1;
                    invalidate();
                }
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
                // A second finger ends the drag: the piece must not jump over to it.
                dragging = false;
                if (event.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN) selected = -1;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    private boolean tryMove(int to) {
        if (selected < 0 || to < 0) return false;
        String uci = BoardUtil.squareName(selected) + BoardUtil.squareName(to);
        if (!legal.contains(uci)) return false;
        onMove.moved(uci);
        return true;
    }

    /** Puts a move that was not played back: the piece stands where it was. */
    void takeBack() {
        selected = -1;
        dragging = false;
        invalidate();
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
        leaveApp();
    }
}
