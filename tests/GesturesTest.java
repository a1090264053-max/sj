package pocket.pad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class GesturesTest implements Gestures.Sink {
    final List<String> log = new ArrayList<>();
    final List<Runnable> timers = new ArrayList<>();
    Gestures pad = new Gestures(this, 2f, false);

    public void mouse(int buttons, int x, int y, int wheel) {
        log.add("mouse " + buttons + " " + x + " " + y + " " + wheel);
    }
    public void click(int button) { log.add("click " + button); }
    public void key(int mod, int code) { log.add("key " + mod + " " + code); }
    public void later(Runnable r, int ms) {
        if (ms != 450) throw new AssertionError("unexpected delay");
        timers.add(r);
    }
    public void pulse() { log.add("pulse"); }
    public void exitHint() { log.add("hint"); }
    public void exit() { log.add("exit"); }

    void expect(String... entries) {
        if (!log.equals(Arrays.asList(entries)))
            throw new AssertionError("expected " + Arrays.toString(entries) + " got " + log);
        log.clear();
    }
    void event(int action, int n, float x, float y, long time) {
        pad.touch(action, n, x, y, 800, time);
    }
    void runTimers() {
        timers.forEach(Runnable::run);
        timers.clear();
    }

    void taps() {
        event(0, 1, 10, 10, 0);
        event(2, 1, 14, 14, 150);
        event(1, 1, 10, 12, 390);
        event(0, 1, 10, 790, 415);
        timers.remove(0).run(); // timer for previous tap
        event(1, 1, 10, 790, 510);
        runTimers();
        expect("click 1", "pulse", "click 1", "pulse");

        event(0, 1, 40, 440, 800);
        event(5, 2, 90, 500, 835);
        event(6, 2, 92, 500, 890);
        event(2, 1, 40, 440, 900);
        event(1, 1, 30, 440, 930);
        runTimers();
        expect("click 2", "pulse");
        event(0, 1, 100, 500, 950);
        event(3, 1, 100, 500, 985);
        runTimers();
        expect();
    }

    void dragAndMove() {
        event(0, 1, 50, 50, 10);
        runTimers();
        event(2, 1, 54, 47, 485);
        event(1, 1, 54, 47, 545);
        expect("mouse 1 0 0 0", "pulse", "mouse 1 8 -6 0", "mouse 0 0 0 0");
        event(0, 1, 30, 75, 700);
        runTimers();
        pad.cancel();
        pad.cancel();
        expect("mouse 1 0 0 0", "pulse", "mouse 0 0 0 0");
        event(0, 1, 30, 75, 1220);
        event(2, 1, 41, 75, 1350);
        runTimers();
        event(1, 1, 41, 77, 1720);
        expect("mouse 0 22 0 0", "mouse 0 0 4 0");
    }

    void scrollAndSwitch() {
        for (boolean reverse : new boolean[] {false, true}) {
            pad = new Gestures(this, 1, reverse);
            event(0, 1, 0, 70, 0);
            event(5, 2, 40, 95, 40);
            event(2, 2, 40, 76, 80);
            event(6, 2, 40, 71, 90);
            event(1, 1, 0, 46, 95);
            runTimers();
            String tick = "mouse 0 0 0 " + (reverse ? -1 : 1);
            expect(tick, tick);
        }
        event(0, 1, 0, 100, 500);
        event(5, 2, 40, 100, 520);
        event(5, 3, 100, 100, 540);
        event(2, 3, 157, 105, 630);
        event(2, 3, 200, 100, 650);
        event(6, 3, 200, 100, 670);
        event(6, 2, 220, 100, 670);
        event(1, 1, 250, 100, 690);
        runTimers();
        expect("key 8 43", "pulse");
    }

    void swipe(long start) {
        event(0, 1, 160, 744, start);
        event(2, 1, 162, 712, start + 40);
        event(1, 1, 163, 655, start + 100);
    }

    void safeExit() {
        swipe(0);
        runTimers();
        expect("pulse", "hint");
        swipe(2001);
        expect("pulse", "hint"); // expired
        event(0, 1, 155, 775, 2300);
        event(1, 1, 155, 690, 2400); // short flick with no MOVE
        expect("pulse", "exit");
        swipe(3000);
        pad.cancel();
        swipe(3500);
        expect("pulse", "hint", "pulse", "hint");
        event(0, 1, 150, 780, 3700);
        event(1, 1, 150, 768, 3800); // insufficient distance
        swipe(4000);
        expect("pulse", "hint");
        event(0, 1, 150, 730, 4200); // outside bottom zone
        event(1, 1, 150, 650, 4300);
        swipe(4500);
        runTimers();
        expect("mouse 0 0 -80 0", "pulse", "hint");
    }

    public static void main(String[] args) {
        GesturesTest test = new GesturesTest();
        test.taps();
        test.dragAndMove();
        test.scrollAndSwitch();
        test.safeExit();
        System.out.println("GesturesTest passed");
    }
}
