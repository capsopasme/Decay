#!/usr/bin/env python3
"""走笔：一管大笔，和笔走过之后自己长出来的松、竹、亭、山、飞鸟。全是算出来的水墨，没有原图。
墨的深浅存在透明度里，颜色是白的，进了游戏再染（白天浓墨，夜里月白）；笔是带颜色的。
用法: python3 tools/art/make_brush.py，坐标打印出来抄进 FlightArt.BRUSHES"""
import os, math
import numpy as np, cv2
from PIL import Image
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))); OUT = os.path.join(ROOT, 'app/src/main/assets/art'); SS = 3
def ss(a, b, x): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
def fbm(h, w, scale, seed, oct_=5):
    g = np.random.default_rng(seed); o = np.zeros((h, w), np.float32); k = 1.0; t = 0
    for i in range(oct_):
        n = max(2, int(math.ceil(w / scale)) + 2); m = max(2, int(math.ceil(h / scale)) + 2); o += k * cv2.resize(g.random((m, n)).astype(np.float32), (w, h), interpolation=cv2.INTER_CUBIC); t += k; k *= 0.55; scale = max(1.5, scale / 2)
    return o / t
class Ink:
    def __init__(s, w, h, seed): s.w, s.h = w, h; s.a = np.zeros((h * SS, w * SS), np.float32); s.g = np.random.default_rng(seed); s.seed = seed
    def lay(s, draw, k):                                       # 叠墨：越叠越深，到不了死黑
        m = np.zeros(s.a.shape, np.uint8); draw(m); s.a = 1 - (1 - s.a) * (1 - m.astype(np.float32) / 255 * k)
    def stroke(s, pts, w0, w1, k=0.8, dry=0.0):
        pts = np.array(pts, np.float32); n = len(pts); u = np.linspace(0, 1, n); r = w0 + (w1 - w0) * u; r = r * (1 + 0.16 * (s.g.random(n) - 0.5))
        def d(m):
            for i in range(n - 1): cv2.line(m, tuple(int(q * SS * 16) for q in pts[i]), tuple(int(q * SS * 16) for q in pts[i + 1]), 255, max(1, int(round((r[i] + r[i + 1]) * SS / 2))), cv2.LINE_AA, 4)
            if dry: m[:] = (m * (fbm(m.shape[0], m.shape[1], 7 * SS, int(s.g.integers(1e6)), 3) > dry)).astype(np.uint8)
        s.lay(d, k)
    def poly(s, pts, k): z = np.round(np.array(pts, np.float32) * SS * 16).astype(np.int32); s.lay(lambda m: cv2.fillPoly(m, [z], 255, cv2.LINE_AA, 4), k)
    def done(s, bleed=0.55):                                   # 洇：边上毛一点，里头积墨不匀
        a = s.a; H, W = a.shape; n = fbm(H, W, 26 * SS, s.seed + 5); f = fbm(H, W, 5 * SS, s.seed + 9, 3); soft = cv2.GaussianBlur(a, (0, 0), 2.6 * SS); a = a * (0.66 + 0.62 * n) + soft * 0.30 * bleed * ss(0.35, 0.65, f); a = np.clip(a, 0, 1)
        return cv2.resize(a, (s.w, s.h), interpolation=cv2.INTER_AREA)
def curve(p, n=40):
    p = np.array(p, np.float32); t = np.linspace(0, len(p) - 1, n); i = np.clip(t.astype(int), 0, len(p) - 2); f = (t - i)[:, None]; q = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]]); a, b, c, d = q[i], q[i + 1], q[i + 2], q[i + 3]
    return 0.5 * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f ** 2 + (3 * b - a - 3 * c + d) * f ** 3)
def needles(k, x, y, r, flat=0.6, dens=1.0):                   # 一团松针：扇面朝上，一根根从心里撒开
    g = k.g; k.stroke([(x - r * 0.8, y + r * 0.1), (x + r * 0.8, y + r * 0.08)], r * 0.5, r * 0.26, 0.10)
    for i in range(int(34 * dens)):
        a = math.pi * (1.02 + 0.96 * (i + g.random()) / (34 * dens)) ; l = r * (0.72 + 0.36 * g.random()); cx = x + r * 0.30 * (g.random() - 0.5); k.stroke([(cx, y), (cx + math.cos(a) * l * 0.6, y + math.sin(a) * l * 0.6 * flat), (cx + math.cos(a) * l, y + math.sin(a) * l * flat + 1)], 1.5, 0.5, 0.55 + 0.35 * g.random())
