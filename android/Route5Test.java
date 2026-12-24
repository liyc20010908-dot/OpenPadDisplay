package org.openpaddisplay.client;
import java.util.Arrays;
class Route5Test {
 public static void main(String[] args){
  Route5 lan=new Route5(1,"lan",7,65),remote=new Route5(2,"remote",39,80),usb=new Route5(3,"usb",2,320),bt=new Route5(4,"",0,0),weak=new Route5(1,"slow",10,18);
  java.util.List<Route5> all=Arrays.asList(lan,usb,remote,bt);
  assert Route5.choose(all,0,2)==usb;
  for(Route5 route:all)assert Route5.choose(all,route.type,2)==route;
  assert Route5.choose(Arrays.asList(lan,bt),2,2)==null;
  assert Route5.choose(Arrays.asList(lan,bt),0,2)==lan;
  assert Route5.choose(Arrays.asList(weak,remote,bt),0,2)==remote;
  assert Route5.choose(Arrays.asList(weak,remote,bt),0,0)==weak;
  assert Route5.choose(Arrays.asList(bt),0,0)==bt;
  assert !Route5.better(lan,usb,2);
  assert Route5.better(weak,remote,2);
  System.out.println("12 route checks passed");
 }
}
