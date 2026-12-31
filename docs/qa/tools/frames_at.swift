import AVFoundation
import AppKit
// usage: frames_at <video> <outdir> <maxW> <t1> <t2> ...
let a = CommandLine.arguments
let asset = AVURLAsset(url: URL(fileURLWithPath: a[1])); let out = a[2]; let maxW = Double(a[3])!
let gen = AVAssetImageGenerator(asset: asset)
gen.appliesPreferredTrackTransform = true
gen.requestedTimeToleranceBefore = .zero; gen.requestedTimeToleranceAfter = .zero
gen.maximumSize = CGSize(width: maxW, height: maxW*2)
let track = asset.tracks(withMediaType: .video).first!
print("duration", CMTimeGetSeconds(asset.duration), "size", track.naturalSize, "fps", track.nominalFrameRate)
for ts in a.dropFirst(4) {
  let t = Double(ts)!
  var actual = CMTime.zero
  if let cg = try? gen.copyCGImage(at: CMTime(seconds: t, preferredTimescale: 6000), actualTime: &actual) {
    let rep = NSBitmapImageRep(cgImage: cg)
    try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: String(format: "%@/v_%.3f.png", out, t)))
    print(ts, "actual", CMTimeGetSeconds(actual), cg.width, cg.height)
  } else { print(ts, "fail") }
}
