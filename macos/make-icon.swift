import AppKit

let image = NSImage(size:NSSize(width:1024,height:1024),flipped:false) { _ in
    func rect(_ x:Int,_ y:Int,_ w:Int,_ h:Int,_ radius:Int,_ color:NSColor){
        color.setFill()
        NSBezierPath(roundedRect:NSRect(x:x,y:y,width:w,height:h),xRadius:CGFloat(radius),yRadius:CGFloat(radius)).fill()
    }
    let ink=NSColor(calibratedWhite:0.16,alpha:1)
    rect(72,72,880,880,195,NSColor(calibratedWhite:0.95,alpha:1))
    rect(343,191,338,604,55,ink)
    rect(359,759,102,57,15,NSColor(calibratedRed:0.96,green:0.42,blue:0.13,alpha:1))
    rect(502,749,135,25,11,.white)
    rect(408,338,208,208,104,NSColor(calibratedWhite:0.95,alpha:1))
    return true
}
let pixels=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1024,pixelsHigh:1024,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState()
NSGraphicsContext.current=NSGraphicsContext(bitmapImageRep:pixels)
image.draw(in:NSRect(x:0,y:0,width:1024,height:1024))
NSGraphicsContext.restoreGraphicsState()
try pixels.representation(using:.png,properties:[:])!.write(to:URL(fileURLWithPath:CommandLine.arguments[1]))
