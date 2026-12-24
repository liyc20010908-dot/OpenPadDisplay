import AppKit
let id=CGDirectDisplayID(CommandLine.arguments[1])!
func bounds()->CGRect?{
 guard let s=NSScreen.screens.first(where:{($0.deviceDescription[.init("NSScreenNumber")] as? NSNumber)?.uint32Value==id}),s.localizedName=="OpenPadDisplay",CGDisplayIsInMirrorSet(id)==0,CGDisplayIsMain(id)==0 else{return nil}
 return CGDisplayBounds(id)
}
if CommandLine.arguments.contains("--ask"){print(CGRequestPostEventAccess());exit(0)}
var held=false, last=CGPoint.zero
func send(_ type:CGEventType,_ p:CGPoint){
 let e=CGEvent(mouseEventSource:nil,mouseType:type,mouseCursorPosition:p,mouseButton:.left)
 e?.setIntegerValueField(.mouseEventClickState,value:1)
 e?.post(tap:.cghidEventTap)
}
func release(){if held{send(.leftMouseUp,last);held=false}}
while let line=readLine(){
 let a=line.split(separator:" ")
 guard let r=bounds(),CGPreflightPostEventAccess() else{release();print("blocked");fflush(stdout);continue}
 if a.count==3 || a.count==4,let x=Double(a[1]),let y=Double(a[2]),(0...1).contains(x),(0...1).contains(y){
 let p=CGPoint(x:r.minX+x*(r.width-1),y:r.minY+y*(r.height-1))
 switch a[0]{
 case "scroll":
  if a.count==4,let d=Int32(a[3]){
   let e=CGEvent(scrollWheelEvent2Source:nil,units:.pixel,wheelCount:1,wheel1:max(-200,min(200,d)),wheel2:0,wheel3:0)
   e?.location=p;e?.post(tap:.cghidEventTap)
  }
 case "down":release();send(.mouseMoved,p);send(.leftMouseDown,p);held=true;last=p
 case "move":if held{send(.leftMouseDragged,p);last=p}
 case "up":if held{last=p;release()}
 default:release()
 }
 }else{release()}
 print("ok");fflush(stdout)
}
release()
