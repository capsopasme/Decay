"""玄鸢风筝的画面：从背上看的一只鸢，墨青打底、暗金勾羽、翎尖一抹朱。写出 kite.png 和竹骨走向 kite.json"""
import numpy as np, cv2, json, math, os
H=os.path.dirname(os.path.abspath(__file__)); W,HH=1720,1320; S=2; w,h=W*S,HH*S; asp=w/h
img=np.zeros((h,w,3),np.float32); al=np.zeros((h,w),np.float32); rng=np.random.default_rng(3)
K=0.84
P=lambda x,y:(int((x*K*0.5+0.5)*w),int((0.5-(y*K-0.03)*asp*0.5)*h))         # x、y 同一把尺子，-1..1 是横向满幅
ns=cv2.resize(rng.random((h//160+2,w//160+2)).astype(np.float32),(w,h),interpolation=cv2.INTER_CUBIC); fine=cv2.GaussianBlur(rng.random((h,w)).astype(np.float32),(0,0),1.3)
GOLD=(0.80,0.60,0.26); INK=(0.015,0.018,0.045)
def cr(p,n=14,close=True):
    p=np.array(p,float); N=len(p); o=[]
    for i in range(N if close else N-1):
        g=lambda k:p[(i+k)%N] if close else p[min(max(i+k,0),N-1)]
        for t in np.linspace(0,1,n,endpoint=False): o.append(0.5*(2*g(0)+(g(1)-g(-1))*t+(2*g(-1)-5*g(0)+4*g(1)-g(2))*t*t+(3*g(0)-g(-1)-3*g(1)+g(2))*t**3))
    return np.array(o)
def shape(pts,col,line=INK,lw=5,shadow=0.0):
    global img,al
    q=np.array([P(x,y) for x,y in pts],np.int32); a=np.maximum(q.min(0)-26,0); b=q.max(0)+26; x0,y0=a; x1,y1=min(b[0],w),min(b[1],h); m=np.zeros((y1-y0,x1-x0),np.uint8); cv2.fillPoly(m,[q-a],255,cv2.LINE_AA); m=m.astype(np.float32)/255
    if shadow: s=cv2.GaussianBlur(np.roll(m,(10,-6),(0,1)),(0,0),12)*shadow*(al[y0:y1,x0:x1]>0.5); img[y0:y1,x0:x1]*=(1-s)[...,None]
    X,Y=np.meshgrid(np.arange(x0,x1),np.arange(y0,y1)); c=col((X/w*2-1)/K,((0.5-Y/h)*2/asp+0.03)/K); img[y0:y1,x0:x1]=img[y0:y1,x0:x1]*(1-m[...,None])+c*m[...,None]; al[y0:y1,x0:x1]=np.maximum(al[y0:y1,x0:x1],m)
    cv2.polylines(img,[q],True,line,lw,cv2.LINE_AA)
def feather(x,y,a,L,wd,c0,c1,tip,gold=0.8,red=0.0,shadow=0.55,s=1,point=0.55):
    ca,sa=math.cos(a),math.sin(a); prof=[(0,0.30),(0.12,0.62),(0.40,0.95),(0.72,1.0),(0.90,0.72),(1.0,0.0)]; q=[(u*L,wd*v*(1.12 if v else 1)) for u,v in prof]+[(u*L*(0.985),-wd*v*0.80) for u,v in prof[::-1][1:]]; pts=cr([(s*(x+ca*u-sa*v),y+sa*u+ca*v) for u,v in q])
    def col(X,Y):
        dx,dy=s*X-x,Y-y; u=(dx*ca+dy*sa)/L; v=(-dx*sa+dy*ca)/wd; t=np.clip(u,0,1); k=np.clip(t*1.1-0.05,0,1)[...,None]; c=np.array(c0,np.float32)*(1-k)+np.array(c1,np.float32)*k; barb=0.5+0.5*np.sin((u*L*330)+np.abs(v)*7); c=c*(0.90+0.16*barb[...,None]*np.clip(np.abs(v),0,1)[...,None]); c=c*(1.12-0.30*np.clip(v*0.5+0.5,0,1))[...,None]
        r=np.clip((t-0.70)/0.26,0,1)[...,None]*red; c=c*(1-r)+np.array(tip,np.float32)*r; return c
    shape(pts,col,INK,5,shadow); e=np.array([P(s*(x+ca*u*L-sa*v*wd),y+sa*u*L+ca*v*wd) for u,v in ((0.06,0),(0.5,0.04),(0.93,0.0))],np.int32); cv2.polylines(img,[e],False,tuple(g*gold for g in GOLD),5,cv2.LINE_AA)
    if gold>0.5: q=np.array([P(s*(x+ca*u*L-sa*v*wd),y+sa*u*L+ca*v*wd) for u,v in ((0.45,0.80),(0.72,0.84),(0.88,0.58),(0.955,0.04),(0.88,-0.44),(0.72,-0.66),(0.45,-0.62))],np.int32); cv2.polylines(img,[q],False,tuple(g*gold*0.9 for g in GOLD),3,cv2.LINE_AA)
RED=(0.74,0.13,0.09); D0,D1=(0.035,0.045,0.10),(0.13,0.16,0.33); V1=(0.24,0.20,0.46)
for i in range(7):                                  # 尾羽：扇开
    k=i-3; a=-math.pi/2+k*0.135; feather(0.012*k,-0.20,a,0.44+0.05*abs(k),0.040,D0,V1,RED,0.85,0.9,0.5)
for s in (-1,1):
    sh=np.array((0.045,0.20)); el=np.array((0.24,0.36)); wr=np.array((0.52,0.44)); tp=np.array((0.80,0.30))
    shape(cr([sh+(0,0.03),el+(0,0.02),wr+(0.02,0.0),tp,tp-(0.12,0.10),wr-(0.06,0.17),el-(0.0,0.22),(0.05,-0.02)]*np.array((s,1))),lambda X,Y:np.ones(X.shape+(3,),np.float32)*np.array(D0,np.float32),INK,4)
    for i in range(10):                             # 初级飞羽：从腕到梢一根根甩出去
        t=i/9; p=wr*(1-t)+tp*t+np.array((0,0.03*math.sin(math.pi*t))); a=math.radians(-86+62*t**1.05); feather(p[0]-0.02,p[1]-0.02,a,0.40-0.10*abs(t-0.45)-0.06*t,0.040,D0,V1,RED,0.95,1.0,0.6,s)
    for i in range(10):                             # 次级飞羽
        t=i/9; p=wr*(1-t)+np.array((0.075,0.20))*t; a=math.radians(-86-12*t); feather(p[0],p[1]-0.03,a,0.345-0.05*t,0.036,D0,D1,RED,0.85,0.55,0.6,s)
    path=lambda t:cr([sh,el,wr,tp],40,False)[min(119,int(t*119.9))]
    for row,(n,L,wd,off,c1) in enumerate(((17,0.150,0.030,0.055,D1),(19,0.100,0.026,0.020,(0.17,0.19,0.40)),(21,0.066,0.022,-0.008,(0.22,0.23,0.46)))):
        for i in range(n): t=1-i/(n-1); p=path(t*0.97); a=math.radians(-96+52*max(0,t-0.35)/0.65); feather(p[0],p[1]-off+0.02,a,L*(1-0.25*t),wd,D0,c1,RED,0.7-0.1*row,0.0,0.45,s)
    lead=cr([sh,el,wr,tp,(0.905,0.215)],30,False); 
    for i in range(len(lead)-1): u=i/len(lead); cv2.line(img,P(s*lead[i][0],lead[i][1]+0.012),P(s*lead[i+1][0],lead[i+1][1]+0.012),INK,int(46*(1-0.72*u))+6,cv2.LINE_AA); cv2.line(al,P(s*lead[i][0],lead[i][1]+0.012),P(s*lead[i+1][0],lead[i+1][1]+0.012),1.0,int(46*(1-0.72*u))+6,cv2.LINE_AA)
    for i in range(len(lead)-1): u=i/len(lead); cv2.line(img,P(s*lead[i][0],lead[i][1]+0.016),P(s*lead[i+1][0],lead[i+1][1]+0.016),RED,int(17*(1-0.6*u))+3,cv2.LINE_AA)
def bodycol(X,Y):
    k=np.clip(1-np.abs(X)/0.085,0,1)[...,None]; return np.array(D0,np.float32)*(1-k)+np.array((0.13,0.15,0.32),np.float32)*k
shape(cr([(0,0.44),(0.045,0.38),(0.074,0.22),(0.068,0.02),(0.040,-0.18),(0,-0.30),(-0.040,-0.18),(-0.068,0.02),(-0.074,0.22),(-0.045,0.38)]),bodycol,INK,7,0.6)
for r in range(12):                                 # 背上的鳞羽
    y=0.33-0.045*r; half=0.062*math.sin(math.pi*min(1,(r+3.0)/13.5)); n=5 if r%2 else 4
    for i in range(n): x=(i-(n-1)/2)*half*2/max(1,n)*1.05; q=cr([(x-half/n*1.05,y+0.012),(x,y-0.030),(x+half/n*1.05,y+0.012)],10,False); cv2.polylines(img,[np.array([P(*p) for p in q],np.int32)],False,tuple(g*0.72 for g in GOLD),4,cv2.LINE_AA)
shape(cr([(0,0.625),(0.017,0.590),(0.036,0.560),(0.052,0.510),(0.050,0.450),(0.030,0.395),(0,0.375),(-0.030,0.395),(-0.050,0.450),(-0.052,0.510),(-0.036,0.560),(-0.017,0.590)]),bodycol,INK,7,0.6)
shape(cr([(0,0.650),(0.014,0.606),(0.020,0.575),(0,0.560),(-0.020,0.575),(-0.014,0.606)]),lambda X,Y:np.array((0.86,0.60,0.20),np.float32)*(0.75+0.4*np.clip((0.02-np.abs(X))/0.02,0,1))[...,None],INK,5)
for s in (-1,1):                                    # 眼：斜斜一线金红
    q=cr([(s*0.022,0.548),(s*0.038,0.528),(s*0.043,0.498),(s*0.030,0.515)],8); cv2.fillPoly(img,[np.array([P(*p) for p in q],np.int32)],(0.96,0.42,0.12),cv2.LINE_AA)
    for k in range(3): q=cr([(s*(0.012+0.010*k),0.500-0.012*k),(s*(0.018+0.009*k),0.455-0.012*k),(s*0.010,0.415-0.010*k)],8,False); cv2.polylines(img,[np.array([P(*p) for p in q],np.int32)],False,tuple(g*0.7 for g in GOLD),4,cv2.LINE_AA)
img*=(0.92+0.12*fine)[...,None]; img*=(0.86+0.22*ns)[...,None]
out=np.dstack([np.clip(img,0,1)[...,::-1],np.clip(al,0,1)]); out=cv2.resize(out,(W,HH),interpolation=cv2.INTER_AREA); cv2.imwrite(H+'/kite.png',(out*255).astype(np.uint8))
k=asp*K; json.dump([[(0,0.60*k),(0,0.1*k),(0,-0.56*k)],[(-0.88*K,0.22*k),(-0.52*K,0.44*k),(-0.24*K,0.36*k),(0,0.24*k),(0.24*K,0.36*k),(0.52*K,0.44*k),(0.88*K,0.22*k)]],open(H+'/kite.json','w'))
