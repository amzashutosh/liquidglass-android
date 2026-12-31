import sys,math; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
import io,contextlib
with contextlib.redirect_stdout(io.StringIO()):
    from fit import step,vel
S=10.0; x0,x1=46.5,253.5; D=x1-x0
px=lambda p:(p-146.25)/2.625
# right-edge (diff extent max) during travel, top-overflow centre during settle
edge=[(3265,652),(3794,714),(4410,740),(4978,820),(5222,823),(5524,901),(5849,934)]
ctr=[(6404,812.5),(6624,818),(6709,818.5),(7055,821.5),(7152,821.5),(7404,821.5),(7943,820),(8044,820),(8509,818.5),(8620,816.5),(9037,816.5),(9176,813.5),(9532,813.5),(10079,812.5),(10263,812.5),(10494,811.5),(10734,810.5),(11150,810.5),(11862,810.5)]
off=px(810.5)-x1   # systematic px offset of this detector at rest
def X(t): return x0+D*step(t)
def R(t): 
    v=abs(vel(t))*D
    return X(t)+49*(1+0.18*math.tanh(v/1200))
best=None
for i in range(1500,3200):
    t0=i/1000
    e=sum((R((t/1000-t0)/S)-px(p))**2 for t,p in edge)+sum((X((t/1000-t0)/S)-(px(p)-off))**2 for t,p in ctr)
    if best is None or e<best[0]: best=(e,t0)
e,t0=best; n=len(edge)+len(ctr)
print('t0=%.3f s  rms=%.2f dp (n=%d)'%(t0,math.sqrt(e/n),n))
for t,p in edge: tt=(t/1000-t0)/S; print(' travel  t=%4.0f ms  right edge meas %.1f dp  model %.1f  resid %+.1f'%(tt*1000,px(p),R(tt),px(p)-R(tt)))
for t,p in ctr: tt=(t/1000-t0)/S; print(' settle  t=%4.0f ms  centre meas %.1f dp  model %.1f  resid %+.1f'%(tt*1000,px(p)-off,X(tt),px(p)-off-X(tt)))
pk=max(p for _,p in ctr); print('peak overshoot measured: %.1f dp = %.2f %% of travel'%((pk-810.5)/2.625,(pk-810.5)/2.625/D*100))
band=[(t/1000-t0)/S*1000 for t,p in ctr if abs((p-810.5)/2.625)>0.02*D]; print('frames outside 2%% band (>%.1f dp) at unscaled ms:'%(0.02*D),[round(b) for b in band])
