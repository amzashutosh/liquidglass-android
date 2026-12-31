import math
def step(t,k=100.0,z=0.78):
    if t<=0: return 0.0
    w=math.sqrt(k); wd=w*math.sqrt(1-z*z)
    return 1-math.exp(-z*w*t)*(math.cos(wd*t)+z/math.sqrt(1-z*z)*math.sin(wd*t))
def vel(t,k=100.0,z=0.78):
    h=1e-5; return (step(t+h,k,z)-step(t-h,k,z))/(2*h)
data=[(2426,68.4),(2649,76.8),(2772,101.7),(3223,145.3),(3372,163.6),(3845,175.0),(3994,206.4),(4418,214.1),(4760,230.0),(4913,234.2),(5313,244.9),(5681,251.1),(5793,252.6),(6231,255.8),(6497,257.2),(6633,257.3),(7053,257.4),(7329,257.0),(7604,256.9),(7799,256.2),(8227,255.8),(8672,255.1),(8819,254.9),(9161,254.3),(9368,253.9),(9723,253.9),(10108,253.4)]
x0,x1=46.5,253.5; S=10.0
best=None
for t0 in [i/1000 for i in range(1500,2600)]:
    err=sum((x0+(x1-x0)*step((t/1000-t0)/S)-x)**2 for t,x in data)
    if best is None or err<best[0]: best=(err,t0)
err,t0=best
print('best t0 %.3f  rms %.2f dp'%(t0, math.sqrt(err/len(data))))
for t,x in data:
    m=x0+(x1-x0)*step((t/1000-t0)/S)
    print('t_unscaled=%4.0f ms  meas %.1f  model %.1f  resid %+.1f'%((t/1000-t0)/S*1000, x, m, x-m))
# spec timings
T=[i/10000 for i in range(1,15000)]
t95=next(t for t in T if step(t)>=0.95); 
band=max(t for t in T if abs(step(t)-1)>0.02)
pk=max(T,key=step)
print('model: 95%% at %.0f ms; last outside 2%% band %.0f ms; overshoot %.2f%% (%.2f dp of 207) at %.0f ms'%(t95*1000,band*1000,(step(pk)-1)*100,(step(pk)-1)*207,pk*1000))
vp=max(vel(t) for t in T); print('peak velocity 207dp: %.0f dp/s ; 69dp: %.0f dp/s'%(vp*207, vp*69))
print('one-slot overshoot dp: %.2f'%((step(pk)-1)*69))
# velocity stretch at peak
s=math.tanh(vp*207/1200); print('stretch scaleX at peak 207: %.3f; 69dp: %.3f'%(1+0.18*s, 1+0.18*math.tanh(vp*69/1200)))
