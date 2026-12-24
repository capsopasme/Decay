#!/usr/bin/env python3
"""从三张原画抠出游戏部件。用法: python3 tools/art/make_art.py
只重做“抹掉眼尾电光”这一步（不需要原画）: python3 tools/art/make_art.py calm

原画（不入库，放在 tools/art/ 下）：
  body.jpeg  不带披风的全身      head.jpeg  斗笠和头      cape.jpeg  单独铺开的披风（只取里面那张鬼面）
产物：app/src/main/assets/art/*.webp，以及记录各部件锚点的 game/ArtMeta.java
重做部件后要再跑一遍 make_volume.py。披风、袖、下摆没有贴图，全由着色器画。
"""
import os
import sys

import cv2
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(ROOT, "app/src/main/assets/art")
META = os.path.join(ROOT, "app/src/main/java/io/github/capsopasme/decay/game/ArtMeta.java")
meta = []


def load(name):
    return np.asarray(Image.open(os.path.join(HERE, name)).convert("RGB")).copy()


def matte(rgb, keep=()):
    """白底转透明。深色实心处保持原色原样，浅淡的气、烟按“白转透明”还原出半透明。"""
    c = rgb.astype(np.float32)
    m = c.min(axis=2)
    a = np.clip((255 - m - 7) / (255 * 0.68), 0, 1)
    core = (m < 120).astype(np.uint8)
    core = cv2.morphologyEx(core, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (9, 9)))
    core = cv2.erode(core, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (3, 3)))
    solid = (core > 0) & (m < 226)
    safe = np.maximum(a, 1e-3)[..., None]
    col = np.clip((c - 255 * (1 - a[..., None])) / safe, 0, 255)
    col = np.where(solid[..., None], c, col)
    a = np.where(solid, 1.0, a)
    for x, y, r in keep:  # 发光的眼睛接近纸白，不能当底色抠掉
        yy, xx = np.ogrid[:a.shape[0], :a.shape[1]]
        disk = (xx - x) ** 2 + (yy - y) ** 2 <= r * r
        a = np.where(disk, 1.0, a)
        col = np.where(disk[..., None], c, col)
    return np.dstack([col, a * 255]).astype(np.uint8)


def poly_mask(shape, pts, soft=1.2):
    big = np.zeros((shape[0], shape[1]), np.uint8)
    cv2.fillPoly(big, [np.array(pts, np.int32)], 255, cv2.LINE_AA)
    return cv2.GaussianBlur(big, (0, 0), soft).astype(np.float32) / 255


def save(name, rgba):
    Image.fromarray(rgba, "RGBA").save(os.path.join(OUT, name + ".webp"), lossless=True, method=6)
    print("%-10s %dx%d" % (name, rgba.shape[1], rgba.shape[0]))


def resize(rgba, scale):
    # 按预乘透明度缩小，边缘才不会带出黑边或白边
    f = rgba.astype(np.float32)
    f[..., :3] *= f[..., 3:] / 255
    w, h = max(1, round(f.shape[1] * scale)), max(1, round(f.shape[0] * scale))
    f = cv2.resize(f, (w, h), interpolation=cv2.INTER_AREA)
    a = np.maximum(f[..., 3:], 1e-3)
    f[..., :3] = np.clip(f[..., :3] * 255 / a, 0, 255)
    return np.clip(f, 0, 255).astype(np.uint8)


PAD = 12


def sprite(name, rgba, pts, scale, anchor, up=(0, -1), extra=None):
    """按多边形抠一个部件；anchor 是原画里的挂点，up 是原画里指向“上”的方向。"""
    cut = rgba.astype(np.float32)
    cut[..., 3] *= poly_mask(rgba.shape, pts)
    if extra is not None:
        extra(cut)
    xs, ys = np.where(cut[..., 3] > 6)[1], np.where(cut[..., 3] > 6)[0]
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    out = resize(cut[y0:y1, x0:x1].astype(np.uint8), scale)
    save(name, np.pad(out, ((PAD, PAD), (PAD, PAD), (0, 0))))
    ux, uy = up
    d = float(np.hypot(ux, uy))
    meta.append((name, (anchor[0] - x0) * scale + PAD, (anchor[1] - y0) * scale + PAD, ux / d, uy / d))


