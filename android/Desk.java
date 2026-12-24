package org.openpaddisplay.client;
import android.app.*;
import android.media.*;
import android.net.wifi.WifiManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import java.io.*;
import java.net.*;
import java.security.*;
import java.security.cert.CertificateFactory;
import java.util.concurrent.*;
import javax.net.ssl.*;
public class Desk extends Activity {
 ImageView view; TextView status; volatile int gen; volatile Socket sock;
 final BlockingQueue<String> q=new ArrayBlockingQueue<>(180);
 volatile boolean connected; volatile boolean drag; boolean scroll; float prev;
 Handler h=new Handler(Looper.getMainLooper());
 Runnable hold=new Runnable(){public void run(){if(drag){send("hold");h.postDelayed(this,350);}}};
 void send(String s){if(connected&&!q.offer(s))closeLink();}
 void closeLink(){connected=false;try{if(link!=null)link.close();}catch(Exception ignored){}try{if(sock!=null)sock.close();}catch(Exception ignored){}}
 void full(){getWindow().getDecorView().setSystemUiVisibility(5894);}
 public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)full();}
 android.content.SharedPreferences prefs;
 boolean enabled,touch; volatile boolean visible=true;
 volatile int mode;
 int applied=-1;
 TextView state,info,action,chip,done,tip;
 TextView[] cards=new TextView[3];
 String[] titles={"流畅","均衡","高清"},sizes={"16 Mbps","28 Mbps","45 Mbps"};
 ScrollView overlay;
 final int white=0xfff5f8ff,muted=0xffa7bad0,mint=0xff6be4ce,navy=0xff10202e;
 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 android.graphics.drawable.GradientDrawable bg(int color,int radius){
  android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
  d.setColor(color);d.setCornerRadius(dp(radius));return d;
 }
 TextView label(String s,int size,int color){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(17);t.setIncludeFontPadding(false);return t;
 }
 void add(LinearLayout box,View v,int height,int gap){
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(height));p.topMargin=dp(gap);box.addView(v,p);
 }
 void show(boolean open){
  visible=open;overlay.setVisibility(open?0:8);chip.setVisibility(open?8:0);
  if(drag)send("release");drag=false;h.removeCallbacks(hold);
 }
 void refresh(){
  action.setText(enabled?"断开副屏":"连接副屏");action.setTextColor(enabled?0xffffb2a9:navy);
  action.setBackground(bg(enabled?0xff452b35:mint,14));
  done.setText(enabled?"返回画面":"等待连接");done.setEnabled(enabled);done.setAlpha(enabled?1f:.35f);
  String[] speeds=radio?new String[]{"320 kbps","550 kbps","850 kbps"}:sizes;
  for(int i=0;i<3;i++)cards[i].setText(titles[i]+"\n"+speeds[i]);
  networkUI();
  chip.setText("☰  "+(connected&&status.getVisibility()==View.GONE?routeName():enabled?"连接中":"已断开")+" · "+titles[mode]+(touch?"":" · 只看"));
  tip.setText(connected&&applied!=mode?"正在切换画质…":radio?"蓝牙低带宽模式 · 适合文字与静态画面":"全分辨率 H.264 · 按网络情况选择目标码率");
  for(int i=0;i<3;i++){
   cards[i].setTextColor(i==mode?navy:white);
   cards[i].setBackground(bg(i==mode?mint:0xff26384c,13));
   cards[i].setSelected(i==mode);
  }
 }
 TextView directButton,networkLabel;
 WifiManager.LocalOnlyHotspotReservation hotspot;
 boolean starting;
 int requestId;
 volatile boolean direct;
 AlertDialog details;
 volatile String radioAddress="";
 volatile boolean radio;
 volatile android.bluetooth.BluetoothSocket link;
 volatile int preference,activeRoute;
 volatile String remoteHost="";
 volatile String qualityInfo="";
 volatile int connectionId;

 TextView[] routes=new TextView[5];
 TextView remoteEdit;
 String routeName(){return direct?"热点":Route5.LABEL[activeRoute];}
 boolean canRadio(){
  return (Build.VERSION.SDK_INT<31||checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)==0)
   &&!radioAddress.isEmpty();
 }
 void selectRoute(int value){
  if(value==Route5.BT&&!canRadio()){
   if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=0)
    requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT},85);
   else note("在 Mac 开启蓝牙副屏后重新扫码，并完成系统蓝牙配对。");
   return;
  }
  if(value==Route5.REMOTE&&remoteHost.isEmpty()){editRemote(true);return;}
  if(direct||starting)stopDirect();
  preference=value;activeRoute=value;radio=value==Route5.BT;
  prefs.edit().putInt("route5",value).apply();
  qualityInfo="";restart();show(true);
 }
 void editRemote(boolean connect){
  EditText host=new EditText(this);
  host.setHint("私有组网 IPv4 地址");host.setSingleLine();host.setText(remoteHost);
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("跨网地址")
   .setMessage("请填 Mac 的可达私有组网 IPv4 地址，端口 18661。保存后自动模式也会测速，可能使用移动数据。")
   .setView(host).setPositiveButton(connect?"保存并选择":"保存",null).setNegativeButton("取消",null)
   .setNeutralButton("清除地址",(d,i)->{remoteHost="";prefs.edit().remove("remote5").apply();selectRoute(preference==2?0:preference);}).create();
  dlg.show();
  dlg.getButton(-1).setOnClickListener(v->{
   String value=host.getText().toString().trim();
   if(value.startsWith("[")&&value.endsWith("]"))value=value.substring(1,value.length()-1);
   if(!value.matches("[A-Za-z0-9.:-]{1,253}")||value.indexOf(':')!=value.lastIndexOf(':')&&!value.matches("[0-9a-fA-F:.]+")||value.indexOf(':')>=0&&value.indexOf(':')==value.lastIndexOf(':')){
    host.setError("请仅填入地址，不含协议或端口");return;
   }
   remoteHost=value;prefs.edit().putString("remote5",value).apply();
   dlg.dismiss();selectRoute(connect?Route5.REMOTE:preference);
  });
 }
 void routePanel(LinearLayout box){
  LinearLayout row=new LinearLayout(this);add(box,row,43,4);
  for(int i=0;i<5;i++){
   final int k=i;
   TextView t=routes[i]=label(Route5.LABEL[i],14,white);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);p.leftMargin=i==0?0:dp(5);row.addView(t,p);
   t.setOnClickListener(v->selectRoute(k));
  }
  remoteEdit=label("设置跨网地址",12,mint);
  remoteEdit.setOnClickListener(v->editRemote(false));
  networkUI();
 }
 void networkUI(){
  if(routes[0]==null||networkLabel==null)return;
  for(int i=0;i<5;i++){
   boolean on=!direct&&preference==i;
   routes[i].setTextColor(on?navy:white);
   routes[i].setBackground(bg(on?mint:0xff26384c,10));routes[i].setSelected(on);
  }
  networkLabel.setText(direct?"本地热点 · 不上网":starting?"正在开启热点":qualityInfo.isEmpty()?(preference==0?"自动测速，优先高清":"固定使用"+Route5.LABEL[preference]):qualityInfo);
  directButton.setEnabled(!starting);directButton.setText(direct?"管理热点":"离线热点");
  remoteEdit.setText(remoteHost.isEmpty()?"设置跨网地址":"修改跨网地址");
 }
 Route5 probe(int type,String addr,SSLContext context,String token,int id){
  if(addr==null||addr.isEmpty()||gen!=id)return null;
  try(SSLSocket s=(SSLSocket)context.getSocketFactory().createSocket()){
   Route5 r=new Route5(type,addr,0,0);
   s.setTcpNoDelay(true);s.setSoTimeout(2000);
   s.connect(new InetSocketAddress(addr,r.port),type==2?2200:950);
   s.startHandshake();
   if(gen!=id)return null;
   DataInputStream src=new DataInputStream(s.getInputStream());
   OutputStream dst=s.getOutputStream();
   long t=System.nanoTime();
   dst.write((token+" test5\n").getBytes("UTF-8"));dst.flush();
   if(src.readInt()!=0x56354f4b)return null;
   long first=System.nanoTime();
   dst.write('?');dst.flush();
   src.readFully(new byte[131072]);
   double delay=(first-t)/1e6;
   double speed=1048.576/Math.max(.5,(System.nanoTime()-first)/1e6-delay*.5);
   return new Route5(type,addr,delay,speed);
  }catch(Exception ex){return null;}
 }
 Route5 chooseRoute(SSLContext context,String token,String ip,int id,boolean background)throws Exception{
  final int wanted=direct?1:preference;
  if(wanted==4)return new Route5(4,"",0,0);
  ExecutorService pool=Executors.newFixedThreadPool(3);
  CompletionService<Route5> results=new ExecutorCompletionService<>(pool);
  int count=0;
  try{
   if(wanted==0||wanted==1){
    results.submit(()->{
     String addr=discover(direct?null:ip);
     Route5 route=probe(1,addr,context,token,id);
     if(route==null&&!direct&&!ip.equals(addr))return probe(1,ip,context,token,id);
     return route;
    });count++;
   }
   if(wanted==0||wanted==3){
    results.submit(()->probe(3,"127.0.0.1",context,token,id));count++;
   }
   if((wanted==0||wanted==2)&&!remoteHost.isEmpty()){
    results.submit(()->probe(2,remoteHost,context,token,id));count++;
   }
   java.util.List<Route5> options=new java.util.ArrayList<>();
   long until=SystemClock.elapsedRealtime()+4800;
   for(int i=0;i<count&&gen==id;i++){
    Future<Route5> task=results.poll(Math.max(1,until-SystemClock.elapsedRealtime()),TimeUnit.MILLISECONDS);
    if(task==null)break;
    Route5 r=task.get();
    if(r!=null){options.add(r);if(!background&&wanted==0)until=Math.min(until,SystemClock.elapsedRealtime()+1100);}
   }
   if(wanted==0&&canRadio())options.add(new Route5(4,"",0,0));
   if(background&&gen==id){
    latestDelay=999;latestSpeed=0;
    for(Route5 r:options)if(r.type==activeRoute){
     latestDelay=r.ms;latestSpeed=r.mbps;
     qualityInfo=String.format(java.util.Locale.ROOT,"%s · %.0f ms",routeName(),r.ms);
     runOnUiThread(()->{if(gen==id)networkUI();});
    }
   }
   return Route5.choose(options,wanted,mode);
  }finally{pool.shutdownNow();}
 }
 void monitor(SSLContext ctx,String token,String ip,int id,int ticket,Socket live,Route5 current){
  if(direct||preference!=0)return;
  new Thread(()->{
   int last=-1,streak=0;
   while(gen==id&&ticket==connectionId&&!live.isClosed()){
    try{
     Thread.sleep(current.type==4?9000:25000);
     if(gen!=id||ticket!=connectionId||live.isClosed())return;
     Route5 best=chooseRoute(ctx,token,ip,id,true);
     if(gen!=id||ticket!=connectionId||live.isClosed())return;
     if(best==null||best.type==4){streak=0;continue;}
     if(best.type==current.type){streak=0;continue;}
     if(current.type==4||Route5.better(new Route5(current.type,current.host,latestDelay,latestSpeed),best,mode)){
      streak=last==best.type?streak+1:1;last=best.type;
      if(streak>=(current.type==4?1:2)&&!drag&&!visible){
       live.close();return;
      }
     }else streak=0;
    }catch(Exception ex){return;}
   }
  },"Quality-check").start();
 }
 volatile double latestDelay,latestSpeed;
 void pipe(InputStream input,OutputStream output,Socket local,android.bluetooth.BluetoothSocket remote){
  new Thread(()->{
   byte[] buf=new byte[8192];
   try{int n;while((n=input.read(buf))!=-1)output.write(buf,0,n);}
   catch(IOException ignored){}
   finally{try{local.close();}catch(Exception ignored){}try{remote.close();}catch(Exception ignored){}}
  },"Radio-relay").start();
 }
 void attach(SSLSocket tls,int id)throws Exception{
  String addr=radioAddress;
  android.bluetooth.BluetoothAdapter adapter=getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
  if(!adapter.isEnabled())throw new IOException("Bluetooth off");
  android.bluetooth.BluetoothSocket rf=adapter.getRemoteDevice(addr).createRfcommSocketToServiceRecord(java.util.UUID.fromString("31076f25-187e-4d00-b70e-c281d45db1f0"));
  if(gen!=id){rf.close();throw new IOException("cancelled");}
  link=rf;
  try{
   // Keep an unavailable Bluetooth peer from blocking automatic Wi-Fi retries.
   java.util.concurrent.atomic.AtomicBoolean pending=new java.util.concurrent.atomic.AtomicBoolean(true);
   Runnable cancelDial=()->{if(pending.compareAndSet(true,false))new Thread(()->{try{rf.close();}catch(IOException ignored){}}).start();};
   h.postDelayed(cancelDial,preference==0?5000:12000);
   try{rf.connect();}finally{pending.set(false);h.removeCallbacks(cancelDial);}
   if(gen!=id)throw new IOException("cancelled");
   try(ServerSocket ss=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){
    tls.connect(ss.getLocalSocketAddress(),2000);
    ss.setSoTimeout(2000);
    Socket local=ss.accept();
    if(local.getPort()!=tls.getLocalPort()){local.close();throw new IOException("relay");}
    local.setTcpNoDelay(true);
    pipe(local.getInputStream(),rf.getOutputStream(),local,rf);
    pipe(rf.getInputStream(),local.getOutputStream(),local,rf);
   }
  }catch(Exception e){rf.close();throw e;}
 }
 void stopDirect(){
  requestId++;starting=false;direct=false;
  if(details!=null){details.dismiss();details=null;}
  if(hotspot!=null){hotspot.close();hotspot=null;}
  networkUI();
 }
 void note(String message){
  if(!isFinishing()&&!isDestroyed())new AlertDialog.Builder(this).setTitle("无线直连").setMessage(message).setPositiveButton("知道了",null).show();
 }
 void credentials(){
  if(hotspot==null)return;
  String name,pass;
  if(Build.VERSION.SDK_INT>=30){
   android.net.wifi.SoftApConfiguration cfg=hotspot.getSoftApConfiguration();
   name=cfg.getSsid();pass=cfg.getPassphrase();
  }else{
   android.net.wifi.WifiConfiguration cfg=hotspot.getWifiConfiguration();
   name=cfg.SSID;pass=cfg.preSharedKey;
  }
  if(name==null||pass==null){stopDirect();note("系统没有提供加密热点信息，已停止直连。");return;}
  details=new AlertDialog.Builder(this).setTitle("在 Mac 的 Wi-Fi 菜单加入热点")
   .setMessage("网络名  "+name+"\n密码  "+pass+"\n\n在 Mac 上启动无线副屏，加入后会自动连接。若提示没有互联网，请保留连接。")
   .setPositiveButton("返回面板",null).setNegativeButton("关闭热点",(d,i)->{stopDirect();restart();show(true);}).create();
  details.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  details.show();
 }
 void beginDirect(){
  if(starting||direct)return;
  if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=0){
   requestPermissions(new String[]{android.Manifest.permission.ACCESS_COARSE_LOCATION,android.Manifest.permission.ACCESS_FINE_LOCATION},84);return;
  }
  final int rid=++requestId;starting=true;networkUI();
  try{
   WifiManager wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
   wifi.startLocalOnlyHotspot(new WifiManager.LocalOnlyHotspotCallback(){
    public void onStarted(WifiManager.LocalOnlyHotspotReservation r){
     if(rid!=requestId||isDestroyed()||isFinishing()){r.close();return;}
     hotspot=r;direct=true;starting=false;enabled=true;radio=false;
     networkUI();restart();show(true);credentials();
    }
    public void onStopped(){if(rid==requestId){stopDirect();restart();show(true);}}
    public void onFailed(int why){
     if(rid==requestId){stopDirect();note("系统未能建立本地热点（"+why+"）。请先关闭已有热点，检查定位服务。若系统不支持，可在系统设置中手动开热点，再让 Mac 加入。");}
    }
   },h);
  }catch(RuntimeException e){stopDirect();note("系统未允许应用开启热点。请检查定位服务和应用权限，或使用系统热点。");}
 }
 public void onRequestPermissionsResult(int code,String[] names,int[] results){
  super.onRequestPermissionsResult(code,names,results);
  if(code==85){
   if(results.length>0&&results[0]==0)selectRoute(4);
   else note("蓝牙直连需要附近设备权限，Wi-Fi 模式仍可使用。");
  }
  if(code==84){
   if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==0)beginDirect();
   else note("开启本地热点需要系统授予精确位置权限。普通 Wi-Fi 投屏可继续使用。");
  }
 }
 protected void onStop(){if(status!=null)stopDirect();super.onStop();}
 void directPanel(LinearLayout box){
  LinearLayout row=new LinearLayout(this);add(box,row,42,8);
  networkLabel=label("",12,white);networkLabel.setGravity(19);
  directButton=label("",14,mint);directButton.setBackground(bg(0xff254447,12));
  row.addView(networkLabel,new LinearLayout.LayoutParams(0,-1,1));row.addView(directButton,dp(90),-1);
  row.addView(remoteEdit,dp(104),-1);networkUI();
  directButton.setOnClickListener(v->{
   if(direct){credentials();return;}
   new AlertDialog.Builder(this).setTitle("使用平板热点直连？")
    .setMessage("无需路由器。此热点不提供互联网，可能断开当前 Wi-Fi。Mac 加入热点后也可能离线。\n\n系统要求精确位置权限来开启热点。应用不会读取位置。离开应用或断开副屏会关闭热点。")
    .setPositiveButton("继续",(d,i)->beginDirect()).setNegativeButton("取消",null).show();
  });
 }
 void panel(FrameLayout root){
  prefs=getSharedPreferences("desk",0);
  preference=prefs.getInt("route5",0);activeRoute=preference;remoteHost=prefs.getString("remote5","");enabled=prefs.getBoolean("enabled",true);
  touch=prefs.getBoolean("touch",true);mode=prefs.getInt("mode",0);
  chip=label("",13,white);chip.setBackground(bg(0xb0192a40,20));chip.setPadding(dp(14),0,dp(14),0);
  FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,dp(40),Gravity.RIGHT|Gravity.CENTER_VERTICAL);cp.rightMargin=dp(8);
  root.addView(chip,cp);chip.setOnClickListener(v->show(true));
  overlay=new ScrollView(this);overlay.setFillViewport(true);overlay.setBackgroundColor(0x88051120);root.addView(overlay,-1,-1);
  FrameLayout inner=new FrameLayout(this);overlay.addView(inner,-1,-2);inner.setPadding(dp(16),dp(18),dp(16),dp(18));
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setBackground(bg(0xfc122235,24));box.setPadding(dp(22),dp(18),dp(22),dp(22));box.setClickable(true);
  inner.addView(box,new FrameLayout.LayoutParams(Math.min(dp(460),getResources().getDisplayMetrics().widthPixels-dp(36)),-2,17));
  inner.setOnClickListener(v->{if(enabled)show(false);});
  LinearLayout top=new LinearLayout(this);add(box,top,44,0);
  TextView title=label("OpenPadDisplay  6.0",20,white);title.setGravity(19);title.setTypeface(Typeface.DEFAULT_BOLD);top.addView(title,new LinearLayout.LayoutParams(0,-1,1));
  state=label("",13,mint);top.addView(state,-2,-1);
  info=label("连接后显示实时画质",13,muted);info.setGravity(19);add(box,info,26,0);
  routePanel(box);directPanel(box);
  TextView subtitle=label("动态画质",14,white);subtitle.setGravity(19);add(box,subtitle,30,14);
  LinearLayout row=new LinearLayout(this);add(box,row,72,6);
  for(int i=0;i<3;i++){
   final int j=i;TextView t=cards[i]=label(titles[i]+"\n"+sizes[i],14,white);t.setLineSpacing(dp(5),1);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);if(i>0)p.leftMargin=dp(8);row.addView(t,p);
   t.setOnClickListener(v->{if(mode!=j){mode=j;prefs.edit().putInt("mode",mode).apply();send("mode "+mode);refresh();}});
  }
  tip=label("",12,muted);add(box,tip,30,3);
  Switch sw=new Switch(this);sw.setText("触控 Mac");sw.setTextColor(white);sw.setTextSize(16);sw.setChecked(touch);
  sw.setOnCheckedChangeListener((v,on)->{touch=on;prefs.edit().putBoolean("touch",touch).apply();refresh();});add(box,sw,54,6);
  LinearLayout buttons=new LinearLayout(this);add(box,buttons,50,12);
  action=label("",16,white);done=label("返回画面",16,navy);done.setBackground(bg(mint,14));
  buttons.addView(action,new LinearLayout.LayoutParams(0,-1,1));
  LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-1,1);rp.leftMargin=dp(12);buttons.addView(done,rp);
  action.setOnClickListener(v->{enabled=!enabled;if(!enabled)stopDirect();prefs.edit().putBoolean("enabled",enabled).apply();restart();if(enabled)show(false);});
  TextView pairAgain=label("扫描新配对码  /  Pair another Mac",14,mint);
  add(box,pairAgain,40,6);
  pairAgain.setOnClickListener(v->startActivity(new android.content.Intent(this,Pair.class)));
  done.setOnClickListener(v->show(false));refresh();
 }
 void restart(){
  int id=++gen;connectionId++;closeLink();applied=-1;drag=false;view.setImageDrawable(null);status.setVisibility(0);
  state.setText(enabled?"正在连接":"已断开");status.setText(enabled?"正在连接 Mac…":"");info.setText(enabled?"正在验证所选线路":"选择画质后，点「连接副屏」");
  if(preference==4&&enabled){info.setText("请确认两端蓝牙已打开");status.setText("正在连接 Mac 蓝牙…");}
  refresh();show(!enabled||!prefs.getBoolean("seen",false));prefs.edit().putBoolean("seen",true).apply();
  if(enabled){getWindow().addFlags(128);new Thread(()->loop(id)).start();}else getWindow().clearFlags(128);
 }
 public void onBackPressed(){if(!visible)show(true);else if(enabled)show(false);else super.onBackPressed();}
 public void onCreate(Bundle b){
 super.onCreate(b);if(!new File(getFilesDir(),"pair").isFile()){startActivity(new android.content.Intent(this,Pair.class));finish();return;}getWindow().addFlags(128);full();
 FrameLayout root=new FrameLayout(this);surface=new SurfaceView(this);root.addView(surface,-1,-1);view=new ImageView(this);view.setScaleType(ImageView.ScaleType.FIT_CENTER);root.addView(view,-1,-1);
 status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(19);status.setGravity(17);status.setBackgroundColor(0xff101c2a);root.addView(status,-1,-1);setContentView(root);panel(root);
 view.setOnTouchListener((v,e)->{
 int a=e.getActionMasked();float w=Math.min(v.getWidth(),v.getHeight()*1.6f),hh=w/1.6f;
 float x=(e.getX()-(v.getWidth()-w)/2)/w,y=(e.getY()-(v.getHeight()-hh)/2)/hh;
 String xy=" "+Math.max(0,Math.min(1,x))+" "+Math.max(0,Math.min(1,y));
 if(!connected||!touch||visible)return true;if(a==0){scroll=false;if(x>=0&&x<=1&&y>=0&&y<=1){drag=true;send("down"+xy);h.postDelayed(hold,350);}}
 else if(a==5){if(drag)send("release");drag=false;scroll=true;prev=e.getY();}
 else if(a==2&&scroll&&e.getPointerCount()==2){int d=(int)((e.getY()-prev)/2);if(d!=0){send("scroll"+xy+" "+d);prev=e.getY();}}
 else if(a==2&&drag)send("move"+xy);
 else if(a==1||a==3){if(drag)send(a==1?"up"+xy:"release");drag=false;}
 if(!drag)h.removeCallbacks(hold);return true;});
 }
 protected void onResume(){super.onResume();if(status!=null)restart();}
 protected void onPause(){gen++;drag=false;closeLink();if(view!=null)view.setImageDrawable(null);super.onPause();}
 String discover(String fallback){
 try(DatagramSocket d=new DatagramSocket()){
  d.setBroadcast(true);d.setSoTimeout(850);
  byte[] b="OpenPad-v6?".getBytes("UTF-8");
  java.util.Set<InetAddress> targets=new java.util.LinkedHashSet<>();
  for(NetworkInterface ni:java.util.Collections.list(NetworkInterface.getNetworkInterfaces())){
   if(!ni.isUp()||ni.isLoopback())continue;
   for(InterfaceAddress ia:ni.getInterfaceAddresses()){
    InetAddress dest=ia.getBroadcast();
    if(dest!=null&&ia.getAddress().isSiteLocalAddress())targets.add(dest);
   }
  }
  targets.add(InetAddress.getByName("255.255.255.255"));
  for(InetAddress dest:targets)try{d.send(new DatagramPacket(b,b.length,dest,18662));}catch(IOException ignored){}
  DatagramPacket reply=new DatagramPacket(new byte[32],32);d.receive(reply);
  if(new String(reply.getData(),0,reply.getLength(),"UTF-8").equals("OpenPad-v6!"))return reply.getAddress().getHostAddress();
 }catch(Exception ignored){}
 return fallback;
}
 SurfaceView surface;

 void play(int id,DataInputStream in,Socket socket)throws Exception{
  for(int i=0;i<100&&!surface.getHolder().getSurface().isValid();i++)Thread.sleep(20);
  if(id!=gen)return;
  final boolean bt=radio;
  final java.util.concurrent.atomic.AtomicReference<String> resolution=new java.util.concurrent.atomic.AtomicReference<>(routeName());
  MediaCodecInfo hw=null;
  for(MediaCodecInfo c:new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()){
   if(c.isEncoder()||(Build.VERSION.SDK_INT>=29?!c.isHardwareAccelerated():c.getName().startsWith("OMX.google.")))continue;
   if(java.util.Arrays.asList(c.getSupportedTypes()).contains("video/avc")){hw=c;break;}
  }
  if(hw==null)throw new IOException("No AVC hardware decoder");
  MediaCodec codec=MediaCodec.createByCodecName(hw.getName());
  Thread output=null;
  WifiManager.WifiLock lock=null;
  try{
   MediaFormat f=MediaFormat.createVideoFormat("video/avc",bt?1280:2560,bt?800:1600);
   f.setInteger("priority",0);f.setInteger("low-latency",1);f.setInteger("operating-rate",60);
   f.setInteger("max-input-size",4194304);
   if(hw.getName().toLowerCase().contains("qcom")||hw.getName().startsWith("c2.qti")){
    f.setInteger("vendor.qti-ext-dec-low-latency.enable",1);
    f.setInteger("vendor.qti-ext-dec-picture-order.enable",1);
   }
   if(!bt&&Build.VERSION.SDK_INT>=29)try{
    WifiManager wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
    lock=wifi.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY,"OpenPadDisplay:video");
    lock.acquire();
   }catch(RuntimeException e){android.util.Log.w("OpenPadDisplay","wifi latency",e);}
   codec.configure(f,surface.getHolder().getSurface(),null,0);
   codec.setOnFrameRenderedListener(new MediaCodec.OnFrameRenderedListener(){
    long start=0;int frames=0;
    public void onFrameRendered(MediaCodec c,long pts,long ns){
     if(gen!=id||!connected)return;
     if(start==0||ns-start>2500000000L){start=ns;frames=0;return;}
     if(ns<=start)return;
     frames++;
     if(ns-start>=1000000000L){
      send("shown "+Math.round(frames*1000000000.0/(ns-start)));
      frames=0;start=ns;
     }
    }
   },h);
   codec.start();
   android.util.Log.i("OpenPadDisplay","AVC "+codec.getName()+" "+codec.getCodecInfo().getName());
   output=new Thread(()->{
    MediaCodec.BufferInfo b=new MediaCodec.BufferInfo();
    int count=0,prev=-1;long start=SystemClock.elapsedRealtime();
    try{
     while(gen==id&&!Thread.currentThread().isInterrupted()){
      int index=codec.dequeueOutputBuffer(b,15000);
      if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
       MediaFormat fmt=codec.getOutputFormat();
       int w=fmt.getInteger("width"),height=fmt.getInteger("height");
       if(fmt.containsKey("crop-right")&&fmt.containsKey("crop-left"))w=1+fmt.getInteger("crop-right")-fmt.getInteger("crop-left");
       if(fmt.containsKey("crop-bottom")&&fmt.containsKey("crop-top"))height=1+fmt.getInteger("crop-bottom")-fmt.getInteger("crop-top");
       resolution.set((bt?"蓝牙 ":"")+w+" × "+height);
      }
      if(index<0)continue;
      int m=(int)(b.presentationTimeUs%10);
      codec.releaseOutputBuffer(index,true);
      if(id!=gen)return;
      send("ack");
      if(m!=prev){prev=m;runOnUiThread(()->{if(id==gen){
       applied=m;state.setText("●  "+routeName());status.setVisibility(8);refresh();
       info.setText(resolution.get()+"  ·  H.264 硬解码");}});}
      count++;long t=SystemClock.elapsedRealtime();
      if(t-start>=1000){
       long rate=Math.round(count*1000.0/(t-start));send("fps "+rate);
       runOnUiThread(()->{if(gen==id)info.setText(resolution.get()+"  ·  "+rate+" 解码 FPS  ·  H.264 硬解");});
       count=0;start=t;
      }
     }
    }catch(Exception e){if(gen==id){android.util.Log.w("OpenPadDisplay","decode",e);try{socket.close();}catch(Exception ignored){}}}
   },"AVC-output");output.start();
   byte[] buf=new byte[262144];
   while(gen==id){
    int n=in.readInt();
    if(n==0){send("ping");runOnUiThread(()->{if(gen==id)info.setText(resolution.get()+"  ·  静止  ·  H.264 硬解");});continue;}
    if(n<=5||n>8000000)throw new IOException("AVC size");
    int m=in.readUnsignedByte();in.readInt();n-=5;
    if(buf.length<n)buf=new byte[n];
    in.readFully(buf,0,n);
    int idx=codec.dequeueInputBuffer(500000);
    if(idx<0)throw new IOException("decoder busy");
    java.nio.ByteBuffer input=codec.getInputBuffer(idx);input.clear();input.put(buf,0,n);
    codec.queueInputBuffer(idx,0,n,System.nanoTime()/10000*10+m,0);
   }
  }finally{
   if(lock!=null&&lock.isHeld())lock.release();
   if(output!=null){output.interrupt();output.join(500);}
   codec.release();
  }
 }