def pine(w, h, seed, lean):
    k = Ink(w + 60, h, seed); g = k.g; x0, y0 = 30 + w * (0.5 - 0.24 * lean), h - 2; t = curve([(x0, y0), (x0 + lean * w * 0.10, h * 0.78), (x0 - lean * w * 0.03, h * 0.56), (x0 + lean * w * 0.20, h * 0.36), (x0 + lean * w * 0.26, h * 0.18)]); k.stroke(t, 15, 4, 0.72); k.stroke(t + np.array([2.5, 0]), 7, 2, 0.55, 0.48)
    for i in range(12): p = t[2 + i * 2]; r = 5.4 - 0.3 * i; k.lay(lambda m: cv2.ellipse(m, (int(p[0] * SS), int(p[1] * SS)), (int(r * SS * 0.7), int(r * SS * 0.5)), 0, 20, 300, 255, int(1.1 * SS), cv2.LINE_AA), 0.5)   # 鳞
    for side, at, reach, up in ((1, 0.60, 0.44, 0.03), (-1, 0.50, 0.34, 0.07), (1, 0.34, 0.30, 0.06), (-1, 0.26, 0.26, 0.05), (1, 0.14, 0.16, 0.07)):
        i = int((1 - at) * 39); p = t[i]; s_ = side * (1 if lean > 0 else -1); e = (p[0] + s_ * reach * w, p[1] - up * h); b = curve([p, (p[0] + s_ * reach * w * 0.4, p[1] + 0.02 * h), e], 16); k.stroke(b, 6, 2, 0.7)
        for j in range(3): q = b[5 + j * 5]; needles(k, q[0] + 6 * (g.random() - .5), q[1] - 3, (21 + 9 * g.random()) * (w / 260), 0.62)
    q = t[-1]; needles(k, q[0], q[1], 26 * w / 260); needles(k, q[0] - 16, q[1] + 10, 22 * w / 260); return k.done()
def bamboo(w, h, seed, n):
    k = Ink(w, h, seed); g = k.g
    for c in range(n):
        x = w * (0.28 + 0.44 * (c + 0.5) / n) + 6 * (g.random() - .5); lean = (g.random() - 0.5) * 0.22; tall = h * (0.98 - 0.2 * g.random()); joint = 30 + 6 * g.random(); wid = 6.5 - 1.2 * c; tone = 0.72 - 0.2 * c / max(1, n - 1); y = 0; prev = (x, h)
        while y < tall:
            y1 = min(tall, y + joint * (0.85 + 0.3 * y / h)); p0 = (x + lean * y * y / h, h - y - 1.6); p1 = (x + lean * y1 * y1 / h, h - y1 + 1.6); k.stroke([p0, ((p0[0] + p1[0]) / 2, (p0[1] + p1[1]) / 2), p1], wid * 1.08, wid, tone); k.stroke([(p1[0] - wid * 0.7, p1[1] - 1), (p1[0] + wid * 0.7, p1[1] - 1)], 1.6, 1.6, 0.8); wid *= 0.93
            if y1 > tall * 0.38:
                for s_ in (-1, 1):
                    if g.random() < 0.72:
                        bx, by = p1[0] + s_ * (18 + 22 * g.random()), p1[1] - 10 - 16 * g.random(); k.stroke(curve([p1, ((p1[0] + bx) / 2, p1[1] - 10), (bx, by)], 8), 2, 1, 0.7)
                        for l in range(4 + int(3 * g.random())): a = math.pi / 2 - s_ * (0.15 + 1.25 * g.random()); L = 26 + 20 * g.random(); ex, ey = bx + math.cos(a) * L, by + math.sin(a) * L * 0.9; nx, ny = -math.sin(a), math.cos(a); ww = 3.4 + 1.6 * g.random(); k.poly([(bx, by), (bx + (ex - bx) * .35 + nx * ww, by + (ey - by) * .35 + ny * ww), (ex, ey), (bx + (ex - bx) * .35 - nx * ww, by + (ey - by) * .35 - ny * ww)], 0.50 + 0.42 * g.random())
            y = y1
    return k.done()
