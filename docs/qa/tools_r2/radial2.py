import sys, math; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
K=2.625
def samp(im,x,y):
    x0=int(math.floor(x)); y0=int(math.floor(y)); fx=x-x0; fy=y-y0
    v=[0,0,0]
    for dx,dy,w in ((0,0,(1-fx)*(1-fy)),(1,0,fx*(1-fy)),(0,1,(1-fx)*fy),(1,1,fx*fy)):
        p=im.px(x0+dx,y0+dy)
        for c in range(3): v[c]+=p[c]*w
    return v
def ray(im,cx,cy,ang,r0,r1,step=0.25):
    t=math.radians(ang); rs=[]; vs=[]
    r=r0
    while r<=r1:
        rs.append(r); vs.append(samp(im,cx+r*math.cos(t),cy+r*math.sin(t))); r+=step
    return rs,vs
def crossings(rs,vals,mid):
    out=[]
    for i in range(1,len(vals)):
        a,b=vals[i-1],vals[i]
        if (a-mid)*(b-mid)<0: out.append((rs[i-1]+(mid-a)/(b-a)*(rs[i]-rs[i-1]), 1 if b>a else -1))
    return out
if __name__=='__main__':
    im=Img(sys.argv[1]); cx,cy,R=map(float,sys.argv[2:5]); mode=sys.argv[5]
    if mode=='tint':
        # mean colour in band [R-5dp, R-1.5dp] per angle
        for ang in range(0,360,15):
            rs,vs=ray(im,cx,cy,ang,R-5*K,R-1.5*K,0.5)
            m=[sum(v[c] for v in vs)/len(vs) for c in range(3)]
            print('%3d  (%3.0f,%3.0f,%3.0f) chroma %3.0f'%(ang,m[0],m[1],m[2],max(m)-min(m)))
    else:
        a0,a1=float(sys.argv[6]),float(sys.argv[7]); depth=float(sys.argv[8]) if len(sys.argv)>8 else 14
        allsep=[]
        for ang in range(int(a0),int(a1)+1,2):
            rs,vs=ray(im,cx,cy,ang,R-depth*K,R-1.0*K)
            ch=[[v[c] for v in vs] for c in range(3)]
            lo=min(min(c) for c in ch); hi=max(max(c) for c in ch)
            if hi-lo<60: continue
            mid=(lo+hi)/2
            cr=crossings(rs,ch[0],mid); cg=crossings(rs,ch[1],mid); cb=crossings(rs,ch[2],mid)
            line=[]
            for r,d in cr:
                same=[b for b,db in cb if db==d]
                if not same: continue
                b=min(same,key=lambda q:abs(q-r)); sep=abs(b-r)/K
                if sep<8:
                    line.append('rb %.2fdp @%.1fdp-in'%(sep,(R-(r+b)/2)/K)); allsep.append((sep,(R-(r+b)/2)/K,ang))
            if line: print(ang,' | '.join(line))
        if allsep:
            s=sorted(x[0] for x in allsep); print('n',len(s),'median %.2f min %.2f max %.2f'%(s[len(s)//2],s[0],s[-1]))
            rim=sorted(x[0] for x in allsep if x[1]<=6)
            if rim: print('within 6dp of rim: n',len(rim),'median %.2f min %.2f max %.2f'%(rim[len(rim)//2],rim[0],rim[-1]))
