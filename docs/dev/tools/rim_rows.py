# R/B 50%-crossing offset (dp) on horizontal rows across the right rim band of a circular lens.
# usage: python3 rim_rows.py <screenshot.png> <lensCx px> <lensCy px> <radius px> [px_per_dp=2.625]
# Uses docs/qa/tools/img.py. Only rows within +-25 px of cy give radial (= horizontal) offsets.
import sys, math
sys.path.insert(0, __file__.rsplit('/docs/', 1)[0] + '/docs/qa/tools')
from img import Img
im = Img(sys.argv[1]); cx, cy, R = map(float, sys.argv[2:5]); k = float(sys.argv[5]) if len(sys.argv) > 5 else 2.625
def crossings(ch, y, x0, x1):
    vals = [im.px(x, y)[ch] for x in range(x0, x1)]
    lo, hi = min(vals), max(vals)
    if hi - lo < 60: return []
    mid = (lo + hi) / 2; out = []
    for i in range(1, len(vals)):
        a, b = vals[i-1], vals[i]
        if (a - mid) * (b - mid) < 0: out.append(x0 + i - 1 + (mid - a) / (b - a))
    return out
for y in range(int(cy - 40), int(cy + 20), 2):
    half = math.sqrt(max(0, R*R - (y - cy)**2))
    x1 = int(cx + half - 2.5*k); x0 = int(cx + half - 8*k)
    r = crossings(0, y, x0, x1); b = crossings(2, y, x0, x1)
    pairs = [round(abs(min(b, key=lambda q: abs(q - rr)) - rr) / k, 2) for rr in r] if b else []
    if pairs: print(y, 'sep dp', pairs)
