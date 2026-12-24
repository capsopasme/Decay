#!/usr/bin/env python3
"""把原画拆成游戏用的贴图。用法: python3 tools/art/make_art.py
坐标都是原画 (2496x1664) 上的像素坐标。需要 pillow numpy opencv-python。

- 斗笠头 / 躯干 / 手 / 靴：多边形抠图 + 去纸底
- 披风三层 / 下摆 / 飘带：按上下两条边线把笔触“拉直”成矩形贴图，运行时贴到模拟出来的布料上
"""
import os

import cv2
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "../../app/src/main/assets/art")

SRC = np.array(Image.open(os.path.join(HERE, "hero.jpeg")).convert("RGB")).astype(np.float32)
H, W = SRC.shape[:2]
PAPER = np.median(SRC[:60, :600].reshape(-1, 3), axis=0)


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def matte():
    """纸底抠像：与纸色差得越多越不透明，半透明处反解出本色。灰色水墨烟另给一张权重"""
    d = np.clip(PAPER - SRC, 0, 255).max(axis=2)
    a = smooth(9, 96, d)
    fg = (SRC - (1 - a[..., None]) * PAPER) / np.maximum(a, 0.08)[..., None]
    fg = np.clip(fg, 0, 255)
    mx, mn = SRC.max(axis=2), SRC.min(axis=2)
    sat = (mx - mn) / np.maximum(mx, 1)
    lum = SRC @ np.array([0.299, 0.587, 0.114], np.float32)
    gray = smooth(0.16, 0.07, sat) * smooth(45, 80, lum)  # 1 = 灰墨烟或纸
    return a, fg, gray


ALPHA, FG, GRAY = matte()


def save(name, rgb, a, scale, pad=2):
    rgba = np.dstack([rgb, a * 255]).clip(0, 255).astype(np.uint8)
    im = Image.fromarray(rgba, "RGBA")
    size = (max(1, round(im.width * scale)), max(1, round(im.height * scale)))
    # 缩小前预乘，免得透明处的杂色渗到边缘
    im = im.convert("RGBa").resize(size, Image.LANCZOS)
    canvas = Image.new("RGBa", (im.width + pad * 2, im.height + pad * 2))
    canvas.paste(im, (pad, pad))
    canvas.convert("RGBA").save(os.path.join(OUT, name + ".webp"), lossless=True, method=6)
    print(name, canvas.size)


def sprite(name, poly, scale, solid=False, gray_cut=0.0, feather=0.8, keep=()):
    """按多边形抠一块。返回裁剪框左上角（原画坐标），换算锚点用"""
    pts = np.array(poly, np.int32)
    x0, y0 = pts.min(axis=0) - 2
    x1, y1 = pts.max(axis=0) + 3
    mask = np.zeros((H * 4, W * 4), np.uint8)
    cv2.fillPoly(mask, [pts * 4], 255, lineType=cv2.LINE_AA)
    mask = cv2.resize(mask, (W, H), interpolation=cv2.INTER_AREA).astype(np.float32) / 255
    mask = cv2.GaussianBlur(mask, (0, 0), feather)
    if solid:
        a, rgb = mask, SRC
    else:
        a = ALPHA * (1 - GRAY * gray_cut)
        rgb = FG
        # keep: 颜色接近纸白但其实是发光体的地方（紫瞳），强制用原色
        for cx, cy, r in keep:
            yy, xx = np.mgrid[0:H, 0:W]
            k = smooth(r, r * 0.6, np.hypot(xx - cx, yy - cy))[..., None]
            rgb = rgb * (1 - k) + SRC * k
            a = np.maximum(a, k[..., 0])
        a = a * mask
    save(name, rgb[y0:y1, x0:x1], a[y0:y1, x0:x1], scale)
    return x0, y0


def poly_at(points, t):
    """折线按弧长取点"""
    p = np.array(points, np.float32)
    seg = np.linalg.norm(np.diff(p, axis=0), axis=1)
    s = np.concatenate([[0], np.cumsum(seg)])
    d = t * s[-1]
    return np.stack([np.interp(d, s, p[:, 0]), np.interp(d, s, p[:, 1])], axis=-1).astype(np.float32)


