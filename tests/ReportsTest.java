package pocket.pad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

public final class ReportsTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static class Job implements Comparable<Job> {
        int time;
        Runnable runnable;

        Job(int time, Runnable runnable) {
            this.time = time;
            this.runnable = runnable;
        }

        public int compareTo(Job other) {
            return Integer.compare(time, other.time);
        }
    }

    private static class Device implements Reports.Sink {
        final Reports reports = new Reports(this);
        final PriorityQueue<Job> pending = new PriorityQueue<>();
        final List<byte[]> sent = new ArrayList<>();
        final List<Integer> times = new ArrayList<>();
        int now, reject, errors, attempts;

        public boolean send(int id, byte[] data) {
            attempts++;
            check(id == 1 && data.length == 4 || id == 2 && data.length == 8, "report format");
            if (reject > 0) {
                reject--;
                return false;
            }
            times.add(now);
            sent.add(data.clone());
            return true;
        }

        public void later(Runnable r, int delay) {
            check(delay > 0, "positive delay");
            pending.add(new Job(now + delay, r));
        }

        public void failed() {
            errors++;
        }

        void flush() {
            while (!pending.isEmpty()) {
                Job job = pending.remove();
                now = job.time;
                check(now < 5000, "unbounded retry");
                job.runnable.run();
            }
        }

        void expect(int index, int... bytes) {
            byte[] wanted = new byte[bytes.length];
            for (int i = 0; i < bytes.length; i++) wanted[i] = (byte) bytes[i];
            check(Arrays.equals(wanted, sent.get(index)), "report " + index);
        }
    }

    private static void repeatedTaps() {
        Device d = new Device();
        d.reports.click(1);
        d.reports.click(1);
        d.reports.click(2);
        check(d.sent.size() == 1 && d.reports.current(1)[0] == 1, "first tap starts immediately");
        d.flush();
        check(d.sent.size() == 6, "all taps delivered");
        for (int i = 0; i < 6; i++) {
            d.expect(i, i % 2 != 0 ? 0 : i < 4 ? 1 : 2, 0, 0, 0);
            if (i > 0) check(d.times.get(i) > d.times.get(i - 1), "distinct edges");
        }
    }

    private static void keyboard() {
        Device d = new Device();
        d.reports.key(8, 11); // Command + H
        d.reports.key(10, 43);
        d.reports.current(2)[0] = 0;
        check(d.reports.current(2)[0] == 8, "independent keyboard state");
        d.flush();
        d.expect(0, 8, 0, 11, 0, 0, 0, 0, 0);
        d.expect(1, 0, 0, 0, 0, 0, 0, 0, 0);
        d.expect(2, 10, 0, 43, 0, 0, 0, 0, 0);
        d.expect(3, 0, 0, 0, 0, 0, 0, 0, 0);
        check(d.times.get(1) - d.times.get(0) >= 20, "key held");
    }

    private static void drag() {
        Device d = new Device();
        d.reports.mouse(0, -200, 300, 1);
        d.expect(0, 0, -127, 127, 1);
        check(Arrays.equals(d.reports.current(1), new byte[4]), "no motion replay");
        d.reports.mouse(1, 0, 0, 0);
        d.reports.mouse(1, 5, 7, 0);
        d.reports.mouse(1, 8, -9, 0);
        d.reports.click(2);
        d.reports.mouse(0, 0, 0, 0);
        d.flush();
        d.expect(1, 1, 0, 0, 0);
        d.expect(2, 1, 13, -2, 0);
        d.expect(3, 3, 0, 0, 0);
        d.expect(4, 1, 0, 0, 0);
        d.expect(5, 0, 0, 0, 0);
    }

    private static void retry() {
        Device d = new Device();
        d.reject = 2;
        d.reports.click(2);
        d.flush();
        d.expect(0, 2, 0, 0, 0);
        d.expect(1, 0, 0, 0, 0);
        check(d.attempts == 4 && d.errors == 0, "retry down");
        d.reports.click(1);
        d.reject = 1;
        d.flush();
        d.expect(3, 0, 0, 0, 0);
        check(d.attempts == 7, "retry up");
        d.reject = 100;
        d.reports.key(0, 5);
        d.flush();
        check(d.errors == 1 && d.attempts <= 14, "bounded retries");
    }

    private static void reset() {
        Device d = new Device();
        d.reports.click(1);
        d.reports.key(8, 11);
        d.reports.reset();
        d.expect(1, 0, 0, 0, 0);
        d.expect(2, 0, 0, 0, 0, 0, 0, 0, 0);
        d.now += 10;
        d.reports.click(2);
        d.flush();
        check(d.sent.size() == 5 && d.times.get(4) - d.times.get(3) == 40, "stale timers cancelled");
        for (int i = 0; i < 25; i++) d.reports.key(0, 4);
        d.flush();
        check(d.errors == 1 && d.sent.size() == 8, "overload releases and cancels");
    }

    public static void main(String[] args) {
        repeatedTaps();
        keyboard();
        drag();
        retry();
        reset();
        System.out.println("ReportsTest OK");
    }
}
