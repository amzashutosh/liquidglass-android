import math,sys
sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa/tools')
from fit import step
S=10.0
def fit(data,x0,x1,k,z,lo,hi):
    best=None
    for i in range(int(lo*1000),int(hi*1000)):
        t0=i/1000
        e=sum((x0+(x1-x0)*step((t/1000-t0)/S,k,z)-x)**2 for t,x in data)
        if best is None or e<best[0]: best=(e,t0)
    e,t0=best
    print('  t0=%.3f rms=%.2f'%(t0,math.sqrt(e/len(data))))
    for t,x in data:
        m=x0+(x1-x0)*step((t/1000-t0)/S,k,z); print('   %4.0f ms  meas %.1f model %.1f'%((t/1000-t0)/S*1000,x,m))
def times(k,z):
    T=[i/10000 for i in range(1,20000)]
    t95=next(t for t in T if step(t,k,z)>=0.95)
    settle95=max(t for t in T if abs(step(t,k,z)-1)>0.05)
    pk=max(T,key=lambda t: step(t,k,z))
    return t95*1000, settle95*1000, (step(pk,k,z)-1)*100
print('press k500 z.6: 95%% first %.0f ms, settled within 5%% after %.0f ms, overshoot %.1f%%'%times(500,.6))
print('release k400 z.7: 95%% first %.0f ms, settled within 5%% after %.0f ms, overshoot %.1f%%'%times(400,.7))
print('bar return k700 z.7: 95%% first %.0f ms, settled 5%% %.0f, overshoot %.1f%%'%times(700,.7))
# bar return: within 1 dp of rest from 23 dp
T=[i/10000 for i in range(1,20000)]
print('bar return from 22dp: last |x|>1dp at %.0f ms; max overshoot past rest %.2f dp'%(max(t for t in T if abs(1-step(t,700,.7))*22>1)*1000, max((step(t,700,.7)-1)*22 for t in T)))
print('press width (px):'); fit([(2643,245),(2765,242.5),(3230,225),(3336,215),(4044,213),(4182,213.5),(4641,215),(4725,217),(4932,217)],259,215.25,500,.6,1.5,3.0)
print('release width (px):'); fit([(7682,236.5),(8102,237.5),(8306,252),(8695,254),(8786,260),(9047,261),(9622,261),(10363,260.5),(10936,259)],217,259,400,.7,6.0,8.0)
print('one-slot center (dp):'); fit([(12485,250.0),(12581,248.1),(12806,242.2),(13127,232.2),(13255,230.4),(13628,226.0),(13796,213.6),(14219,212.9),(14337,200.4),(14573,198.9),(15432,190.1),(15831,186.0),(15993,185.8),(16423,184.5),(16554,183.2),(17089,183.1),(17613,182.9),(18067,183.2),(18663,183.5),(19329,184.3)],253.5,184.5,100,.78,11.0,12.6)
