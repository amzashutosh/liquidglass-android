import sys,os; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
d=sys.argv[1]
for f in sorted(os.listdir(d)):
    if not f.endswith('.png'): continue
    im=Img(d+'/'+f)
    bg=luma(im.px(600,20)); bar=luma(im.px(700,100)); 
    lens_top=sum(luma(im.px(268,y)) for y in (68,69,70))/3   # rows 1118-1120: bright only if lens overflows bar top
    ref_top=sum(luma(im.px(600,y)) for y in (68,69,70))/3    # same rows where there is no lens
    red=sum(1 for y in range(110,170,2) for x in range(236,300,2) if (lambda p: p[0]>170 and p[1]<140 and p[2]<140)(im.px(x,y)))
    grey=sum(1 for y in range(110,170,2) for x in range(236,300,2) if luma(im.px(x,y))<120)
    print(f,'bg %.0f bar %.0f | lensTopRows@Home %.0f vs noLens %.0f | home red px %d dark px %d'%(bg,bar,lens_top,ref_top,red,grey))
