import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
im=Img(sys.argv[1]); y0,y1=int(sys.argv[2]),int(sys.argv[3])
for name,x0,x1 in [a.split(':')[0:1]+list(map(int,a.split(':')[1:])) for a in sys.argv[4:]]:
    best=0; bestat=None; widths=[]
    for y in range(y0,y1):
        prev=luma(im.px(x0,y))
        for x in range(x0+1,x1):
            l=luma(im.px(x,y)); d=abs(l-prev)
            if d>best: best=d; bestat=(x,y)
            prev=l
    print('%-22s x %d-%d  max |dLuma/px| = %.1f at %s'%(name,x0,x1,best,bestat))
