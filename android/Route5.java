package org.openpaddisplay.client;

final class Route5 {
 static final int AUTO=0,LAN=1,REMOTE=2,USB=3,BT=4;
 static final String[] LABEL={"自动","局域网","跨网","USB","蓝牙"};
 final int type,port;
 final String host;
 final double ms,mbps;
 Route5(int type,String host,double ms,double mbps){
  this.type=type;this.host=host;this.ms=ms;this.mbps=mbps;
  port=type==USB?18665:type==REMOTE?18661:18661;
 }
 double cost(int quality){
  double target=new double[]{16,28,45}[quality]*1.2;
  return ms+Math.max(0,1-mbps/target)*130+(type==REMOTE?5:0)+(type==BT?200:0);
 }
 static Route5 choose(java.util.List<Route5> routes,int preferred,int quality){
  Route5 best=null;
  for(Route5 r:routes){
   if(preferred!=AUTO&&r.type!=preferred)continue;
   if(best==null||r.cost(quality)<best.cost(quality))best=r;
  }
  return best;
 }
 static boolean better(Route5 current,Route5 candidate,int quality){
  return current!=null&&candidate!=null&&current.type!=candidate.type&&
    candidate.cost(quality)+Math.max(8,current.cost(quality)*.25)<current.cost(quality);
 }
}
