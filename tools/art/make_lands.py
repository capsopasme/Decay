#!/usr/bin/env python3
"""把四处画好的地方抠成素材。用法: python3 tools/art/make_lands.py

原图（不入库，放在 tools/art/ 下）：
    dunes_far.png dunes_mid.png dunes_ground.png dunes_items.png      赤砂遗都
    forge_far.jpeg forge_mid.jpeg forge_ground.jpeg forge_items.jpeg  熔炉深渊
    dock_far.png dock_mid.png dock_ground.png dock_items.png          坠云港
    library_far.png library_mid.png library_ground.png library_items.png 禁页书库
除远景外都是纯绿底。产物（四处同名）：
    assets/art/{land}_far.webp    远景（整张天或深处）
    assets/art/{land}_mid.webp    中景长卷，用的时候一正一反接着铺
    assets/art/{land}_glow.webp   中景里发光的部分（四分之一大小，加色叠上去）
    assets/art/{land}_road_t.webp 路面连着下头的墙，一个像素一个世界单位
    assets/art/s_{land}.webp      浮台、垂挂、摆件
    game/LandCut.java                    图集里的方框和脚踩线
"""
import os

import cv2
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(ROOT, "app/src/main/assets/art")
JAVA = os.path.join(ROOT, "app/src/main/java/io/github/capsopasme/decay/game/LandCut.java")


def load(name):
    for ext in (".png", ".jpeg"):
        p = os.path.join(HERE, name + ext)
        if os.path.exists(p):
            return np.asarray(Image.open(p).convert("RGB")).astype(np.float32)
    raise FileNotFoundError(name)


def key(rgb):
    """抠绿：绿比红蓝高出多少，就透多少；边上沾的绿压回去"""
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    top = np.maximum(r, b)
    spill = g - top
    a = 1 - np.clip((spill - 36) / 110, 0, 1)
    a = cv2.erode(a, np.ones((3, 3), np.uint8))
    a = np.minimum(a, cv2.GaussianBlur(a, (3, 3), 0.8))
    out = rgb.copy()
    out[..., 1] = np.minimum(g, top + 6)
    return np.dstack([out, a * 255])


def bleed(rgba):
    """透明处填上邻近的颜色，双线性采样时边上不带杂色"""
    im = np.clip(rgba + 0.5, 0, 255).astype(np.uint8)
    solid = im[..., 3] > 8
    lab = cv2.distanceTransformWithLabels((~solid).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)[1]
    ys, xs = np.where(solid)
    table = np.zeros((lab.max() + 1, 2), np.int32)
    table[lab[ys, xs]] = np.stack([ys, xs], 1)
    src = table[lab]
    im[..., :3] = im[src[..., 0], src[..., 1], :3]
    return im


def shrink(rgba, w, h):
    f = rgba.astype(np.float32).copy()
    f[..., :3] *= f[..., 3:] / 255
    f = cv2.resize(f, (w, h), interpolation=cv2.INTER_AREA)
    f[..., :3] = np.clip(f[..., :3] * 255 / np.maximum(f[..., 3:], 1e-3), 0, 255)
    return f


