#!/usr/bin/env python3
"""把云鲲画胖。原来那头鲲（f_beast 里的一整件）太瘦太长，鳍和尾都死死画在身上，这里拆开、重新塑形：
身子照着新的轮廓鼓起来，喉下的褶补密，眼睛原样放大；胸鳍、尾鳍、背上的小山各成一件，好各动各的。
用法: python3 tools/art/make_kun.py 旧的f_beast.webp（改之前那张，从 git 里取：git show 3440824:app/src/main/assets/art/f_beast.webp）
产物：assets/art/f_kun.webp，坐标打印出来，抄进 FlightArt.KUNS"""
import os, sys
import numpy as np, cv2
from scipy.interpolate import CubicSpline
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(os.path.dirname(HERE)); OUT = os.path.join(ROOT, 'app/src/main/assets/art')
D = 1.2346                                                     # 量坐标时图放大了这么多
src = np.asarray(Image.open(sys.argv[1]).convert('RGBA')).astype(np.float32)[4:360, 4:1292]; H, W = src.shape[:2]; PAD = 24
src = np.pad(src, ((PAD, PAD), (PAD, PAD), (0, 0))); H += 2 * PAD; W += 2 * PAD
P = lambda pts: np.array([(x / D - 4 + PAD, y / D - 4 + PAD) for x, y in pts], np.float32)
def poly(pts, soft=1.0):
    m = np.zeros((H, W), np.uint8); cv2.fillPoly(m, [np.round(P(pts) * 16).astype(np.int32)], 255, cv2.LINE_AA, 4); return cv2.GaussianBlur(m, (0, 0), soft).astype(np.float32) / 255
def ss(a, b, x): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
FIN = [(954, 440), (958, 434), (1008, 404), (1090, 372), (1100, 364), (1090, 358), (1072, 352), (1096, 320), (1130, 308), (1180, 288), (1196, 270), (1206, 254), (1240, 242), (1268, 241), (1282, 250), (1282, 270), (1274, 300), (1250, 340), (1210, 376), (1150, 405), (1116, 416), (1060, 418), (1000, 436)]
ISLE = [(984, 190), (990, 142), (1034, 122), (1062, 108), (1058, 84), (1100, 56), (1146, 66), (1150, 30), (1190, 0), (1290, 30), (1362, 70), (1360, 116), (1322, 124), (1290, 124), (1262, 134), (1240, 152), (1216, 172), (1190, 186), (1160, 196), (1100, 202), (1040, 190)]
TAIL = [(0, 0), (60, 0), (262, 190), (300, 206), (240, 222), (286, 238), (200, 300), (60, 400), (0, 400)]
fin_m, isle_m, tail_m = poly(FIN), poly(ISLE), poly(TAIL, 1.5)
def piece(mask, pts, grow=3):
    a = src.copy(); a[..., 3] *= mask; q = P(pts); x0, y0 = np.floor(q.min(0) - grow).astype(int); x1, y1 = np.ceil(q.max(0) + grow).astype(int); return a[max(0, y0):y1, max(0, x0):x1], (max(0, x0), max(0, y0))
# ---- 身子：先把皮揭下来摊平（横着是身长，竖着 0 是背脊、0.5 是水线和嘴缝、1 是肚皮），在平的上头补
xs = np.arange(W, dtype=np.float32); px = lambda pts: np.interp(xs, P(pts)[:, 0], P(pts)[:, 1])
def smooth(y, s=14): return cv2.GaussianBlur(y.reshape(1, -1).astype(np.float32), (0, 0), s, borderType=cv2.BORDER_REPLICATE)[0]
T0 = smooth(px([(190, 222), (280, 206), (400, 196), (560, 190), (700, 180), (840, 174), (980, 186), (1100, 172), (1220, 146), (1320, 122), (1420, 116), (1500, 130), (1560, 150), (1590, 170), (1600, 180)]), 9)
B0 = smooth(px([(190, 230), (280, 242), (400, 288), (520, 332), (640, 372), (760, 388), (900, 380), (1000, 372), (1100, 398), (1200, 406), (1300, 396), (1400, 360), (1500, 290), (1560, 226), (1590, 190), (1600, 184)]), 9)
M0 = smooth(px([(190, 226), (400, 232), (700, 258), (1000, 262), (1200, 250), (1290, 226), (1350, 196), (1400, 188), (1480, 184), (1560, 182), (1600, 181)]), 9)
VN = 400; v = np.linspace(0, 1, VN, dtype=np.float32)[:, None]; ym = np.where(v < .5, T0 + (M0 - T0) * v * 2, M0 + (B0 - M0) * (v * 2 - 1)).astype(np.float32); xm = np.repeat(xs[None], VN, 0)
skin = np.clip(cv2.remap(src[..., :3], xm, ym, cv2.INTER_CUBIC), 0, 255); bare = (cv2.remap(src[..., 3], xm, ym, cv2.INTER_LINEAR) < 235).astype(np.uint8)
skin = cv2.inpaint(skin.astype(np.uint8), cv2.dilate(bare, np.ones((5, 5), np.uint8)), 5, cv2.INPAINT_TELEA).astype(np.float32)
def quilt(shape, dx, dv=0, soft=9):                            # 从别处揭一块一样的皮盖上，颜色照着周围走
    m = np.zeros((VN, W), np.uint8); cv2.fillPoly(m, [np.array(shape, np.int32)], 255); m = cv2.GaussianBlur(m, (0, 0), soft).astype(np.float32)[..., None] / 255
    q = np.roll(np.roll(skin, dx, 1), dv, 0); return skin * (1 - m) + q * m
