#!/usr/bin/env python3
"""技能键的图：一张底盘加八枚浮雕纹样，拼成 assets/art/keys.webp（3 x 3，每格 256）。

每一枚都由若干块矢量形状叠成；每块按“离边缘多远”算出厚度，再打一盏左上方来的灯，于是有刀面、有棱线、有檐下的影；
最后在背后衬一层紫色的余光。坐标以键的半径为 1，y 向下。

用法: python3 tools/art/make_keys.py [预览图.png]
"""
import math
import os
import sys

import cairocffi as cairo
import cv2
import numpy as np

CELL, SS = 256, 2
N = CELL * SS
SPAN = 1.30                     # 一格的半边长是键半径的多少倍
K = N / 2 / SPAN                # 键半径有多少像素
ORDER = ["disc", "kunai", "edge", "ward", "hat", "swap", "ghost", "lotus", "sun"]

PALE, SILVER = (250, 246, 255), (214, 204, 238)
LILAC, VIOLET, DEEP, NIGHT = (186, 150, 250), (128, 78, 226), (74, 40, 150), (22, 12, 40)
rng = np.random.default_rng(7)


def noise(freq, seed, stretch=(1, 1)):
    r = np.random.default_rng(seed)
    g = r.random((max(2, int(freq * stretch[1])), max(2, int(freq * stretch[0])))).astype(np.float32)
    return cv2.resize(g, (N, N), interpolation=cv2.INTER_CUBIC)


YY, XX = np.mgrid[0:N, 0:N].astype(np.float32)
X, Y = (XX + 0.5 - N / 2) / K, (YY + 0.5 - N / 2) / K


def spline(p, closed, n=14):
    """过每个点的光滑曲线"""
    p = np.asarray(p, float)
    out = []
    m = len(p)
    for i in range(m if closed else m - 1):
        a, b, c, d = (p[(i + j) % m] if closed else p[min(max(i + j, 0), m - 1)] for j in (-1, 0, 1, 2))
        for t in np.linspace(0, 1, n, endpoint=False):
            out.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    if not closed:
        out.append(p[-1])
    return np.array(out)


def ribbon(line, width, n=60):
    """一笔：沿着曲线，宽度随进度变"""
    c = spline(line, False)
    s = np.r_[0, np.cumsum(np.hypot(*np.diff(c, axis=0).T))]
    t = np.linspace(0, 1, n)
    q = np.c_[np.interp(t * s[-1], s, c[:, 0]), np.interp(t * s[-1], s, c[:, 1])]
    d = np.gradient(q, axis=0)
    d /= np.hypot(*d.T)[:, None] + 1e-9
    w = np.array([width(u) for u in t])[:, None]
    nrm = np.c_[-d[:, 1], d[:, 0]]
    return np.r_[q + nrm * w, (q - nrm * w)[::-1]]


def arc(cx, cy, rx, ry, a0, a1, tilt=0, n=24):
    a = np.radians(np.linspace(a0, a1, n))
    x, y, c, s = rx * np.cos(a), ry * np.sin(a), math.cos(math.radians(tilt)), math.sin(math.radians(tilt))
    return np.c_[cx + x * c - y * s, cy + x * s + y * c]


def place(p, ang=0, at=(0, 0), scale=1.0):
    c, s = math.cos(math.radians(ang)), math.sin(math.radians(ang))
    p = np.asarray(p, float) * scale
    return np.c_[p[:, 0] * c - p[:, 1] * s + at[0], p[:, 0] * s + p[:, 1] * c + at[1]]


def mask(*shapes, cut=()):
    surf = cairo.ImageSurface(cairo.FORMAT_A8, N, N)
    ctx = cairo.Context(surf)
    ctx.translate(N / 2, N / 2)
    ctx.scale(K, K)
    for group, op in ((shapes, cairo.OPERATOR_OVER), (cut, cairo.OPERATOR_CLEAR)):
        ctx.set_operator(op)
        for p in group:
            ctx.move_to(*p[0])
            for q in p[1:]:
                ctx.line_to(*q)
            ctx.close_path()
            ctx.fill()
    a = np.frombuffer(surf.get_data(), np.uint8).reshape(N, surf.get_stride())[:, :N]
    return a.astype(np.float32) / 255


