import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
im=Img(sys.argv[1])
def mode(x0,x1,y0,y1,pred=lambda c:True):
    from collections import Counter
    c=Counter(im.px(x,y) for y in range(y0,y1) for x in range(x0,x1) if pred(im.px(x,y)))
    return c.most_common(1)[0][0]
bg=mode(30,90,300,360); print('background',hexc(bg),'dE vs #F2F2F2 %.2f'%de2000(bg,hx('F2F2F2')))
top=im.px(540,1128); bot=im.px(540,1297); print('bar fill top',hexc(top),'dE vs F5F5F5 %.2f'%de2000(top,hx('F5F5F5')),'| bottom',hexc(bot),'dE vs FCFCFC %.2f'%de2000(bot,hx('FCFCFC')))
ic=mode(425,475,1170,1220,lambda c:luma(c)<90); print('unselected icon',hexc(ic),'dE vs 3C3C3C %.2f'%de2000(ic,hx('3C3C3C')))
lb=mode(420,480,1245,1270,lambda c:luma(c)<125); print('label',hexc(lb),'dE vs 6B6B6B %.2f'%de2000(lb,hx('6B6B6B')))
sel=mode(240,298,1166,1218,lambda c:c[0]>170 and c[1]<110); print('selected icon (under released lens)',hexc(sel),'dE vs E5383B %.2f'%de2000(sel,hx('E5383B')))
# rim
print('rim luma col 540:',[int(luma(im.px(540,y))) for y in range(1120,1130)],' bottom:',[int(luma(im.px(540,y))) for y in range(1296,1306)])
# shadow
bgl=luma(im.px(540,1800)); 
print('bg luma far below',bgl,'; below bar:',[(y-1302,int(luma(im.px(540,y)))) for y in (1304,1306,1310,1320,1340,1380,1420,1460,1500,1520,1540,1560,1600)])
d=[y for y in range(1304,1800) if bgl-luma(im.px(540,y))>=1.0]; print('darkening at +1.5px: %.1f %%'%((bgl-luma(im.px(540,1304)))/bgl*100),'; last row >=1 luma darker than bg: +%.0f dp'%((max(d)-1302.5)/2.625))