def save(name, im, quality=90):
    path = os.path.join(OUT, name + ".webp")
    mode = "RGBA" if im.shape[2] == 4 else "RGB"
    Image.fromarray(np.clip(im + 0.5, 0, 255).astype(np.uint8), mode).save(path, quality=quality, method=6, exact=True) if mode == "RGBA" else \
        Image.fromarray(np.clip(im + 0.5, 0, 255).astype(np.uint8), mode).save(path, quality=quality, method=6)
    print("%-12s %dx%d %d KB" % (name, im.shape[1], im.shape[0], os.path.getsize(path) // 1024))


def grade(rgb, gain, haze, colour, sat=1.0):
    """压亮度、掺一层空气色、收一点饱和：景得比人和敌人退后"""
    grey = rgb[..., :3] @ np.array([0.30, 0.55, 0.15], np.float32)
    c = grey[..., None] + (rgb[..., :3] - grey[..., None]) * sat
    c = c * gain
    return c * (1 - haze) + np.array(colour, np.float32) * haze


def emission(rgba, floor, warm, k):
    """挑出又亮又暖的地方（铁水、炉口、火苗），糊开一点，四分之一大小"""
    r, g, b = rgba[..., 0], rgba[..., 1], rgba[..., 2]
    m = np.clip((r - floor) / 50, 0, 1) * np.clip((r - b - warm) / 70, 0, 1) * (rgba[..., 3] / 255)
    h, w = m.shape
    m = cv2.resize(m, (w // 4, h // 4), interpolation=cv2.INTER_AREA)
    col = cv2.resize(rgba[..., :3] * (rgba[..., 3:] / 255), (w // 4, h // 4), interpolation=cv2.INTER_AREA)
    a = np.clip(cv2.GaussianBlur(m, (0, 0), 2.2) * 1.5 * k + m * 0.35 * k, 0, 1)
    c = cv2.GaussianBlur(col * m[..., None], (0, 0), 2.2) / np.maximum(cv2.GaussianBlur(m, (0, 0), 2.2), 1e-3)[..., None]
    return np.dstack([np.where(a[..., None] > 0.004, c, 0), a * 255])


def rows(rgba):
    """有东西的那几行"""
    ys = np.where((rgba[..., 3] > 30).sum(1) > 6)[0]
    return ys.min(), ys.max() + 1


# ---------------------------------------------------------------- 远景和中景

def scenery(land, far_size, far_grade, mid_w, mid_grade, glow, patch=None):
    far = load(land + "_far")
    far = cv2.resize(far, far_size, interpolation=cv2.INTER_AREA)
    save(land + "_far", grade(far, *far_grade), 90)

    mid = load(land + "_mid")
    if patch is not None:
        mid = patch(mid)
    mid = key(mid)
    y0, y1 = rows(mid)
    mid = mid[max(0, y0 - 2):y1]
    h, w = mid.shape[:2]
    mid = shrink(mid, mid_w, round(h * mid_w / w))
    glows = emission(mid, *glow)
    mid[..., :3] = grade(mid, *mid_grade)
    save(land + "_mid", bleed(mid), 90)
    if glows[..., 3].max() > 40:
        save(land + "_glow", glows, 80)


# ---------------------------------------------------------------- 路

def road(land, parts, width, walk, fade, xs=None):
    """parts：从上到下叠起来的几段 (y0, y1)；width：缩到多宽（一个像素一个世界单位）；walk：脚踩在第一段往下几个原图像素；xs：左右只取这一段（两头留着绿边的图）"""
    src = key(load(land + "_ground"))
    if xs is not None:
        src = src[:, xs[0]:xs[1]]
    k = width / src.shape[1]
    strips = [shrink(src[y0:y1], width, round((y1 - y0) * k)) for y0, y1 in parts]
    im = np.vstack(strips)
    h = im.shape[0]
    depth = np.clip((np.arange(h) - walk * k) / (h - walk * k), 0, 1)[:, None, None]
    im[..., :3] *= 1 - fade * depth ** 0.9  # 越深越暗
    y0 = max(0, int(walk * k) + 6)
    im[y0:, :, 3] = 255
    im = bleed(im).astype(np.float32)
    save(land + "_road_t", np.hstack([im, im[:, ::-1]]), 90)  # 一正一反，左右天然接得上
    return round(walk * k), width * 2, h


# ---------------------------------------------------------------- 浮台、垂挂、摆件

def items(land, boxes, sizes, patch=None):
    """boxes：每件在原图里的方框；sizes：(缩到原图的几成, 脚踩线在方框上沿往下几个原图像素, 画到世界里一个原图像素几个单位)"""
    src = load(land + "_items")
    if patch is not None:
        src = patch(src)
    src = key(src)
    cut = []
    for (x0, y0, x1, y1), (k, walk, unit) in zip(boxes, sizes):
        piece = src[max(0, y0 - 3):y1 + 3, max(0, x0 - 3):x1 + 3].copy()
        h, w = piece.shape[:2]
        sw, sh = max(1, round(w * k)), max(1, round(h * k))
        cut.append((shrink(piece, sw, sh), round((walk + 3) * sh / h), unit * w / sw))
    order = sorted(range(len(cut)), key=lambda i: -cut[i][0].shape[0])
    x, y, row, spots, used = 3, 3, 0, {}, 0
    for i in order:
        h, w = cut[i][0].shape[:2]
        if x + w + 3 > 1536:
            x, y, row = 3, y + row + 4, 0
        spots[i] = (x, y)
        x += w + 4
        used = max(used, x)
        row = max(row, h)
    sheet = np.zeros((y + row + 3, used, 4), np.float32)
    table = []
    for i, (im, walk, unit) in enumerate(cut):
        sx, sy = spots[i]
        h, w = im.shape[:2]
        sheet[sy:sy + h, sx:sx + w] = im
        table.append("{%d, %d, %d, %d, %d, %.3ff}" % (sx, sy, sx + w, sy + h, walk, unit))
    save("s_" + land, bleed(sheet), 92)
    return table


# ---------------------------------------------------------------- 原图上的小毛病

def flatten_towers(rgb):
    """坠云港中景里两座塔戴着飞檐顶，像亭子：削掉屋顶，换成别处的铁梁平顶和一盏灯"""
    out = rgb.copy()
    beam = rgb[410:444, 596:728].copy()
    lamp = rgb[297:345, 1246:1275].copy()
    green = np.array([0, 250, 20], np.float32)
    for x0, x1 in ((356, 484), (1668, 1796)):
        keep = out[340:440, x0:x1]
        keep[...] = green
        w = x1 - x0 - 30
        cap = cv2.resize(beam, (w, 34), interpolation=cv2.INTER_AREA)
        lit = (cap[..., 1] - np.maximum(cap[..., 0], cap[..., 2])) < 80
        spot = out[428:462, x0 + 15:x0 + 15 + w]
        spot[lit] = cap[lit]
        on = (lamp[..., 1] - np.maximum(lamp[..., 0], lamp[..., 2])) < 80
        at = out[382:430, (x0 + x1) // 2 - 14:(x0 + x1) // 2 + 15]
        at[on] = lamp[on]
    return out


def glaze(rgb):
    """书库吊灯的玻璃里是绿的，抠绿会掏成洞：灯身那一段里四面被框住的绿换成暖黄的玻璃"""
    out = rgb.copy()
    x0, y0, x1, y1 = 332, 150, 436, 292
    part = out[y0:y1, x0:x1]
    green = ((part[..., 1] - np.maximum(part[..., 0], part[..., 2])) > 45).astype(np.uint8)
    n, lab, stats, _ = cv2.connectedComponentsWithStats(green, 4)
    rim = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]])))
    yy = np.linspace(0, 1, part.shape[0])[:, None]
    for i in range(1, n):
        if i in rim or stats[i, cv2.CC_STAT_AREA] < 12:
            continue
        m = lab == i
        shade = 0.55 + 0.45 * np.exp(-((yy - 0.55) / 0.28) ** 2) * np.ones((1, part.shape[1]))
        part[m] = (np.array([176, 122, 52], np.float32)[None, :] * shade[m][:, None])
    return out


def main():
    # 赤砂遗都：远景原样（略收一点），中景掺沙尘色退远
    scenery("dunes", (1792, 768), (0.94, 0.02, (150, 108, 92), 0.96), 1918, (0.86, 0.34, (186, 128, 100), 0.86), (215, 120, 0.6))
    # 熔炉深渊：铁水太亮会抢人，压暗、掺一层暗烟色
    scenery("forge", (1792, 768), (0.88, 0.04, (34, 46, 60), 0.92), 2240, (0.56, 0.20, (44, 44, 58), 0.84), (190, 100, 0.9))

    # 坠云港：雷云远景原样，中景掺一层风暴蓝退远
    scenery("dock", (1792, 768), (0.96, 0.0, (60, 70, 104), 0.95), 1918, (0.80, 0.26, (64, 76, 112), 0.66), (150, 70, 0.9), flatten_towers)
    # 禁页书库：书架长廊掺月光蓝，红幡压得灰一些
    scenery("library", (1792, 768), (0.94, 0.0, (48, 56, 110), 0.95), 1916, (0.70, 0.30, (46, 54, 104), 0.66), (150, 70, 0.9))

    roads = [
        road("dunes", [(266, 352), (395, 690), (395, 690)], 1024, 40, 0.55),
        road("forge", [(919, 1280), (1056, 1280)], 1400, 56, 0.55),
        road("dock", [(296, 381), (417, 592), (417, 592)], 1400, 30, 0.50, (22, 1895)),
        road("library", [(286, 369), (406, 582), (406, 582)], 1400, 30, 0.50, (23, 1896)),
    ]

    # 顺序：浮台（小、中、大），垂挂两样，摆件五样
    dunes = items("dunes",
                  [(1183, 179, 1451, 331), (702, 171, 1118, 336), (45, 132, 635, 353),
                   (1500, 40, 1687, 370), (1750, 40, 1863, 361),
                   (67, 476, 424, 741), (499, 425, 737, 740), (879, 501, 1043, 741), (1198, 587, 1454, 740), (1566, 439, 1774, 741)],
                  [(1, 13, 1.0), (1, 14, 1.0), (1, 20, 1.0),
                   (0.9, 0, 0.72), (0.9, 0, 0.72),
                   (0.9, 0, 0.82), (0.9, 0, 0.80), (0.9, 0, 0.66), (0.9, 0, 0.62), (0.9, 0, 0.80)])
    forge = items("forge",
                  [(1744, 260, 2112, 542), (1021, 259, 1636, 562), (95, 246, 916, 618),
                   (2262, 0, 2423, 694), (2605, 0, 2850, 806),
                   (193, 835, 583, 1221), (700, 877, 1294, 1220), (1438, 667, 1637, 1228), (1772, 711, 2243, 1229), (2386, 918, 2776, 1229)],
                  [(0.7, 24, 0.7), (0.7, 26, 0.7), (0.7, 36, 0.7),
                   (0.55, 0, 0.42), (0.55, 0, 0.40),
                   (0.6, 0, 0.42), (0.6, 0, 0.40), (0.6, 0, 0.44), (0.6, 0, 0.44), (0.6, 0, 0.40)])

    dock = items("dock",
                 [(552, 211, 798, 354), (861, 183, 1273, 363), (1329, 138, 1877, 366),
                  (43, 39, 329, 430), (384, 40, 498, 335),
                  (50, 414, 411, 752), (537, 448, 688, 746), (843, 609, 979, 750), (1134, 573, 1330, 745), (1542, 413, 1751, 747)],
                 [(1, 14, 1.0), (1, 15, 1.0), (1, 17, 1.0),
                  (0.62, 0, 0.60), (0.75, 0, 0.72),
                  (0.85, 0, 0.78), (0.85, 0, 0.85), (0.85, 0, 0.70), (0.85, 0, 0.80), (0.85, 0, 0.82)])
    library = items("library",
                    [(525, 198, 756, 333), (814, 166, 1206, 359), (1265, 125, 1883, 342),
                     (35, 23, 246, 385), (332, 22, 436, 327),
                     (137, 431, 418, 745), (559, 485, 744, 745), (869, 520, 1180, 745), (1277, 453, 1463, 745), (1622, 452, 1745, 745)],
                    [(1, 10, 1.0), (1, 12, 1.0), (1, 14, 1.0),
                     (0.7, 0, 0.64), (0.75, 0, 0.70),
                     (0.85, 0, 0.80), (0.85, 0, 0.80), (0.85, 0, 0.74), (0.85, 0, 0.78), (0.85, 0, 0.80)], glaze)

    with open(JAVA, "w") as f:
        f.write("""package io.github.capsopasme.decay.game;

// 由 tools/art/make_lands.py 生成，别手改

/** 画好的四处地方（赤砂遗都、熔炉深渊、坠云港、禁页书库）的素材表 */
final class LandCut {
    static final String[] LANDS = {"dunes", "forge", "dock", "library"};
    /** 路那张图里脚踩线在第几行、多宽、多高（一个像素一个世界单位） */
    static final int[][] ROAD = {%s};
    static final int SMALL = 0, MID = 1, BIG = 2, HANG0 = 3, HANG1 = 4, PROP = 5, PROPS = 5;
    /** 图集里的 {u0, v0, u1, v1, 脚踩线在上沿往下几像素, 一个像素几个世界单位} */
    static final float[][][] ITEMS = {
""" % ", ".join("{%d, %d, %d}" % r for r in roads))
        for t in (dunes, forge, dock, library):
            f.write("            {" + ",\n             ".join(t) + "},\n")
        f.write("    };\n}\n")


if __name__ == "__main__":
    main()
