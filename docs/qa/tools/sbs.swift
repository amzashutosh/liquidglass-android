import AppKit
// usage: sbs <out.png> <panelW> <label> <path> <x> <y> <w> <h> [<label> <path> x y w h]...
// crops (x,y,w,h in source pixels, top-left origin) scaled to panelW wide, placed side by side, caption on top.
let a = CommandLine.arguments
let out = a[1]; let pw = CGFloat(Double(a[2])!)
var panels: [(String, NSImage, CGRect)] = []
var i = 3
while i + 5 < a.count {
  let im = NSImage(contentsOfFile: a[i+1])!
  let r = CGRect(x: Double(a[i+2])!, y: Double(a[i+3])!, width: Double(a[i+4])!, height: Double(a[i+5])!)
  panels.append((a[i], im, r)); i += 6
}
let cap: CGFloat = 34
let ph = panels.map { pw * $0.2.height / $0.2.width }.max()!
let W = Int(pw) * panels.count + 8 * (panels.count - 1); let H = Int(ph + cap)
let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: W, pixelsHigh: H, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
NSGraphicsContext.saveGraphicsState()
let ctx = NSGraphicsContext(bitmapImageRep: rep)!
NSGraphicsContext.current = ctx
ctx.imageInterpolation = .high
NSColor.white.setFill(); NSRect(x: 0, y: 0, width: W, height: H).fill()
for (k, p) in panels.enumerated() {
  let im = p.1; let r = p.2
  let px = im.representations[0].pixelsWide, pyh = im.representations[0].pixelsHigh
  let sx = im.size.width / CGFloat(px), sy = im.size.height / CGFloat(pyh)
  let src = NSRect(x: r.minX * sx, y: (CGFloat(pyh) - r.maxY) * sy, width: r.width * sx, height: r.height * sy)
  let h = pw * r.height / r.width
  let x0 = CGFloat(k) * (pw + 8)
  im.draw(in: NSRect(x: x0, y: ph - h, width: pw, height: h), from: src, operation: .copy, fraction: 1)
  (p.0 as NSString).draw(at: NSPoint(x: x0 + 6, y: ph + 7), withAttributes: [.font: NSFont.boldSystemFont(ofSize: 18), .foregroundColor: NSColor.black])
}
NSGraphicsContext.restoreGraphicsState()
try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: out))
print("wrote", out, W, H)
