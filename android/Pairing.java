package org.openpaddisplay.client;

import java.io.*;
import java.net.*;
import java.security.*;
import java.security.cert.*;
import java.util.Base64;
import javax.net.ssl.*;

final class Pairing {
 static String hex(byte[] b) {
  StringBuilder s=new StringBuilder();
  for(byte x:b)s.append(String.format(java.util.Locale.ROOT,"%02x",x & 255));
  return s.toString();
 }
 static SSLContext pinned(String pin) throws Exception {
  SSLContext ctx=SSLContext.getInstance("TLS");
  ctx.init(null,new TrustManager[]{new X509TrustManager(){
   public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
   public void checkClientTrusted(X509Certificate[] chain,String type)throws CertificateException{throw new CertificateException();}
   public void checkServerTrusted(X509Certificate[] chain,String type)throws CertificateException{
    try{
     chain[0].checkValidity();
     if(!hex(MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded())).equals(pin))
      throw new CertificateException("Wrong Mac");
    }catch(GeneralSecurityException|RuntimeException e){throw new CertificateException(e);}
   }
  }},null);
  return ctx;
 }
 // QR content never goes to a browser, clipboard or web service.
 static String[] redeem(String text) throws Exception {
  String[] a=text.trim().split("[|]",-1);
  if(a.length!=4||!a[0].equals("OPD6")||!a[1].matches("[0-9.]{7,15}")||
    !a[2].matches("[a-f0-9]{64}")||!a[3].matches("[a-f0-9]{64}"))throw new IOException("Invalid QR");
  InetAddress ip=InetAddress.getByName(a[1]);
  if(!ip.isSiteLocalAddress()&&!ip.isLoopbackAddress()&&
    !(ip.getAddress()[0]==100&&(ip.getAddress()[1]&192)==64))throw new IOException("Private IP required");
  try(SSLSocket s=(SSLSocket)pinned(a[2]).getSocketFactory().createSocket()){
   s.connect(new InetSocketAddress(ip,18661),4000);
   s.setSoTimeout(5000);s.startHandshake();
   s.getOutputStream().write(("PAIR6 "+a[3]+"\n").getBytes("US-ASCII"));
   BufferedReader r=new BufferedReader(new InputStreamReader(s.getInputStream(),"US-ASCII"));
   String line=r.readLine();
   if(line==null||!line.matches("OK [0-9a-f]{64} ([A-F0-9]{2}(:[A-F0-9]{2}){5})?"))throw new IOException("Expired");
   String[] fields=line.split(" ",-1);
   return new String[]{ip.getHostAddress(),fields[1],a[2],fields[2]};
  }
 }
}