class Plate:
    """一格画布，预乘的浮点 RGBA"""

    def __init__(self):
        self.c = np.zeros((N, N, 4), np.float32)

    def over(self, rgb, a):
        rgb = np.broadcast_to(np.asarray(rgb, np.float32) / 255, (N, N, 3))
        a = np.clip(a, 0, 1)[..., None]
        self.c[..., :3] = rgb * a + self.c[..., :3] * (1 - a)
        self.c[..., 3:] = a + self.c[..., 3:] * (1 - a)

    def relief(self, m, top, low, bevel=0.10, flat=0.0, shadow=0.5, spec=0.6, axis=(0, 1)):
        """一块浮雕：top/low 是沿 axis 的两端颜色，bevel 是斜边有多宽，flat 越大越平"""
        if shadow > 0:
            self.over(NIGHT, cv2.GaussianBlur(m, (0, 0), K * 0.035) * shadow)
        d = cv2.distanceTransform((m > 0.5).astype(np.uint8), cv2.DIST_L2, 5) / (K * bevel)
        h = 1 - np.square(1 - np.clip(d, 0, 1))
        h = cv2.GaussianBlur(h, (0, 0), K * 0.012) * bevel * K * (1 - flat)
        gx, gy = cv2.Sobel(h, cv2.CV_32F, 1, 0, scale=1 / 8), cv2.Sobel(h, cv2.CV_32F, 0, 1, scale=1 / 8)
        z = 1 / np.sqrt(1 + gx * gx + gy * gy)
        lit = (gx * 0.52 + gy * 0.68 + 0.52) * z
        ys, xs = np.nonzero(m > 0.5)
        if len(xs) == 0:
            return
        t = X * axis[0] + Y * axis[1]
        lo, hi = t[ys, xs].min(), t[ys, xs].max()
        t = np.clip((t - lo) / (hi - lo + 1e-6), 0, 1)[..., None]
        col = np.asarray(top, np.float32) * (1 - t) + np.asarray(low, np.float32) * t
        col = col * (0.50 + 0.92 * np.clip(lit, 0, 1.2))[..., None]
        s = np.clip(lit - 0.72, 0, 1) ** 1.4 * 2.6 * spec
        col = col + (255 - col) * np.clip(s, 0, 0.9)[..., None]
        self.over(np.clip(col, 0, 255), m)

    def glow(self, m, rgb, size, a):
        """衬在已经画好的东西后面"""
        g = cv2.GaussianBlur(m, (0, 0), K * size) * a
        g = np.clip(g, 0, 1)[..., None] * (1 - self.c[..., 3:])
        self.c[..., :3] += np.asarray(rgb, np.float32) / 255 * g
        self.c[..., 3:] += g

    def shine(self, m, rgb, size, a):
        """落在最上面的光"""
        self.over(rgb, cv2.GaussianBlur(m, (0, 0), K * size) * a)

    def done(self, halo=True):
        if halo:
            m = self.c[..., 3].copy()
            self.glow(m, (120, 60, 230), 0.055, 1.1)
            self.glow(m, (104, 48, 214), 0.16, 0.55)
        return cv2.resize(self.c, (CELL, CELL), interpolation=cv2.INTER_AREA)


# ---------------------------------------------------------------- 底盘

