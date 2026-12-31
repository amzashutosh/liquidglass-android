import AVFoundation
import AppKit
// usage: vframes <video> <outdir> <cropY> <cropH>   -> writes every decoded frame (cropped rows) as PNG named by PTS (ms)
let a = CommandLine.arguments
let asset = AVURLAsset(url: URL(fileURLWithPath: a[1])); let out = a[2]
let cy = Int(a[3])!, ch = Int(a[4])!
let track = asset.tracks(withMediaType: .video).first!
let reader = try! AVAssetReader(asset: asset)
let o = AVAssetReaderTrackOutput(track: track, outputSettings: [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA])
reader.add(o); reader.startReading()
var n = 0
let ctx = CIContext()
while let sb = o.copyNextSampleBuffer() {
  guard let pb = CMSampleBufferGetImageBuffer(sb) else { continue }
  let pts = CMTimeGetSeconds(CMSampleBufferGetPresentationTimeStamp(sb))
  let ci = CIImage(cvPixelBuffer: pb)
  let h = CVPixelBufferGetHeight(pb), w = CVPixelBufferGetWidth(pb)
  let rect = CGRect(x: 0, y: h - cy - ch, width: w, height: ch)
  let cg = ctx.createCGImage(ci, from: rect)!
  let rep = NSBitmapImageRep(cgImage: cg)
  try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: String(format: "%@/p_%06d.png", out, Int(pts*1000))))
  n += 1
}
print("frames", n, "size", track.naturalSize)
