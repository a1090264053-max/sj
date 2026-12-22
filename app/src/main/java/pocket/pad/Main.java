package pocket.pad;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.*;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

public class Main extends Activity {
    private BluetoothAdapter bt;
    private BluetoothHidDevice hid;
    private BluetoothDevice host;
    private boolean registered, active, requested, binding, registering;
    private int attempts;
    private static final String[] PERMISSIONS = {
        "android.permission.BLUETOOTH_CONNECT", "android.permission.BLUETOOTH_ADVERTISE"
    };
    final Handler timer = new Handler(Looper.getMainLooper());
    SharedPreferences prefs;
    private FrameLayout root;
    private ControlPanel panel;
    PadView pad;
    private Toast toast;

    private final Reports reports = new Reports(new Reports.Sink() {
        public boolean send(int id, byte[] data) {
            if (!live()) return false;
            try {
                return hid.sendReport(host, id, data);
            } catch (SecurityException ignored) {
                return false;
            }
        }
        public void later(Runnable r, int ms) { timer.postDelayed(r, ms); }
        public void failed() { notice("蓝牙发送失败，请检查连接或重新配对"); }
    });

    private static byte[] descriptor() {
        // ID 1: buttons, dx, dy, wheel. ID 2: modifiers, reserved, six keyboard usages.
        String s = "05010902a10185010901a1000509190129031500250195037501810295017505810305010930093109381581257f750895038106c0c0"
                 + "05010906a1018502050719e029e71500250175019508810295017508810395057501050819012905910295017503910395067508150025650507190029658100c0";
        byte[] a = new byte[s.length()/2];
        for (int i=0; i<a.length; i++) a[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);
        return a;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getPreferences(MODE_PRIVATE);
        BluetoothManager manager = getSystemService(BluetoothManager.class);
        bt = manager == null ? null : manager.getAdapter();
        root = new FrameLayout(this);
        panel = new ControlPanel(this);
        root.addView(panel);
        setContentView(root);
        bars();
    }