def disc():
    p = Plate()
    r = np.hypot(X, Y)
    inside = np.clip((0.985 - r) * K + 0.5, 0, 1)
    n = noise(7, 1) * 0.6 + noise(19, 2) * 0.4
    # 一汪深墨：上暗下透紫，越近边越沉
    v = np.clip(0.5 + 0.5 * Y - 0.25 * X, 0, 1)
    glow = np.exp(-((X - 0.18) ** 2 + (Y - 0.42) ** 2) / 0.42)
    col = np.stack([18 + 44 * glow + 10 * v, 11 + 22 * glow + 5 * v, 34 + 92 * glow + 22 * v], -1)
    col *= (0.86 + 0.30 * n)[..., None]
    col *= (1 - 0.45 * np.clip((r - 0.70) / 0.28, 0, 1) ** 2)[..., None]
    p.over(np.clip(col, 0, 255), inside * 0.90)
    # 墨里晕开的几缕
    w = noise(5, 3, (1, 3))
    streak = np.clip(1 - np.abs(w - 0.5) * 9, 0, 1) * np.clip(1 - r, 0, 1)
    p.over((116, 72, 214), streak * 0.16 * inside)
    # 右下缘一弯透光，左上缘一弯高光
    a = np.degrees(np.arctan2(Y, X))
    edge = np.exp(-((r - 0.93) / 0.035) ** 2)
    p.over((168, 116, 255), edge * np.exp(-((a - 48) / 46) ** 2) * 0.85)
    p.over((250, 244, 255), np.exp(-((r - 0.90) / 0.020) ** 2) * np.exp(-((a + 128) / 34) ** 2) * 0.55)
    # 一笔枯墨画的圈：起笔饱满，收笔飞白，两头不接
    u = ((a + 118) % 360) / 338
    on = (u < 1).astype(np.float32)
    hair = cv2.remap(noise(150, 4, (0.25, 1)), (u * N * 0.9).astype(np.float32) % (N - 1), ((r - 0.9) * 4.2 * N * 0.5 + N * 0.4).astype(np.float32) % (N - 1), cv2.INTER_LINEAR)
    wide = 0.052 * (1 - 0.62 * u) * np.clip(u / 0.03, 0, 1) ** 0.5
    body = np.clip((wide - np.abs(r - 1.03 + 0.012 * np.sin(np.radians(a * 2)))) * K * 0.55 + 0.4, 0, 1)
    dry = np.clip((hair - (u * 1.05 - 0.42)) * 5, 0, 1)
    p.over((246, 240, 252), body * dry * on * 0.96)
    p.glow(body * dry * on, (128, 70, 232), 0.05, 0.6)
    return p.done(False)


# ---------------------------------------------------------------- 纹样

def kunai():
    p = Plate()
    ang = -45
    for off, ln, c in ((0.30, 0.52, LILAC), (-0.29, 0.40, VIOLET)):  # 掠过的两道风
        w = ribbon(place([(-ln, off * 1.12), (0, off), (ln * 0.8, off * 0.82)], ang), lambda t: 0.034 * math.sin(math.pi * t ** 1.5) + 0.002)
        p.relief(mask(w), c, c, 0.03, shadow=0.2, spec=0.3)
    ring = mask(place(arc(-0.615, 0, 0.135, 0.135, 0, 360), ang), cut=[place(arc(-0.615, 0, 0.075, 0.075, 0, 360), ang)])
    p.relief(ring, PALE, LILAC, 0.035)
    grip = place([(-0.50, -0.055), (-0.10, -0.062), (-0.10, 0.062), (-0.50, 0.055)], ang)
    p.relief(mask(grip), (120, 92, 190), DEEP, 0.05)
    for i in range(5):  # 缠柄
        x = -0.47 + i * 0.082
        p.relief(mask(place([(x, -0.066), (x + 0.034, -0.066), (x + 0.066, 0.066), (x + 0.032, 0.066)], ang)), SILVER, LILAC, 0.02, shadow=0.35)
    tip, tail, wide, at = 0.80, -0.13, 0.205, 0.14
    up = place([(tip, 0), (at, -wide), (tail, -0.052), (tail, 0)], ang)
    dn = place([(tip, 0), (at, wide), (tail, 0.052), (tail, 0)], ang)
    p.relief(mask(up, dn), LILAC, VIOLET, 0.04)
    p.relief(mask(up), PALE, SILVER, 0.030, shadow=0, spec=0.9)
    p.relief(mask(dn), (170, 134, 242), (104, 66, 196), 0.030, shadow=0, spec=0.4)
    p.over((255, 255, 255), mask(ribbon(place([(tail, 0), (0.3, 0), (tip, 0)], ang), lambda t: 0.010 * (1 - t) + 0.003)) * 0.8)
    q = place([(tip - 0.03, 0)], ang)[0]
    p.shine(mask(arc(q[0], q[1], 0.05, 0.05, 0, 360)), (255, 250, 255), 0.05, 0.9)
    return p.done()


