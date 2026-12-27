# 看零件：python3 look.py 出图.png 每行宽 配色 零件...，和手机上 LIMB 着色器同一套打光
import sys, numpy as np
from PIL import Image
from sheet import load
def c(*v): return np.array(v, np.float32)
PAL = {
 'iron': (c(.075,.065,.10), c(.36,.32,.40), c(.24,.13,.06), c(1.0,.74,.36), c(.16,.03,.05), c(.62,.13,.12), c(.62,.56,.86), c(1.0,.40,.12)),
 'bone': (c(.20,.17,.25), c(.86,.80,.74), c(.24,.13,.06), c(1.0,.74,.36), c(.07,.06,.12), c(.30,.26,.42), c(.66,.60,.92), c(1.0,.40,.12)),
 'moth': (c(.03,.12,.16), c(.10,.42,.44), c(.30,.16,.05), c(1.0,.76,.36), c(.20,.44,.42), c(.80,1.0,.90), c(.6,.95,.9), c(1.0,.46,.16)),
 'gold': (c(.20,.17,.22), c(.80,.74,.70), c(.30,.17,.07), c(1.0,.78,.42), c(.05,.05,.09), c(.24,.22,.34), c(.7,.62,.9), c(1.0,.42,.12))}
def shade(name, pal='iron', charge=.35):
    n = load(name+'_n.pam'); m = load(name+'_m.pam'); s0,l0,s1,l1,s2,l2,rim,hot = PAL[pal]; a = n[...,3:4]
    nx = n[...,0:1]*2-1; ny = n[...,1:2]*2-1; nz = np.sqrt(np.clip(1-nx*nx-ny*ny,0,1)); ao = n[...,2:3]
    L = np.array([-.50,.70,.51]); L /= np.linalg.norm(L); d = nx*L[0]+ny*L[1]+nz*L[2]
    ss = lambda p,q,x: (lambda t: t*t*(3-2*t))(np.clip((x-p)/(q-p),0,1))
    key = ss(.0,.95,d)*ss(.25,.85,ao); sky = .58+.42*ny; H = np.array([-.28,.40,.87]); H/=np.linalg.norm(H); sp = np.clip(nx*H[0]+ny*H[1]+nz*H[2],0,1); r = (1-nz)**2.4*(.45+.55*ny)*ao
    t3 = m[...,0:1]; h = m[...,1:2]; tr = m[...,2:3]
    S = (s0*(1-t3)+s2*t3)*(1-tr)+s1*tr; K = (l0*(1-t3)+l2*t3)*(1-tr)+l1*tr
    col = S*sky*ao*1.25+K*key+rim*r*.75+(K*.6+.4)*(sp**30*(.35+.5*tr)+sp**8*.08)*ao
    col = col*(1-h)+hot*h*(.75+.7*charge)+.45*h*h*charge
    return np.clip(col,0,1), a
if __name__ == '__main__':
    out, W, pal = sys.argv[1], int(sys.argv[2]), sys.argv[3]; x=y=rh=0; o = np.zeros((6000,W,3),np.float32)+np.array([.46,.50,.60],np.float32)
    for nm in sys.argv[4:]:
        p = pal
        if ':' in nm: nm,p = nm.split(':')
        q,a = shade(nm,p); h,w = q.shape[:2]
        if x+w>W: x=0; y+=rh+6; rh=0
        o[y:y+h,x:x+w] = o[y:y+h,x:x+w]*(1-a[:,:W-x])+q[:,:W-x]*a[:,:W-x]; x+=w+6; rh=max(rh,h)
    Image.fromarray((o[:y+rh]*255).astype(np.uint8)).save(out)
