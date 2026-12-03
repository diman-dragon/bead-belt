import re,sys
sys.path.insert(0,'.')
from measure import *
src=open('../../app/src/main/kotlin/dev/beadbelt/game/LessonText.kt',encoding='utf-8').read()
# lessons: pairs of (ru,en) from tr( "ru", "en") in body()
body=src[src.index('fun body'):src.index('fun ok(')]
pairs=re.findall(r'tr\(\s*"((?:[^"\\]|\\.)*)",\s*"((?:[^"\\]|\\.)*)"\)',body,re.S)
print('lesson bodies',len(pairs))
for ru,en in pairs:
    for lang,t in (('ru',ru),('en',en)):
        size=18
        lines=wrap(t,size,500,272)
        while len(lines)>11 and size>14: size-=1; lines=wrap(t,size,500,272)
        h=228+(1)*0+ (len(lines)-1)*size*1.38
        print(f'{lang} size {size} lines {len(lines)} cardH {h:.0f}  widest {max(width(l,size,500) for l in lines):.0f}')
# help
ss=open('../../app/src/main/kotlin/dev/beadbelt/game/Screens.kt',encoding='utf-8').read()
for name in ('rulesRu','rulesEn'):
    blk=ss[ss.index('private val '+name):]
    blk=blk[:blk.index('\n    )')]
    rules=re.findall(r'^\s+"(.*)",$',blk,re.M)
    room=626-24-118; size=17.0
    while True:
        lines=[wrap(r,size,500,262) for r in rules]; step=size*1.32
        used=sum(len(l) for l in lines)*step+(len(rules)-1)*8
        if used<=room or size<=13: break
        size-=0.5
    print(name,'size',size,'total lines',sum(len(l) for l in lines),'used',round(used),'room',room)
# shop titles/subs
tx=re.findall(r'tr\("([^"$]*)", "([^"$]*)"\)',ss)