def head_and_hat():
    rgb = load("head.jpeg")
    rgba = matte(rgb, keep=[(1522, 826, 34)])
    hat = [(600, 448), (900, 440), (1100, 425), (1340, 390), (1300, 250), (1370, 262), (1470, 250), (1520, 300),
           (1610, 480), (1830, 630), (2090, 825), (2290, 935), (2100, 945), (1900, 915), (1690, 865), (1590, 802),
           (1370, 735), (1180, 650), (1010, 615), (860, 590), (700, 520)]
    sprite("hat", rgba, hat, 0.15, anchor=(1440, 1080))

    # 头与发：笠檐以下。斗笠飞出去时头顶要有东西，用面部同样的墨色补一个颅顶
    face = [(760, 660), (1000, 640), (1300, 690), (1600, 785), (1640, 900), (1665, 1000), (1700, 1080), (1620, 1190),
            (1570, 1090), (1545, 990), (1490, 1055), (1400, 1070), (1430, 1150), (1500, 1220), (1560, 1400),
            (1470, 1420), (1330, 1350), (1150, 1240), (900, 1200), (720, 1240), (540, 1200), (520, 1090),
            (640, 960), (620, 860), (720, 760)]

    def skull(cut):
        h, w = cut.shape[:2]
        dome = np.zeros((h, w), np.uint8)
        cv2.ellipse(dome, (1345, 850), (235, 190), -8, 0, 360, 255, -1, cv2.LINE_AA)
        d = cv2.GaussianBlur(dome, (0, 0), 3).astype(np.float32) / 255
        under = d * (1 - cut[..., 3] / 255)
        col = np.array([13, 8, 22], np.float32)
        a = cut[..., 3] / 255 + under
        cut[..., :3] = (cut[..., :3] * (cut[..., 3:] / 255) + col * under[..., None]) / np.maximum(a, 1e-3)[..., None]
        cut[..., 3] = a * 255

    sprite("head", rgba, face, 0.15, anchor=(1440, 1080), extra=skull)
    calm_eye()


def calm_eye():
    """原画的眼尾带着一道电光，这里抹掉，用周围的发丝颜色补上，只留瞳光"""
    path = os.path.join(OUT, "head.webp")
    rgba = np.asarray(Image.open(path).convert("RGBA")).copy()
    rgb = rgba[..., :3].astype(np.float32)
    zone = np.zeros(rgba.shape[:2], np.uint8)
    bolt = np.array([(104, 13), (114, 22), (127, 20), (139, 29), (148, 34), (157, 37)], np.int32)
    cv2.polylines(zone, [bolt], False, 255, 13)
    cv2.circle(zone, (164, 40), 7, 0, -1)
    bright = rgb[..., 2] * 0.6 + rgb[..., 0] * 0.4
    hot = ((zone > 0) & (bright > 34)).astype(np.uint8) * 255
    hot = cv2.dilate(hot, np.ones((3, 3), np.uint8)) & zone
    fixed = cv2.inpaint(rgba[..., :3].copy(), hot, 4, cv2.INPAINT_TELEA)
    soft = cv2.GaussianBlur(hot, (0, 0), 0.8).astype(np.float32)[..., None] / 255
    rgba[..., :3] = np.clip(rgb * (1 - soft) + fixed * 0.85 * soft, 0, 255).astype(np.uint8)
    save("head", rgba)


def body():
    rgb = load("body.jpeg")
    rgba = matte(rgb, keep=[(1000, 436, 14)])
    # 躯干：领口到腰带
    sprite("torso", rgba, [(790, 610), (850, 540), (930, 525), (1000, 570), (1050, 660), (1070, 760), (1120, 880),
                           (1125, 1000), (1060, 1030), (940, 1020), (830, 1030), (805, 940), (800, 800), (770, 680)],
           0.3, anchor=(935, 570), up=(-0.14, -1))
    # 缠带前臂与手
    sprite("forearm", rgba, [(606, 1004), (694, 998), (702, 1060), (704, 1140), (724, 1196), (716, 1214),
                             (630, 1216), (622, 1150), (612, 1080)], 0.3, anchor=(655, 1012), up=(-0.09, -1))
    sprite("hand", rgba, [(626, 1180), (712, 1182), (734, 1218), (752, 1234), (768, 1292), (750, 1302),
                          (736, 1268), (724, 1260), (722, 1300), (720, 1352), (700, 1358), (680, 1332),
                          (652, 1328), (630, 1304), (614, 1262), (614, 1206)], 0.3, anchor=(668, 1196))
    # 靴
    sprite("boot", rgba, [(1108, 2030), (1190, 2026), (1206, 2096), (1270, 2138), (1330, 2158), (1334, 2196),
                          (1260, 2205), (1150, 2194), (1095, 2160), (1098, 2090)], 0.3, anchor=(1148, 2050))
    # 脚下那股墨烟
    ink = rgba.astype(np.float32)
    ink[..., 3] *= poly_mask(rgba.shape, [(36, 1895), (130, 1915), (215, 2028), (310, 2036), (372, 2096),
                                          (466, 2084), (540, 2150), (492, 2255), (260, 2236), (96, 2182),
                                          (150, 2105), (92, 1995)], soft=6)
    ink = ink[1890:2260, 30:545]
    save("ink", resize(ink.astype(np.uint8), 0.5))


