import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
def bbox(im,x0,x1,y0,y1,pred):
    xs=[];ys=[]
    for y in range(y0,y1):
        for x in range(x0,x1):
            if pred(im.px(x,y)): xs.append(x);ys.append(y)
    return (min(xs),max(xs),min(ys),max(ys)) if xs else None
red=lambda c: c[0]>170 and c[1]<140 and c[2]<140 and c[0]-c[1]>70
dark=lambda c: luma(c)<150 and abs(c[0]-c[2])<40
if __name__=='__main__':
    im=Img(sys.argv[1]); x0,x1,y0,y1=map(int,sys.argv[2:6]); p=red if sys.argv[6]=='red' else dark
    b=bbox(im,x0,x1,y0,y1,p); print(sys.argv[1].split('/')[-1],sys.argv[6],b,'w px',b[1]-b[0]+1,'h px',b[3]-b[2]+1,'w dp %.1f'%((b[1]-b[0]+1)/2.625),'cx %.1f'%((b[0]+b[1])/2))