skin = quilt([(800, -30), (1150, -30), (1120, 12), (1040, 62), (990, 102), (900, 100), (850, 66), (800, 34)], 330); skin = quilt([(858, 430), (872, 300), (905, 240), (975, 200), (1000, 184), (1064, 184), (1084, 226), (1070, 290), (1030, 360), (990, 430)], 300)
skin = quilt([(1052, 190), (1070, 150), (1120, 150), (1150, 176), (1136, 206), (1110, 222), (1066, 226)], 540, 0, 7)
# ---- 新轮廓：头大而圆，喉囊鼓到最下头，往后一路收到尾柄
LX, LY, ox, oy = 1030, 560, 20, 50
def K(pts, s=10): return smooth(np.interp(np.arange(LX, dtype=np.float32), [p[0] + ox for p in pts], [p[1] + oy for p in pts]), s)
def curve(pts):                                                # 过这些点的一条顺溜的线，一个横坐标一个高
    q = np.array(pts, np.float64); d = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(q, axis=0).T) ** 0.5)]); t = np.linspace(0, d[-1], 9000); xx, yy = CubicSpline(d, q[:, 0])(t), CubicSpline(d, q[:, 1])(t); return np.interp(np.arange(LX), xx + ox, yy + oy).astype(np.float32)
TOP = curve([(-20, 236), (40, 229), (150, 190), (270, 136), (400, 90), (530, 62), (660, 52), (770, 64), (860, 96), (930, 138), (972, 178), (988, 208), (990, 220)]); BOT = curve([(-20, 262), (40, 272), (150, 322), (270, 384), (400, 434), (530, 464), (660, 474), (770, 456), (860, 408), (930, 342), (974, 276), (988, 238), (990, 222)])
MID = K([(-20, 248), (0, 248), (150, 262), (300, 290), (470, 312), (600, 304), (680, 282), (740, 262), (790, 244), (850, 232), (920, 224), (990, 218), (1010, 218)], 14)
tx = np.arange(LX, dtype=np.float32) - ox; sx = smooth(np.interp(tx, [-20, 0, 190, 420, 600, 740, 830, 900, 960, 1010], [150, 168, 380, 640, 850, 1050, 1150, 1215, 1262, 1290]), 20)
gy, gx = np.mgrid[0:LY, 0:LX].astype(np.float32); T, M_, B = TOP[None], MID[None], BOT[None]
vn = np.where(gy < M_, (gy - T) / np.maximum(M_ - T, 1) * 0.5, 0.5 + (gy - M_) / np.maximum(B - M_, 1) * 0.5); col = cv2.remap(skin, np.repeat(sx[None], LY, 0), (np.clip(vn, 0, 1) * (VN - 1)).astype(np.float32), cv2.INTER_CUBIC)
live = (tx > 0) & (tx < 990); a = (ss(-0.8, 0.8, gy - T) * ss(-0.8, 0.8, B - gy) * live[None]).astype(np.float32)[..., None]
blur = cv2.GaussianBlur(col, (0, 0), 2.0); col = np.clip(col + (col - blur) * 0.8, 0, 255)                 # 拉大了发虚，提一提
v = np.clip((gy - T) / np.maximum(B - T, 1), 0, 1); front = ss(880, 990, gx - ox)
lit = 1 + 0.20 * np.exp(-((v - 0.15) / 0.12) ** 2) - 0.30 * ss(0.66, 1.0, v) ** 1.3 - 0.14 * ss(0.07, 0.0, v) - 0.12 * front; col = col * lit[..., None] * (1 - ss(0.6, 1.0, v)[..., None] * np.array([0.10, 0.03, -0.02], np.float32))
# 背上那溜浪脊：照原画的样子，长在新的背上
pre = src.copy(); pre[..., 3] *= 1 - ss(P([(930, 0)])[0, 0], P([(975, 0)])[0, 0], xs)[None]; pre[..., :3] *= pre[..., 3:4] / 255; ty = np.interp(sx, xs, T0)[None]
r = np.clip(cv2.remap(pre, np.repeat(sx[None], LY, 0), (ty + 2 + (gy - T) * 0.82).astype(np.float32), cv2.INTER_CUBIC), 0, 255); ra = r[..., 3:4] / 255 * (gy < T + 1)[..., None] * (live & (tx > 60))[None, :, None]; rcol = np.where(ra > 0.01, r[..., :3] / np.maximum(r[..., 3:4] / 255, 0.01), 0); rcol = np.clip(rcol + (rcol - cv2.GaussianBlur(rcol, (0, 0), 2)) * 0.5, 0, 255)
col = col * (1 - ra) + rcol * ra; a = np.maximum(a, ra)
ink = np.zeros((LY, LX), np.float32)
def stroke(pts, w, a_=1.0, taper=True):
    global ink
    pts = np.array(pts, np.float32); n = len(pts); lay = np.zeros((LY * 3, LX * 3), np.uint8)
    for i in range(n - 1): u = (i + .5) / (n - 1); r = w * (np.sin(np.pi * (0.04 + 0.92 * u)) ** 0.6 if taper else 1); cv2.line(lay, tuple(int(q * 48) for q in pts[i]), tuple(int(q * 48) for q in pts[i + 1]), 255, max(1, int(round(r * 3))), cv2.LINE_AA, 4)
    ink = np.maximum(ink, cv2.resize(lay, (LX, LY), interpolation=cv2.INTER_AREA).astype(np.float32) / 255 * a_)
