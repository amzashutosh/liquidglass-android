import sys,os; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa/tools')
from lens import *
def vext(im,x,ytop=82,ybot=262):
    # crop coords: bar top ~82.5, bottom ~262.5. find lens top: scan up from ytop-1 while bright (>=244)
    y=ytop-1
    while y>0 and luma(im.px(x,y))>=243: y-=1
    top=y+1
    y=ybot+2
    # skip outer line of bar bottom
    while y<im.h-1 and luma(im.px(x,y))>=240: y+=1
    bot=y-1
    return top,bot
if __name__=='__main__':
    d=sys.argv[1]; xc=int(sys.argv[2])
    for f in sorted(os.listdir(d)):
        im=Img(d+'/'+f)
        e=[round(x,1) for x in lens_edges(im,172)]
        t,b=vext(im,xc-30)
        t2,b2=vext(im,xc+30)
        print(f, e, 'top/bot@-30', t,b, '@+30',t2,b2)
