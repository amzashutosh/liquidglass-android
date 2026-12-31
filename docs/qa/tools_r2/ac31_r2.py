import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
import io,contextlib
with contextlib.redirect_stdout(io.StringIO()):
    from fit import step
W=300.0
spec1=[(0.50,0.16),(0.55,0.319),(0.60,0.402),(0.65,0.572),(0.70,0.630),(0.75,0.670),(0.80,0.797),(0.85,0.790),(0.90,0.830),(0.95,0.8335)]
spec2=[(2.00,0.855),(2.05,0.797),(2.10,0.569),(2.15,0.533),(2.20,0.391),(2.25,0.326),(2.30,0.264),(2.35,0.188),(2.40,0.178),(2.45,0.174),(2.50,0.141)]
def model(t,tl,xs,xe,lag):
    if t<tl+lag: return xs
    return xs+(xe-xs)*step(t-tl-lag)
# start positions: overdrag 75dp -> stretch s, lens offset 0.35*s
import math
print('lag_s  mean|err|  max|err|  n>0.07  verdict(mean<=0.035 & max<=0.07)')
for lag in (-0.017,0.0,0.0083,0.017,0.033,0.050):
    errs=[]
    for t,c in spec1: errs.append((t,model(t,0.48,38.9,253.5,lag)/W-c))
    for t,c in spec2: errs.append((t,model(t,2.00,261.1,46.5,lag)/W-c))
    a=[abs(e) for _,e in errs]; mean=sum(a)/len(a); mx=max(a)
    print('%+.4f  %.4f  %.4f  %d  %s   worst at %.2fs'%(lag,mean,mx,sum(x>0.07 for x in a),'PASS' if mean<=0.035 and mx<=0.07 else 'FAIL',errs[a.index(mx)][0]))
    if lag==0.0: print('   per-sample:',' '.join('%.2f:%+.3f'%e for e in errs))
