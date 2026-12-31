import sys, math
import os; sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'qa', 'tools'))
from img import Img
path=sys.argv[1]; cx=float(sys.argv[2]); cy=float(sys.argv[3]); R=float(sys.argv[4])
a0=float(sys.argv[5]) if len(sys.argv)>5 else -80; a1=float(sys.argv[6]) if len(sys.argv)>6 else 80
im=Img(path)
def samp(x,y,ch):
    x0=int(math.floor(x)); y0=int(math.floor(y)); fx=x-x0; fy=y-y0
    v=0
    for dx,dy,w in ((0,0,(1-fx)*(1-fy)),(1,0,fx*(1-fy)),(0,1,(1-fx)*fy),(1,1,fx*fy)):
        v+=im.px(x0+dx,y0+dy)[ch]*w
    return v
def cross(vals, rs):
    lo,hi=min(vals),max(vals)
    if hi-lo<45: return []
    mid=(lo+hi)/2; out=[]
    for i in range(1,len(vals)):
        a,b=vals[i-1],vals[i]
        if (a-mid)*(b-mid)<0: out.append(rs[i-1]+(mid-a)/(b-a)*(rs[i]-rs[i-1]))
    return out
best=[]
for ang in range(int(a0),int(a1)+1,3):
    t=math.radians(ang); rs=[R-14*2.625+k*0.25 for k in range(int(14*2.625*4)-6)]
    rv=[samp(cx+r*math.cos(t),cy+r*math.sin(t),0) for r in rs]
    bv=[samp(cx+r*math.cos(t),cy+r*math.sin(t),2) for r in rs]
    cr=cross(rv,rs); cb=cross(bv,rs)
    for r in cr:
        if not cb: continue
        b=min(cb,key=lambda q:abs(q-r))
        d=abs(b-r)/2.625; dist=(R-(r+b)/2)/2.625
        if d<6: best.append((ang,round(dist,2),round(d,2)))
for x in best: print(x)
rim=[x for x in best if x[1]<=5]
if rim: print('rim (<=5dp) separations: median', sorted(x[2] for x in rim)[len(rim)//2], 'max', max(x[2] for x in rim), 'n', len(rim))
