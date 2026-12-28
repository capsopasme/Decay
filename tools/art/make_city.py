#!/usr/bin/env python3
# 灯城（万灯夜）的素材，整套用笔画出来。和雕刻那一路用同一种贴图约定：R 主光、G 天光、B 料子、A 覆盖，
# 手机上由 RELIEF 着色器按天色上色。这里 B=0 是石木瓦（靛青），B=1 是透着火光的东西（窗、灯笼、梅花）。
# 用法：python3 tools/art/make_city.py
import math, os, random
import cairocffi as cairo
import cv2
import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../..'))
ART = ROOT + '/app/src/main/assets/art'
TAU = math.pi * 2


class Sheet:
    """一张画布。wrap 为真时左右接得上：靠边的东西在另一头再画一遍。"""

    def __init__(self, w, h, wrap=False):
        self.W, self.H, self.wrap = w, h, wrap
        self.surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, w, h)
        self.c = cairo.Context(self.surf)

    def put(self, x, half, fn):
        for dx in ((-self.W, 0, self.W) if self.wrap else (0,)):
            if x + dx + half > 0 and x + dx - half < self.W:
                fn(self.c, x + dx)

    def rgba(self):
        self.surf.flush()
        a = np.frombuffer(self.surf.get_data(), np.uint8).reshape(self.H, self.W, 4)
        al = a[..., 3].astype(np.float32)
        out = np.zeros((self.H, self.W, 4), np.uint8)
        for i, j in ((0, 2), (1, 1), (2, 0)):
            out[..., i] = np.clip(a[..., j] * 255.0 / np.maximum(al, 1), 0, 255)
        out[..., 3] = a[..., 3]
        return out


def ink(c, k, g, m=0.0, a=1.0):
    c.set_source_rgba(k, g, m, a)


def grad(c, x0, y0, x1, y1, stops):
    p = cairo.LinearGradient(x0, y0, x1, y1)
    for t, k, g, m, a in stops:
        p.add_color_stop_rgba(t, k, g, m, a)
    c.set_source(p)


def radial(c, x, y, r, stops):
    p = cairo.RadialGradient(x, y, 0, x, y, r)
    for t, k, g, m, a in stops:
        p.add_color_stop_rgba(t, k, g, m, a)
    c.set_source(p)


def poly(c, pts):
    c.move_to(*pts[0])
    for p in pts[1:]:
        c.line_to(*p)
    c.close_path()


def rect(c, x0, y0, x1, y1, k, g, m=0.0, a=1.0):
    ink(c, k, g, m, a)
    c.rectangle(x0, y0, x1 - x0, y1 - y0)
    c.fill()


def line(c, pts, width, k, g, m=0.0, a=1.0):
    ink(c, k, g, m, a)
    c.set_line_width(width)
    c.set_line_cap(cairo.LINE_CAP_ROUND)
    c.move_to(*pts[0])
    for p in pts[1:]:
        c.line_to(*p)
    c.stroke()


# ---------------------------------------------------------------- 零件

def lantern(c, x, y, r, k=1.0, cord=0.0):
    """红灯笼：中间亮黄、边上深红。cord 是上头那根绳有多长"""
    if cord > 0:
        line(c, [(x, y - r * 1.2 - cord), (x, y - r)], max(1.0, r * 0.12), 0.10, 0.30)
    c.save()
    c.translate(x, y)
    c.scale(1.0, 1.08)
    radial(c, -r * 0.12, r * 0.08, r * 1.12, [(0, 0.95 * k, 0.95, 1, 1), (0.45, 0.55 * k, 0.80, 1, 1), (1, 0.04, 0.50, 1, 1)])
    c.arc(0, 0, r, 0, TAU)
    c.fill()
    if r > 5:
        for s in (0.38, 0.75):
            c.save()
            c.scale(s, 1)
            ink(c, 0.05, 0.40, 1, 0.55)
            c.set_line_width(max(0.7, r * 0.07 / s))
            c.arc(0, 0, r * 0.98, 0, TAU)
            c.stroke()
            c.restore()
    c.restore()
    rect(c, x - r * 0.46, y - r * 1.20, x + r * 0.46, y - r * 0.94, 0.62, 0.60)
    rect(c, x - r * 0.46, y + r * 0.96, x + r * 0.46, y + r * 1.20, 0.45, 0.45)
    if r > 4:
        line(c, [(x, y + r * 1.2), (x, y + r * 2.0)], max(1.0, r * 0.22), 0.14, 0.55, 1, 0.9)


def window(c, x0, y0, x1, y1, rng, warm=1.0):
    """亮着灯的花格窗"""
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    rect(c, x0 - 2, y0 - 2, x1 + 2, y1 + 2, 0.30, 0.45)
    k = warm * (0.72 + 0.28 * rng.random())
    radial(c, cx, cy + (y1 - y0) * 0.15, max(x1 - x0, y1 - y0) * 0.75, [(0, 0.92 * k, 0.95, 1, 1), (1, 0.34 * k, 0.60, 1, 1)])
    c.rectangle(x0, y0, x1 - x0, y1 - y0)
    c.fill()
    w, h = x1 - x0, y1 - y0
    if w >= 8:
        t = max(0.8, w * 0.07)
        for i in (1, 2):
            line(c, [(x0 + w * i / 3, y0), (x0 + w * i / 3, y1)], t, 0.10, 0.30, 0, 0.85)
        line(c, [(x0, y0 + h * 0.3), (x1, y0 + h * 0.3)], t, 0.10, 0.30, 0, 0.85)
        if h > 18:
            line(c, [(x0, y0 + h * 0.7), (x1, y0 + h * 0.7)], t, 0.10, 0.30, 0, 0.85)