def unwrap(name, top, bottom, size, gray_cut=1.0, fade_root=0.0, tear=0.0, seed=1):
    """top/bottom 两条折线之间的区域拉直：u 沿折线，v 从 top 到 bottom"""
    w, h = size
    u = np.linspace(0, 1, w, dtype=np.float32)
    v = np.linspace(0, 1, h, dtype=np.float32)[:, None, None]
    a_line, b_line = poly_at(top, u), poly_at(bottom, u)
    grid = a_line[None] * (1 - v) + b_line[None] * v
    mx, my = grid[..., 0].astype(np.float32), grid[..., 1].astype(np.float32)
    rgb = cv2.remap(FG.astype(np.float32), mx, my, cv2.INTER_CUBIC, borderMode=cv2.BORDER_REPLICATE)
    a = cv2.remap((ALPHA * (1 - GRAY * gray_cut)).astype(np.float32), mx, my, cv2.INTER_LINEAR,
                  borderMode=cv2.BORDER_CONSTANT, borderValue=0)
    uu = u[None, :]
    vv = v[..., 0]
    # 上下两侧和尾端撕成破布边
    rng = np.random.default_rng(seed)

    def noise(n, cells):
        k = rng.random(cells + 2)
        return np.interp(np.linspace(0, cells, n), np.arange(cells + 2), k).astype(np.float32)

    edge_top = 0.015 + tear * (noise(w, 23) ** 3 + 0.4 * noise(w, 71) ** 2)
    edge_bot = 0.015 + tear * (noise(w, 19) ** 3 + 0.4 * noise(w, 83) ** 2)
    a = a * smooth(0, 0.025, vv - edge_top[None, :] * uu) * smooth(0, 0.025, (1 - vv) - edge_bot[None, :] * uu)
    tail = 0.985 - tear * 1.6 * (noise(h, 9) ** 2)
    a = a * smooth(0, 0.02, tail[:, None] - uu)
    if fade_root > 0:
        a = a * smooth(0, fade_root, uu)
    save(name, rgb, a, 1.0)


os.makedirs(OUT, exist_ok=True)

# ---- 斗笠头（含紫瞳和眼尾电光）
head_poly = [(1618, 188), (1700, 197), (1800, 196), (1862, 192), (1884, 165), (1893, 132), (1912, 150),
             (1936, 128), (1956, 170), (1985, 204), (2060, 250), (2140, 313), (2236, 351), (2150, 354),
             (2070, 350), (2000, 340), (1994, 372), (2006, 405), (1988, 432), (1975, 440), (1940, 452),
             (1905, 462), (1860, 445), (1815, 405), (1790, 372), (1772, 330), (1800, 290), (1786, 262),
             (1700, 238), (1645, 210)]
sprite("head", head_poly, 0.42, keep=[(1944, 312, 26)])

# ---- 躯干（领口到腰带）
torso_poly = [(1850, 392), (1935, 405), (1972, 428), (1992, 480), (2025, 560), (2062, 645), (2048, 700),
              (2068, 748), (2000, 772), (1900, 772), (1848, 735), (1812, 640), (1788, 540), (1796, 465)]
sprite("torso", torso_poly, 0.4)

# ---- 手
hand_poly = [(1836, 800), (1866, 804), (1884, 822), (1896, 842), (1910, 860), (1919, 878), (1925, 898),
             (1916, 906), (1918, 920), (1906, 908), (1902, 920), (1910, 947), (1899, 947), (1884, 932),
             (1868, 924), (1855, 903), (1850, 878), (1842, 858), (1830, 838), (1828, 815)]
sprite("hand", hand_poly, 0.5, solid=True, feather=0.7)

# ---- 靴（朝右）
boot_poly = [(2040, 1468), (2095, 1478), (2100, 1505), (2118, 1528), (2142, 1542), (2170, 1557),
             (2186, 1556), (2202, 1546), (2208, 1560), (2196, 1576), (2170, 1590), (2128, 1590),
             (2088, 1582), (2048, 1582), (2028, 1566), (2036, 1540), (2046, 1500)]
sprite("boot", boot_poly, 0.45, gray_cut=1.0)

