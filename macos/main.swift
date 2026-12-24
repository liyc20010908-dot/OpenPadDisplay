import AppKit
import CoreImage
import IOBluetooth

func qr(_ value:String) -> NSImage? {
 guard let filter=CIFilter(name:"CIQRCodeGenerator") else{return nil}
 filter.setValue(Data(value.utf8),forKey:"inputMessage")
 filter.setValue("M",forKey:"inputCorrectionLevel")
 guard let output=filter.outputImage else{return nil}
 let scaled=output.transformed(by:CGAffineTransform(scaleX:8,y:8))
 guard let raw=CIContext().createCGImage(scaled,from:scaled.extent) else{return nil}
 let size=NSSize(width:raw.width+80,height:raw.height+80)
 let image=NSImage(size:size)
 image.lockFocus()
 NSColor.white.setFill()
 NSRect(origin:.zero,size:size).fill()
 NSGraphicsContext.current?.imageInterpolation = .none
 NSGraphicsContext.current?.cgContext.draw(raw,in:CGRect(x:40,y:40,width:raw.width,height:raw.height))
 image.unlockFocus()
 return image
}
// Headless round-trip test. Input is provided over a pipe, never as an argument.
if CommandLine.arguments.contains("--qr-test"){
 guard let line=readLine(),let img=qr(line),let data=img.tiffRepresentation,let bitmap=NSBitmapImageRep(data:data),let png=bitmap.representation(using:.png,properties:[:]) else{exit(1)}
 FileHandle.standardOutput.write(png);exit(0)
}
func addresses()->[String] {
 var ptr:UnsafeMutablePointer<ifaddrs>?
 guard getifaddrs(&ptr)==0,let start=ptr else{return []}
 defer{freeifaddrs(ptr)}
 var rows=[String]()
 for p in sequence(first:start,next:{$0.pointee.ifa_next}){
  guard let sa=p.pointee.ifa_addr,sa.pointee.sa_family==AF_INET else{continue}
  var bytes=[CChar](repeating:0,count:Int(NI_MAXHOST))
  guard getnameinfo(sa,socklen_t(sa.pointee.sa_len),&bytes,socklen_t(bytes.count),nil,0,NI_NUMERICHOST)==0 else{continue}
  let ip=String(cString:bytes),a=ip.split(separator:".").compactMap{Int($0)}
  if a.count==4 && (a[0]==10 || (a[0]==192 && a[1]==168) || (a[0]==172 && (16...31).contains(a[1])) || (a[0]==100 && (64...127).contains(a[1]))) {
   rows.append(String(cString:p.pointee.ifa_name)+"   "+ip)
  }
 }
 return rows.sorted()
}
class App:NSObject,NSApplicationDelegate,NSWindowDelegate{
 let item=NSStatusBar.system.statusItem(withLength:NSStatusItem.variableLength)
 let window=NSWindow(contentRect:NSMakeRect(0,0,440,612),styleMask:[.titled,.closable,.miniaturizable],backing:.buffered,defer:false)
 let process=Process(),input=Pipe(),output=Pipe()
 let status=NSTextField(labelWithString:"正在启动…")
 let hint=NSTextField(labelWithString:"")
 let routes=NSPopUpButton()
 let code=NSImageView()
 let touch=NSButton(checkboxWithTitle:"允许平板触控副屏",target:nil,action:nil)
 let bluetooth=NSButton(title:"启用蓝牙备用",target:nil,action:nil)
 var expiry:Timer?
 var ready=false
 func label(_ text:String,_ y:CGFloat,_ size:CGFloat,_ bold:Bool=false)->NSTextField{
  let v=NSTextField(labelWithString:text)
  v.font=NSFont.systemFont(ofSize:size,weight:bold ? .semibold:.regular)
  v.textColor=bold ? .labelColor:.secondaryLabelColor
  put(v,24,y,392,24);return v
 }
 func put(_ v:NSView,_ x:CGFloat,_ y:CGFloat,_ w:CGFloat,_ h:CGFloat){
  v.frame=NSMakeRect(x,y,w,h);window.contentView!.addSubview(v)
 }
 func button(_ title:String,_ action:Selector,_ x:CGFloat,_ y:CGFloat,_ w:CGFloat){
  let b=NSButton(title:title,target:self,action:action);put(b,x,y,w,32)
 }
 func send(_ s:String){if process.isRunning{try? input.fileHandleForWriting.write(contentsOf:Data((s+"\n").utf8))}}
 func applicationDidFinishLaunching(_ n:Notification){
  signal(SIGPIPE,SIG_IGN)
  item.button?.image=NSImage(systemSymbolName:"rectangle.on.rectangle",accessibilityDescription:"OpenPadDisplay")
  let menu=NSMenu()
  for (title,action) in [("OpenPadDisplay 6.0",#selector(show)),("撤销全部配对",#selector(revoke)),("退出并停止副屏",#selector(quit))] {
   let it=menu.addItem(withTitle:title,action:action,keyEquivalent:"");it.target=self
  }
  item.menu=menu
  window.title="OpenPadDisplay";window.isReleasedWhenClosed=false;window.delegate=self
  window.sharingType = .none;window.center()
  _=label("OpenPadDisplay   /   6.0",568,21,true)
  put(status,24,539,390,23);status.textColor = .systemTeal
  put(routes,22,502,250,30);routes.target=self;routes.action=#selector(change)
  button("刷新配对码",#selector(refresh),278,500,140)
  code.imageScaling = .scaleProportionallyUpOrDown
  put(code,95,238,250,250)
  hint.alignment = .center;hint.font=NSFont.systemFont(ofSize:12)
  put(hint,6,207,428,24)
  _=label("平板连接同一局域网，打开 OpenPadDisplay 扫码。",176,13)
  _=label("二维码一次有效。只与自己的设备配对。",153,13)
  put(touch,24,113,221,30);touch.target=self;touch.action=#selector(toggle)
  bluetooth.target=self;bluetooth.action=#selector(enableRadio);put(bluetooth,258,112,160,33)
  button("屏幕录制权限",#selector(permission),18,70,129)
  button("撤销全部配对",#selector(revoke),151,70,133)
  button("退出副屏",#selector(quit),292,70,126)
  _=label("关闭窗口后可通过菜单栏重新打开。退出会断开连接。",30,12)
  process.executableURL=Bundle.main.executableURL!.deletingLastPathComponent().appendingPathComponent("Host")
  process.standardInput=input;process.standardOutput=output
  process.terminationHandler={ [weak self] _ in DispatchQueue.main.async{
   self?.ready=false;self?.clear();self?.status.stringValue="服务已停止，请检查端口或是否重复启动"
  }}
  show()
  do{try process.run()}catch{status.stringValue="无法启动服务";return}
  DispatchQueue.global().async{
   var pending=Data()
   while true{
    let chunk=self.output.fileHandleForReading.availableData
    if chunk.isEmpty{break};pending.append(chunk)
    while let i=pending.firstIndex(of:10){
     let text=String(decoding:pending[..<i],as:UTF8.self)
     pending.removeSubrange(...i)
     DispatchQueue.main.async{self.event(text)}
    }
   }
  }
 }
 func event(_ s:String){
  let a=s.split(separator:" ")
  switch a.first{
  case "READY":ready=true;status.stringValue="等待连接   ·   仅观看";refresh()
  case "QR":
   guard window.isVisible,a.count==3,let ip=routes.titleOfSelectedItem?.split(separator:" ").last else{return}
   code.image=qr("OPD6|"+String(ip)+"|"+a[1]+"|"+a[2])
   hint.stringValue="120 秒内扫码   ·   Scan to pair"
   expiry?.invalidate();expiry=Timer.scheduledTimer(withTimeInterval:120,repeats:false){[weak self]_ in self?.clear()}
  case "PAIRED":clear();status.stringValue="已配对，等待平板连接"
  case "CONNECTED":status.stringValue="已连接   ·   "+String(a.last ?? "")+"   ·   2560 × 1600".replacingOccurrences(of:"2560 × 1600",with:a.last=="BT" ? "1280 × 800":"2560 × 1600")
  case "IDLE":status.stringValue="等待连接"
  case "REVOKED":clear();status.stringValue="已撤销全部配对"
  case "CAPTURE_ERROR":hint.stringValue="无法采集屏幕，请检查录屏权限并重启应用"
  case "DISCOVERY_ERROR":status.stringValue="自动发现不可用，请检查 UDP 18662"
  default:break
  }
 }
 func clear(){
  expiry?.invalidate();code.image=nil;hint.stringValue="点「刷新配对码」添加设备";send("hide")
 }
 @objc func show(){NSApp.activate(ignoringOtherApps:true);window.makeKeyAndOrderFront(nil);if ready{refresh()}}
 func windowWillClose(_ n:Notification){clear()}
 @objc func refresh(){
  let old=routes.titleOfSelectedItem
  routes.removeAllItems();routes.addItems(withTitles:addresses())
  if let old=old{routes.selectItem(withTitle:old)}
  change()
 }
 @objc func change(){clear();if routes.numberOfItems>0{send("pair")}else{hint.stringValue="未找到私有 IPv4 地址，请连接 Wi-Fi 后刷新"}}
 @objc func permission(){
  if CGPreflightScreenCaptureAccess(){hint.stringValue="已允许屏幕录制";return}
  _=CGRequestScreenCaptureAccess()
  if let url=URL(string:"x-apple.systempreferences:com.apple.preference.security?Privacy_ScreenCapture"){NSWorkspace.shared.open(url)}
 }
 @objc func toggle(){
  if touch.state == .on && !CGPreflightPostEventAccess(){
   _=CGRequestPostEventAccess();touch.state = .off;hint.stringValue="授权辅助功能后，请再次勾选"
  }
  send(touch.state == .on ? "touch":"view")
  status.stringValue=touch.state == .on ? "允许触控副屏":"仅观看"
 }
 @objc func enableRadio(){
  guard let addr=IOBluetoothHostController.default()?.addressAsString()?.replacingOccurrences(of:"-",with:":").uppercased(),addr.count==17 else{hint.stringValue="蓝牙地址不可用，请检查蓝牙权限";return}
  send("radio "+addr);bluetooth.isEnabled=false;refresh();status.stringValue="蓝牙备用已请求，请完成系统配对并重新扫码"
 }
 @objc func revoke(){
  let alert=NSAlert();alert.messageText="断开所有平板并撤销配对？";alert.informativeText="下次连接需要重新扫码。"
  alert.addButton(withTitle:"取消");alert.addButton(withTitle:"撤销")
  if alert.runModal() == .alertSecondButtonReturn{send("revoke")}
 }
 @objc func quit(){NSApp.terminate(nil)}
 func applicationWillTerminate(_ n:Notification){try? input.fileHandleForWriting.close();if process.isRunning{process.waitUntilExit()}}
}
let app=NSApplication.shared
let delegate=App()
app.delegate=delegate
app.setActivationPolicy(.accessory)
app.run()