def wall(c, cx, hw, top, bottom, rng, lit=0.6, shade=1.0, warm=1.0):
    """屋身：木柱分开间，窗里有的亮有的黑"""
    grad(c, cx, top, cx, bottom, [(0, 0.06 * shade, 0.26 * shade, 0, 1), (0.3, 0.18 * shade, 0.46 * shade, 0, 1), (1, 0.12 * shade, 0.34 * shade, 0, 1)])
    c.rectangle(cx - hw, top, hw * 2, bottom - top)
    c.fill()
    bays = max(1, int(hw * 2 // 30))
    bw = hw * 2 / bays
    h = bottom - top
    for i in range(bays):
        x = cx - hw + i * bw
        if h > 18:
            wy0, wy1 = top + h * 0.26, top + h * (0.74 if h < 60 else 0.62)
            if rng.random() < lit:
                window(c, x + bw * 0.22, wy0, x + bw * 0.78, wy1, rng, warm)
            else:
                rect(c, x + bw * 0.22, wy0, x + bw * 0.78, wy1, 0.04, 0.20 * shade)
    for i in range(bays + 1):
        x = cx - hw + i * bw
        rect(c, x - 2.2, top, x + 2.2, bottom, 0.14 * shade, 0.30 * shade)
        rect(c, x + 0.6, top, x + 2.2, bottom, 0.48 * shade, 0.55 * shade)
    rect(c, cx - hw - 3, bottom - 5, cx + hw + 3, bottom, 0.38 * shade, 0.60 * shade)


def roof(c, cx, eave, hw, rise, lift, shade=1.0, ornaments=True):
    """歇山顶：两头起翘，瓦垄一道道，檐口一排瓦当"""
    ridge = hw * 0.54
    top = eave - rise
    tip = hw * 1.16
    # 檐下的影子
    grad(c, cx, eave, cx, eave + rise * 0.34, [(0, 0.02, 0.10, 0, 0.92), (1, 0.02, 0.14, 0, 0.0)])
    c.rectangle(cx - hw * 0.92, eave, hw * 1.84, rise * 0.34)
    c.fill()

    def outline():
        c.move_to(cx - tip, eave - lift)
        c.curve_to(cx - hw * 0.86, eave - lift * 0.12, cx - ridge - hw * 0.10, eave - rise * 0.42, cx - ridge, top)
        c.line_to(cx + ridge, top)
        c.curve_to(cx + ridge + hw * 0.10, eave - rise * 0.42, cx + hw * 0.86, eave - lift * 0.12, cx + tip, eave - lift)
        c.curve_to(cx + hw * 0.92, eave + rise * 0.08, cx + hw * 0.72, eave + rise * 0.10, cx + hw * 0.5, eave + rise * 0.07)
        c.line_to(cx - hw * 0.5, eave + rise * 0.07)
        c.curve_to(cx - hw * 0.72, eave + rise * 0.10, cx - hw * 0.92, eave + rise * 0.08, cx - tip, eave - lift)
        c.close_path()

    grad(c, cx, top, cx, eave, [(0, 0.66 * shade, 0.92 * shade, 0, 1), (0.55, 0.34 * shade, 0.66 * shade, 0, 1), (1, 0.22 * shade, 0.50 * shade, 0, 1)])
    outline()
    c.fill()
    c.save()
    outline()
    c.clip()
    step = max(6.0, min(11.0, hw / 9))
    n = max(2, int(ridge / step))
    for i in range(-n, n + 1):
        t = i / n
        xt, xb = cx + t * ridge, cx + t * hw * 1.04
        c.set_line_width(step * 0.34)
        ink(c, 0.80 * shade, 0.92 * shade, 0, 0.42)
        c.move_to(xt, top)
        c.curve_to(xt + t * 3, top + rise * 0.55, xb - t * hw * 0.10, eave - rise * 0.16, xb, eave + rise * 0.10)
        c.stroke()
        ink(c, 0.02, 0.18, 0, 0.45)
        c.move_to(xt - step * 0.36, top)
        c.curve_to(xt - step * 0.36 + t * 3, top + rise * 0.55, xb - step * 0.36 - t * hw * 0.10, eave - rise * 0.16, xb - step * 0.36, eave + rise * 0.10)
        c.stroke()
    grad(c, cx - tip, top, cx + tip, top, [(0, 0.02, 0.14, 0, 0.42), (0.5, 0.0, 0.0, 0, 0.0), (1, 0.85 * shade, 0.75 * shade, 0, 0.30)])
    c.rectangle(cx - tip, top - 4, tip * 2, rise + 16)
    c.fill()
    c.restore()
    if hw > 18:
        x = -hw * 0.9
        while x <= hw * 0.9:
            t = abs(x) / tip
            y = eave + rise * 0.07 - lift * max(0.0, t - 0.55) ** 2 * 3.6
            ink(c, (0.55 + 0.25 * (x > 0)) * shade, 0.70 * shade)
            c.arc(cx + x, y, max(1.4, step * 0.22), 0, TAU)
            c.fill()
            x += step
    # 檐脊的亮线
    c.set_line_width(max(1.4, rise * 0.06))
    ink(c, 0.86 * shade, 0.88 * shade)
    c.move_to(cx + ridge, top)
    c.curve_to(cx + ridge + hw * 0.10, eave - rise * 0.42, cx + hw * 0.86, eave - lift * 0.12, cx + tip, eave - lift)
    c.stroke()
    ink(c, 0.34 * shade, 0.72 * shade)
    c.move_to(cx - ridge, top)
    c.curve_to(cx - ridge - hw * 0.10, eave - rise * 0.42, cx - hw * 0.86, eave - lift * 0.12, cx - tip, eave - lift)
    c.stroke()
    # 正脊
    t = max(3.0, rise * 0.16)
    rect(c, cx - ridge - 4, top - t * 0.7, cx + ridge + 4, top + t * 0.3, 0.20 * shade, 0.46 * shade)
    rect(c, cx - ridge - 4, top - t * 0.7, cx + ridge + 4, top - t * 0.3, 0.88 * shade, 0.95 * shade)
    if ornaments and hw > 24:
        for s in (-1, 1):
            x = cx + s * (ridge + 2)
            poly(c, [(x - s * 4, top - t * 0.6), (x + s * 5, top - t * 0.6), (x + s * 7, top - t * 2.6), (x + s * 2, top - t * 1.7), (x - s * 4, top - t * 1.5)])
            ink(c, (0.70 if s > 0 else 0.30) * shade, 0.72 * shade)
            c.fill()
            line(c, [(cx + s * tip, eave - lift), (cx + s * (tip + lift * 0.28), eave - lift * 1.5)], max(1.5, rise * 0.07), (0.8 if s > 0 else 0.35) * shade, 0.8 * shade)


def house(c, cx, base, hw, h, rng, lit, shade, floors=1, warm=1.0):
    y = base
    w = hw
    for f in range(floors):
        fh = h * (1.0 - 0.10 * f)
        wall(c, cx, w * 0.82, y - fh * 0.62, y, rng, lit, shade, warm)
        roof(c, cx, y - fh * 0.62, w, fh * 0.40, fh * 0.17, shade, floors == 1 or f == floors - 1)
        y -= fh * 0.96
        w *= 0.82
    return y


def pagoda(c, cx, base, tiers, w, th, rng, shade=1.0, lit=0.75):
    y = base
    for i in range(tiers):
        k = 1 - i * 0.085
        hw = w * 0.36 * k
        wall(c, cx, hw, y - th * 0.66, y, rng, 0.0, shade)
        if rng.random() < lit:
            ww = hw * 0.34
            c.save()
            c.rectangle(cx - ww - 3, y - th * 0.56, ww * 2 + 6, th * 0.50)
            c.clip()
            radial(c, cx, y - th * 0.24, th * 0.40, [(0, 0.95, 0.95, 1, 1), (1, 0.30, 0.55, 1, 1)])
            c.arc(cx, y - th * 0.30, ww, math.pi, TAU)
            c.line_to(cx + ww, y - th * 0.08)
            c.line_to(cx - ww, y - th * 0.08)
            c.close_path()
            c.fill()
            c.restore()
        roof(c, cx, y - th * 0.66, w * 0.56 * k, th * 0.34, th * 0.19, shade, False)
        if i < tiers - 1 and th > 40:
            for s in (-1, 1):
                lantern(c, cx + s * w * 0.56 * k * 1.12, y - th * 0.66 - th * 0.19 + th * 0.16, max(2.2, th * 0.055), 0.9)
        y -= th * 0.90
    y += th * 0.24 - th * 0.34
    line(c, [(cx, y + 6), (cx, y - th * 0.95)], max(2.0, th * 0.07), 0.62 * shade, 0.82 * shade)
    for i in range(4):
        c.save()
        c.translate(cx, y - th * (0.10 + 0.17 * i))
        c.scale(1, 0.42)
        ink(c, 0.78 * shade, 0.86 * shade)
        c.arc(0, 0, th * (0.17 - 0.028 * i), 0, TAU)
        c.fill()
        c.restore()
    ink(c, 0.95, 0.95, 1)
    c.arc(cx, y - th * 0.98, max(2.0, th * 0.06), 0, TAU)
    c.fill()


def festoon(c, x0, y0, x1, y1, sag, n, r, k=0.9):
    """两点之间挂一串小灯笼"""
    pts = [(x0 + (x1 - x0) * t / 20, y0 + (y1 - y0) * t / 20 + sag * 4 * (t / 20) * (1 - t / 20)) for t in range(21)]
    line(c, pts, 1.3, 0.16, 0.40, 0, 0.9)
    for i in range(1, n + 1):
        t = i / (n + 1)
        x, y = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t + sag * 4 * t * (1 - t)
        lantern(c, x, y + r * 1.5, r, k)


def willow(c, x, base, h, rng, shade=1.0):
    top = base - h
    line(c, [(x, base), (x - 5, base - h * 0.35), (x + 7, base - h * 0.64)], h * 0.075, 0.16 * shade, 0.34 * shade)
    line(c, [(x + 2, base), (x - 3, base - h * 0.35), (x + 9, base - h * 0.64)], h * 0.022, 0.58 * shade, 0.62 * shade)
    for dx, dy in ((-0.20, 0.82), (0.24, 0.80), (0.02, 0.92), (-0.08, 0.70)):
        line(c, [(x + 7, base - h * 0.64), (x + h * dx * 0.6, base - h * (dy - 0.04)), (x + h * dx, base - h * dy + 8)], h * 0.02, 0.14 * shade, 0.34 * shade)
    for i in range(150):
        u = rng.random() * 2 - 1
        sx = x + u * h * 0.44 + rng.uniform(-5, 5)
        sy = top + u * u * h * 0.22 + rng.random() * h * 0.16
        ln = h * rng.uniform(0.18, 0.52)
        bend = u * h * 0.07 + rng.uniform(-6, 6)
        lit = 0.5 + 0.5 * u
        c.set_line_width(rng.uniform(1.0, 2.2))
        grad(c, sx, sy, sx + bend, sy + ln, [(0, (0.22 + 0.42 * lit) * shade, (0.55 + 0.3 * rng.random()) * shade, 0, 0.95), (1, (0.12 + 0.3 * lit) * shade, 0.40 * shade, 0, 0.0)])
        c.move_to(sx, sy)
        c.curve_to(sx + bend * 0.7, sy + ln * 0.2, sx + bend, sy + ln * 0.6, sx + bend, sy + ln)
        c.stroke()


# ---------------------------------------------------------------- 长卷

def ridge_line(rng, W, base, amp, terms):
    ph = [(rng.random() * TAU, k, a) for k, a in terms]

    def y(x):
        s = 0.0
        for p, k, a in ph:
            t = (x / W) * k + p / TAU
            tri = abs((t % 1.0) * 2 - 1)
            s += a * tri
        return base - amp * s
    return y


def mountains(s, rng, y, k0, g0):
    c = s.c
    pts = [(x, y(x)) for x in range(-4, s.W + 9, 4)]
    top = min(p[1] for p in pts)
    grad(c, 0, top, 0, s.H, [(0, k0, g0, 0, 1), (0.45, k0 * 0.55, g0 * 0.72, 0, 1), (1, k0 * 0.25, g0 * 0.45, 0, 1)])
    poly(c, pts + [(s.W + 8, s.H + 4), (-4, s.H + 4)])
    c.fill()
    c.save()
    poly(c, pts + [(s.W + 8, s.H + 4), (-4, s.H + 4)])
    c.clip()
    # 向着月亮（右边）的坡面提亮，脊线往下拖出几道沟
    peaks = [i for i in range(3, len(pts) - 3) if pts[i][1] <= min(p[1] for p in pts[i - 3:i + 4])]
    for i in peaks:
        px, py = pts[i]
        run = []
        j = i
        while j < len(pts) - 1 and pts[j + 1][1] >= pts[j][1] - 0.5 and j - i < 40:
            run.append(pts[j])
            j += 1
        if len(run) < 4:
            continue
        ex, ey = run[-1]
        grad(c, px, py, ex, ey + 70, [(0, 0.90, 0.92, 0, 0.55), (1, 0.45, 0.60, 0, 0.0)])
        poly(c, run + [(ex - 8, ey + 60), (px + (ex - px) * 0.35, py + (ey - py) * 0.9 + 80), (px - 4, py + 46)])
        c.fill()
        for q in range(2):
            x, yy = px + rng.uniform(-6, 24), py + rng.uniform(8, 26)
            line(c, [(x, yy), (x + rng.uniform(4, 16), yy + 34), (x + rng.uniform(6, 30), yy + 74)], rng.uniform(2, 4), 0.04, g0 * 0.55, 0, 0.35)
    c.restore()


def far_tile():
    rng = random.Random(11)
    s = Sheet(2048, 512, True)
    c = s.c
    y1 = ridge_line(rng, 2048, 372, 190, [(2, 0.55), (5, 0.30), (11, 0.15), (27, 0.05)])
    mountains(s, rng, y1, 0.34, 0.86)
    for x, n, th in ((240, 5, 30), (1180, 7, 34), (1720, 4, 26)):
        s.put(x, 90, lambda cc, px, x=x, n=n, th=th: pagoda(cc, px, y1(x) + 16, n, th * 1.9, th, random.Random(x), 0.66))
    y2 = ridge_line(rng, 2048, 452, 122, [(3, 0.50), (7, 0.32), (17, 0.13), (41, 0.05)])
    mountains(s, rng, y2, 0.44, 0.64)
    # 山脚下的村子：零星几点灯
    for i in range(120):
        x, yy = rng.random() * 2048, 0
        yy = max(y2(x) + rng.uniform(16, 70), 420 + rng.random() * 70)
        r = rng.uniform(1.1, 2.4)
        s.put(x, 4, lambda cc, px: (ink(cc, 0.9, 0.9, 1, rng.uniform(0.6, 1.0)), cc.arc(px, min(yy, 500), r, 0, TAU), cc.fill()))
    for i in range(26):
        x = rng.random() * 2048
        base = max(y2(x) + 40, 452 + rng.random() * 30)
        hw, h, seed = rng.uniform(16, 30), rng.uniform(30, 46), rng.randrange(1 << 20)
        s.put(x, hw * 1.4, lambda cc, px: house(cc, px, base, hw, h, random.Random(seed), 0.75, 0.62))
    rect(c, 0, 496, 2048, 512, 0.10, 0.40)
    return s


def mid_tile():
    rng = random.Random(23)
    H = 640
    s = Sheet(2048, H, True)

    def row(base, hw, h, shade, lit, floors_odds, gap, seed, warm=1.0):
        x = rng.random() * 40
        while x < 2048:
            w = rng.uniform(*hw)
            hh = rng.uniform(*h)
            floors = 2 if rng.random() < floors_odds else 1
            sd = seed + int(x)
            b = base + rng.uniform(-10, 10)
            s.put(x, w * 1.5, lambda cc, px, w=w, hh=hh, floors=floors, sd=sd, b=b: (rect(cc, px - w * 0.82, b - 2, px + w * 0.82, H, 0.05 * shade, 0.30 * shade), house(cc, px, b, w, hh, random.Random(sd), lit, shade, floors, warm)))
            x += w * 2 * gap

    # 最后一排：矮、暗、密
    row(540, (34, 56), (58, 80), 0.56, 0.42, 0.25, 0.78, 100, 0.8)
    # 大塔
    s.put(1430, 130, lambda c, x: pagoda(c, x, 556, 7, 148, 62, random.Random(5), 0.82, 0.9))
    # 两座楼
    s.put(330, 140, lambda c, x: house(c, x, 570, 104, 108, random.Random(31), 0.85, 0.86, 3))
    s.put(950, 110, lambda c, x: house(c, x, 574, 80, 96, random.Random(47), 0.80, 0.80, 3))
    row(596, (40, 70), (62, 88), 0.76, 0.50, 0.18, 0.92, 300, 0.9)
    for x0, y0, x1, y1, sag, n in ((420, 420, 640, 500, 40, 6), (1030, 440, 1300, 468, 52, 8), (1570, 450, 1800, 520, 36, 6), (1880, 500, 2110, 478, 34, 5), (60, 512, 232, 462, 30, 4)):
        s.put((x0 + x1) / 2, (x1 - x0) / 2 + 20, lambda c, x, x0=x0, y0=y0, x1=x1, y1=y1, sag=sag, n=n: festoon(c, x - (x1 - x0) / 2, y0, x + (x1 - x0) / 2, y1, sag, n, 6.0, 0.9))
    row(636, (52, 88), (66, 96), 0.96, 0.46, 0.08, 1.16, 500)
    rect(s.c, 0, 628, 2048, H, 0.08, 0.34)
    return s


def hill_tile():
    rng = random.Random(41)
    H = 440
    s = Sheet(2048, H, True)
    # 墙后的树和屋
    for x, h in ((170, 210), (720, 170), (1270, 224), (1840, 180)):
        s.put(x, h * 0.62, lambda c, px, x=x, h=h: willow(c, px, 372, h, random.Random(x), 0.86))
    for x, w, h, fl in ((440, 84, 92, 2), (980, 66, 80, 1), (1540, 92, 90, 2), (2030, 60, 74, 1)):
        s.put(x, w * 1.5, lambda c, px, x=x, w=w, h=h, fl=fl: house(c, px, 364, w, h, random.Random(x + 3), 0.55, 0.92, fl, 0.9))
    # 城墙
    c = s.c
    top = 346
    grad(c, 0, top, 0, H, [(0, 0.34, 0.66, 0, 1), (0.3, 0.20, 0.50, 0, 1), (1, 0.06, 0.28, 0, 1)])
    c.rectangle(0, top, 2048, H - top)
    c.fill()
    bh = 19
    for j in range((H - top) // bh + 1):
        y = top + j * bh
        rect(c, 0, y, 2048, y + 1.6, 0.04, 0.22, 0, 0.8)
        x = (j % 2) * 24
        while x < 2048:
            rect(c, x, y, x + 1.6, y + bh, 0.04, 0.22, 0, 0.8)
            rect(c, x + 2, y + 2, x + 46, y + 4, 0.56, 0.72, 0, 0.30 * rng.random())
            x += 48
    x = 0
    while x < 2048:  # 垛口
        rect(c, x, top - 22, x + 40, top + 2, 0.18, 0.46)
        rect(c, x + 36, top - 22, x + 40, top + 2, 0.58, 0.66)
        rect(c, x - 2, top - 25, x + 42, top - 21, 0.78, 0.92)
        x += 64
    for x in range(110, 2048, 256):  # 墙上的灯
        s.put(x, 20, lambda cc, px: lantern(cc, px, top + 26, 8.5, 0.85, 16))
    for x0, y0, x1, y1, sag, n in ((520, 266, 900, 318, 34, 9), (1600, 262, 1980, 312, 30, 9)):
        s.put((x0 + x1) / 2, (x1 - x0) / 2 + 20, lambda cc, px, x0=x0, y0=y0, x1=x1, y1=y1, sag=sag, n=n: festoon(cc, px - (x1 - x0) / 2, y0, px + (x1 - x0) / 2, y1, sag, n, 5.5, 0.85))
    return s


def rock_tile():
    """路面底下的城墙砖：一层层青砖，棱上吃着月光"""
    rng = random.Random(53)
    s = Sheet(1024, 640, True)
    c = s.c
    rect(c, 0, 0, 1024, 640, 0.05, 0.22)
    bh = 40
    for j in range(16):
        y = j * bh
        x = (j % 2) * 44 + rng.uniform(-8, 8)
        first = x
        while x < first + 1024 - 1:
            w = rng.choice((72, 88, 96, 112))
            if x + w > first + 1024 - 40:
                w = first + 1024 - x
            seed = rng.randrange(1 << 20)

            def brick(cc, px, y=y, w=w, seed=seed):
                r = random.Random(seed)
                k, g = 0.34 + 0.18 * r.random(), 0.52 + 0.20 * r.random()
                x0, y0, x1, y1 = px - w / 2 + 2.5, y + 2.5, px + w / 2 - 2.5, y + bh - 2.5
                grad(cc, x0, y0, x0 + w * 0.3, y1, [(0, k + 0.10, g + 0.10, 0, 1), (1, k - 0.14, g - 0.16, 0, 1)])
                poly(cc, [(x0 + 3, y0), (x1 - 2, y0), (x1, y0 + 3), (x1, y1 - 2), (x1 - 3, y1), (x0 + 2, y1), (x0, y1 - 3), (x0, y0 + 2)])
                cc.fill()
                line(cc, [(x0 + 3, y0 + 1.2), (x1 - 3, y0 + 1.2)], 2.2, 0.82, 0.88, 0, 0.55)
                line(cc, [(x1 - 1.2, y0 + 3), (x1 - 1.2, y1 - 3)], 2.2, 0.90, 0.60, 0, 0.45)
                line(cc, [(x0 + 3, y1 - 1.2), (x1 - 3, y1 - 1.2)], 2.6, 0.02, 0.20, 0, 0.6)
                for q in range(r.randrange(3, 9)):
                    cc.arc(x0 + r.random() * (x1 - x0), y0 + r.random() * (y1 - y0), r.uniform(1, 3.4), 0, TAU)
                    ink(cc, 0.04, 0.26, 0, 0.45)
                    cc.fill()
                if r.random() < 0.14:
                    cx = x0 + r.random() * (x1 - x0)
                    line(cc, [(cx, y0), (cx + r.uniform(-8, 8), y0 + 14), (cx + r.uniform(-12, 12), y1)], 1.4, 0.02, 0.18, 0, 0.8)

            mid = (x + w / 2) % 1024
            s.put(mid, w, brick)
            x += w
    return s


def edge_tile():
    """路面：石板铺的檐口。第 126 行是地面"""
    rng = random.Random(61)
    s = Sheet(1024, 200, True)
    c = s.c
    G = 126
    # 石板缝里的几丛细草（很矮，不挡路）
    for i in range(46):
        x = rng.random() * 1024
        blades = [(rng.uniform(-5, 5), rng.uniform(-9, 9), rng.uniform(5, 15), rng.random()) for _ in range(rng.randrange(3, 7))]

        def tuft(cc, px, blades=blades):
            for dx, lean, h, lit in blades:
                line(cc, [(px + dx, G + 2), (px + dx + lean * 0.4, G - h * 0.6), (px + dx + lean, G - h)], 1.5, 0.2 + 0.45 * lit, 0.5 + 0.3 * lit, 0, 0.95)
        s.put(x, 20, tuft)
    # 望柱
    for x in (130, 642):
        def post(cc, px):
            rect(cc, px - 8, G - 26, px + 8, G + 2, 0.26, 0.56)
            rect(cc, px + 3, G - 26, px + 8, G + 2, 0.70, 0.66)
            rect(cc, px - 11, G - 30, px + 11, G - 25, 0.80, 0.90)
            ink(cc, 0.66, 0.84)
            cc.arc(px, G - 34, 6, 0, TAU)
            cc.fill()
        s.put(x, 16, post)
    # 石板面
    rect(c, 0, G, 1024, G + 13, 0.66, 0.90)
    rect(c, 0, G, 1024, G + 2.4, 0.95, 1.0)
    rect(c, 0, G + 10, 1024, G + 13, 0.40, 0.70)
    x = 0
    while x < 1024:
        w = rng.choice((56, 72, 88))
        if x + w > 1024 - 40:
            w = 1024 - x
        rect(c, x, G, x + 2, G + 13, 0.10, 0.34)
        rect(c, x + 2, G + 2, x + 4, G + 13, 0.90, 0.90, 0, 0.6)
        x += w
    # 枋子和椽头
    grad(c, 0, G + 13, 0, G + 34, [(0, 0.22, 0.46, 0, 1), (1, 0.10, 0.30, 0, 1)])
    c.rectangle(0, G + 13, 1024, 21)
    c.fill()
    for x in range(0, 1024, 32):
        rect(c, x + 6, G + 17, x + 22, G + 28, 0.30, 0.50)
        rect(c, x + 18, G + 17, x + 22, G + 28, 0.72, 0.62)
        rect(c, x + 6, G + 17, x + 22, G + 19, 0.70, 0.78, 0, 0.8)
    rect(c, 0, G + 33, 1024, G + 37, 0.56, 0.70)
    # 底下的影子与垂藤
    grad(c, 0, G + 37, 0, G + 62, [(0, 0.02, 0.14, 0, 0.9), (1, 0.02, 0.14, 0, 0.0)])
    c.rectangle(0, G + 37, 1024, 25)
    c.fill()
    for i in range(70):
        x = rng.random() * 1024
        h, bend, k = rng.uniform(10, 32), rng.uniform(-7, 7), rng.random()
        s.put(x, 16, lambda cc, px: line(cc, [(px, G + 34), (px + bend * 0.5, G + 34 + h * 0.6), (px + bend, G + 34 + h)], 1.6, 0.14 + 0.3 * k, 0.36 + 0.3 * k, 0, 0.9))
    return s


# ---------------------------------------------------------------- 零件图集

def isle(w, seed):
    """半空里的屋脊：面上能跑，底下是起翘的檐、斗拱和一截亮灯的阁楼，往下化进雾里。落脚点在面的正中"""
    rng = random.Random(seed)
    s = Sheet(w, 232)
    c = s.c
    cx, top = w / 2, 20
    hw = w / 2 - 6
    # 阁楼
    bw = hw * (0.52 if w < 500 else 0.62)
    wall(c, cx, bw, top + 62, top + 142, rng, 0.75, 0.92)
    roof(c, cx, top + 142, bw * 1.08, 24, 15, 0.82, False)
    wall(c, cx, bw * 0.72, top + 160, top + 204, rng, 0.45, 0.70, 0.8)
    # 斗拱
    n = max(3, int(bw * 2 // 44))
    for i in range(n + 1):
        x = cx - bw + i * bw * 2 / n
        for j, ww in enumerate((17, 12, 7)):
            rect(c, x - ww, top + 56 + j * 7, x + ww, top + 62 + j * 7, 0.20 + 0.1 * j, 0.40)
            rect(c, x + ww - 4, top + 56 + j * 7, x + ww, top + 62 + j * 7, 0.70, 0.62)
    # 大檐：面是平的，两头翘
    lip = [(cx - hw - 4, top + 24), (cx - hw * 0.93, top + 34), (cx - hw * 0.84, top + 8), (cx - hw * 0.8, top)]

    def brim():
        c.move_to(*lip[0])
        c.curve_to(cx - hw * 0.93, top + 28, cx - hw * 0.90, top + 2, cx - hw * 0.82, top)
        c.line_to(cx + hw * 0.82, top)
        c.curve_to(cx + hw * 0.90, top + 2, cx + hw * 0.93, top + 28, cx + hw + 4, top + 24)
        c.curve_to(cx + hw * 0.92, top + 52, cx + hw * 0.8, top + 58, cx + hw * 0.66, top + 56)
        c.line_to(cx - hw * 0.66, top + 56)
        c.curve_to(cx - hw * 0.8, top + 58, cx - hw * 0.92, top + 52, cx - hw - 4, top + 24)
        c.close_path()

    grad(c, cx, top, cx, top + 58, [(0, 0.72, 0.95, 0, 1), (0.45, 0.34, 0.66, 0, 1), (1, 0.18, 0.44, 0, 1)])
    brim()
    c.fill()
    c.save()
    brim()
    c.clip()
    x = -hw
    while x <= hw:
        t = x / hw
        line(c, [(cx + x * 0.94, top + 8), (cx + x * 0.98, top + 30), (cx + x * 1.04, top + 56)], 3.8, 0.82, 0.92, 0, 0.40)
        line(c, [(cx + x * 0.94 - 4, top + 8), (cx + x * 0.98 - 4, top + 30), (cx + x * 1.04 - 4, top + 56)], 3.4, 0.02, 0.16, 0, 0.5)
        x += 12
    grad(c, cx - hw, 0, cx + hw, 0, [(0, 0.02, 0.14, 0, 0.45), (0.5, 0, 0, 0, 0), (1, 0.9, 0.8, 0, 0.28)])
    c.rectangle(cx - hw - 8, top, hw * 2 + 16, 62)
    c.fill()
    c.restore()
    x = -hw * 0.86
    while x <= hw * 0.86:
        ink(c, 0.56 + 0.28 * (x > 0), 0.72)
        c.arc(cx + x, top + 56, 3.0, 0, TAU)
        c.fill()
        x += 12
    rect(c, cx - hw * 0.82, top, cx + hw * 0.82, top + 9, 0.40, 0.66)
    rect(c, cx - hw * 0.82, top, cx + hw * 0.82, top + 3, 0.95, 1.0)
    for sx in (-1, 1):  # 翘角
        line(c, [(cx + sx * (hw + 2), top + 25), (cx + sx * (hw + 5), top + 8)], 4.5, 0.82 if sx > 0 else 0.36, 0.82)
        lantern(c, cx + sx * hw * 0.80, top + 82, 10, 0.95, 14)
    # 往下化掉
    c.set_operator(cairo.OPERATOR_DEST_OUT)
    grad(c, cx, top + 150, cx, top + 208, [(0, 0, 0, 0, 0), (1, 0, 0, 0, 1)])
    c.rectangle(0, top + 150, w, 90)
    c.fill()
    c.set_operator(cairo.OPERATOR_OVER)
    return s, (cx, top)


def stone_lantern():
    s = Sheet(130, 190)
    c = s.c
    x = 65
    for x0, x1, y0, y1 in ((-38, 38, 176, 188), (-28, 28, 164, 176), (-11, 11, 104, 164), (-30, 30, 92, 106)):
        grad(c, x + x0, y0, x + x1, y0, [(0, 0.10, 0.40, 0, 1), (0.6, 0.30, 0.60, 0, 1), (1, 0.82, 0.70, 0, 1)])
        c.rectangle(x + x0, y0, x1 - x0, y1 - y0)
        c.fill()
        rect(c, x + x0, y0, x + x1, y0 + 2.5, 0.80, 0.92)
    rect(c, x - 22, 58, x + 22, 92, 0.24, 0.50)
    radial(c, x, 76, 22, [(0, 1.0, 1.0, 1, 1), (1, 0.42, 0.62, 1, 1)])
    c.rectangle(x - 13, 64, 26, 24)
    c.fill()
    line(c, [(x, 64), (x, 88)], 2, 0.1, 0.3)
    line(c, [(x - 13, 76), (x + 13, 76)], 2, 0.1, 0.3)
    roof(c, x, 58, 40, 26, 13, 1.0, False)
    ink(c, 0.7, 0.85)
    c.arc(x, 24, 7, 0, TAU)
    c.fill()
    return s, (x, 184)


def plum():
    """一树红梅"""
    rng = random.Random(71)
    s = Sheet(300, 300)
    c = s.c
    tips = []

    def branch(x, y, ang, ln, wd, depth):
        ex, ey = x + math.cos(ang) * ln, y - math.sin(ang) * ln
        mx, my = (x + ex) / 2 + rng.uniform(-ln, ln) * 0.18, (y + ey) / 2 + rng.uniform(-ln, ln) * 0.12
        line(c, [(x, y), (mx, my), (ex, ey)], wd, 0.14, 0.34)
        line(c, [(x + wd * 0.25, y), (mx + wd * 0.25, my), (ex + wd * 0.2, ey)], max(1.0, wd * 0.25), 0.62, 0.66)
        tips.extend([(mx, my), (ex, ey)])
        if depth > 0:
            for d in (-1, 1):
                branch(ex, ey, ang + d * rng.uniform(0.35, 0.85), ln * rng.uniform(0.62, 0.8), wd * 0.6, depth - 1)

    branch(146, 296, 1.66, 84, 19, 0)
    branch(140, 214, 2.25, 66, 11, 3)
    branch(140, 214, 1.00, 72, 12, 3)
    for x, y in tips:
        for q in range(rng.randrange(2, 6)):
            px, py, r = x + rng.uniform(-13, 13), y + rng.uniform(-12, 12), rng.uniform(2.6, 5.2)
            k = rng.uniform(0.04, 0.40)
            for p in range(5):
                ink(c, k, 0.62, 0.74, 0.97)
                c.arc(px + math.cos(p * TAU / 5) * r * 0.62, py + math.sin(p * TAU / 5) * r * 0.62, r * 0.55, 0, TAU)
                c.fill()
            ink(c, 0.95, 0.9, 1)
            c.arc(px, py, r * 0.3, 0, TAU)
            c.fill()
    return s, (146, 294)


def lamp_pole():
    """挑着两盏灯笼的木杆"""
    s = Sheet(190, 300)
    c = s.c
    line(c, [(95, 296), (95, 30)], 9, 0.16, 0.36)
    line(c, [(98, 296), (98, 30)], 2.6, 0.66, 0.66)
    line(c, [(30, 62), (162, 62)], 6, 0.18, 0.40)
    line(c, [(30, 60), (162, 60)], 2, 0.80, 0.85)
    roof(c, 95, 36, 26, 18, 9, 1.0, False)
    lantern(c, 40, 106, 19, 1.0, 22)
    lantern(c, 150, 114, 19, 1.0, 30)
    rect(c, 80, 284, 112, 298, 0.34, 0.60)
    return s, (95, 296)


def big_pagoda():
    s = Sheet(260, 540)
    pagoda(s.c, 130, 538, 6, 150, 70, random.Random(83), 1.0, 0.95)
    return s, (130, 536)


def paifang():
    """三间牌坊"""
    rng = random.Random(91)
    s = Sheet(520, 380)
    c = s.c
    base = 376
    for x, h in ((70, 236), (186, 284), (334, 284), (450, 236)):
        rect(c, x - 11, base - h, x + 11, base, 0.20, 0.42)
        rect(c, x + 4, base - h, x + 11, base, 0.74, 0.66)
        rect(c, x - 19, base - 30, x + 19, base, 0.30, 0.56)
        rect(c, x - 19, base - 32, x + 19, base - 28, 0.80, 0.90)
    for x0, x1, y in ((70, 186, 168), (334, 450, 168), (186, 334, 118)):
        rect(c, x0, y, x1, y + 17, 0.28, 0.52)
        rect(c, x0, y, x1, y + 3, 0.78, 0.90)
        rect(c, x0, y + 28, x1, y + 38, 0.20, 0.44)
    rect(c, 224, 138, 296, 176, 0.14, 0.34)
    window(c, 230, 144, 290, 170, rng, 0.55)
    roof(c, 128, 166, 76, 34, 19, 1.0)
    roof(c, 392, 166, 76, 34, 19, 1.0)
    roof(c, 260, 110, 104, 46, 26, 1.0)
    for x, y in ((128, 232), (392, 232), (222, 218), (298, 218)):
        lantern(c, x, y, 14, 1.0, 16)
    return s, (260, 372)


def bridge():
    """石拱桥"""
    s = Sheet(620, 240)
    c = s.c
    base = 236

    def deck(x):
        t = (x - 310) / 300.0
        return 196 - 116 * max(0.0, 1 - t * t)

    pts = [(x, deck(x)) for x in range(10, 611, 6)]
    grad(c, 0, 70, 0, base, [(0, 0.44, 0.72, 0, 1), (1, 0.08, 0.32, 0, 1)])
    poly(c, pts + [(610, base), (10, base)])
    c.fill()
    c.set_operator(cairo.OPERATOR_DEST_OUT)
    ink(c, 0, 0, 0, 1)
    c.save()
    c.translate(310, base + 2)
    c.scale(1.34, 1)
    c.arc(0, 0, 118, math.pi, TAU)
    c.fill()
    c.restore()
    c.set_operator(cairo.OPERATOR_OVER)
    c.save()
    c.translate(310, base + 2)
    c.scale(1.34, 1)
    for r, k, g, w in ((121, 0.82, 0.90, 4), (134, 0.20, 0.40, 3)):
        ink(c, k, g)
        c.set_line_width(w)
        c.arc(0, 0, r, math.pi, TAU)
        c.stroke()
    c.restore()
    line(c, pts, 7, 0.76, 0.90)
    line(c, [(x, y - 26) for x, y in pts], 4.5, 0.62, 0.84)
    for i, x in enumerate(range(22, 611, 36)):
        y = deck(x)
        rect(c, x - 4, y - 32, x + 4, y, 0.30, 0.58)
        rect(c, x + 1, y - 32, x + 4, y, 0.74, 0.70)
        if i % 3 == 1:
            lantern(c, x, y - 44, 7.5, 0.9)
    return s, (310, 232)


def hang():
    """从画面顶上垂下来的一串灯笼，近得很"""
    s = Sheet(240, 250)
    c = s.c
    line(c, [(0, 6), (80, 26), (170, 24), (240, 4)], 3, 0.20, 0.34)
    lantern(c, 62, 96, 27, 0.78, 44)
    lantern(c, 138, 164, 32, 0.86, 98)
    lantern(c, 196, 70, 19, 0.70, 26)
    return s, (120, 0)


def drop_lamp():
    """城墙檐下挂的小灯笼"""
    s = Sheet(48, 80)
    lantern(s.c, 24, 42, 13, 0.92, 22)
    return s, (24, 4)


def pack(name, items, W=2048):
    """items: (名字, (画布, 落脚点))。按高矮一排排摆"""
    cuts = []
    for nm, (s, (ax, ay)) in items:
        im = s.rgba()
        a = im[..., 3] > 3
        ys, xs = np.where(a.any(1))[0], np.where(a.any(0))[0]
        x0, y0 = xs[0], ys[0]
        cuts.append((nm, im[y0:ys[-1] + 1, x0:xs[-1] + 1], ax - x0, ay - y0))
    order = sorted(range(len(cuts)), key=lambda i: -cuts[i][1].shape[0])
    x = y = rh = 0
    pos = {}
    P = 4
    for i in order:
        h, w = cuts[i][1].shape[:2]
        if x + w + P * 2 > W:
            x, y, rh = 0, y + rh, 0
        pos[i] = (x + P, y + P, w, h)
        x += w + P * 2
        rh = max(rh, h + P * 2)
    H = (y + rh + 63) // 64 * 64
    out = np.zeros((H, W, 4), np.uint8)
    rows = []
    for i, (nm, im, ax, ay) in enumerate(cuts):
        x, y, w, h = pos[i]
        e = np.pad(im, ((P, P), (P, P), (0, 0)), 'edge')
        e[:P, :, 3] = 0
        e[-P:, :, 3] = 0
        e[:, :P, 3] = 0
        e[:, -P:, 3] = 0
        out[y - P:y + h + P, x - P:x + w + P] = e
        rows.append((nm, x, y, w, h, ax, ay))
    return out, rows


# ---------------------------------------------------------------- 出图

def brush(im, seed, amount=0.11, wrap=True):
    """手绘的笔触：大小两层噪声轻轻扰动明暗"""
    h, w = im.shape[:2]
    rs = np.random.RandomState(seed)
    out = im.astype(np.float32)
    k = np.zeros((h, w), np.float32)
    for cell, a in ((28, 0.6), (7, 0.4)):
        gh, gw = h // cell + 3, max(1, w // cell)
        g = rs.rand(gh, gw).astype(np.float32) - 0.5
        g = np.concatenate([g[:, -2:], g, g[:, :2]], 1)
        big = cv2.resize(g, ((gw + 4) * cell, gh * cell), interpolation=cv2.INTER_CUBIC)
        big = cv2.resize(big[:h, 2 * cell:2 * cell + gw * cell], (w, h))
        k += big * a * 2
    for ch in (0, 1):
        out[..., ch] = np.clip(out[..., ch] * (1 + k * amount * np.where(im[..., 2] > 128, 0.3, 1.0)), 0, 255)
    return out.astype(np.uint8)


def bleed(im):
    """透明处填上邻近的颜色，缩小时不渗黑"""
    m = im[..., 3] < 8
    if not m.any() or m.all():
        return im
    h, w = im.shape[:2]
    s = cv2.resize(im, (max(1, w // 4), max(1, h // 4)), interpolation=cv2.INTER_AREA)
    wt = s[..., 3].astype(np.float32) / 255
    col = s[..., :3].astype(np.float32) * wt[..., None]
    for _ in range(5):
        col = cv2.blur(col, (9, 9))
        wt = cv2.blur(wt, (9, 9))
    col = cv2.resize(col / np.maximum(wt, 1e-4)[..., None], (w, h))
    out = im.copy()
    out[..., :3][m] = np.clip(col, 0, 255)[m]
    return out


def save(im, name, q=88, mode='RGBA'):
    p = f'{ART}/{name}.webp'
    img = Image.fromarray(im, 'RGBA')
    if mode == 'RGB':
        img = img.convert('RGB')
    img.save(p, quality=q, method=6, exact=True, alpha_quality=92)
    print(name, im.shape[1], im.shape[0], os.path.getsize(p) // 1024, 'KB')


def sky_lamp():
    """孔明灯，原色直接画（不走浮雕那套）：纸身下亮上红，底下一小团火"""
    s = Sheet(96, 128)
    c = s.c

    def body():
        c.move_to(30, 112)
        c.curve_to(20, 84, 4, 60, 9, 38)
        c.curve_to(15, 8, 81, 8, 87, 38)
        c.curve_to(92, 60, 76, 84, 66, 112)
        c.close_path()

    p = cairo.LinearGradient(0, 112, 0, 12)
    for t, rgb in ((0, (1.0, 0.95, 0.66)), (0.22, (1.0, 0.76, 0.34)), (0.6, (0.98, 0.50, 0.22)), (1, (0.72, 0.22, 0.18))):
        p.add_color_stop_rgb(t, *rgb)
    c.set_source(p)
    body()
    c.fill()
    c.save()
    body()
    c.clip()
    q = cairo.LinearGradient(4, 0, 92, 0)
    q.add_color_stop_rgba(0, 0.35, 0.05, 0.12, 0.55)
    q.add_color_stop_rgba(0.35, 0.6, 0.1, 0.1, 0.0)
    q.add_color_stop_rgba(0.62, 1.0, 0.95, 0.7, 0.20)
    q.add_color_stop_rgba(1, 0.45, 0.08, 0.14, 0.50)
    c.set_source(q)
    c.rectangle(0, 0, 96, 128)
    c.fill()
    for x in (26, 48, 70):
        c.set_source_rgba(0.55, 0.14, 0.08, 0.35)
        c.set_line_width(1.6)
        c.move_to(48 + (x - 48) * 0.75, 112)
        c.curve_to(48 + (x - 48) * 1.3, 76, 48 + (x - 48) * 1.35, 36, 48 + (x - 48) * 0.5, 14)
        c.stroke()
    g = cairo.RadialGradient(48, 104, 0, 48, 104, 44)
    g.add_color_stop_rgba(0, 1, 1, 0.9, 0.95)
    g.add_color_stop_rgba(1, 1, 0.8, 0.3, 0)
    c.set_source(g)
    c.rectangle(0, 40, 96, 90)
    c.fill()
    c.restore()
    c.set_source_rgb(0.34, 0.12, 0.10)
    c.set_line_width(4)
    c.move_to(30, 112)
    c.line_to(66, 112)
    c.stroke()
    f = cairo.RadialGradient(48, 115, 0, 48, 115, 10)
    f.add_color_stop_rgba(0, 1, 1, 0.92, 1)
    f.add_color_stop_rgba(0.5, 1, 0.78, 0.3, 0.9)
    f.add_color_stop_rgba(1, 1, 0.5, 0.1, 0)
    c.set_source(f)
    c.arc(48, 115, 10, 0, TAU)
    c.fill()
    s.surf.flush()
    a = np.frombuffer(s.surf.get_data(), np.uint8).reshape(128, 96, 4)
    al = a[..., 3:4].astype(np.float32)
    rgb = np.clip(a[..., 2::-1] * 255.0 / np.maximum(al, 1), 0, 255).astype(np.uint8)
    return np.concatenate([rgb, a[..., 3:4]], 2)


def java(rows):
    o = ['package io.github.capsopasme.decay.game;', '',
         '/** 灯城图集里每个零件的位置，由 tools/art/make_city.py 写出来，别手改。{@link #AT} 每行：图集、x、y、宽、高、落脚点 x、y */',
         'final class CityCut {']
    for i, r in enumerate(rows):
        o.append(f'    static final int {r[0]} = Cut.AT.length + {i};')
    o.append('    static final String[] SHEETS = {"s_city"};')
    o.append('    static final float[][] AT = {')
    o.append(',\n'.join('            {0, %s}' % ', '.join(f'{float(v):.1f}f' for v in r[1:]) for r in rows) + '};')
    o += ['}', '']
    open(ROOT + '/app/src/main/java/io/github/capsopasme/decay/game/CityCut.java', 'w').write('\n'.join(o))


def main():
    save(bleed(brush(far_tile().rgba(), 1)), 'city_far_t')
    save(bleed(brush(mid_tile().rgba(), 2)), 'city_mid_t')
    save(bleed(brush(hill_tile().rgba(), 3)), 'city_hill_t')
    save(brush(rock_tile().rgba(), 4, 0.22), 'city_rock_t', 86, 'RGB')
    save(bleed(brush(edge_tile().rgba(), 5)), 'city_edge_t')
    items = [('PAGODA', big_pagoda()), ('PAIFANG', paifang()), ('BRIDGE', bridge()), ('POLE', lamp_pole()),
             ('PLUM', plum()), ('STONE', stone_lantern()), ('HANG', hang()),
             ('ISLE0', isle(340, 101)), ('ISLE1', isle(580, 102)), ('ISLE2', isle(900, 103)), ('DROP', drop_lamp())]
    im, rows = pack('s_city', items)
    save(bleed(brush(im, 6, 0.08, False)), 's_city')
    java(rows)
    save(sky_lamp(), 'p_skylamp', 92)


if __name__ == '__main__':
    main()