def crescent(cx, cy, r, a0, a1, thick, tilt=0, squash=1.0):
    """两头尖的月牙"""
    out = arc(cx, cy, r, r * squash, a0, a1, tilt, 60)
    t = np.linspace(0, 1, 60)
    w = thick * np.sin(math.pi * t ** 0.86) ** 0.85
    a = np.radians(np.linspace(a0, a1, 60))
    rr = r - w
    x, y = rr * np.cos(a), rr * squash * np.sin(a)
    c, s = math.cos(math.radians(tilt)), math.sin(math.radians(tilt))
    inn = np.c_[cx + x * c - y * s, cy + x * s + y * c]
    return np.r_[out, inn[::-1]]


def edge():
    p = Plate()
    back = crescent(0.06, 0.16, 0.66, -178, 4, 0.15, 24, 0.92)
    p.relief(mask(back), VIOLET, DEEP, 0.05, spec=0.3)
    main = crescent(-0.16, 0.06, 0.78, -112, 74, 0.27, 6)
    p.relief(mask(main), PALE, LILAC, 0.09, spec=1.0, axis=(-0.4, 0.9))
    p.over((255, 255, 255), mask(ribbon(arc(-0.16, 0.06, 0.765, 0.765, -86, 48, 6), lambda t: 0.011 * math.sin(math.pi * t))) * 0.95)
    for a, b, w in (((-0.66, 0.30), (0.10, -0.02), 0.028), ((-0.60, 0.50), (0.04, 0.28), 0.020)):  # 收在后面的两道余势
        p.relief(mask(ribbon([a, ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2 + 0.05), b], lambda t: w * math.sin(math.pi * t ** 0.7) + 0.002)), LILAC, VIOLET, 0.03, shadow=0.2, spec=0.3)
    star(p, 0.40, -0.44, 0.25)
    return p.done()


def star(p, x, y, r):
    pts = [(x + (r if i % 2 == 0 else r * 0.13) * math.cos(i * math.pi / 4), y + (r if i % 4 == 0 else r * 0.62 if i % 2 == 0 else r * 0.13) * math.sin(i * math.pi / 4)) for i in range(8)]
    pts = []
    for i in range(8):
        a, q = i * math.pi / 4, (r if i % 4 == 2 else r * 0.62 if i % 2 == 0 else r * 0.10)
        pts.append((x + q * math.cos(a), y + q * math.sin(a)))
    m = mask(np.array(pts))
    p.shine(m, (200, 160, 255), 0.05, 1.2)
    p.over((255, 252, 255), m)


