import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
# which tab is tinted red + where the lens centre is (row scan of lens outline not needed): count red px per slot
im=Img(sys.argv[1]); cy=int(sys.argv[2]) if len(sys.argv)>2 else 1212; rtl=len(sys.argv)>3
names=['Home','New','Radio','Library']
cx=[268,449,630,811]
if rtl: names=names[::-1]
res=[]
for n,c in zip(names,cx):
    k=0
    for y in range(cy-50,cy+12,2):
        for x in range(c-34,c+34,2):
            p=im.px(x,y)
            if p[0]>170 and p[1]<140 and p[2]<140: k+=1
    res.append((n,k))
print(' '.join('%s=%d'%r for r in res),'=> selected:',max(res,key=lambda r:r[1])[0] if max(r[1] for r in res)>20 else 'none')
