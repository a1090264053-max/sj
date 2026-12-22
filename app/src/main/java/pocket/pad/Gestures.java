package pocket.pad;

/** Single-threaded recognizer. Positions are in dp, times use MotionEvent's monotonic clock. */
final class Gestures {
    interface Sink {
        void mouse(int buttons, int x, int y, int wheel);
        void click(int button);
        void key(int mod, int code);
        void later(Runnable r, int ms);
        void pulse();
        void exitHint();
        void exit();
    }

    private static final int DOWN = 0, UP = 1, MOVE = 2, CANCEL = 3, POINTER_DOWN = 5, POINTER_UP = 6;
    private static final int SLOP = 8, HOLD_MS = 450, EXIT_DISTANCE = 56;
    static final int EDGE_DP = 24, EXIT_WINDOW_MS = 2000;
    private enum State { IDLE, TAP, MOVE_POINTER, DRAG, EDGE, SCROLL, SWITCH, DONE }

    private final Sink sink;
    private final float speed, scrollSign;
    private State state = State.IDLE;
    private int fingers, generation;
    private long downTime, exitUntil = -1;
    private int edge;
    private boolean canTap;
    private float startX, startY, lastX, lastY, remX, remY;

    Gestures(Sink sink, float speed, boolean reverse) {
        this.sink = sink;
        this.speed = speed;
        this.scrollSign = reverse ? 1 : -1;
    }

    void cancel() {
        exitUntil = -1;
        finish();
    }

    private void finish() {
        generation++;
        boolean release = state == State.DRAG;
        state = State.IDLE;
        if (release) sink.mouse(0, 0, 0, 0);
    }

    // n and the centroid include the departing finger on POINTER_UP.
    void touch(int action, int n, float x, float y, float width, long timeMs) {
        if (action == CANCEL) {
            // Android takes over the edge stream before dispatching Back.
            finish();
            return;
        }
        if (action == DOWN) {
            finish();
            downTime = timeMs;
            canTap = true;
            edge = x <= EDGE_DP ? 1 : x >= width - EDGE_DP ? -1 : 0;
            if (timeMs > exitUntil) exitUntil = -1;
            begin(1, x, y);
            int token = generation;
            sink.later(() -> {
                if (generation != token || state != State.TAP || fingers != 1) return;
                state = State.DRAG;
                exitUntil = -1;
                sink.mouse(1, 0, 0, 0);
                sink.pulse();
            }, HOLD_MS);
            return;
        }
        if (state == State.IDLE || state == State.DONE) return;
        if (action == POINTER_DOWN) {
            if (state == State.DRAG || state == State.EDGE || n > 3) {
                cancel();
                return;
            }
            canTap &= state == State.TAP && n == 2;
            edge = 0;
            exitUntil = -1;
            begin(n, x, y);
            return;
        }
        if (n != fingers) {
            cancel();
            return;
        }
        if (action == MOVE || action == POINTER_UP || action == UP) {
            // Fast swipes may have no intermediate MOVE. Never treat one as a tap.
            update(x, y);
            if (action == MOVE) return;
            State result = state;
            finish(); // Ignore trailing fingers until the next fresh DOWN.
            if (result == State.EDGE && edge * (x - startX) >= EXIT_DISTANCE
                    && edge * (x - startX) > Math.abs(y - startY)) {
                back(timeMs);
            } else {
                exitUntil = -1;
                if (result == State.TAP && canTap && timeMs - downTime < HOLD_MS) {
                    sink.click(fingers);
                    sink.pulse();
                }
            }
        }
    }

    // Share a single confirmation window between system Back and raw edge gestures.
    void back(long timeMs) {
        finish();
        boolean leave = timeMs <= exitUntil;
        exitUntil = leave ? -1 : timeMs + EXIT_WINDOW_MS;
        sink.pulse();
        if (leave) sink.exit();
        else sink.exitHint();
    }

    private void begin(int count, float x, float y) {
        state = State.TAP;
        fingers = count;
        startX = lastX = x;
        startY = lastY = y;
        remX = remY = 0;
    }

    private void update(float x, float y) {
        float dx = x - startX, dy = y - startY;
        if (state == State.TAP) {
            if (dx * dx + dy * dy <= SLOP * SLOP) {
                lastX = x;
                lastY = y;
                return;
            }
            // Handle inward edge swipes when immersive mode delivers them to the app.
            if (edge * dx > Math.abs(dy)) state = State.EDGE;
            else if (fingers == 1) state = State.MOVE_POINTER;
            else if (fingers == 2) state = State.SCROLL;
            else state = State.SWITCH;
            if (state != State.EDGE) exitUntil = -1;
            lastX = startX;
            lastY = startY;
        }
        if (state == State.DRAG || state == State.MOVE_POINTER) {
            remX += (x - lastX) * speed;
            remY += (y - lastY) * speed;
            int mx = (int) remX, my = (int) remY;
            remX -= mx;
            remY -= my;
            if (mx != 0 || my != 0) sink.mouse(state == State.DRAG ? 1 : 0, mx, my, 0);
        } else if (state == State.SCROLL) {
            remY += scrollSign * (y - lastY) / 12;
            int ticks = (int) remY;
            remY -= ticks;
            if (ticks != 0) sink.mouse(0, 0, 0, ticks);
        } else if (state == State.SWITCH && Math.abs(dx) >= 52 && Math.abs(dx) > Math.abs(dy)) {
            state = State.DONE;
            sink.key(dx > 0 ? 8 : 10, 43); // Command (+ Shift) + Tab
            sink.pulse();
        }
        lastX = x;
        lastY = y;
    }
}
