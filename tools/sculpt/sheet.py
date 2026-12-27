import numpy as np,sys
from PIL import Image
def load(f):
    b=open(f,'rb').read();h=b.index(b'ENDHDR\n')+7;t=b[:h].decode().split();w=int(t[2]);hh=int(t[4]);return np.frombuffer(b[h:],np.uint8).reshape(hh,w,4).astype(np.float32)/255
def col(h):return np.array([int(h[i:i+2],16)/255 for i in (0,2,4)],np.float32)
PAL=dict(day=('4f5a78','ffdcae','2f5f5a','dfe58c','a9cbe0'),dusk=('5a4a78','ffb79a','4a4a78','ffd0b8','e8b6c0'),night=('0f2438','4fb8b0','0c3a3c','7ff0c0','0d2030'),ice=('4a6a98','ffe6d8','8fb0dc','ffffff','b8d0ec'))
def shade(im,p='day',amb=1.0,key=.78):
    s0,l0,s1,l1=[col(c) for c in PAL[p][:4]];k,g,m,a=[im[...,i:i+1] for i in range(4)]
    return np.clip((s0*g*amb+l0*k*key)*(1-m)+(s1*g*amb+l1*k*key)*m,0,1),a
if __name__=='__main__':
    names=sys.argv[3:];W=1600;x=y=rh=0;pal=sys.argv[2]
    o=np.zeros((4200,W,3),np.float32)+col(PAL[pal][4])
    for n in names:
        im=load(n+'.pam');s=min(1,1600/im.shape[1]*1.0)
        if im.shape[1]>1024: s=.78
        else: s=.72
        t=Image.fromarray((im*255).astype(np.uint8),'RGBA').resize((int(im.shape[1]*s),int(im.shape[0]*s)),Image.LANCZOS);im=np.asarray(t).astype(np.float32)/255
        c,a=shade(im,pal);h,w=c.shape[:2]
        if x+w>W:x=0;y+=rh+6;rh=0
        w=min(w,W-x);o[y:y+h,x:x+w]=o[y:y+h,x:x+w]*(1-a[:,:w])+c[:,:w]*a[:,:w];x+=w+6;rh=max(rh,h)
    Image.fromarray((o[:y+rh]*255).astype(np.uint8)).save(sys.argv[1])