def hat_shape(p, cx, cy, s, tilt=0):
    f = lambda q: place(q, tilt, (cx, cy), s)
    under = spline([(-0.80, 0.20), (-0.36, 0.33), (0, 0.37), (0.36, 0.33), (0.80, 0.20), (0.36, 0.16), (0, 0.14), (-0.36, 0.16)], True)
    p.relief(mask(f(under)), DEEP, NIGHT, 0.05, spec=0.1)
    cone = np.r_[spline([(0.02, -0.52), (0.20, -0.16), (0.46, 0.08), (0.80, 0.20)], False), spline([(0.80, 0.20), (0.38, 0.235), (0, 0.25), (-0.38, 0.235), (-0.80, 0.20)], False),
                 spline([(-0.80, 0.20), (-0.44, 0.08), (-0.17, -0.16), (0.02, -0.52)], False)]
    m = mask(f(cone))
    p.relief(m, PALE, LILAC, 0.13, spec=0.7)
    for i in range(-3, 4):  # 笠面上一道道竹骨
        a = i / 3.4
        rib = ribbon([(0.02, -0.50), (0.02 + a * 0.26, -0.12 + 0.03 * abs(a)), (a * 0.76, 0.235 - 0.035 * abs(a))], lambda t: 0.006 + 0.010 * t)
        p.over((96, 60, 176), mask(f(rib)) * m * 0.62)
    p.over(NIGHT, mask(f(np.r_[cone[:0], spline([(0.02, -0.52), (-0.17, -0.16), (-0.44, 0.08), (-0.80, 0.20)], False), spline([(-0.80, 0.20), (-0.40, 0.235), (-0.12, 0.245)], False)])) * 0.34)
    p.relief(mask(f(spline([(0.02, -0.60), (0.075, -0.50), (0.02, -0.43), (-0.035, -0.50)], True))), PALE, VIOLET, 0.03)


def hat():
    p = Plate()
    p.relief(mask(crescent(0, 0.30, 0.80, 186, 352, 0.09, 0, 0.36)), VIOLET, DEEP, 0.03, spec=0.3)
    hat_shape(p, 0, -0.10, 0.98, -8)
    # 贴着檐转的一圈刃
    p.relief(mask(crescent(0, 0.24, 0.90, 4, 168, 0.17, -4, 0.38)), PALE, LILAC, 0.05, spec=1.0)
    p.relief(mask(crescent(0.02, 0.40, 0.66, 22, 158, 0.09, -4, 0.36)), LILAC, VIOLET, 0.03, spec=0.5)
    star(p, 0.74, 0.32, 0.20)
    return p.done()


def swap():
    p = Plate()
    for k in (0, 180):  # 首尾相逐的两道
        body = ribbon(arc(0, 0, 0.70, 0.70, 200 + k, 330 + k), lambda t: 0.012 + 0.052 * t)
        a = math.radians(330 + k)
        head = np.array([(0.70 + 0.17, 0), (0.70 - 0.17, 0), (0.70, 0.30)])
        head = place(head, 330 + k)
        p.relief(mask(body, head), PALE if k == 0 else LILAC, LILAC if k == 0 else VIOLET, 0.05, spec=0.7)
    hat_shape(p, 0, 0.03, 0.56, 0)
    return p.done()


def flame(x, y, h, w, lean):
    """一条火舌，根在 (x,y)"""
    return spline([(x - w, y), (x - w * 0.95 + lean * 0.15, y - h * 0.34), (x - w * 0.28 + lean * 0.42, y - h * 0.66), (x + lean, y - h),
                   (x + w * 0.42 + lean * 0.52, y - h * 0.60), (x + w * 1.02 + lean * 0.12, y - h * 0.28), (x + w, y)], True)


def mirrored(half):
    """只给右半边（从上到下），左边对称补齐"""
    return np.array(list(half) + [(-x, y) for x, y in half[::-1]])


def blaze(k, dy=0.0):
    """贴着人往上烧的一团气：两肩各甩出三条火舌，底下收圆"""
    tips = [(0.00, -0.62), (0.10, -0.52), (0.20, -0.80), (0.27, -0.50), (0.45, -0.66), (0.45, -0.34), (0.66, -0.40), (0.60, -0.08), (0.76, -0.02), (0.68, 0.26), (0.62, 0.50), (0.40, 0.70), (0.16, 0.78), (0, 0.79)]
    pts = []
    for (x0, y0), (x1, y1) in zip(tips[:-1], tips[1:]):
        for t in np.linspace(0, 1, 8, endpoint=False):  # 两尖之间往里凹
            sag = 0.05 * math.sin(math.pi * t) if y0 < 0.2 else -0.018 * math.sin(math.pi * t)
            pts.append((x0 + (x1 - x0) * t - sag, y0 + (y1 - y0) * t + sag))
    return mirrored([(x * k, y * k + dy) for x, y in pts])


