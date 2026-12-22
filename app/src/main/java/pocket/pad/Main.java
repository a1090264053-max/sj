package pocket.pad;
import android.app.*;
import android.bluetooth.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.content.*;
import android.graphics.drawable.GradientDrawable;
import java.util.*;
public class Main extends Activity {
 BluetoothAdapter bt;
 BluetoothHidDevice hid;
 BluetoothDevice host;
 boolean registered,active,buzz=true,requested,reverse,binding,registering;
 float speed;
 int attempts;
 Runnable reconnect=()->{
 if(active&&registered&&hid!=null&&host==null&&allowed()&&bt.isEnabled())connectLast();
 };
 void retry(){
 timer.removeCallbacks(reconnect);
 if(active&&attempts<3&&getPreferences(0).contains("last")){
 status.setText("连接中断 · 正在重试 "+(attempts+1)+"/3");
 timer.postDelayed(reconnect,2000L<<attempts++);
 }}
 void settings(){
 LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(20),dp(12),dp(20),dp(8));
 Switch h=new Switch(this),r=new Switch(this);
 h.setText("点击触感（跟随系统）");h.setChecked(buzz);
 r.setText("反向滚动");r.setChecked(reverse);
 box.addView(h,-1,dp(52));box.addView(r,-1,dp(52));
 TextView title=new TextView(this);title.setText("指针速度     慢                         快");box.addView(title,-1,dp(34));
 SeekBar slider=new SeekBar(this);slider.setMax(7);slider.setProgress(Math.round(speed*2)-1);box.addView(slider,-1,dp(44));
 new AlertDialog.Builder(this).setTitle("触控设置").setView(box).setPositiveButton("保存",(d,i)->{
 buzz=h.isChecked();reverse=r.isChecked();speed=(slider.getProgress()+1)*0.5f;
 getPreferences(0).edit().putBoolean("buzz",buzz).putBoolean("reverse",reverse).putFloat("speed",speed).apply();pulse();
 }).setNegativeButton("取消",null).show();
 }
 TextView status,pad;
 LinearLayout root,keys;
 Handler timer=new Handler(Looper.getMainLooper());
 String[] permissions={"android.permission.BLUETOOTH_CONNECT","android.permission.BLUETOOTH_ADVERTISE"};
 static byte[] descriptor(){
 String s="05010902a10185010901a1000509190129031500250195037501810295017505810305010930093109381581257f750895038106c0c0"+
 "05010906a1018502050719e029e71500250175019508810295017508810395057501050819012905910295017503910395067508150025650507190029658100c0";
 byte[] a=new byte[s.length()/2];
 for(int i=0;i<a.length;i++)a[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);
 return a;
 }
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 TextView tile(LinearLayout parent,String label,int size,int color,int height,float weight){
 TextView t=new TextView(this);t.setText(label);t.setTextSize(size);t.setTextColor(0xffecfff9);t.setGravity(Gravity.CENTER);
 GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(14));t.setBackground(g);
 LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(parent==root?-1:0,dp(height),weight);p.setMargins(dp(2),dp(2),dp(2),dp(2));parent.addView(t,p);return t;
 }
 LinearLayout row(LinearLayout parent,int height){
 LinearLayout l=new LinearLayout(this);parent.addView(l,-1,dp(height));return l;
 }
 void button(LinearLayout r,String title,Runnable f){
 TextView t=tile(r,title,14,0xff25343e,0,1);t.getLayoutParams().height=-1;
 t.setOnClickListener(v->{pulse();f.run();});
 }
 void pulse(){if(buzz)pad.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);}
 public void onCreate(Bundle b){
 super.onCreate(b);
 buzz=getPreferences(0).getBoolean("buzz",true);
 reverse=getPreferences(0).getBoolean("reverse",false);
 speed=getPreferences(0).getFloat("speed",2f);
 getWindow().addFlags(128);
 root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(10),dp(8),dp(10),dp(10));root.setBackgroundColor(0xff0c141c);setContentView(root);
 status=tile(root,"掌上触控板",16,0xff0c141c,44,0);status.setTextColor(0xff73efd0);
 LinearLayout bar=row(root,48);
 button(bar,"配对",()->{if(ready())startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,120));});
 button(bar,"设备",this::select);
 button(bar,"设置",this::settings);
 button(bar,"键盘",()->keys.setVisibility(keys.isShown()?8:0));
 pad=tile(root,"单指移动  ·  轻点点击  ·  长按拖动\n\n双指滚动  ·  双指轻点右键\n\n三指横滑切换应用",15,0xff14252c,0,1);
 pad.setTextColor(0xff94b8bc);pad.setOnTouchListener((v,e)->touch(e));
 LinearLayout quick=row(root,46);
 button(quick,"主屏幕",()->key(8,11));button(quick,"搜索",()->key(8,44));button(quick,"切换应用",()->key(8,43));
 LinearLayout lr=row(root,50);button(lr,"左键",()->click(1));button(lr,"右键",()->click(2));
 keys=new LinearLayout(this);keys.setOrientation(1);root.addView(keys,-1,-2);
 for(String s:new String[]{"1234567890","qwertyuiop","asdfghjkl","zxcvbnm,."}){
 LinearLayout r=row(keys,40);
 for(char c:s.toCharArray()){int code="abcdefghijklmnopqrstuvwxyz1234567890".indexOf(c)+4;button(r,""+c,()->key(0,c==','?54:c=='.'?55:code));}}
 LinearLayout r=row(keys,44);button(r,"中/英",()->key(1,44));button(r,"空格",()->key(0,44));button(r,"退格",()->key(0,42));button(r,"回车",()->key(0,40));keys.setVisibility(8);
 bt=getSystemService(BluetoothManager.class).getAdapter();
 }
 boolean allowed(){return Build.VERSION.SDK_INT<31||(checkSelfPermission(permissions[0])==0&&checkSelfPermission(permissions[1])==0);}
 public void onRequestPermissionsResult(int code,String[] names,int[] results){super.onRequestPermissionsResult(code,names,results);if(allowed()&&active&&hid==null)init();}
 protected void onResume(){super.onResume();active=true;attempts=0;init();}
 void init(){
 if(bt==null){status.setText("此手机没有蓝牙");return;}
 if(!allowed()){status.setText("请允许附近设备权限");if(!requested){requested=true;requestPermissions(permissions,3);}return;}
 if(!bt.isEnabled()){status.setText("请开启蓝牙后点设备");return;}
 if(hid==null){if(binding)return;status.setText("正在启动蓝牙键鼠…");binding=bt.getProfileProxy(this,listener,BluetoothProfile.HID_DEVICE);if(!binding)status.setText("手机未提供 HID 外设服务");}
 else if(!registered)register();
 else if(host==null)connectLast();
 }
 boolean ready(){if(!registered||!allowed()||!bt.isEnabled()){requested=false;init();return false;}return true;}
 BluetoothProfile.ServiceListener listener=new BluetoothProfile.ServiceListener(){
 public void onServiceConnected(int p,BluetoothProfile proxy){
 binding=false;if(isDestroyed()){bt.closeProfileProxy(p,proxy);return;}
 hid=(BluetoothHidDevice)proxy;if(active&&allowed())register();}
 public void onServiceDisconnected(int p){binding=registering=registered=false;hid=null;host=null;status.setText("蓝牙服务已断开");}
 };
 void register(){
 if(registering)return; registering=hid.registerApp(new BluetoothHidDeviceAppSdpSettings("Pocket Pad","Mouse and keyboard","Pocket",(byte)0xc0,descriptor()),null,null,getMainExecutor(),callback);if(!registering)status.setText("注册失败，请关闭其他蓝牙键鼠应用");
 }
 BluetoothHidDevice.Callback callback=new BluetoothHidDevice.Callback(){
 public void onAppStatusChanged(BluetoothDevice d,boolean ok){
 registering=false;registered=ok;if(!ok){host=null;status.setText("外设已停止 · 点设备重试");}
 else if(active&&hid!=null&&allowed()){if(d!=null&&hid.getConnectionState(d)==2)connected(d);else connectLast();}}
 public void onConnectionStateChanged(BluetoothDevice d,int state){
 if(!allowed()||hid==null)return;
 if(state==2)connected(d);
 if(state==0&&(host==null||d.equals(host))){host=null;drag=false;timer.removeCallbacks(hold);status.setText("已断开 · 点设备重新连接");retry();}}
 public void onGetReport(BluetoothDevice d,byte type,byte id,int size){
 if(hid!=null&&allowed()&&(id==1||id==2))hid.replyReport(d,type,id,new byte[type==2?1:id==1?4:8]);}
 };
 void connected(BluetoothDevice d){
 timer.removeCallbacks(reconnect);attempts=0;host=d;getPreferences(0).edit().putString("last",d.getAddress()).apply();status.setText("已连接  ·  "+d.getName());mouse(0,0,0,0);hid.sendReport(d,2,new byte[8]);}
 void connectLast(){
 String a=getPreferences(0).getString("last","");
 for(BluetoothDevice d:bt.getBondedDevices())if(a.equals(d.getAddress())){connect(d);return;}
 status.setText("点配对，或从设备中选择");}
 void connect(BluetoothDevice d){
 timer.removeCallbacks(reconnect);
 int state=hid.getConnectionState(d);
 if(state==BluetoothProfile.STATE_CONNECTED){connected(d);return;}
 if(state==BluetoothProfile.STATE_CONNECTING||hid.connect(d))status.setText("正在连接  ·  "+d.getName());
 else{status.setText("连接失败 · 请在对端点手机名称");retry();}
 }
 void select(){
 if(!ready())return;
 if(host!=null){new AlertDialog.Builder(this).setMessage("断开当前设备并取消自动重连？").setPositiveButton("断开",(a,i)->{getPreferences(0).edit().clear().apply();if(host!=null&&hid!=null&&allowed())hid.disconnect(host);}).setNegativeButton("取消",null).show();return;}
 ArrayList<BluetoothDevice> list=new ArrayList<>(bt.getBondedDevices());String[] names=new String[list.size()];
 for(int i=0;i<names.length;i++)names[i]=list.get(i).getName();
 new AlertDialog.Builder(this).setTitle("已配对设备").setItems(names,(a,i)->{if(ready()){attempts=0;getPreferences(0).edit().remove("last").apply();connect(list.get(i));}}).setNegativeButton("取消",null).show();}
 protected void onStop(){timer.removeCallbacksAndMessages(null);mouse(0,0,0,0);active=false;drag=false;super.onStop();}
 protected void onDestroy(){if(hid!=null&&allowed()){if(registered)hid.unregisterApp();bt.closeProfileProxy(19,hid);}super.onDestroy();}
 boolean live(){return active&&host!=null&&hid!=null&&allowed();}
 byte limit(int x){return (byte)Math.max(-127,Math.min(127,x));}
 void mouse(int b,int x,int y,int wheel){if(live())hid.sendReport(host,1,new byte[]{(byte)b,limit(x),limit(y),limit(wheel)});}
 void click(int b){mouse(b,0,0,0);mouse(0,0,0,0);}
 void key(int mod,int k){if(live()){hid.sendReport(host,2,new byte[]{(byte)mod,0,(byte)k,0,0,0,0,0});hid.sendReport(host,2,new byte[8]);}}
 float x,y,startX,startY,scroll,rx,ry;
 int fingers;boolean moved,drag,swiped;
 Runnable hold=()->{if(!moved&&fingers==1&&live()){drag=true;mouse(1,0,0,0);pulse();}};
 boolean touch(MotionEvent e){
 int a=e.getActionMasked(),n=e.getPointerCount();float u=0,v=0;
 for(int i=0;i<n;i++){u+=e.getX(i)/n;v+=e.getY(i)/n;}
 if(a==0&&!live()){Toast.makeText(this,"请先连接设备",0).show();return false;}
 if(a==0||a==5){
 timer.removeCallbacks(hold);
 if(a==0){moved=drag=swiped=false;timer.postDelayed(hold,450);}
 if(drag){mouse(0,0,0,0);drag=false;moved=true;}
 fingers=n;x=startX=u;y=startY=v;scroll=rx=ry=0;
 }else if(a==2&&n==fingers){
 if(Math.hypot(u-startX,v-startY)>dp(5))moved=true;
 if(!moved&&!drag)return true;
 float scale=getResources().getDisplayMetrics().density;
 if(n==1){rx+=(u-x)*speed/scale;ry+=(v-y)*speed/scale;mouse(drag?1:0,(int)rx,(int)ry,0);rx-=(int)rx;ry-=(int)ry;}
 if(n==2){scroll+=(reverse?v-y:y-v)/dp(12);if(Math.abs(scroll)>=1){mouse(0,0,0,(int)scroll);scroll-=(int)scroll;}}
 if(n==3&&!swiped&&Math.abs(u-startX)>dp(52)&&Math.abs(u-startX)>Math.abs(v-startY)){key(u>startX?8:10,43);pulse();swiped=true;}
 x=u;y=v;
 }else if(a==1||a==3){
 timer.removeCallbacks(hold);if(drag)mouse(0,0,0,0);
 else if(a==1&&!moved&&fingers<=2&&e.getEventTime()-e.getDownTime()<330){click(fingers);pulse();}
 drag=false;fingers=0;
 }return true;}
}
