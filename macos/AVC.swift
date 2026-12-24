import Foundation
import ScreenCaptureKit
import VideoToolbox

let radio=CommandLine.arguments.contains("--radio")
let remote=CommandLine.arguments.contains("--remote")
func check(_ code:OSStatus,_ line:Int = #line) {
 if code != 0 { fputs("VideoToolbox line \(line) \(code)\n",stderr);exit(2) }
}
func output(_ sample:CMSampleBuffer, _ mode:Int,_ start:UInt64) {
 guard let desc=sample.formatDescription,let block=sample.dataBuffer else {exit(3)}
 var data=Data([UInt8(mode)])
 var elapsed=UInt32((DispatchTime.now().uptimeNanoseconds-start)/1000).bigEndian
 withUnsafeBytes(of:&elapsed){data.append(contentsOf:$0)}
 let prefix:[UInt8]=[0,0,0,1]
 let attachments=CMSampleBufferGetSampleAttachmentsArray(sample,createIfNecessary:false) as? [[CFString:Any]]
 if attachments?.first?[kCMSampleAttachmentKey_NotSync] as? Bool != true {
  for i in 0...1 {
   var ptr:UnsafePointer<UInt8>?
   var len=0
   check(CMVideoFormatDescriptionGetH264ParameterSetAtIndex(desc,parameterSetIndex:i,parameterSetPointerOut:&ptr,parameterSetSizeOut:&len,parameterSetCountOut:nil,nalUnitHeaderLengthOut:nil))
   data.append(contentsOf:prefix);data.append(ptr!,count:len)
  }
 }
 var pos=0
 let total=CMBlockBufferGetDataLength(block)
 while pos+4<=total {
  var n:UInt32=0
  check(CMBlockBufferCopyDataBytes(block,atOffset:pos,dataLength:4,destination:&n))
  let len=Int(n.bigEndian);pos+=4
  guard pos+len<=total else {exit(4)}
  data.append(contentsOf:prefix)
  let offset=data.count
  data.count+=len
  data.withUnsafeMutableBytes{ p in check(CMBlockBufferCopyDataBytes(block,atOffset:pos,dataLength:len,destination:p.baseAddress!+offset)) }
  pos+=len
 }
 var size=UInt32(data.count).bigEndian
 FileHandle.standardOutput.write(Data(bytes:&size,count:4))
 FileHandle.standardOutput.write(data)
}
final class Encoder:NSObject,SCStreamOutput,@unchecked Sendable {
 let queue=DispatchQueue(label:"video",qos:.userInteractive)
 var session:VTCompressionSession!
 var mode = -1
 var latest:CVPixelBuffer?
 var last:UInt64=0
 var inflight=0
 var dirty=false
 var forceNext=false
 var refine=0
 var still=false
 func staticDetail(_ active:Bool) {
  if active==still{return}
  still=active
  let rate=active ? 1600000:[320000,550000,850000][mode]
  check(VTSessionSetProperty(session,key:kVTCompressionPropertyKey_AverageBitRate,value:NSNumber(value:rate)))
 }
 var generation=0
 var nextDue:UInt64=0
 func update(_ im:CVPixelBuffer,_ key:Bool){
  latest=im
  if !radio && !remote {encode(im,key);return}
  if radio {staticDetail(false)}
  generation+=1;let g=generation
  forceNext=forceNext || key
  dirty=true;refine=0
  pump()
  queue.asyncAfter(deadline:.now()+0.35){[weak self] in
   guard let self=self,self.generation==g else{return}
   if radio {self.staticDetail(true);self.refine=8}
   else {self.forceNext=true;self.refine=1}
   self.pump()
  }
 }
 func pump(){
  // Queue only the newest captured image, never drop encoded reference frames.
  guard let im=latest,dirty || refine>0 else{return}
  if inflight>=(remote ? 7:4) {return}
  let now=DispatchTime.now().uptimeNanoseconds
  // Only pace idle refinements. Motion already follows ScreenCaptureKit.
  if !dirty && now+1500000<nextDue {
   let g=generation
   queue.asyncAfter(deadline:DispatchTime(uptimeNanoseconds:nextDue)){[weak self] in
    if self?.generation==g {self?.pump()}
   }
   return
  }
  if !dirty {
   refine-=1
   if refine==4 {forceNext=true}
  }
  nextDue=now+85000000
  dirty=false;inflight+=1
  encode(im,forceNext,true);forceNext=false
  if refine>0 {pump()}
 }
 func acknowledge(){
  inflight=max(0,inflight-1);pump()
 }
 func setup(){
  let spec=[kVTVideoEncoderSpecification_RequireHardwareAcceleratedVideoEncoder:true,kVTVideoEncoderSpecification_EnableLowLatencyRateControl:true] as CFDictionary
  check(VTCompressionSessionCreate(allocator:nil,width:radio ? 1280:2560,height:radio ? 800:1600,codecType:kCMVideoCodecType_H264,encoderSpecification:spec,imageBufferAttributes:nil,compressedDataAllocator:nil,outputCallback:nil,refcon:nil,compressionSessionOut:&session))
  let props:[CFString:Any]=[kVTCompressionPropertyKey_RealTime:true,kVTCompressionPropertyKey_AllowFrameReordering:false,kVTCompressionPropertyKey_ProfileLevel:kVTProfileLevel_H264_High_AutoLevel,kVTCompressionPropertyKey_ExpectedFrameRate:60,kVTCompressionPropertyKey_MaxKeyFrameInterval:radio ? 600:120]
  for (k,v) in props {let r=VTSessionSetProperty(session,key:k,value:v as CFTypeRef);if r != 0 {fputs("\(k) \(r)\n",stderr)}}
  if radio {
   let result=VTSessionSetProperty(session,key:kVTCompressionPropertyKey_DataRateLimits,value:[24000,0.26] as CFArray)
   fputs("BT limits \(result)\n",stderr)
  }
  select(Int(CommandLine.arguments[2])!)
  check(VTCompressionSessionPrepareToEncodeFrames(session))
  fputs("H264 hardware required, low latency enabled\n",stderr)
 }
 func select(_ m:Int){
  mode=m
  check(VTSessionSetProperty(session,key:kVTCompressionPropertyKey_AverageBitRate,value:NSNumber(value:(radio ? [320000,550000,850000] : [16000000,28000000,45000000])[m])))
  if let p=latest { update(p,true) }
 }
 func stream(_ stream:SCStream,didOutputSampleBuffer sample:CMSampleBuffer,of type:SCStreamOutputType){
  guard let p=sample.imageBuffer else{return}
  update(p,false)
 }
 func encode(_ p:CVPixelBuffer,_ force:Bool,_ flush:Bool=false){
  let now=DispatchTime.now().uptimeNanoseconds
  let key=force || last==0
  last=now
  // Refresh desktop text with a full keyframe once motion settles.
  if !radio && !flush {
   queue.asyncAfter(deadline:.now()+0.12){ [weak self] in
    guard let self=self,self.last==now,let latest=self.latest else{return}
    self.encode(latest,true,true)
   }
  }
  let options=key ? [kVTEncodeFrameOptionKey_ForceKeyFrame:true] as CFDictionary : nil
  let m=mode
  check(VTCompressionSessionEncodeFrame(session,imageBuffer:p,presentationTimeStamp:CMTime(value:Int64(now),timescale:1000000000),duration:CMTime(value:1,timescale:60),frameProperties:options,infoFlagsOut:nil){status,_,sample in
   check(status)
   if let sample=sample {output(sample,m,now)}
   else if radio || remote { self.queue.async {self.acknowledge()} }
  })
 }
}
@main struct Main {
 static func main() async throws {
 let content=try await SCShareableContent.current
 guard let target=content.displays.first(where:{$0.displayID==UInt32(CommandLine.arguments[1])}) else{return}
 let c=SCStreamConfiguration()
 c.queueDepth=3;c.width=radio ? 1280:2560;c.height=radio ? 800:1600;c.minimumFrameInterval=CMTime(value:1,timescale:120);c.showsCursor=true;c.pixelFormat=(radio || remote) ? kCVPixelFormatType_32BGRA : kCVPixelFormatType_420YpCbCr8BiPlanarVideoRange
 let stream=SCStream(filter:SCContentFilter(display:target,excludingWindows:[]),configuration:c,delegate:nil)
 let out=Encoder();out.setup()
 DispatchQueue.global().async {
  while let line=readLine(){
   if line=="ack" && (radio || remote) {out.queue.async{out.acknowledge()}}
   else if let m=Int(line),(0...2).contains(m){out.queue.async{out.select(m)}}
  }
 }
 try stream.addStreamOutput(out,type:.screen,sampleHandlerQueue:out.queue)
 try await stream.startCapture()
 defer { withExtendedLifetime((stream,out)) {} }
 while CGDisplayIsActive(target.displayID) != 0 {try await Task.sleep(nanoseconds:500000000)}
 }
}
