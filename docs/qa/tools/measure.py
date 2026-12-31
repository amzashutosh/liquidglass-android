import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa/tools')
from img import *
D=2.625
def edges_row(im,y,x0,x1,thr):
    # return list of x where |luma diff| > thr between consecutive pixels
    out=[]; prev=luma(im.px(x0,y))
    for x in range(x0+1,x1):
        l=luma(im.px(x,y))
        if abs(l-prev)>thr: out.append((x,int(prev),int(l)))
        prev=l
    return out
def edges_col(im,x,y0,y1,thr):
    out=[]; prev=luma(im.px(x,y0))
    for y in range(y0+1,y1):
        l=luma(im.px(x,y))
        if abs(l-prev)>thr: out.append((y,int(prev),int(l)))
        prev=l
    return out
def dark_extent(im,x0,x1,y0,y1,pred):
    xs=[];ys=[]
    for y in range(y0,y1):
        for x in range(x0,x1):
            if pred(im.px(x,y)): xs.append(x); ys.append(y)
    if not xs: return None
    return min(xs),max(xs),min(ys),max(ys)
