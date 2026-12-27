# 打包：把一处场景的零件拼进一张图集，写出 webp 和一份坐标表
import numpy as np,sys,json,os
from PIL import Image
from sheet import load
OUT=sys.argv[1]
def rgba(f):
    im=(load(f+'.pam')*255+.5).astype(np.uint8);a=im[...,3]
    # 透明处填上邻近的值，缩小时不渗黑
    import cv2
    m=(a<8).astype(np.uint8)
    if m.any() and not m.all():
        s=cv2.resize(im,(max(1,im.shape[1]//4),max(1,im.shape[0]//4)),interpolation=cv2.INTER_AREA)
        w=s[...,3:4].astype(np.float32)/255;c=s[...,:3].astype(np.float32)*w
        for _ in range(5):
            c=cv2.blur(c,(9,9));w=cv2.blur(w,(9,9)).reshape(w.shape[0],w.shape[1],1)
        c=cv2.resize(c/np.maximum(w,1e-4),(im.shape[1],im.shape[0]));im=im.copy();im[...,:3][m>0]=np.clip(c,0,255)[m>0]
    return im
def crop(im):
    a=im[...,3]>3;ys=np.where(a.any(1))[0];xs=np.where(a.any(0))[0];return im[ys[0]:ys[-1]+1,xs[0]:xs[-1]+1],xs[0],ys[0]
def save(im,name,q=88):
    p=f'{OUT}/{name}.webp';Image.fromarray(im,'RGBA').save(p,quality=q,method=6,exact=True,alpha_quality=92);return os.path.getsize(p)
def atlas(name,items,W=2048):
    # items: (文件, 缩放, 落脚行离底边多少像素)；按高矮一排排摆
    ims=[]
    for f,s,foot in items:
        im=rgba(f);H=im.shape[0]
        if s!=1: im=np.asarray(Image.fromarray(im,'RGBA').resize((round(im.shape[1]*s),round(im.shape[0]*s)),Image.LANCZOS));foot*=s;H=im.shape[0]
        fw=im.shape[1];c,x0,y0=crop(im);ims.append((f,c,fw/2-x0,(H-foot)-y0))
    ims.sort(key=lambda t:-t[1].shape[0]);x=y=rh=0;pos=[];P=4
    for f,c,ax,ay in ims:
        h,w=c.shape[:2]
        if x+w+P*2>W:x=0;y+=rh;rh=0
        pos.append((f,x+P,y+P,w,h,ax,ay));x+=w+P*2;rh=max(rh,h+P*2)
    Hh=(y+rh+63)//64*64;o=np.zeros((Hh,W,4),np.uint8)
    for (f,x,y,w,h,ax,ay),(_,c,_,_) in zip(pos,ims):
        e=np.pad(c,((P,P),(P,P),(0,0)),'edge');e[:P,:,3]=0;e[-P:,:,3]=0;e[:,:P,3]=0;e[:,-P:,3]=0
        o[y-P:y+h+P,x-P:x+w+P]=e
    print(name,W,Hh,save(o,name)//1024,'KB');return [(p[0].replace('k_','').upper(),)+tuple(round(float(v),1) for v in p[1:]) for p in pos]