X = np.arange(LX)
for q in range(7):                                            # 喉下的褶：从下巴兜到肚子，一道比一道长
    f = 0.30 + 0.66 * (q + 0.5) / 7; r = np.arange(ox + 560 + 20 * abs(q - 3) - 22 * q, ox + 968 - 7 * (q - 1) ** 1.4 if q > 1 else ox + 962, 5); y = np.interp(r, X, MID) * (1 - f) + np.interp(r, X, BOT) * f + 4 * np.sin(r * 0.016 + q * 1.7); stroke(np.stack([r, y], 1), 2.4 - 0.12 * q, 0.34)
e = np.arange(ox + 2, ox + 989, 3); stroke([(x, TOP[x] + 0.8) for x in e], 2.6, 0.92, False); stroke([(x, BOT[x] - 0.8) for x in e], 2.2, 0.80, False); stroke([(ox + 989.2, y) for y in range(int(TOP[ox + 988]), int(BOT[ox + 988]) + 1, 2)], 2.4, 0.9, False)
mx = [(x, MID[x] + 1) for x in range(ox + 986, ox + 772, -4)]; q0 = mx[-1]; mx += [(q0[0] - 2.6 * t, q0[1] + 0.9 * t + 0.11 * t * t) for t in range(1, 14)]; stroke(mx, 4.2, 0.96)
DARK = np.array([18, 32, 40], np.float32); col = col * (1 - ink[..., None]) + DARK * ink[..., None]; a = np.maximum(a, (ink * live[None])[..., None])
# 眼睛：小小一只，上下几道褶，含着一点亮
cx, cy = ox + 712, oy + 238; big = cv2.resize(np.clip(col, 0, 255), None, fx=4, fy=4, interpolation=cv2.INTER_CUBIC)
def arc(x, y, rx, ry, rot, t0, t1, c, w): cv2.ellipse(big, (int((cx + x) * 4), int((cy + y) * 4)), (int(rx * 4), int(ry * 4)), rot, t0, t1, c, int(w * 4), cv2.LINE_AA)
def dot(x, y, rx, ry, rot, c): cv2.ellipse(big, (int((cx + x) * 4), int((cy + y) * 4)), (int(rx * 4), int(ry * 4)), rot, 0, 360, c, -1, cv2.LINE_AA)
glow = np.exp(-((gx - cx) / 34) ** 2 - ((gy - cy - 3) / 20) ** 2)[..., None]; big = big * (1 - cv2.resize(glow, (LX * 4, LY * 4))[..., None] * 0.55) + np.array([92, 128, 132], np.float32) * cv2.resize(glow, (LX * 4, LY * 4))[..., None] * 0.55; big = np.ascontiguousarray(big.astype(np.float32)); dk = (18, 32, 40)
dot(0, 0, 14.5, 8.6, 10, dk); dot(0, 0.5, 12.4, 6.8, 10, (150, 168, 164)); dot(0.6, 0.1, 8.4, 7.0, 0, (34, 46, 52)); dot(0.8, 0.9, 6.4, 5.2, 0, (70, 104, 112)); dot(0.9, 0.3, 4.3, 4.3, 0, (8, 12, 16)); dot(3.2, -2.5, 1.9, 1.6, 0, (250, 252, 246)); dot(-2.0, 2.6, 0.9, 0.7, 0, (196, 216, 212))
arc(0, 1.5, 16, 11, 10, 186, 354, dk, 3.2); arc(-1, 3, 22, 18, 10, 200, 338, dk, 1.5); arc(-1, 5, 29, 25, 10, 212, 322, dk, 1.0); arc(0, -3, 17, 13, 10, 24, 152, dk, 1.5); arc(-2, -3, 24, 20, 10, 46, 140, dk, 1.1)
col = cv2.resize(big, (LX, LY), interpolation=cv2.INTER_AREA)
g = np.random.default_rng(11)
def shell(x, y, r):
    for rr, c, dy in ((r + 1.0, (40, 60, 68), 0), (r, (214, 222, 214), -0.3), (r * 0.42, (74, 94, 98), 0.1)): cv2.circle(col, (int(x * 16), int((y + dy) * 16)), int(rr * 16), c, -1, cv2.LINE_AA, 4)
