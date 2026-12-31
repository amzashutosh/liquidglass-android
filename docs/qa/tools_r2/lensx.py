import sys,os; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
# frames cropped at y0=1050. Lens position: find where rows 68-70 (screen 1118-1120, above bar top) are bright (lens overflow) 
d=sys.argv[1]
for f in sorted(os.listdir(d)):
    if not f.endswith('.png'): continue
    im=Img(d+'/'+f); xs=[x for x in range(60,1040) if sum(luma(im.px(x,y)) for y in (67,68,69))/3>244]
    print(f, (min(xs),max(xs),'cx %.1f w %d'%((min(xs)+max(xs))/2,max(xs)-min(xs))) if xs else None)
