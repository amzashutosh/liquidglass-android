import sys,re
s=sys.stdin.read()
for m in re.finditer(r'<node [^>]*>',s):
    n=m.group(0); g=lambda k: (re.search(k+r'="([^"]*)"',n) or [None,''])[1]
    if g('content-desc') or g('text') or g('focused')=='true':
        print('  %-10s text=%-12s class=%s clickable=%s focusable=%s focused=%s selected=%s %s'%(g('content-desc'),g('text')[:12],g('class').split('.')[-1],g('clickable'),g('focusable'),g('focused'),g('selected'),g('bounds')))