col = np.ascontiguousarray(col.astype(np.float32))
for cx_, cy_, n_, sp in ((ox + 946, TOP[ox + 946] + 24, 9, 9), (ox + 936, MID[ox + 936] + 36, 8, 10), (ox + 842, MID[ox + 842] - 22, 5, 9)):   # 鼻尖、下巴上几簇藤壶
    for i in range(n_): shell(cx_ + g.normal() * sp, cy_ + g.normal() * sp * 0.6, 1.4 + 2.4 * g.random())
BODY = np.dstack([np.clip(col, 0, 255), np.clip(a[..., 0], 0, 1) * 255])
# ---- 鳍、尾、小山
fin, fo = piece(fin_m, FIN); isle, io = piece(isle_m, ISLE); tail, to = piece(tail_m, TAIL)
fx, fy = P([(1262, 262)])[0] - fo; q = (P(FIN) - np.array(fo)) * 1.22; fin = cv2.resize(fin, None, fx=1.22, fy=1.22, interpolation=cv2.INTER_CUBIC); fx *= 1.22; fy *= 1.22
fh, fw = fin.shape[:2]; lead = [(fx + 16, fy + 6), (fx + 15, fy + 34), (fx - 6, fy + 84), (fx - 52, fy + 128), (fx - 112, fy + 154), (fx - 190, fy + 172), (fx - 262, fy + 166), (6, fh - 26)]; trail = [(6, fh - 26), (46, fh - 50), (104, fh - 72), (150, fh - 92), (200, fh - 122), (fx - 62, fy + 12), (fx - 34, fy - 12), (fx - 6, fy - 19), (fx + 16, fy + 6)]
def spl(pts, scal=0.0, n=260):
    z = np.array(pts, np.float64); d = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(z, axis=0).T) ** 0.5)]); t = np.linspace(0, d[-1], n); o = np.stack([CubicSpline(d, z[:, 0])(t), CubicSpline(d, z[:, 1])(t)], 1); g_ = np.gradient(o, axis=0); nr = np.stack([-g_[:, 1], g_[:, 0]], 1) / np.maximum(np.hypot(g_[:, 0], g_[:, 1]), 1e-6)[:, None]; u = np.linspace(0, 1, n); return o - nr * (np.abs(np.sin(u * np.pi * 7)) ** 0.7 * scal * np.sin(np.pi * u) ** 0.5)[:, None]