def pavilion(w, h, seed):
    k = Ink(w, h, seed); cx = w / 2; g = k.g
    for lev, (y, half, rise) in enumerate(((h * 0.40, w * 0.44, h * 0.17), (h * 0.20, w * 0.30, h * 0.13))):
        l = curve([(cx - half, y - 7), (cx - half * 0.72, y + 1), (cx - half * 0.34, y - rise * 0.5), (cx - half * 0.14, y - rise)], 20); r = l.copy(); r[:, 0] = 2 * cx - r[:, 0]; k.poly(np.vstack([l, r[::-1], [(cx + half * 0.7, y + 4), (cx - half * 0.7, y + 4)]]), 0.62)
        for s_ in range(-5, 6): k.stroke([(cx + s_ * half * 0.028, y - rise * 0.95), (cx + s_ * half * 0.135, y)], 0.9, 1.3, 0.45)
        k.stroke(l, 2.4, 2.4, 0.85); k.stroke(r, 2.4, 2.4, 0.85); k.stroke([(cx - half * 0.74, y + 3), (cx + half * 0.74, y + 3)], 2.6, 2.6, 0.8)
        if lev: k.stroke([(cx, y - rise - 13), (cx, y - rise + 2)], 2, 5, 0.9)
        else: k.poly([(cx - half * .42, h * 0.20), (cx + half * .42, h * 0.20), (cx + half * .42, h * 0.27), (cx - half * .42, h * 0.27)], 0.30)
    for s_ in (-0.62, -0.24, 0.24, 0.62): k.stroke([(cx + s_ * w * 0.44, h * 0.41), (cx + s_ * w * 0.44, h * 0.90)], 3.6, 3.6, 0.78)
    for y in (0.74, 0.82): k.stroke([(cx - w * 0.30, h * y), (cx + w * 0.30, h * y)], 1.5, 1.5, 0.6)
    k.stroke([(cx - w * 0.38, h * 0.91), (cx + w * 0.38, h * 0.91)], 5, 5, 0.75); k.stroke([(cx - w * 0.42, h * 0.97), (cx + w * 0.42, h * 0.97)], 6, 6, 0.55); return k.done()
def mount(w, h, seed, peaks):
    H, W = h * SS // 2, w * SS // 2; x = np.linspace(0, 1, W); top = np.zeros(W)
    for c, a, b in peaks: top = np.maximum(top, a * np.clip(1 - np.abs(x - c) / b, 0, 1) ** 1.25)
    top += 0.10 * (fbm(1, W, 40, seed)[0] - 0.5) * (top > 0.02) + 0.05 * (fbm(1, W, 12, seed + 1)[0] - 0.5) * (top > 0.02); y = np.linspace(1, 0, H)[:, None]; d = top[None] - y; body = ss(0, 0.012, d); n = fbm(H, W, 60, seed + 2); m = fbm(H, W, 16, seed + 3)
    gx = cv2.Sobel(cv2.GaussianBlur(np.repeat(top[None], H, 0).astype(np.float32), (0, 0), 5), cv2.CV_32F, 1, 0, ksize=3) * W / 8; sh = np.repeat(x[None], H, 0); warp = cv2.remap(fbm(H * 2, W, 9, seed + 4, 3), (sh * W + 40 * (n - .5)).astype(np.float32), ((d * 0.5 + 0.2 + 0.3 * np.sign(gx) * 0) * H).astype(np.float32), cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT)
    cut = ss(0.50, 0.66, warp) * np.exp(-d / 0.38); a = body * (0.16 + 0.62 * np.exp(-d / 0.055) + 0.50 * cut + 0.22 * ss(0.45, 0.7, n) * np.exp(-d / 0.3)) * ss(0.0, 0.42, y + 0.05 * (m - .5)); edge = np.minimum(1, np.minimum(x, 1 - x) / 0.06)[None]; return cv2.resize(np.clip(a * edge, 0, 1).astype(np.float32), (w, h), interpolation=cv2.INTER_AREA)
def bird(w, h, seed, lift):
    k = Ink(w, h, seed); cx, cy = w * .5, h * .55
    for s_ in (-1, 1): k.stroke(curve([(cx, cy), (cx + s_ * w * .20, cy - lift * h * .36), (cx + s_ * w * .46, cy - lift * h * .12)], 16), 4.4, 0.9, 0.9)
    k.stroke([(cx - w * .10, cy + 1), (cx + w * .13, cy - 1)], 4, 2.4, 0.9); return k.done(0.3)
