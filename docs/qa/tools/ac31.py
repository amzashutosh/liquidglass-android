import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa/tools')
import io,contextlib
with contextlib.redirect_stdout(io.StringIO()):
    from fit import step
W=300.0
spec1=[(0.50,0.16),(0.55,0.319),(0.60,0.402),(0.65,0.572),(0.70,0.630),(0.75,0.670),(0.80,0.797),(0.85,0.790),(0.90,0.830),(0.95,0.8335)]
spec2=[(2.00,0.855),(2.05,0.797),(2.10,0.569),(2.15,0.533),(2.20,0.391),(2.25,0.326),(2.30,0.264),(2.35,0.188),(2.40,0.178),(2.45,0.174),(2.50,0.141)]
def model(t,tl,xs,xe,lag):
    if t<tl+lag: return xs
    return xs+(xe-xs)*step(t-tl-lag)
for lag in (0.0,0.017,0.033):
    out=[];mx=0;n=0;fails=0
    for t,c in spec1:
        m=model(t,0.48,38.9,253.5,lag)/W; d=m-c; mx=max(mx,abs(d)); n+=1; fails+=abs(d)>0.03; out.append('%.2f:%+.3f'%(t,d))
    for t,c in spec2:
        m=model(t,2.00,261.1,46.5,lag)/W; d=m-c; mx=max(mx,abs(d)); n+=1; fails+=abs(d)>0.03; out.append('%.2f:%+.3f'%(t,d))
    print('lag %.3f s: max |err| %.3f W, samples outside ±0.03 W: %d/%d'%(lag,mx,fails,n)); print('  ',' '.join(out))
