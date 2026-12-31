import sys,os; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
d=sys.argv[1]
for f in sorted(os.listdir(d)):
    if not f.endswith('.png'): continue
    im=Img(d+'/'+f)
    # outermost right silhouette on centre row (crop row 162): scan from right for first px brighter than 244
    x=1060
    while x>700 and luma(im.px(x,162))<244: x-=1
    # lens top overflow extent rows 58-60 (pressed lens overflows 18px: rows 55..72) and 68-70 (released)
    top=[xx for xx in range(600,1060) if sum(luma(im.px(xx,y)) for y in (68,69,70))/3 - sum(luma(im.px(xx,y)) for y in (40,41,42))/3 > 8]
    top2=[xx for xx in range(600,1060) if sum(luma(im.px(xx,y)) for y in (58,59,60))/3 - sum(luma(im.px(xx,y)) for y in (40,41,42))/3 > 8]
    print(f,'outer right edge',x,'| overflow@1119',(min(top),max(top)) if top else None,'| overflow@1109',(min(top2),max(top2)) if top2 else None)
