package org.openpaddisplay.client;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
import android.view.*;
import android.hardware.Camera;
import android.content.Intent;
import android.graphics.*;
import android.util.AtomicFile;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

public class Pair extends Activity implements SurfaceHolder.Callback {
 SurfaceView preview;
 Camera camera;
 TextView message;
 boolean resumed,ready;
 AtomicBoolean busy=new AtomicBoolean();
 int px(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 TextView text(String value,int size,int color){
  TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);v.setGravity(17);return v;
 }
 public void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().addFlags(8192);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setGravity(17);
  root.setBackgroundColor(0xff0c1828);root.setPadding(px(24),px(10),px(24),px(10));
  root.addView(text("OpenPadDisplay   /   6.0",24,0xff72e2cf),-1,px(52));
  root.addView(text("连接同一局域网，扫描 Mac 上的配对码   ·   Scan the code on your Mac",16,-1),-1,px(40));
  preview=new SurfaceView(this);preview.getHolder().addCallback(this);
  root.addView(preview,new LinearLayout.LayoutParams(px(420),0,1));
  message=text("只扫描你信任的 Mac   ·   Only scan a Mac you trust",14,0xffbdd4e2);
  root.addView(message,-1,px(48));
  Button retry=new Button(this);retry.setText("开启相机  /  Scan again");retry.setOnClickListener(v->start());
  root.addView(retry,px(250),px(46));setContentView(root);
  if(checkSelfPermission(android.Manifest.permission.CAMERA)!=0)requestPermissions(new String[]{android.Manifest.permission.CAMERA},6);
 }
 public void onRequestPermissionsResult(int code,String[] p,int[] result){super.onRequestPermissionsResult(code,p,result);if(result.length>0&&result[0]==0)start();else message.setText("请在应用权限中允许相机 / Camera permission required");}
 protected void onResume(){super.onResume();resumed=true;start();}
 protected void onPause(){resumed=false;stop();super.onPause();}
 public void surfaceCreated(SurfaceHolder h){ready=true;start();}
 public void surfaceChanged(SurfaceHolder h,int f,int w,int y){}
 public void surfaceDestroyed(SurfaceHolder h){ready=false;stop();}
 void stop(){if(camera!=null){camera.setPreviewCallback(null);camera.release();camera=null;}}
 void start(){
  if(!ready||!resumed||busy.get()||camera!=null)return;
  if(checkSelfPermission(android.Manifest.permission.CAMERA)!=0){message.setText("请在应用权限中允许相机 / Camera permission required");return;}
  try{
   camera=Camera.open();
   Camera.Parameters p=camera.getParameters();
   if(p.getSupportedFocusModes().contains("continuous-picture"))p.setFocusMode("continuous-picture");
   Camera.Size best=null;
   for(Camera.Size s:p.getSupportedPreviewSizes())if(s.width<=1280&&(best==null||s.width>best.width))best=s;
   if(best!=null)p.setPreviewSize(best.width,best.height);
   p.setPreviewFormat(ImageFormat.NV21);camera.setParameters(p);
   Camera.CameraInfo info=new Camera.CameraInfo();
   for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,info);if(info.facing==Camera.CameraInfo.CAMERA_FACING_BACK)break;}
   camera.setDisplayOrientation((info.orientation+360-getWindowManager().getDefaultDisplay().getRotation()*90)%360);
   camera.setPreviewDisplay(preview.getHolder());camera.startPreview();
   message.setText("请将完整二维码放在画面中央 / Center the entire QR code");
   camera.setPreviewCallback((bytes,c)->{
    if(bytes==null||!busy.compareAndSet(false,true))return;
    Camera.Size size=c.getParameters().getPreviewSize();
    new Thread(()->scan(bytes,size.width,size.height)).start();
   });
  }catch(Exception e){stop();message.setText("无法开启后置相机 / Rear camera unavailable");}
 }
 void scan(byte[] bytes,int w,int h){
  String qr;
  try{
   LuminanceSource src=new PlanarYUVLuminanceSource(bytes,w,h,0,0,w,h,false);
   qr=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(src))).getText();
  }catch(Exception ignored){android.os.SystemClock.sleep(100);busy.set(false);return;}
  runOnUiThread(()->{stop();message.setText("正在验证 Mac… / Verifying Mac…");});
  try{
   String[] a=Pairing.redeem(qr);
   AtomicFile f=new AtomicFile(new File(getFilesDir(),"pair"));
   FileOutputStream out=f.startWrite();
   try{out.write((String.join("\n",a)+"\n").getBytes("UTF-8"));f.finishWrite(out);}
   catch(Exception e){f.failWrite(out);throw e;}
   getSharedPreferences("desk",0).edit().putInt("route5",0).putBoolean("enabled",true).remove("remote5").apply();
   runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){
    startActivity(new Intent(this,Desk.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));finish();
   }});
  }catch(Exception e){runOnUiThread(()->{busy.set(false);message.setText("配对失败，请检查网络并刷新二维码 / Check Wi-Fi and refresh the code");});}
 }
}
