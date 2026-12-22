package pocket.pad;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;

final class ControlPanel extends ScrollView {
    static final int BG = 0xff0c1015;
    private static final int CARD = 0xff191f27, LINE = 0xff2a323d, TEXT = 0xfff2f6fa,
        SUB = 0xffa4b1bf, MINT = 0xff85edd1, INK = 0xff0b2b25;
    private final Main main;
    private final LinearLayout page;
    private TextView device, state, choose;
    private ImageView signal;

    ControlPanel(Main activity) {
        super(activity);
        main = activity;
        setBackgroundColor(BG);
        setVerticalScrollBarEnabled(false);
        page = group(true);
        page.setPadding(dp(18),dp(16),dp(18),dp(28));
        addView(page, new FrameLayout.LayoutParams(-1,-2));
        LinearLayout title = row(page,0);
        ImageView logo = icon(Symbol.PAD, 28, MINT);
        title.addView(logo, dp(30), dp(44));
        TextView name = text("掌上触控板",24,TEXT,true);
        name.setPadding(dp(10),0,0,0);
        title.addView(name, weighted());
        TextView help = action(main,"",14,TEXT,CARD,LINE,24,this::guide);
        help.setContentDescription("使用说明");
        help.setCompoundDrawablesWithIntrinsicBounds(new Symbol(main,Symbol.HELP,22,SUB),null,null,null);
        help.setPadding(dp(12),0,dp(12),0);
        title.addView(help,dp(46),dp(46));
        connection();
        entry();
        section("屏幕按键");
        LinearLayout switches = row(page,0);
        addSwitch(switches,"显示左键","showLeft",false,Symbol.LEFT,true);
        switches.addView(new Space(main),dp(10),1);
        addSwitch(switches,"显示右键","showRight",false,Symbol.RIGHT,true);
        section("快捷操作");
        LinearLayout shortcuts = row(page,0);
        shortcuts.setBackground(surface(main,CARD,0,18));
        shortcut(shortcuts,"主屏幕",Symbol.HOME,()->main.key(8,11));
        shortcut(shortcuts,"搜索",Symbol.SEARCH,()->main.key(8,44));
        shortcut(shortcuts,"切换应用",Symbol.APPS,()->main.key(8,43));
        shortcut(shortcuts,"键盘",Symbol.KEYBOARD,this::keyboard);
        section("触控偏好");
        LinearLayout settings = group(true);
        settings.setBackground(surface(main,CARD,0,18));
        settings.setPadding(dp(16),dp(14),dp(16),dp(5));
        add(page,settings,0);
        speed(settings);
        divider(settings);
        addSwitch(settings,"点击触感","buzz",true,Symbol.VIBRATE,false);
        divider(settings);
        addSwitch(settings,"反向滚动","reverse",false,Symbol.SCROLL,false);
    }