void loop(int id){

 while(gen==id){
 try(BufferedReader r=new BufferedReader(new FileReader(new File(getFilesDir(),"pair")))){
 String ip=r.readLine(),token=r.readLine(),pin=r.readLine();
 radioAddress=r.readLine();
 SSLContext ctx=Pairing.pinned(pin);
 try(SSLSocket socket=(SSLSocket)ctx.getSocketFactory().createSocket()){
 Route5 selected=chooseRoute(ctx,token,ip,id,false);
 if(gen!=id)return;
 if(selected==null)throw new IOException("No verified route");
 activeRoute=selected.type;radio=activeRoute==4;
 latestDelay=selected.ms;latestSpeed=selected.mbps;
 qualityInfo=radio?"蓝牙 · 低带宽":String.format(java.util.Locale.ROOT,"%s · %.0f ms",routeName(),selected.ms);
 runOnUiThread(()->{if(gen==id)refresh();});
 sock=socket;socket.setTcpNoDelay(true);
 if(radio)attach(socket,id);
 else socket.connect(new InetSocketAddress(selected.host,selected.port),3500);
 socket.setSoTimeout(radio?15000:8000);socket.startHandshake();if(gen!=id)return;
 PrintWriter out=new PrintWriter(socket.getOutputStream(),true);int initialMode=mode;out.println(token+" "+initialMode+" avc3");
 DataInputStream in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
 if(gen!=id)return;q.clear();connected=true;monitor(ctx,token,ip,id,++connectionId,socket,selected);if(initialMode!=mode)send("mode "+mode);
 Thread writer=new Thread(()->{try{while(gen==id&&!socket.isClosed())out.println(q.take());}catch(Exception ignored){}});writer.start();
 try{
 if(in.readInt()!=-4)throw new IOException("protocol");
 play(id,in,socket);
 return;
 }finally{writer.interrupt();}
 }
 }catch(Exception exc){if(gen!=id)return;connectionId++;connected=false;qualityInfo="";
 if(preference==0){radio=false;activeRoute=0;}
 android.util.Log.w("OpenPadDisplay",exc.toString());runOnUiThread(()->{if(gen==id){status.setVisibility(0);refresh();state.setText("正在重连");String why=direct?"请让 Mac 加入平板热点":new String[]{"未连接，正在重试 Wi-Fi、USB 和可用备用线路","请检查同一 Wi-Fi 与网络互通","请检查跨网地址和 Mac 跨网入口","请配置 ADB reverse 18665","请检查蓝牙配对和附近设备权限"}[preference];
    info.setText(why);status.setText(why+" · 点右侧菜单切换");}});SystemClock.sleep(1400);}
 }
 }
}
