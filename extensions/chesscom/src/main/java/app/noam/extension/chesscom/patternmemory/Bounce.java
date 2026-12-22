package app.noam.extension.chesscom.patternmemory;

/**
 * A box that flies across a screen and bounces off its edges, as the old DVD logo did. While the phone is
 * being moved it slows down, so the text on it can be read. It never rests, and every bounce bends its path a
 * little, so it does not run over the same pixels again and again. Plain Java.
 */
final class Bounce {
    /** How much of the full speed is left while the phone moves, and how fast it gets there. */
    static final float SLOW = 0.12f;
    private static final float EASE_SECONDS = 0.6f;
    /** The flattest and the steepest path, in radians: it must never run along an edge. */
    private static final double FLATTEST = Math.toRadians(25), STEEPEST = Math.toRadians(65);

    private final java.util.Random random;
    float x, y;
    /** Counts the bounces; the colour follows it. */
    int bounces;
    private double angle = Math.toRadians(40);
    private int directionX = 1, directionY = 1;
    private float speed = 1f;
    private boolean placed;

    Bounce(long seed) {
        random = new java.util.Random(seed);
    }

    /**
     * Moves on.
     *
     * @param seconds since the last step
     * @param width   the free room to the right of the box, height the one below it
     * @param pace    full speed in pixels per second
     * @param moving  whether the phone is being moved
     */
    void step(float seconds, float width, float height, float pace, boolean moving) {
        if (!placed) {
            placed = true;
            x = random.nextFloat() * width;
            y = random.nextFloat() * height;
        }
        float dt = Math.max(0f, Math.min(0.25f, seconds));
        float wanted = moving ? SLOW : 1f;
        speed += (wanted - speed) * Math.min(1f, dt / EASE_SECONDS);
        x += (float) (Math.cos(angle) * directionX * pace * speed * dt);
        y += (float) (Math.sin(angle) * directionY * pace * speed * dt);
        boolean hit = false;
        if (x <= 0 && directionX < 0 || x >= width && directionX > 0) {
            directionX = -directionX;
            hit = true;
        }
        if (y <= 0 && directionY < 0 || y >= height && directionY > 0) {
            directionY = -directionY;
            hit = true;
        }
        x = Math.max(0, Math.min(Math.max(0, width), x));
        y = Math.max(0, Math.min(Math.max(0, height), y));
        if (hit) {
            bounces++;
            angle = Math.max(FLATTEST, Math.min(STEEPEST, angle + (random.nextDouble() - 0.5) * 0.35));
        }
    }

    float speed() {
        return speed;
    }
}
