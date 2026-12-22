package pocket.pad;

import java.util.ArrayDeque;

/**
 * UI-thread HID sequencer. Report ID 1 is the relative mouse, ID 2 the keyboard.
 * Tap releases must not run in the same instant as their press, or overtake it
 * when Android's Bluetooth stack rejects a send.
 */
final class Reports {
    interface Sink {
        boolean send(int id, byte[] data);
        void later(Runnable r, int ms);
        void failed();
    }

    private static final int MOUSE = 1, KEYBOARD = 2;
    private static final int PRESS_MS = 40, GAP_MS = 16;
    private static final int MAX_PENDING = 48, MAX_RETRIES = 3;

    private static final class Frame {
        final int id;
        final byte[] bytes;
        final int pause;

        Frame(int id, byte[] bytes, int pause) {
            this.id = id;
            this.bytes = bytes;
            this.pause = pause;
        }
    }

    private final Sink sink;
    private final ArrayDeque<Frame> queue = new ArrayDeque<>();
    private int held, generation, retries;
    private boolean waiting;
    private byte lastButtons;
    private byte[] lastKeys = new byte[8];

    Reports(Sink sink) {
        this.sink = sink;
    }

    // Answer GET_REPORT with the transmitted state. Never replay relative motion.
    byte[] current(int id) {
        return id == MOUSE ? new byte[] {lastButtons, 0, 0, 0} : lastKeys.clone();
    }

    private static byte axis(int value) {
        return (byte) Math.max(-127, Math.min(127, value));
    }

    void mouse(int buttons, int x, int y, int wheel) {
        buttons &= 7;
        boolean transition = buttons != held;
        held = buttons;
        byte[] bytes = {(byte) buttons, axis(x), axis(y), axis(wheel)};
        // Combine adjacent motion in a backlog, never button transitions or taps.
        Frame tail = queue.peekLast();
        if (!transition && tail != null && tail.id == MOUSE && tail.pause == 0
                && tail.bytes[0] == buttons && canCombine(tail.bytes, bytes)) {
            for (int i = 1; i < 4; i++) tail.bytes[i] += bytes[i];
            return;
        }
        queue.add(new Frame(MOUSE, bytes, transition ? GAP_MS : 0));
        drain();
    }

    private static boolean canCombine(byte[] a, byte[] b) {
        for (int i = 1; i < 4; i++) {
            if (Math.abs(a[i] + b[i]) > 127) return false;
        }
        return true;
    }

    void click(int button) {
        int pressed = held | (button & 7);
        if (pressed == held) return;
        queue.add(new Frame(MOUSE, new byte[] {(byte) pressed, 0, 0, 0}, PRESS_MS));
        queue.add(new Frame(MOUSE, new byte[] {(byte) held, 0, 0, 0}, GAP_MS));
        drain();
    }

    void key(int mod, int code) {
        byte[] pressed = {(byte) mod, 0, (byte) code, 0, 0, 0, 0, 0};
        queue.add(new Frame(KEYBOARD, pressed, PRESS_MS));
        queue.add(new Frame(KEYBOARD, new byte[8], GAP_MS));
        drain();
    }

    private void drain() {
        if (queue.size() > MAX_PENDING) {
            abort();
            return;
        }
        while (!waiting && !queue.isEmpty()) {
            Frame frame = queue.peek();
            if (!sink.send(frame.id, frame.bytes)) {
                if (++retries > MAX_RETRIES) abort();
                else resumeAfter(12 * retries);
                return;
            }
            retries = 0;
            queue.remove();
            if (frame.id == MOUSE) lastButtons = frame.bytes[0];
            else lastKeys = frame.bytes;
            if (frame.pause > 0) resumeAfter(frame.pause);
        }
    }

    private void resumeAfter(int ms) {
        final int session = generation;
        waiting = true;
        sink.later(() -> {
            if (session != generation) return;
            waiting = false;
            drain();
        }, ms);
    }

    private void abort() {
        reset();
        sink.failed();
    }

    // Called on pause or host change, even when the old Bluetooth link is gone.
    void reset() {
        generation++;
        queue.clear();
        waiting = false;
        held = retries = 0;
        lastButtons = 0;
        lastKeys = new byte[8];
        sink.send(MOUSE, new byte[4]);
        sink.send(KEYBOARD, lastKeys);
    }
}