def ward():
    p = Plate()
    p.relief(mask(blaze(1.0)), (150, 98, 246), (88, 46, 184), 0.10, spec=0.25)
    p.relief(mask(blaze(0.80, 0.06)), (206, 176, 255), VIOLET, 0.07, shadow=0, spec=0.35)
    p.over((44, 22, 92), mask(blaze(0.66, 0.10)) * 0.75)
    # 斗篷从两边收拢，裹住全身，下摆是碎的
    left = np.r_[spline([(0.05, -0.30), (-0.17, -0.25), (-0.33, -0.04), (-0.38, 0.26), (-0.36, 0.56)], False),
                 [(-0.30, 0.50), (-0.26, 0.68), (-0.17, 0.55), (-0.10, 0.76), (-0.02, 0.60), (0.06, 0.70)], spline([(0.10, 0.50), (0.12, 0.20), (0.05, -0.06), (0.05, -0.30)], False)]
    right = np.r_[spline([(-0.05, -0.30), (0.17, -0.25), (0.33, -0.04), (0.38, 0.26), (0.36, 0.56)], False),
                  [(0.30, 0.50), (0.25, 0.69), (0.16, 0.56), (0.08, 0.72), (0.0, 0.58)], spline([(-0.06, 0.40), (-0.05, 0.10), (-0.05, -0.30)], False)]
    p.relief(mask(right), LILAC, (86, 48, 172), 0.10, spec=0.5)
    p.relief(mask(left), PALE, (150, 112, 232), 0.10, spec=0.8)
    for x0, x1, x2 in ((-0.10, -0.20, -0.22), (0.0, -0.05, -0.08)):  # 布上的褶
        p.over((92, 54, 176), mask(ribbon([(x0, -0.16), (x1, 0.18), (x2, 0.52)], lambda t: 0.014 * math.sin(math.pi * t) + 0.002)) * 0.75)
    p.over((50, 24, 104), mask(ribbon([(0.17, -0.14), (0.25, 0.16), (0.24, 0.50)], lambda t: 0.014 * math.sin(math.pi * t) + 0.002)) * 0.75)
    p.over(NIGHT, mask(arc(0, -0.27, 0.165, 0.115, 0, 360)))
    hat_shape(p, 0, -0.40, 0.56, 0)
    for s in (-1, 1):
        eye = arc(s * 0.062, -0.232, 0.036, 0.015, 0, 360, s * 16)
        p.shine(mask(eye), (176, 104, 255), 0.03, 1.4)
        p.over((255, 250, 255), mask(eye))
    return p.done()


