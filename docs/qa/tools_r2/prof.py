import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
D=2.625
def row(im,y,x0,x1,thr=3):
    out=[];prev=luma(im.px(x0,y))
    for x in range(x0+1,x1):
        l=luma(im.px(x,y))
        if abs(l-prev)>thr: out.append((x,int(prev),int(l)))
        prev=l
    return out
def col(im,x,y0,y1,thr=3):
    out=[];prev=luma(im.px(x,y0))
    for y in range(y0+1,y1):
        l=luma(im.px(x,y))
        if abs(l-prev)>thr: out.append((y,int(prev),int(l)))
        prev=l
    return out
if __name__=='__main__':
    im=Img(sys.argv[1]); mode=sys.argv[2]; a,b,c=map(int,sys.argv[3:6]); thr=float(sys.argv[6]) if len(sys.argv)>6 else 3
    print(row(im,a,b,c,thr) if mode=='row' else col(im,a,b,c,thr))
