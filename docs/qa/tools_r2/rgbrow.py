import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
im=Img(sys.argv[1]); mode=sys.argv[2]; a,b,c=map(int,sys.argv[3:6])
for i in range(b,c):
    p=im.px(i,a) if mode=='row' else im.px(a,i)
    print(i,p)
