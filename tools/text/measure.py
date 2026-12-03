from PIL import ImageFont
P='/usr/share/fonts/truetype/google-fonts/ofl/roboto/Roboto[wdth,wght].ttf'
_c={}
def font(size,w):
    k=(size,w)
    if k not in _c:
        f=ImageFont.truetype(P,int(size*10)); f.set_variation_by_axes([100,w]); _c[k]=f
    return _c[k]
def width(s,size,w=500): return font(size,w).getlength(s)/10
def wrap(s,size,w,maxw):
    out=[];line=''
    for word in s.split(' '):
        t=word if not line else line+' '+word
        if not line or width(t,size,w)<=maxw: line=t
        else: out.append(line); line=word
    if line: out.append(line)
    return out