    private static int px(Context c, float v) {
        return Math.round(v*c.getResources().getDisplayMetrics().density);
    }
    private int dp(float v) { return px(main,v); }
    static GradientDrawable surface(Context c, int fill, int stroke, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(px(c,radius));
        if (stroke!=0) bg.setStroke(Math.max(1,px(c,0.8f)),stroke);
        return bg;
    }
    static TextView action(Main m,String label,int sp,int color,int fill,int stroke,int radius,Runnable run) {
        TextView b = new TextView(m);
        b.setText(label);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(sp);
        b.setTextColor(color);
        b.setMinHeight(px(m,46));
        b.setPadding(px(m,4),px(m,6),px(m,4),px(m,6));
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(fill==MINT?0x35000000:0x36bcffed),
            surface(m,fill,stroke,radius),surface(m,Color.WHITE,0,radius)));
        b.setFocusable(true);
        b.setOnClickListener(v -> { m.pulse(); run.run(); });
        return b;
    }
    private ImageView icon(int id, int size, int color) {
        ImageView image = new ImageView(main);
        image.setImageDrawable(new Symbol(main,id,size,color));
        image.setScaleType(ImageView.ScaleType.CENTER);
        return image;
    }
    private TextView text(String s,int size,int color,boolean bold) {
        TextView t = new TextView(main);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private LinearLayout group(boolean vertical) {
        LinearLayout g = new LinearLayout(main);
        g.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (!vertical) g.setGravity(Gravity.CENTER_VERTICAL);
        return g;
    }
    private LinearLayout.LayoutParams weighted() { return new LinearLayout.LayoutParams(0,-2,1); }
    private void add(LinearLayout parent, View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin = dp(top);
        parent.addView(v,lp);
    }
    private LinearLayout row(LinearLayout parent,int top) {
        LinearLayout g = group(false);
        add(parent,g,top);
        return g;
    }
    private void divider(LinearLayout parent) {
        View v = new View(main);
        v.setBackgroundColor(LINE);
        parent.addView(v,-1,Math.max(1,dp(0.6f)));
    }
    private void section(String s) {
        TextView t = text(s,15,SUB,true);
        t.setPadding(dp(3),0,0,dp(9));
        add(page,t,20);
    }
    private void connection() {
        LinearLayout card = group(true);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[] {0xff173432,0xff162a2d,0xff19242c});
        bg.setCornerRadius(dp(21));
        bg.setStroke(dp(1),0xff27403f);
        card.setBackground(bg);
        card.setPadding(dp(16),dp(16),dp(16),dp(14));
        add(page,card,16);
        LinearLayout row = row(card,0);
        signal = icon(Symbol.BT,26,MINT);
        signal.setBackground(surface(main,0xff204542,0,16));
        row.addView(signal,dp(50),dp(50));
        LinearLayout info = group(true);
        info.setPadding(dp(13),0,0,0);
        row.addView(info,weighted());
        state = text("蓝牙连接",13,MINT,false);
        device = text("正在检查蓝牙…",17,TEXT,true);
        device.setMaxLines(2);
        device.setEllipsize(android.text.TextUtils.TruncateAt.END);
        add(info,state,0);
        add(info,device,3);
        LinearLayout actions = row(card,14);
        actions.addView(action(main,"配对新设备",15,TEXT,0x14ffffff,0x1affffff,13,main::pair),weighted());
        actions.addView(new Space(main),dp(10),1);
        choose = action(main,"已配对设备",15,TEXT,0x14ffffff,0x1affffff,13,main::select);
        actions.addView(choose,weighted());
    }
    void status(String label,boolean connected) {
        device.setText(label);
        state.setText(connected ? "蓝牙已连接" : "蓝牙未连接");
        state.setTextColor(connected ? MINT : 0xffc3ccc9);
        choose.setText(connected ? "断开连接" : "已配对设备");
        signal.setBackground(surface(main,connected ? MINT : 0xff204542,0,16));
        signal.setImageDrawable(new Symbol(main, Symbol.BT,26,connected ? INK : MINT));
    }
    private void entry() {
        TextView start = action(main,"进入触控板",18,INK,MINT,0,18,main::enterPad);
        start.setCompoundDrawablesWithIntrinsicBounds(new Symbol(main,Symbol.PAD,25,INK),null,
            new Symbol(main,Symbol.RIGHT_ARROW,24,INK),null);
        start.setTypeface(Typeface.DEFAULT_BOLD);
        start.setMinHeight(dp(62));
        start.setPadding(dp(21),dp(12),dp(21),dp(12));
        add(page,start,16);
        TextView hint = text("横屏全屏 · 连续两次侧滑返回即可退出",13,SUB,false);
        hint.setGravity(Gravity.CENTER);
        add(page,hint,9);
    }
    private void addSwitch(LinearLayout parent,String title,String key,boolean initial,int icon,boolean compact) {
        LinearLayout item = group(false);
        if (compact) {
            item.setPadding(dp(12),dp(14),dp(10),dp(14));
            item.setBackground(surface(main,CARD,0,17));
            parent.addView(item,weighted());
        } else {
            item.setMinimumHeight(dp(56));
            add(parent,item,0);
        }
        if (!compact || getResources().getConfiguration().screenWidthDp >= 375) {
            item.addView(icon(icon,21,compact?MINT:SUB),dp(22),dp(26));
        }
        TextView label = text(title, compact?14:16,TEXT,false);
        label.setPadding(dp(compact?6:10),0,dp(2),0);
        item.addView(label,weighted());
        Switch toggle = new Switch(main);
        toggle.setContentDescription(title);
        toggle.setChecked(main.prefs.getBoolean(key,initial));
        int[][] states = {{android.R.attr.state_checked},{}};
        toggle.setThumbTintList(new ColorStateList(states,new int[]{MINT,0xffc4ccd5}));
        toggle.setTrackTintList(new ColorStateList(states,new int[]{0xff277862,0xff414b56}));
        toggle.setOnCheckedChangeListener((v,on) -> {
            main.prefs.edit().putBoolean(key,on).apply();
            main.pulse();
        });
        item.addView(toggle,-2,-2);
        item.setOnClickListener(v -> toggle.toggle());
        item.setContentDescription(title);
    }
    private void speed(LinearLayout parent) {
        LinearLayout bar = row(parent,0);
        bar.addView(icon(Symbol.SPEED,21,SUB),dp(22),dp(26));
        TextView title = text("指针速度",16,TEXT,false);
        title.setPadding(dp(10),0,0,0);
        bar.addView(title,weighted());
        TextView value = text("",15,MINT,true);
        bar.addView(value);
        SeekBar slider = new SeekBar(main);
        slider.setContentDescription("指针速度");
        slider.setMax(7);
        slider.setThumbTintList(ColorStateList.valueOf(MINT));
        slider.setProgressTintList(ColorStateList.valueOf(MINT));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(0xff39454d));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar v,int i,boolean fromUser) {
                float speed = (i+1)*0.5f;
                value.setText(String.format(Locale.ROOT,"%.1f×",speed));
                if (fromUser) main.prefs.edit().putFloat("speed",speed).apply();
            }
            public void onStartTrackingTouch(SeekBar v) {}
            public void onStopTrackingTouch(SeekBar v) { main.pulse(); }
        });
        float current = main.prefs.getFloat("speed",2f);
        slider.setProgress(Math.round(current*2)-1);
        value.setText(String.format(Locale.ROOT,"%.1f×",current));
        parent.addView(slider,-1,dp(46));
    }
    private void shortcut(LinearLayout parent,String s,int icon,Runnable run) {
        TextView b = action(main,s,13,TEXT,CARD,0,17,run);
        b.setCompoundDrawablesWithIntrinsicBounds(null,new Symbol(main,icon,22,MINT),null,null);
        b.setCompoundDrawablePadding(dp(6));
        b.setPadding(dp(1),dp(14),dp(1),dp(13));
        parent.addView(b,weighted());
    }
    private void guide() {
        new AlertDialog.Builder(main).setTitle("触控板使用说明").setMessage(
            "在手机上点「配对新设备」，再从 iPad 或 Mac 的蓝牙设置中选择手机。配对后可在「已配对设备」里重连。\n\n"
          + "单指移动光标，轻点选择，长按后拖动。双指上下滑动滚屏，双指轻点模拟右键。三指横滑发送应用切换快捷键。\n\n"
          + "左键和右键开关仅影响屏幕按钮。全部关闭时，触控板为纯黑全屏。\n\n"
          + "进入后自动横屏。从左边缘向右滑，出现提示后在 2 秒内再滑一次即可退出触控板。使用返回键时也需连按两次。")
            .setPositiveButton("知道了",null).show();
    }
    private void keyboard() {
        Dialog dialog = new Dialog(main,android.R.style.Theme_Material_NoActionBar);
        LinearLayout keys = group(true);
        keys.setPadding(dp(6),dp(14),dp(6),dp(18));
        keys.setBackground(surface(main,CARD,0,22));
        LinearLayout bar = row(keys,0);
        TextView heading = text("蓝牙键盘",19,TEXT,true);
        heading.setPadding(dp(12),0,0,0);
        bar.addView(heading,weighted());
        bar.addView(action(main,"  完成  ",16,MINT,CARD,0,14,dialog::dismiss));
        for (String line : new String[]{"1234567890","qwertyuiop","asdfghjkl","zxcvbnm,."}) {
            LinearLayout r = row(keys,4);
            for (char c:line.toCharArray()) {
                int code = c==','?54:c=='.'?55:"abcdefghijklmnopqrstuvwxyz1234567890".indexOf(c)+4;
                key(r,String.valueOf(c),0,code);
            }
        }
        LinearLayout r = row(keys,6);
        key(r,"中/英",1,44); key(r,"空格",0,44); key(r,"退格",0,42); key(r,"回车",0,40);
        ScrollView scroll = new ScrollView(main);
        scroll.addView(keys);
        dialog.setContentView(scroll);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM);
        window.setLayout(-1,-2);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(0.52f);
        dialog.show();
    }
    private void key(LinearLayout row,String label,int mod,int code) {
        LinearLayout.LayoutParams lp = weighted();
        lp.setMargins(dp(1),0,dp(1),0);
        row.addView(action(main,label,16,TEXT,0xff303945,0,8,()->main.key(mod,code)),lp);
    }
}