edge_ = np.concatenate([spl(lead, 4.5), spl(trail, 0)]); solid = (cv2.erode(((fin[..., 3] > 200) & (fin[..., 1] < 138)).astype(np.uint8), np.ones((9, 9), np.uint8)) == 0).astype(np.uint8); solid[cv2.morphologyEx(1 - solid, cv2.MORPH_OPEN, np.ones((15, 15), np.uint8)) == 0] = 1; tex = cv2.inpaint(np.clip(fin[..., :3], 0, 255).astype(np.uint8), solid, 5, cv2.INPAINT_TELEA).astype(np.float32); m = np.zeros((fh, fw), np.uint8); z = np.round(edge_ * 16).astype(np.int32); cv2.fillPoly(m, [z], 255, cv2.LINE_AA, 4); m = cv2.GaussianBlur(m, (0, 0), 0.6); dist = cv2.distanceTransform((m > 128).astype(np.uint8), cv2.DIST_L2, 5)[..., None]; fy_, fx_ = np.mgrid[0:fh, 0:fw]
tex = np.clip(tex, 0, 255) * (1.10 - 0.25 * np.exp(-dist / 7)) + 46 * np.exp(-((dist - 15) / 11) ** 2) * np.array([0.8, 1, 1], np.float32) * (fy_ > np.interp(fx_, [0, fw], [fh * 0.86, fh * 0.16]))[..., None]; lay = np.zeros((fh * 3, fw * 3), np.uint8); cv2.polylines(lay, [np.round(edge_ * 48).astype(np.int32)], True, 255, 6, cv2.LINE_AA, 4)
for k_ in range(5): u = (k_ + 1) / 6; l = spl(lead, 0, 60) * (1 - u) + spl(trail, 0, 60)[::-1] * u; l = l[8 + 3 * k_:50 - 2 * k_]; cv2.polylines(lay, [np.round(l * 48).astype(np.int32)], False, 120, 3, cv2.LINE_AA, 4)
e_ = cv2.resize(lay, (fw, fh), interpolation=cv2.INTER_AREA).astype(np.float32)[..., None] / 255; fin = np.dstack([tex * (1 - e_) + DARK * e_, m.astype(np.float32)])
lx, ly = P([(1120, 190)])[0] - io; isle = cv2.resize(isle, None, fx=1.16, fy=1.16, interpolation=cv2.INTER_CUBIC); lx *= 1.16; ly *= 1.16
qx, qy = P([(262, 214)])[0] - to
def dress(im): im = np.clip(im, 0, 255); im[..., 3] = np.where(im[..., 3] < 8, 0, im[..., 3]); return im
parts = [('KUN_BODY', BODY, ox + 560, oy + 250, 0.80), ('KUN_FIN', dress(fin), fx, fy, 0.80), ('KUN_TAIL', dress(tail), qx, qy, 0.95), ('KUN_ISLE', dress(isle), lx, ly, 0.80)]
WID = 1290; sheet = np.zeros((1000, WID, 4), np.float32); x = y = 4; row = 0; boxes = []
for name, im, px_, py_, k in parts:
    ys, xs_ = np.where(im[..., 3] > 6); t, b_, l, r = ys.min(), ys.max() + 1, xs_.min(), xs_.max() + 1; c = im[t:b_, l:r]; h, w_ = c.shape[:2]
    if x + w_ + 4 > WID: x, y, row = 4, y + row + 4, 0
    sheet[y:y + h, x:x + w_] = c; boxes.append((name, x, y, x + w_, y + h, x + px_ - l, y + py_ - t, k)); x += w_ + 4; row = max(row, h)
sheet = sheet[:y + row + 4]; al = (sheet[..., 3] > 0).astype(np.uint8); sheet[..., :3] = np.where(al[..., None] > 0, sheet[..., :3], cv2.inpaint(np.clip(sheet[..., :3], 0, 255).astype(np.uint8), (1 - al) * cv2.dilate(al, np.ones((7, 7), np.uint8)), 3, cv2.INPAINT_TELEA))
im = Image.fromarray(np.clip(sheet, 0, 255).astype(np.uint8)); im.save(f'{OUT}/f_kun.webp', quality=92, method=6, exact=True); print(im.size, os.path.getsize(f'{OUT}/f_kun.webp') // 1024, 'KB')
print('    static final int ' + ', '.join(f'{b[0]} = {i}' for i, b in enumerate(boxes)) + ';'); print('    static final float[][] KUNS = {\n' + ',\n'.join('            {%d, %d, %d, %d, %.1ff, %.1ff, %.4ff}' % b[1:] for b in boxes) + '};')
