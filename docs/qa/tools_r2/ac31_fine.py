import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
import io,contextlib
with contextlib.redirect_stdout(io.StringIO()):
    from fit import step
W=300.0
spec1=[(0.50,0.16),(0.55,0.319),(0.60,0.402),(0.65,0.572),(0.70,0.630),(0.75,0.670),(0.80,0.797),(0.85,0.790),(0.90,0.830),(0.95,0.8335)]
spec2=[(2.00,0.855),(2.05,0.797),(2.10,0.569),(2.15,0.533),(2.20,0.391),(2.25,0.326),(2.30,0.264),(2.35,0.188),(2.40,0.178),(2.45,0.174),(2.50,0.141)]
def seg(spec,tl,xs,xe): return [abs((xs if t<tl else xs+(xe-xs)*step(t-tl))/W-c) for t,c in spec]
b1=min((max(seg(spec1,0.44+i/1000,38.9,253.5)),0.44+i/1000) for i in range(90))
b2=min((max(seg(spec2,1.95+i/1000,261.1,46.5)),1.95+i/1000) for i in range(90))
print('seg1 best effective start %.3f s -> max %.3f W ; seg2 best %.3f s -> max %.3f W'%(b1[1],b1[0],b2[1],b2[0]))
a=seg(spec1,b1[1],38.9,253.5)+seg(spec2,b2[1],261.1,46.5); print('combined at best starts: mean %.4f max %.4f'%(sum(a)/len(a),max(a)))
for lag in (0,0.008,0.017,0.033):
    a=seg(spec1,0.48+lag,38.9,253.5)+seg(spec2,2.00+lag,261.1,46.5)
    print('script as shipped + lag %.3f: mean %.4f max %.4f  n>0.07=%d'%(lag,sum(a)/len(a),max(a),sum(x>0.07 for x in a)))
