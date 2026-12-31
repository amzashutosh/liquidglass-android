import sys, math; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
from radial2 import samp
im=Img(sys.argv[1]); cx,cy,R=map(float,sys.argv[2:5])
out=[]
for ang in range(0,360,30):
    t=math.radians(ang); best=0; 
    for k in range(-16,6):
        r=R+k*0.5; v=samp(im,cx+r*math.cos(t),cy+r*math.sin(t)); best=max(best,luma(v))
    inner=luma(samp(im,cx+(R-22*2.625/2)*math.cos(t),cy+(R-22*2.625/2)*math.sin(t)))
    out.append((ang,best))
    print('angle %3d (bearing %3d): rim peak luma %.0f'%(ang,(ang+90)%360,best))