def brush():                                                   # 竖着画：笔尖在下。竹管、铜箍、红绳、吃饱了墨的笔头
    w, h = 190, 640; S = 2; H, W = h * S, w * S; yy, xx = np.mgrid[0:H, 0:W].astype(np.float32) / S; cx = 78.0; col = np.zeros((H, W, 3), np.float32); al = np.zeros((H, W), np.float32)
    def put(c, a): nonlocal col, al; a = np.clip(a, 0, 1); col = col * (1 - a[..., None]) + c * a[..., None]; al = al + (1 - al) * a
    def tube(y0, y1, r, base, gloss=1.0, round_=0):
        v = (xx - cx) / r; m = ss(1, 1 - 1.2 / r.mean() if hasattr(r, 'mean') else 1 - 1.2 / r, np.abs(v)) * ss(y0 - .7, y0 + .7, yy - round_ * (1 - np.sqrt(np.clip(1 - v * v, 0, 1)))) * ss(y1 + .7, y1 - .7, yy); nz = np.sqrt(np.clip(1 - v * v, 0, 1)); lit = 0.34 + 0.62 * np.clip(nz * 0.72 - v * 0.62, 0, 1) + gloss * 0.55 * np.exp(-((v + 0.42) / 0.10) ** 2) + 0.14 * np.exp(-((v - 0.86) / 0.10) ** 2); put(np.array(base, np.float32)[None, None] * lit[..., None], m)
    g = np.random.default_rng(3); R = 15.0; grain = fbm(H, W, 9, 4, 4)
    tube(26, 408, np.full_like(xx, R) + 1.1 * np.exp(-((yy - 150) / 2.2) ** 2) + 1.1 * np.exp(-((yy - 292) / 2.2) ** 2), (196, 158, 96), 0.8)
    spots = ss(0.60, 0.70, fbm(H, W, 20, 8, 3)) * (np.abs(xx - cx) < R) * (yy > 30) * (yy < 405); col = col * (1 - 0.42 * spots[..., None] * np.array([0.8, 1, 1.1])); col *= (0.90 + 0.20 * grain)[..., None]                       # 湘妃竹的斑
    for y in (150, 292): put(np.array([70, 44, 26], np.float32), 0.85 * ss(1.4, 0.4, np.abs(yy - y + 0.5 - 1.6 * np.sqrt(np.clip(1 - ((xx - cx) / R) ** 2, 0, 1)))) * (np.abs(xx - cx) < R + .5))
    tube(12, 30, np.full_like(xx, R + 1.5), (52, 38, 42), 1.3); tube(4, 14, np.full_like(xx, 6.0), (214, 170, 92), 1.2); tube(404, 440, np.full_like(xx, R + 2.5) + 2 * ss(404, 440, yy), (58, 42, 46), 1.4)
    for y in (407, 436): tube(y - 2.2, y + 2.2, np.full_like(xx, R + 4.5), (224, 182, 98), 1.3)
    t = np.clip((yy - 440) / 190, 0, 1); rr = np.maximum(0.3, 17 + 9 * np.sin(np.clip(t * 2.1, 0, math.pi / 2)) * (t < 0.75) + 9 * (t >= 0.75)); rr = np.maximum(0.3, (17 + 9 * np.sin(np.minimum(t * 3.3, math.pi / 2))) * np.clip(1 - np.maximum(0, t - 0.28) / 0.72, 0, 1) ** 0.72); bend = 9 * t ** 2.2; v = (xx - cx - bend) / rr; hair = fbm(H, W * 1, 3, 12, 2); hx = np.clip((v + 1.2) / 2.4 * 255, 0, 255).astype(int); strand = g.random(256); strand = np.convolve(strand, np.ones(2) / 2, 'same')[hx]
    m = ss(1, 0.90, np.abs(v) + 0.07 * strand * ss(0.1, 0.9, t)) * (yy > 439) * (t < 1); nz = np.sqrt(np.clip(1 - v * v, 0, 1)); lit = 0.50 + 0.50 * np.clip(nz * 0.7 - v * 0.6, 0, 1); pale = np.array([228, 214, 186], np.float32); ink = np.array([24, 26, 36], np.float32); wet = ss(0.02, 0.34, t + 0.16 * (strand - 0.5)); c = pale * (1 - wet[..., None]) + ink * wet[..., None]; c = c * lit[..., None] * (0.80 + 0.36 * strand[..., None]) + (150 * np.exp(-((v + 0.40) / 0.13) ** 2) * wet * ss(0.1, 0.4, t) * ss(1, 0.6, t))[..., None] * np.array([0.8, 0.9, 1.15], np.float32); put(c, m)
    def cord(p, r, c): l = np.zeros((H, W), np.uint8); cv2.polylines(l, [np.round(curve(p, 60) * S * 16).astype(np.int32)], False, 255, int(r * S), cv2.LINE_AA, 4); q = l.astype(np.float32) / 255; put(np.array(c, np.float32), q); e = cv2.erode(l, np.ones((3, 3), np.uint8)).astype(np.float32) / 255; put(np.array(c, np.float32) * 1.5, 0.5 * e)
    cord([(cx, 9), (cx + 20, 6), (cx + 40, 32), (cx + 50, 84), (cx + 46, 120)], 3.4, (150, 26, 34)); kx, ky = cx + 46, 124                                                                                # 红绳、结、穗
    for a in (0, 1, 2, 3): an = a * math.pi / 2 + .78; cord([(kx, ky), (kx + 13 * math.cos(an - .4), ky + 13 * math.sin(an - .4)), (kx + 13 * math.cos(an + .4), ky + 13 * math.sin(an + .4)), (kx, ky)], 3, (168, 30, 38))
    tube_ = ss(8, 6, np.abs(xx - kx)) * ss(138, 141, yy) * ss(152, 149, yy); put(np.array([220, 176, 92], np.float32), tube_)
    for i in range(26): u = (i + .5) / 26 - .5; cord([(kx + u * 12, 150), (kx + u * 20, 186), (kx + u * 24 + 2 * g.random(), 228 + 16 * g.random())], 1.3, (132 + 50 * g.random(), 22, 32))
    o = np.dstack([np.clip(col, 0, 255), al * 255]); pm = o.copy(); pm[..., :3] *= o[..., 3:] / 255; pm = cv2.resize(pm, (w, h), interpolation=cv2.INTER_AREA); aa = np.maximum(pm[..., 3:], 0.5) / 255; pm[..., :3] = np.clip(pm[..., :3] / aa, 0, 255); return pm
