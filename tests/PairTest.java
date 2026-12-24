package org.openpaddisplay.client;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.util.Arrays;
import javax.net.ssl.*;
import com.google.zxing.*;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.common.HybridBinarizer;
public class PairTest {
 static void reject(String code)throws Exception{
  try{Pairing.redeem(code);throw new AssertionError("Unexpected pairing");}
  catch(IOException expected){}
 }
 public static void main(String[] args)throws Exception{
  BufferedImage photo=ImageIO.read(System.in);
  int w=photo.getWidth(),h=photo.getHeight();
  LuminanceSource src=new RGBLuminanceSource(w,h,photo.getRGB(0,0,w,h,null,0,w));
  String code=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(src))).getText();
  String[] parts=code.split("[|]");
  reject(code.replace(parts[2],"0".repeat(64)));
  reject(code.replace(parts[3],"0".repeat(64)));
  String[] peer=Pairing.redeem(code);
  reject(code);
  try(SSLSocket s=(SSLSocket)Pairing.pinned(peer[2]).getSocketFactory().createSocket(peer[0],18661)){
   s.setSoTimeout(5000);
   s.getOutputStream().write((peer[1]+" test5\n").getBytes("US-ASCII"));
   DataInputStream input=new DataInputStream(s.getInputStream());
   if(input.readInt()!=0x56354f4b)throw new AssertionError("Probe");
   s.getOutputStream().write('?');input.readFully(new byte[131072]);
  }
  System.out.println(String.join(" ",Arrays.copyOf(peer,3)));
 }
}