    void enterPad() {
        if (pad != null) return;
        if (toast != null) toast.cancel();
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        pad = new PadView(this);
        root.addView(pad);
        panel.setVisibility(View.GONE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        bars();
    }

    void exitPad() {
        if (pad == null) return;
        releaseInput();
        root.removeView(pad);
        pad = null;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        panel.setVisibility(View.VISIBLE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        bars();
    }

    // Immersive sticky permits the user to reveal system bars when needed.
    @SuppressWarnings("deprecation")
    private void bars() {
        Window w = getWindow();
        boolean black = pad != null;
        w.setStatusBarColor(black ? Color.BLACK : ControlPanel.BG);
        w.setNavigationBarColor(black ? Color.BLACK : ControlPanel.BG);
        if (Build.VERSION.SDK_INT >= 29) w.setNavigationBarContrastEnforced(false);
        WindowManager.LayoutParams p = w.getAttributes();
        p.layoutInDisplayCutoutMode = black ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                                             : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
        w.setAttributes(p);
        w.getDecorView().setSystemUiVisibility(black ?
              View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN : View.SYSTEM_UI_FLAG_VISIBLE);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && pad != null) bars();
        if (!focused && pad != null) releaseInput();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (pad != null) {
            pad.systemBack();
        } else super.onBackPressed();
    }

    void pulse() {
        if (prefs.getBoolean("buzz", true)) root.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }
    private void notice(String message) {
        if (pad != null) pad.hint(message, 1900);
        else {
            if (toast != null) toast.cancel();
            toast = Toast.makeText(this, message, Toast.LENGTH_SHORT);
            toast.show();
        }
    }
    private void status(String message) {
        panel.status(message, host != null);
    }
    private boolean live() {
        return active && host != null && registered && hid != null && allowed() && bt.isEnabled();
    }
    private boolean inputReady() {
        if (live()) return true;
        notice(pad == null ? "请先配对或选择已配对设备" : "尚未连接 · 连续侧滑两次返回设置");
        return false;
    }
    void key(int mod, int code) { if (inputReady()) reports.key(mod, code); }
    void click(int button) { if (inputReady()) reports.click(button); }
    void mouse(int buttons, int x, int y, int wheel) {
        if (live()) reports.mouse(buttons, x, y, wheel);
    }
    private void releaseInput() {
        if (pad != null) pad.cancelInput();
        reports.reset();
    }

    @Override protected void onResume() {
        super.onResume();
        active = true;
        attempts = 0;
        init();
    }
    @Override protected void onPause() {
        releaseInput();
        super.onPause();
    }
    @Override protected void onStop() {
        active = false;
        timer.removeCallbacks(reconnect);
        super.onStop();
    }
    @Override protected void onDestroy() {
        timer.removeCallbacksAndMessages(null);
        if (hid != null && allowed()) {
            if (registered) hid.unregisterApp();
            bt.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid);
        }
        super.onDestroy();
    }
    private boolean allowed() {
        return Build.VERSION.SDK_INT < 31 || (checkSelfPermission(PERMISSIONS[0]) == 0
                && checkSelfPermission(PERMISSIONS[1]) == 0);
    }
    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        if (active && code == 3) init();
    }
    private void init() {
        if (bt == null) { status("此手机没有蓝牙"); return; }
        if (!allowed()) {
            status("请允许「附近的设备」权限");
            if (!requested) {
                requested = true;
                requestPermissions(PERMISSIONS, 3);
            }
            return;
        }
        if (!bt.isEnabled()) { lost("蓝牙已关闭，点配对开启"); return; }
        if (hid == null) {
            if (binding) return;
            status("正在启动蓝牙键鼠…");
            binding = bt.getProfileProxy(this, listener, BluetoothProfile.HID_DEVICE);
            if (!binding) status("此手机未提供 HID 外设服务");
        } else if (!registered) register();
        else if (host == null) connectLast();
        else if (hid.getConnectionState(host) != BluetoothProfile.STATE_CONNECTED) {
            lost("连接已中断");
            connectLast();
        }
    }
    private boolean ready() {
        if (bt == null) { notice("此手机没有蓝牙"); return false; }
        if (!allowed()) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:"+getPackageName())));
            return false;
        }
        if (!bt.isEnabled()) {
            startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE));
            return false;
        }
        if (!registered) {
            init();
            notice("蓝牙键鼠尚未就绪，请查看连接状态");
            return false;
        }
        return true;
    }
    void pair() {
        if (!ready()) return;
        if (host != null) { notice("请先断开当前设备"); return; }
        timer.removeCallbacks(reconnect);
        startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
            .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,120));
    }
    void select() {
        if (!ready()) return;
        if (host != null) {
            BluetoothDevice device = host;
            new AlertDialog.Builder(this).setMessage("断开连接并取消这台设备的自动重连？")
                .setPositiveButton("断开", (a,i) -> {
                    if (!device.equals(host) || !live()) return;
                    releaseInput();
                    if (hid.disconnect(device)) {
                        prefs.edit().remove("last").apply();
                        lost("已断开 · 可重新选择设备");
                    } else notice("断开失败，请稍后再试");
                }).setNegativeButton("取消",null).show();
            return;
        }
        List<BluetoothDevice> devices = new ArrayList<>(bt.getBondedDevices());
        if (devices.isEmpty()) { notice("尚无配对记录，请先点「配对」"); return; }
        String[] names = new String[devices.size()];
        for (int i=0; i<names.length; i++) names[i] = name(devices.get(i));
        new AlertDialog.Builder(this).setTitle("已配对设备").setItems(names,(a,i) -> {
            if (ready() && host == null) {
                attempts = 0;
                prefs.edit().remove("last").apply();
                connect(devices.get(i));
            }
        }).setNegativeButton("取消",null).show();
    }
    private String name(BluetoothDevice d) {
        String n = d.getName();
        return n == null || n.isEmpty() ? d.getAddress() : n;
    }
    private final BluetoothProfile.ServiceListener listener = new BluetoothProfile.ServiceListener() {
        public void onServiceConnected(int profile, BluetoothProfile proxy) {
            binding = false;
            if (isDestroyed()) { bt.closeProfileProxy(profile, proxy); return; }
            hid = (BluetoothHidDevice)proxy;
            if (active && allowed()) register();
        }
        public void onServiceDisconnected(int profile) {
            binding = registering = registered = false;
            hid = null;
            lost("蓝牙服务已断开");
        }
    };
    private void register() {
        if (registering || registered) return;
        BluetoothHidDeviceAppSdpSettings sdp = new BluetoothHidDeviceAppSdpSettings(
            "Pocket Pad","Mouse and keyboard","Pocket",(byte)0xc0,descriptor());
        registering = hid.registerApp(sdp,null,null,getMainExecutor(),callback);
        if (!registering) status("注册失败，请关闭其他蓝牙键鼠应用");
    }
    private final BluetoothHidDevice.Callback callback = new BluetoothHidDevice.Callback() {
        public void onAppStatusChanged(BluetoothDevice d, boolean ok) {
            if (isDestroyed()) return;
            registering = false;
            registered = ok;
            if (!ok) lost("外设已停止，点设备重试");
            else if (active && hid != null && allowed()) {
                if (d != null && hid.getConnectionState(d) == BluetoothProfile.STATE_CONNECTED) connected(d);
                else connectLast();
            }
        }
        public void onConnectionStateChanged(BluetoothDevice d, int state) {
            if (isDestroyed() || !allowed() || hid == null || d == null) return;
            if (state == BluetoothProfile.STATE_CONNECTED) connected(d);
            if (state == BluetoothProfile.STATE_DISCONNECTED && (host == null || d.equals(host))) {
                lost("已断开 · 点设备重新连接");
                retry();
            }
        }
        public void onGetReport(BluetoothDevice d, byte type, byte id, int size) {
            if (hid == null || !allowed()) return;
            if (type == BluetoothHidDevice.REPORT_TYPE_INPUT && (id == 1 || id == 2))
                hid.replyReport(d, type, id, reports.current(id));
            else if (type == BluetoothHidDevice.REPORT_TYPE_OUTPUT && id == 2)
                hid.replyReport(d, type, id, new byte[1]);
            else hid.reportError(d, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID);
        }
    };
    private void lost(String message) {
        boolean wasConnected = host != null;
        host = null;
        releaseInput();
        status(message);
        if (wasConnected && pad != null) notice("连接断开 · 连续侧滑两次返回");
    }
    private void connected(BluetoothDevice d) {
        timer.removeCallbacks(reconnect);
        attempts = 0;
        host = d;
        prefs.edit().putString("last", d.getAddress()).apply();
        releaseInput();
        status(name(d));
    }
    private void connectLast() {
        String a = prefs.getString("last","");
        for (BluetoothDevice d : bt.getBondedDevices()) {
            if (a.equals(d.getAddress())) { connect(d); return; }
        }
        status("等待配对或选择设备");
    }
    private void connect(BluetoothDevice d) {
        timer.removeCallbacks(reconnect);
        int state = hid.getConnectionState(d);
        if (state == BluetoothProfile.STATE_CONNECTED) { connected(d); return; }
        if (state == BluetoothProfile.STATE_CONNECTING || hid.connect(d)) status("正在连接 " + name(d));
        else { status("连接失败，请在对端点手机名称"); retry(); }
    }
    private final Runnable reconnect = () -> {
        if (active && registered && hid != null && host == null && allowed() && bt.isEnabled()) connectLast();
    };
    private void retry() {
        timer.removeCallbacks(reconnect);
        if (active && attempts < 3 && prefs.contains("last")) {
            status("连接中断 · 正在重试 " + (attempts+1) + "/3");
            timer.postDelayed(reconnect, 2000L << attempts++);
        }
    }
}
