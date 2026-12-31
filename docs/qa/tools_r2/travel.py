import sys,os; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
d=sys.argv[1]; x0=int(sys.argv[2]); x1=int(sys.argv[3]); thr=float(sys.argv[4]) if len(sys.argv)>4 else 6
fs=sorted(f for f in os.listdir(d) if f.endswith('.png'))
ref=Img(d+'/'+fs[0])
rows=(150,162,174)
for f in fs:
    im=Img(d+'/'+f); xs=[]
    for x in range(x0,x1):
        dm=max(abs(luma(im.px(x,y))-luma(ref.px(x,y))) for y in rows)
        if dm>thr: xs.append(x)
    # top-overflow rows (screen 1118-1120 => crop 68-70): lens flat-top extent
    top=[x for x in range(60,1040) if sum(luma(im.px(x,y)) for y in (68,69,70))/3 - sum(luma(im.px(x,y)) for y in (58,59,60))/3 > 8]
    print(f, 'diff-extent', (min(xs),max(xs)) if xs else None, '| top-overflow', (min(top),max(top)) if top else None)