def ghost():
    p = Plate()
    for x, y, h, w, l in ((-0.40, 0.0, 0.78, 0.15, -0.16), (0.40, 0.0, 0.78, 0.15, 0.16), (-0.16, -0.12, 0.74, 0.14, -0.05), (0.16, -0.12, 0.74, 0.14, 0.05)):
        p.relief(mask(flame(x, y, h, w, l)), VIOLET, DEEP, 0.08, spec=0.2)
    half = [(0, -0.40), (0.15, -0.46), (0.30, -0.38), (0.45, -0.22), (0.50, 0.02), (0.44, 0.24), (0.31, 0.36), (0.27, 0.58), (0.19, 0.46), (0.11, 0.64), (0.05, 0.50), (0, 0.56)]
    face = half + [(-x, y) for x, y in half[-2:0:-1]]
    horn = [(0.24, -0.40), (0.38, -0.58), (0.44, -0.82), (0.58, -0.56), (0.52, -0.28), (0.44, -0.18)]
    eyes, cut = [], []
    for s in (-1, 1):
        p.relief(mask(spline([(s * x, y) for x, y in horn], True)), PALE, VIOLET, 0.07, spec=0.8)
        eye = spline([(s * 0.07, 0.10), (s * 0.19, -0.02), (s * 0.40, -0.16), (s * 0.41, 0.02), (s * 0.27, 0.15)], True)
        eyes.append(eye)
        cut.append(eye)
    cut.append(np.array([(0, 0.18), (0.052, 0.31), (-0.052, 0.31)]))
    m = mask(np.array(face), cut=cut)
    p.over(NIGHT, mask(np.array(face)))
    p.relief(m, PALE, LILAC, 0.11, shadow=0, spec=0.7)
    for s in (-1, 1):  # 眉骨压下来的一道、颧上一道
        p.over((84, 48, 160), mask(ribbon([(s * 0.05, 0.02), (s * 0.20, -0.12), (s * 0.44, -0.25)], lambda t: 0.017 * math.sin(math.pi * t ** 0.7) + 0.002)) * 0.85)
        p.over((104, 66, 186), mask(ribbon([(s * 0.42, 0.10), (s * 0.30, 0.25), (s * 0.23, 0.42)], lambda t: 0.013 * math.sin(math.pi * t) + 0.002)) * 0.7)
        p.over((104, 66, 186), mask(ribbon([(s * 0.10, 0.34), (s * 0.13, 0.46), (s * 0.11, 0.60)], lambda t: 0.010 * math.sin(math.pi * t) + 0.002)) * 0.8)
    p.over((104, 66, 186), mask(ribbon([(0, -0.38), (0, -0.24), (0, -0.06)], lambda t: 0.014 * math.sin(math.pi * t) + 0.002)) * 0.7)
    for e in eyes:
        c = e.mean(0)
        p.shine(mask(e), (150, 70, 255), 0.035, 0.9)
        p.shine(mask(arc(c[0] * 0.96, c[1] + 0.01, 0.060, 0.034, 0, 360, -32 * np.sign(c[0]))), (246, 226, 255), 0.018, 1.25)
    return p.done()


def lotus():
    p = Plate()
    base = (0, 0.42)

    def petal(ang, ln, wide, top, low, spec=0.6, bend=0.0):
        q = np.r_[spline([(0, 0), (wide * 0.82, -ln * 0.34), (wide * 0.74, -ln * 0.66), (bend, -ln)], False), spline([(bend, -ln), (-wide * 0.74, -ln * 0.66), (-wide * 0.82, -ln * 0.34), (0, 0)], False)]
        p.relief(mask(place(q, ang, base)), top, low, 0.09, spec=spec)
        for k in (-0.42, 0, 0.42):  # 瓣上的细筋
            v = ribbon(place([(0, -ln * 0.16), (wide * k, -ln * 0.52), (bend + wide * k * 0.25, -ln * 0.90)], ang, base), lambda t: 0.007 * math.sin(math.pi * t) + 0.001)
            p.over((90, 50, 176), mask(v) * 0.55)

    for a in (-82, 82):
        petal(a, 0.72, 0.17, VIOLET, DEEP, 0.3)
    for a in (-58, 58):
        petal(a, 0.86, 0.21, LILAC, DEEP, 0.4)
    for a in (-17, 17):
        petal(a, 0.98, 0.20, VIOLET, DEEP, 0.3)
    for a in (-33, 33):
        petal(a, 0.92, 0.22, (222, 204, 255), VIOLET, 0.6)
    petal(0, 0.96, 0.225, PALE, LILAC, 0.9)
    core = mask(arc(0, 0.36, 0.09, 0.06, 0, 360))
    p.shine(core, (216, 170, 255), 0.09, 1.5)
    p.shine(core, (255, 250, 255), 0.02, 1.0)
    for r, w, a in ((0.74, 0.020, 0.95), (0.50, 0.014, 0.75)):  # 托着它的两道水纹
        p.relief(mask(crescent(0, 0.50, r, 12, 168, w * 2.4, 0, 0.26)), PALE, VIOLET, 0.02, shadow=0.2, spec=0.3)
    return p.done()