def white(a): return np.dstack([np.full(a.shape + (3,), 255.0, np.float32), a * 255])
def seal():                                                    # 印：朱文方印的底，字到游戏里再写
    n = 128; f = fbm(n * 2, n * 2, 14, 31); e = fbm(n * 2, n * 2, 40, 32); y, x = np.mgrid[0:n * 2, 0:n * 2] / (n * 1.0) - 1; d = np.maximum(np.abs(x), np.abs(y)) + 0.05 * (e - .5); r = np.hypot(np.maximum(np.abs(x) - .72, 0), np.maximum(np.abs(y) - .72, 0)); a = ss(0.20, 0.17, r + 0.05 * (e - .5)) * (0.80 + 0.5 * ss(0.30, 0.42, f)) * ss(0.22, 0.34, f); return cv2.resize(np.clip(a, 0, 1).astype(np.float32), (n, n), interpolation=cv2.INTER_AREA)
parts = [('PEN', brush(), 87, 628, 0.80), ('PINE0', white(pine(300, 290, 11, 1)), 108, 284, 0.80), ('PINE1', white(pine(230, 330, 23, -1)), 200, 324, 0.80), ('BAMBOO0', white(bamboo(200, 320, 5, 3)), 100, 314, 0.80), ('BAMBOO1', white(bamboo(150, 260, 17, 2)), 75, 254, 0.80),
         ('PAVILION', white(pavilion(190, 200, 7)), 95, 194, 0.85), ('MOUNT0', white(mount(420, 300, 41, [(0.42, 0.92, 0.30), (0.66, 0.60, 0.26), (0.20, 0.50, 0.22)])), 210, 270, 1.2), ('MOUNT1', white(mount(380, 220, 57, [(0.55, 0.88, 0.24), (0.34, 0.66, 0.26), (0.76, 0.50, 0.22)])), 190, 198, 1.2),
         ('BIRD0', white(bird(70, 50, 3, 1.0)), 35, 27, 0.7), ('BIRD1', white(bird(70, 50, 4, -0.5)), 35, 27, 0.7), ('CHOP', white(seal()), 64, 64, 1.0)]
W = 1024; sheet = np.zeros((1600, W, 4), np.float32); sheet[..., :3] = 255; x = y = 4; row = 0; boxes = []
for name, im, px, py, k in parts:
    ys, xs = np.where(im[..., 3] > 3); t, b, l, r = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1; c = im[t:b, l:r]; h, w = c.shape[:2]
    if x + w + 4 > W: x, y, row = 4, y + row + 4, 0
    sheet[y:y + h, x:x + w] = c; boxes.append((name, x, y, x + w, y + h, x + px - l, y + py - t, k)); x += w + 4; row = max(row, h)
sheet = sheet[:y + row + 4]; im = Image.fromarray(np.clip(sheet, 0, 255).astype(np.uint8)); im.save(f'{OUT}/f_brush.webp', quality=92, method=6, exact=True); print(im.size, os.path.getsize(f'{OUT}/f_brush.webp') // 1024, 'KB')
print('    static final int ' + ', '.join(f'{b[0]} = {i}' for i, b in enumerate(boxes)) + ';'); print('    static final float[][] BRUSHES = {\n' + ',\n'.join('            {%d, %d, %d, %d, %.1ff, %.1ff, %.4ff}' % b[1:] for b in boxes) + '};')
