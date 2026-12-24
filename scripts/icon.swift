import AppKit
for base in [16,32,128,256,512] {
 for scale in 1...2 {
  let n=base*scale
  let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:n,pixelsHigh:n,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
  NSGraphicsContext.current=NSGraphicsContext(bitmapImageRep:rep)
  NSGraphicsContext.current!.cgContext.scaleBy(x:CGFloat(n)/100,y:CGFloat(n)/100)
  let ink=NSColor(red:0.055,green:0.12,blue:0.21,alpha:1)
  let mint=NSColor(red:0.4,green:0.93,blue:0.81,alpha:1)
  func box(_ x:Int,_ y:Int,_ w:Int,_ h:Int,_ r:CGFloat,_ color:NSColor,_ width:CGFloat){
   let p=NSBezierPath(roundedRect:NSRect(x:x,y:y,width:w,height:h),xRadius:r,yRadius:r)
   ink.setFill();p.fill();color.setStroke();p.lineWidth=width;p.stroke()
  }
  box(6,6,88,88,19,ink,0.4);box(21,39,47,32,4,mint,4)
  mint.setFill();NSRect(x:42,y:29,width:4,height:9).fill();NSRect(x:32,y:27,width:22,height:4).fill()
  box(55,27,23,31,3,.white,4)
  NSGraphicsContext.current=nil
  let name="icon_\(base)x\(base)"+(scale==2 ? "@2x":"")+".png"
  try rep.representation(using:.png,properties:[:])!.write(to:URL(fileURLWithPath:CommandLine.arguments[1]+"/"+name))
 }
}