def sun():
    p = Plate()
    r, a = np.hypot(X, Y), np.arctan2(Y, X)
    # 日冕：绕着圆周的火舌，长短由噪声给
    na = noise(26, 11, (1.4, 1)); nb = noise(60, 12, (1.2, 1))
    u = ((a + math.pi) / (2 * math.pi) * (N - 2)).astype(np.float32)
    ring = lambda n, row: 0.5 * (cv2.remap(n, u, np.full_like(u, row), cv2.INTER_LINEAR) + cv2.remap(n, N - 1 - u, np.full_like(u, row), cv2.INTER_LINEAR))
    reach = 0.10 + 0.40 * ring(na, 100.0) ** 1.6 + 0.12 * ring(nb, 300.0)
    d = (r - 0.47) / reach
    corona = np.clip(1 - d, 0, 1) ** 1.7 * (r > 0.40)
    p.over(np.stack([150 + 100 * corona, 92 + 150 * corona ** 1.4, 246 + 9 * corona], -1), np.clip(corona * 1.5, 0, 1))
    for i in range(12):  # 几道收得很尖的日珥
        t = i * 30 + 11 * math.sin(i * 2.3)
        ln = 0.18 + 0.15 * abs(math.sin(i * 1.7 + 0.6))
        q = place([(0.46, -0.050), (0.46 + ln * 0.55, -0.012), (0.46 + ln, 0.045), (0.46 + ln * 0.45, 0.036), (0.46, 0.058)], t)
        p.relief(mask(spline(q, True)), SILVER, VIOLET, 0.03, shadow=0, spec=0.4, axis=(math.cos(math.radians(t)), math.sin(math.radians(t))))
    rim = np.exp(-((r - 0.475) / 0.022) ** 2)
    p.over((255, 250, 255), rim * (0.62 + 0.38 * np.cos(a + 0.75)))
    hole = np.clip((0.462 - r) * K + 0.5, 0, 1)
    p.over(np.stack([10 + 10 * r, 5 + 4 * r, 20 + 26 * r], -1) * 1.0, hole)
    p.over((130, 84, 220), hole * np.exp(-((r - 0.44) / 0.05) ** 2) * 0.55 * np.clip(0.4 + 0.6 * np.cos(a - 2.4), 0, 1))
    # 当中裂开的一线
    crack = ribbon([(-0.05, -0.33), (0.035, -0.14), (-0.030, 0.02), (0.045, 0.17), (-0.02, 0.33)], lambda t: 0.026 * math.sin(math.pi * t) ** 1.2 + 0.001)
    p.shine(mask(crack), (156, 84, 255), 0.05, 1.5)
    p.over((255, 250, 255), mask(crack))
    star(p, 0.345, -0.325, 0.40)
    p.shine(mask(arc(0.345, -0.325, 0.09, 0.09, 0, 360)), (255, 250, 255), 0.05, 1.1)
    return p.done()


def main():
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../app/src/main/assets/art/keys.webp")
    cells = [globals()[n]() for n in ORDER]
    sheet = np.vstack([np.hstack(cells[i:i + 3]) for i in (0, 3, 6)])
    a = np.clip(sheet[..., 3:], 0, 1)
    rgb = np.where(a > 1e-3, sheet[..., :3] / np.maximum(a, 1e-3), 0)
    img = np.dstack([np.clip(rgb, 0, 1)[..., ::-1], a])
    img = (img * 255 + 0.5).astype(np.uint8)
    cv2.imwrite(root, img, [cv2.IMWRITE_WEBP_QUALITY, 90])
    print(os.path.getsize(root) // 1024, "KB")
    if len(sys.argv) > 1:
        base = cells[0]
        tiles = []
        for bg in ((236, 232, 240), (150, 90, 90)):
            row = []
            for c in cells[1:]:
                t = np.full((CELL, CELL, 3), bg, np.float32) / 255
                for layer in (base, c):
                    t = layer[..., :3] + t * (1 - layer[..., 3:])
                row.append(t)
            tiles.append(np.hstack(row))
        cv2.imwrite(sys.argv[1], (np.clip(np.vstack(tiles), 0, 1)[..., ::-1] * 255).astype(np.uint8))


if __name__ == "__main__":
    main()