def face():
    rgb = load("cape.jpeg")
    # 披风里那张鬼面：按亮度从深紫布面里提出来
    crop = rgb[760:975, 430:690].astype(np.float32)
    lum = crop @ np.array([0.299, 0.587, 0.114], np.float32)
    pale = np.clip((lum - 40) / 42, 0, 1)
    sat = crop.max(axis=2) - crop.min(axis=2)
    pale *= np.clip((120 - sat) / 60, 0, 1)  # 鲜紫色的布边不要
    h, w = lum.shape
    yy, xx = np.mgrid[0:h, 0:w]
    soft = np.clip(1.25 - np.hypot((xx - 130) / 125, (yy - 108) / 92), 0, 1)
    alpha = np.clip(pale * soft * 1.5, 0, 1)
    skull_area = np.clip(1.15 - np.hypot((xx - 165) / 48, (yy - 125) / 55), 0, 1) * 2.5
    alpha = np.maximum(alpha, np.clip(skull_area, 0, 0.9))  # 眼窝和嘴洞保留成深色
    col = np.clip(crop * 1.5 + 14, 0, 255)
    col = np.where((pale < 0.25)[..., None] & (skull_area > 0.3)[..., None], crop * 0.35, col)
    save("face", np.dstack([col, alpha * 255]).astype(np.uint8))


def noise(rng, w, h, cw, ch):
    return cv2.resize(rng.random((ch, cw)).astype(np.float32), (w, h), interpolation=cv2.INTER_CUBIC)


def step(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def brush():
    """一笔枯笔：u=0 起笔浓实，u=1 收笔飞白。白色，画的时候用顶点色上墨。"""
    w, h = 512, 96
    rng = np.random.default_rng(3)
    u = np.linspace(0, 1, w, dtype=np.float32)[None, :]
    v = np.abs(np.linspace(-1, 1, h, dtype=np.float32))[:, None]
    hair = noise(rng, w, h, 9, 40) * 0.6 + noise(rng, w, h, 22, 70) * 0.4
    half = 0.74 + 0.42 * (noise(rng, w, h, 46, 6) - 0.5)
    a = step(half + 0.22, half - 0.1, v)
    a = a * step(0.27, 0.5, hair + (1 - u) * 0.62 - 0.12)
    a *= step(0.0, 0.035, u) * step(1.0, 0.72, u)
    shade = 0.8 + 0.2 * noise(rng, w, h, 14, 24)
    col = np.dstack([shade * 255] * 3)
    save("brush", np.clip(np.dstack([col, a * 255]), 0, 255).astype(np.uint8))


def limb():
    """衣袖、裤管用的墨笔形：横向是粗细，纵向沿肢体；两侧毛边"""
    rgb = load("body.jpeg")
    w, h = 64, 160
    patch = cv2.resize(rgb[1420:1920, 900:1060], (w, h), interpolation=cv2.INTER_AREA).astype(np.float32) * 0.92
    rng = np.random.default_rng(8)
    x = np.abs(np.linspace(-1, 1, w, dtype=np.float32))[None, :]
    half = 0.72 + 0.22 * (noise(rng, w, h, 4, 22) - 0.5) + 0.1 * (noise(rng, w, h, 8, 60) - 0.5)
    a = step(half + 0.1, half - 0.06, x)
    y = np.linspace(0, 1, h, dtype=np.float32)[:, None]
    a = a * step(0.0, 0.06, y) * step(1.0, 0.94, y)
    save("limb", np.clip(np.dstack([patch, a * 255]), 0, 255).astype(np.uint8))


def write_meta():
    lines = ["package io.github.capsopasme.decay.game;", "",
             "/** 由 tools/art/make_art.py 生成：各部件的挂点（贴图像素）与“上”方向。别手改。 */",
             "final class ArtMeta {"]
    for name, ax, ay, ux, uy in meta:
        lines.append("    static final float[] %s = {%.2ff, %.2ff, %.4ff, %.4ff};" % (name.upper(), ax, ay, ux, uy))
    lines += ["", "    private ArtMeta() {", "    }", "}", ""]
    open(META, "w").write("\n".join(lines))


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    if sys.argv[1:] == ["calm"]:
        calm_eye()
        sys.exit()
    head_and_hat()
    body()
    face()
    brush()
    limb()
    write_meta()
