package pocket.pad;

import android.graphics.Color;
import android.view.*;
import android.widget.*;

/** Touch is handled on the black background. Optional buttons have their own hit targets. */
final class PadView extends FrameLayout implements Gestures.Sink {
    private final Main main;
    private final Gestures gestures;
    private final TextView hint;
    private final float density;
    private final Runnable hide = () -> hideHint();

    PadView(Main main) {
        super(main);
        this.main = main;
        density = getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.BLACK);
        setContentDescription("触控板，连续侧滑返回两次退出");
        setMotionEventSplittingEnabled(false);
        gestures = new Gestures(this, main.prefs.getFloat("speed", 2f),
            main.prefs.getBoolean("reverse", false));

        // Keep both side edges free for Back.
        LinearLayout buttons = new LinearLayout(main);
        LayoutParams bp = new LayoutParams(-1, dp(62), Gravity.BOTTOM);
        bp.setMargins(dp(32), 0, dp(32), dp(20));
        for (int i=1; i<=2; i++) {
            int code = i;
            boolean left = code == 1;
            View key;
            if (main.prefs.getBoolean(left ? "showLeft" : "showRight", false)) {
                TextView t = ControlPanel.action(main, left ? "左键" : "右键", 15,
                    0xffb7bdc2, 0xff101214, 0xff303338, 17, () -> {
                        gestures.cancel();
                        hideHint();
                        main.click(code);
                    });
                t.setCompoundDrawablesWithIntrinsicBounds(
                    new Symbol(main, left ? Symbol.LEFT : Symbol.RIGHT, 21, 0xffb7bdc2), null,null,null);
                t.setCompoundDrawablePadding(dp(8));
                t.setPadding(dp(16), 0, dp(16), 0);
                key = t;
            } else key = new Space(main);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
            p.setMargins(dp(5), 0, dp(5), 0);
            buttons.addView(key, p);
        }
        addView(buttons, bp);
        hint = new TextView(main);
        hint.setBackground(ControlPanel.surface(main, 0xf024282e, 0, 22));
        hint.setTextSize(14);
        hint.setTextColor(Color.WHITE);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(20),dp(11),dp(20),dp(11));
        hint.setVisibility(GONE);
        LayoutParams hp = new LayoutParams(-2,-2,Gravity.CENTER);
        hp.setMargins(dp(12),0,dp(12),0);
        addView(hint,hp);
    }

    private int dp(float v) { return Math.round(v*density); }

    void hint(String text, int ms) {
        removeCallbacks(hide);
        hint.setText(text);
        hint.setVisibility(VISIBLE);
        postDelayed(hide, ms);
    }
    private void hideHint() { hint.setVisibility(GONE); }
    void systemBack() { gestures.back(android.os.SystemClock.uptimeMillis()); }
    void cancelInput() {
        gestures.cancel();
        cancelPendingInputEvents();
        removeCallbacks(hide);
        hideHint();
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) hideHint();
        int n = e.getPointerCount();
        float x = 0, y = 0;
        for (int i=0; i<n; i++) { x += e.getX(i); y += e.getY(i); }
        gestures.touch(e.getActionMasked(), n, x/n/density, y/n/density,
                getWidth()/density, e.getEventTime());
        return true;
    }
    public void later(Runnable r, int ms) { main.timer.postDelayed(r, ms); }
    public void mouse(int b, int x, int y, int w) { main.mouse(b,x,y,w); }
    public void click(int b) { main.click(b); }
    public void key(int mod, int key) { main.key(mod,key); }
    public void pulse() { main.pulse(); }
    public void exitHint() { hint("再侧滑返回一次，退出触控板", Gestures.EXIT_WINDOW_MS); }
    public void exit() { main.exitPad(); }
}
