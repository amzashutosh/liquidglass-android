import struct, subprocess, os, hashlib
TMP='/private/tmp/claude-501/s/146904592453/scratchpad/qa/bmpcache'
os.makedirs(TMP, exist_ok=True)
class Img:
    def __init__(self, path):
        if not path.lower().endswith('.bmp'):
            h=hashlib.md5((path+str(os.path.getmtime(path))).encode()).hexdigest()[:10]
            bmp=os.path.join(TMP, os.path.basename(path)+'.'+h+'.bmp')
            if not os.path.exists(bmp):
                subprocess.run(['sips','-s','format','bmp',path,'--out',bmp],capture_output=True)
            path=bmp
        d=open(path,'rb').read(); self.d=d
        self.off=struct.unpack_from('<I',d,10)[0]
        w,h=struct.unpack_from('<ii',d,18); self.bpp=struct.unpack_from('<H',d,28)[0]
        self.w=w; self.h=abs(h); self.flip=h>0
        self.bp=self.bpp//8; self.rs=((w*self.bpp//8)+3)&~3
    def px(self,x,y):
        yy=(self.h-1-y) if self.flip else y
        i=self.off+yy*self.rs+x*self.bp; d=self.d
        return (d[i+2],d[i+1],d[i])
def luma(c): return 0.299*c[0]+0.587*c[1]+0.114*c[2]
def hexc(c): return '#%02X%02X%02X'%c
# CIEDE2000
import math
def _lab(c):
    def f(u):
        u/=255.0
        return u/12.92 if u<=0.04045 else ((u+0.055)/1.055)**2.4
    r,g,b=[f(v) for v in c]
    X=(0.4124*r+0.3576*g+0.1805*b)/0.95047; Y=(0.2126*r+0.7152*g+0.0722*b); Z=(0.0193*r+0.1192*g+0.9505*b)/1.08883
    def g2(t): return t**(1/3) if t>0.008856 else 7.787*t+16/116
    fx,fy,fz=g2(X),g2(Y),g2(Z)
    return (116*fy-16, 500*(fx-fy), 200*(fy-fz))
def de2000(c1,c2):
    L1,a1,b1=_lab(c1); L2,a2,b2=_lab(c2)
    C1=math.hypot(a1,b1); C2=math.hypot(a2,b2); Cb=(C1+C2)/2
    G=0.5*(1-math.sqrt(Cb**7/(Cb**7+25**7)))
    a1p=(1+G)*a1; a2p=(1+G)*a2
    C1p=math.hypot(a1p,b1); C2p=math.hypot(a2p,b2)
    h1p=math.degrees(math.atan2(b1,a1p))%360; h2p=math.degrees(math.atan2(b2,a2p))%360
    dLp=L2-L1; dCp=C2p-C1p
    dh=h2p-h1p
    if C1p*C2p==0: dh=0
    elif dh>180: dh-=360
    elif dh<-180: dh+=360
    dHp=2*math.sqrt(C1p*C2p)*math.sin(math.radians(dh/2))
    Lbp=(L1+L2)/2; Cbp=(C1p+C2p)/2
    if C1p*C2p==0: hbp=h1p+h2p
    elif abs(h1p-h2p)<=180: hbp=(h1p+h2p)/2
    elif h1p+h2p<360: hbp=(h1p+h2p+360)/2
    else: hbp=(h1p+h2p-360)/2
    T=1-0.17*math.cos(math.radians(hbp-30))+0.24*math.cos(math.radians(2*hbp))+0.32*math.cos(math.radians(3*hbp+6))-0.20*math.cos(math.radians(4*hbp-63))
    dth=30*math.exp(-((hbp-275)/25)**2)
    Rc=2*math.sqrt(Cbp**7/(Cbp**7+25**7))
    Sl=1+0.015*(Lbp-50)**2/math.sqrt(20+(Lbp-50)**2); Sc=1+0.045*Cbp; Sh=1+0.015*Cbp*T
    Rt=-math.sin(math.radians(2*dth))*Rc
    return math.sqrt((dLp/Sl)**2+(dCp/Sc)**2+(dHp/Sh)**2+Rt*(dCp/Sc)*(dHp/Sh))
def hx(s):
    s=s.lstrip('#'); return (int(s[0:2],16),int(s[2:4],16),int(s[4:6],16))