# ---- 披风：从肩 (u=0) 到尾梢 (u=1)
unwrap("cape_a",
       [(1885, 398), (1750, 440), (1600, 505), (1450, 562), (1300, 588), (1150, 570), (1000, 512),
        (850, 452), (700, 418), (540, 420), (430, 455), (345, 525), (300, 600)],
       [(1915, 575), (1750, 700), (1600, 745), (1470, 762), (1340, 748), (1200, 700), (1060, 645),
        (930, 640), (790, 600), (650, 560), (540, 545), (440, 580), (360, 690)],
       (896, 256), tear=0.10, seed=3)
unwrap("cape_b",
       [(1850, 600), (1700, 690), (1550, 760), (1420, 770), (1250, 725), (1080, 678), (900, 668),
        (740, 690), (580, 710), (420, 720), (280, 670), (170, 650), (70, 700)],
       [(1860, 800), (1720, 865), (1570, 915), (1420, 955), (1250, 975), (1100, 1000), (950, 1085),
        (800, 1125), (650, 1115), (520, 1050), (400, 1000), (300, 985), (215, 1015)],
       (896, 288), tear=0.10, seed=5)
unwrap("cape_c",
       [(1900, 860), (1720, 930), (1560, 1030), (1420, 1130), (1280, 1190), (1150, 1185), (1010, 1170),
        (880, 1215), (760, 1280), (650, 1320), (560, 1375)],
       [(1850, 1330), (1720, 1420), (1580, 1470), (1430, 1450), (1300, 1420), (1180, 1455),
        (1050, 1490), (920, 1430), (800, 1440), (690, 1420), (610, 1455)],
       (640, 288), tear=0.13, seed=7)

# ---- 下摆：u 从后到前，v 从腰到脚
def skirt():
    w, h = 320, 448
    u = np.linspace(0, 1, w, dtype=np.float32)[None, :]
    v = np.linspace(0, 1, h, dtype=np.float32)
    lft = poly_at([(1975, 715), (1880, 940), (1765, 1180), (1650, 1455)], v)
    rgt = poly_at([(2052, 715), (2118, 950), (2185, 1180), (2275, 1455)], v)
    grid = lft[:, None, :] * (1 - u[..., None]) + rgt[:, None, :] * u[..., None]
    mx, my = grid[..., 0].astype(np.float32), grid[..., 1].astype(np.float32)
    rgb = cv2.remap(FG.astype(np.float32), mx, my, cv2.INTER_CUBIC, borderMode=cv2.BORDER_REPLICATE)
    a = cv2.remap((ALPHA * (1 - GRAY)).astype(np.float32), mx, my, cv2.INTER_LINEAR, borderValue=0)
    rng = np.random.default_rng(11)

    def noise(n, cells):
        k = rng.random(cells + 2)
        return np.interp(np.linspace(0, cells, n), np.arange(cells + 2), k).astype(np.float32)

    # 下摆撕成一绺一绺
    hem = 0.985 - 0.17 * noise(w, 13) ** 2 - 0.09 * noise(w, 41) ** 3
    a = a * smooth(0, 0.015, hem[None, :] - v[:, None])
    a = np.maximum(a, smooth(0.45, 0.30, v)[:, None])  # 腰部不留缝
    a = a * smooth(0, 0.03, u + 0.02 - 0.05 * noise(h, 17)[:, None] * v[:, None]) \
        * smooth(0, 0.03, 1.02 - u - 0.05 * noise(h, 15)[:, None] * v[:, None])
    save("skirt", rgb, a, 1.0)


skirt()

# ---- 飘带（发丝、腰绦、护身缎带）
unwrap("ribbon",
       [(700, 1350), (620, 1355), (560, 1342), (500, 1298), (450, 1250), (390, 1176), (340, 1144), (290, 1146),
        (230, 1146), (188, 1148), (126, 1198), (108, 1222), (130, 1260), (182, 1304)],
       [(694, 1404), (612, 1394), (548, 1378), (496, 1350), (436, 1280), (372, 1230), (330, 1204), (290, 1188),
        (240, 1184), (204, 1192), (170, 1204), (156, 1230), (162, 1262), (186, 1298)],
       (384, 56), gray_cut=1.0, seed=9)

# ---- 布料肌理（手臂、腿）：取下摆内部一块没有纸底的深色笔触
patch = SRC[900:1220, 1925:2085]
save("cloth", patch, np.ones(patch.shape[:2], np.float32), 0.6, pad=0)
