import sys; sys.path.insert(0,'/private/tmp/claude-501/s/146904592453/scratchpad/qa2/tools')
from img import *
im=Img(sys.argv[1]); x0,x1,y0,y1=map(int,sys.argv[2:6])
blue=mag=yel=0
for y in range(y0,y1):
    for x in range(x0,x1):
        r,g,b=im.px(x,y)
        if b>r+25 and b>=g: blue+=1
        elif r>g+40 and b>g+40: mag+=1
        elif r>b+40 and g>b+40: yel+=1
print(sys.argv[1].split('/')[-1],'blue',blue,'magenta/pink',mag,'yellow',yel,'total',blue+mag+yel)
