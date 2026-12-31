import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa/tools')
from measure import *
def lens_edges(im, y, x0=100, x1=1000):
    # faint dark outline pixels: luma in (195,244) with both neighbors +-3 brighter than it by >=4, not near icons (dark)
    cands=[]
    L=[luma(im.px(x,y)) for x in range(im.w)]
    for x in range(max(3,x0),min(im.w-3,x1)):
        l=L[x]
        if 190<l<246 and L[x-3]-l>=4 and L[x+3]-l>=4 and min(L[x-6:x+7])>150:
            cands.append(x)
    # merge runs
    runs=[]
    for x in cands:
        if runs and x-runs[-1][-1]<=3: runs[-1].append(x)
        else: runs.append([x])
    return [sum(r)/len(r) for r in runs]
