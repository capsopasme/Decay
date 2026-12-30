#!/usr/bin/env python3
"""把五处画好的地方抠成素材。用法: python3 tools/art/make_lands.py

原图（不入库，放在 tools/art/ 下）：
    dunes_far.png dunes_mid.png dunes_ground.png dunes_items.png      赤砂遗都
    forge_far.jpeg forge_mid.jpeg forge_ground.jpeg forge_items.jpeg  熔炉深渊
    dock_far.png dock_mid.png dock_ground.png dock_items.png          坠云港
    library_far.png library_mid.png library_ground.png library_items.png 禁页书库
    village_far.png village_mid.png village_mid2.png village_ground.png village_items.png 水车镇（中景两张轮着接）
除远景外都是纯绿底。产物（各处同名）：
    assets/art/{land}_far.webp    远景（整张天或深处）
    assets/art/{land}_mid.webp    中景长卷，用的时候一正一反接着铺
    assets/art/{land}_glow.webp   中景里发光的部分（四分之一大小，加色叠上去）
    assets/art/{land}_road_t.webp 路面连着下头的墙，一个像素一个世界单位
    assets/art/s_{land}.webp      浮台、垂挂、摆件
    assets/art/village_mid2.webp         水车镇的第二张中景（风车叶拆掉了，单独转）
    assets/art/village_mill.webp         风车叶，圆心在正中
    assets/art/village_glow(2).webp      黄昏时亮起来的窗户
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


def key_edge(rgb):
    """水车镇满眼是绿叶和青苔：只在贴着纯绿底的那几个像素上抠、去绿，里头的绿原样留着"""
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    top = np.maximum(r, b)
    spill = g - top
    back = spill > 140
    edge = cv2.distanceTransform((~back).astype(np.uint8), cv2.DIST_L2, 5) <= 4
    a = np.where(edge, 1 - np.clip((spill - 36) / 110, 0, 1), 1.0).astype(np.float32)
    a[back] = 0
    a = cv2.erode(a, np.ones((3, 3), np.uint8))
    a = np.minimum(a, cv2.GaussianBlur(a, (3, 3), 0.8))
    out = rgb.copy()
    out[..., 1] = np.where(edge, np.minimum(g, top + 8), g)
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

def road(land, parts, width, walk, fade, xs=None, keyer=key):
    """parts：从上到下叠起来的几段 (y0, y1)；width：缩到多宽（一个像素一个世界单位）；walk：脚踩在第一段往下几个原图像素；xs：左右只取这一段（两头留着绿边的图）"""
    src = keyer(load(land + "_ground"))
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

def items(land, boxes, sizes, patch=None, keyer=key, extra=()):
    """boxes：每件在原图里的方框；sizes：(缩到原图的几成, 脚踩线在方框上沿往下几个原图像素, 画到世界里一个原图像素几个单位)"""
    src = load(land + "_items")
    if patch is not None:
        src = patch(src)
    src = keyer(src)
    cut = []
    for (x0, y0, x1, y1), (k, walk, unit) in zip(boxes, sizes):
        piece = src[max(0, y0 - 3):y1 + 3, max(0, x0 - 3):x1 + 3].copy()
        h, w = piece.shape[:2]
        sw, sh = max(1, round(w * k)), max(1, round(h * k))
        cut.append((shrink(piece, sw, sh), round((walk + 3) * sh / h), unit * w / sw))
    cut += list(extra)  # 现拼出来的件（水车轮子），排在最后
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


# ---------------------------------------------------------------- 水车镇

GREEN = np.array([5, 249, 14], np.float32)

# 第二张中景里的风车：轴心、四片叶子（原图像素）、塔身轮廓、屋檐高度
HUB = (668.6, 245.3)
SAILS = [[(688, 198), (697, 192), (802, 105), (813, 102), (820, 110), (845, 155), (845, 160), (727, 242), (720, 240), (703, 215), (693, 212)],
         [(495, 132), (500, 127), (532, 87), (545, 86), (643, 200), (645, 210), (607, 235), (592, 223), (507, 140)],
         [(497, 367), (610, 268), (620, 268), (648, 300), (656, 310), (636, 321), (547, 419), (531, 418), (515, 392), (503, 379)],
         [(685, 307), (700, 303), (720, 268), (728, 268), (833, 382), (832, 392), (782, 425), (773, 422), (700, 315)]]
ARMS = [((669, 245), (711, 206)), ((669, 245), (628, 206)), ((669, 245), (630, 282)), ((669, 245), (712, 290))]
TOWER = [(627, 158), (680, 220), (722, 278), (697, 290), (700, 313), (707, 393), (712, 440), (715, 481), (525, 481), (533, 393), (540, 323), (542, 290), (522, 280), (573, 227)]
EAVE = 282


def poly(shape, pts):
    m = np.zeros(shape[:2], np.uint8)
    cv2.fillPoly(m, [np.array(pts, np.int32)], 1)
    return m


def patch_fill(img, hole, source, zones, size=8):
    """拿 source 里最像的小块，从边上往里一块块补 hole；zones 给每个像素分区（瓦顶、石墙），只在同区里找"""
    out = img.copy()
    todo = hole.astype(bool)
    known = ~todo
    n = 2 * size + 1
    ys, xs = np.where(todo)
    if len(ys) == 0:
        return out
    x0, y0, x1, y1 = max(0, xs.min() - 90), max(0, ys.min() - 90), min(img.shape[1], xs.max() + 90), min(img.shape[0], ys.max() + 90)
    whole = cv2.erode(source.astype(np.uint8), np.ones((n, n), np.uint8)).astype(bool)[y0:y1, x0:x1]
    base = img[y0:y1, x0:x1].astype(np.float32)
    good = [whole & (zones[y0:y1, x0:x1] == z) for z in (0, 1)]
    good = [g[size:g.shape[0] - size, size:g.shape[1] - size] for g in good]
    while todo.any():
        front = todo & cv2.dilate(known.astype(np.uint8), np.ones((3, 3), np.uint8)).astype(bool)
        count = cv2.boxFilter(known.astype(np.float32), -1, (n, n), normalize=False)
        count[~front] = -1
        y, x = np.unravel_index(np.argmax(count), count.shape)
        tpl = out[y - size:y + size + 1, x - size:x + size + 1].astype(np.float32)
        m = known[y - size:y + size + 1, x - size:x + size + 1]
        res = cv2.matchTemplate(base, tpl * m[..., None], cv2.TM_SQDIFF, mask=np.dstack([m] * 3).astype(np.float32))
        gy, gx = np.mgrid[0:res.shape[0], 0:res.shape[1]]
        res = res + ((gx + size + x0 - x) ** 2 + (gy + size + y0 - y) ** 2) * m.sum() * 0.06  # 近处的优先，纹路才连得上
        res[~good[zones[y, x]]] = np.inf
        by, bx = np.unravel_index(np.argmin(res), res.shape)
        found = base[by:by + n, bx:bx + n]
        t = todo[y - size:y + size + 1, x - size:x + size + 1]
        out[y - size:y + size + 1, x - size:x + size + 1][t] = found[t]
        known[y - size:y + size + 1, x - size:x + size + 1] = True
        todo[y - size:y + size + 1, x - size:x + size + 1] = False
    return out


def windmill(rgb):
    """把风车叶从第二张中景上拆下来：塔身补齐，叶子用右上那片（整片都衬着天）转出四片"""
    h, w = rgb.shape[:2]
    sails = np.zeros((h, w), np.uint8)
    for pts in SAILS:
        sails |= poly((h, w), pts)
    for a, b in ARMS:
        cv2.line(sails, a, b, 1, 15)
    sails = cv2.dilate(sails, np.ones((5, 5), np.uint8))
    cv2.circle(sails, (int(HUB[0]), int(HUB[1])), 17, 1, -1)
    cv2.line(sails, (680, 216), (694, 204), 1, 9)  # 右上横杆露在瓦上的一小截
    cv2.line(sails, (686, 308), (702, 296), 1, 7)  # 右下叶子角上的木头
    tower = poly((h, w), TOWER)
    spill = rgb[..., 1] - np.maximum(rgb[..., 0], rgb[..., 2])
    source = (tower == 1) & (sails == 0) & (spill < 70)
    zones = (np.arange(h)[:, None] > EAVE) * np.ones((1, w), np.uint8)
    out = rgb.copy()
    out[(sails == 1) & (tower == 0)] = GREEN
    out = patch_fill(out, (sails == 1) & (tower == 1), source, zones.astype(np.uint8))

    one = poly((h, w), SAILS[0])
    cv2.line(one, ARMS[0][0], ARMS[0][1], 1, 9)
    one = cv2.dilate(one, np.ones((3, 3), np.uint8))
    sail = key_edge(rgb)
    sail[..., 3] *= one
    cap = key_edge(rgb)
    disc = np.zeros((h, w), np.float32)
    cv2.circle(disc, (int(round(HUB[0])), int(round(HUB[1]))), 14, 1.0, -1)
    cap[..., 3] *= cv2.GaussianBlur(disc, (0, 0), 0.8)

    r = 210
    side = 2 * r
    rotor = np.zeros((side, side, 4), np.float32)

    def over(top):
        a = top[..., 3:] / 255
        under = rotor[..., 3:] / 255
        na = a + under * (1 - a)
        rotor[..., :3] = (top[..., :3] * a + rotor[..., :3] * under * (1 - a)) / np.maximum(na, 1e-4)
        rotor[..., 3:] = na * 255

    def turned(src, deg):
        m = cv2.getRotationMatrix2D(HUB, deg, 1.0)
        m[0, 2] += r - HUB[0]
        m[1, 2] += r - HUB[1]
        pre = src.astype(np.float32).copy()
        pre[..., :3] *= pre[..., 3:] / 255
        got = cv2.warpAffine(pre, m, (side, side), flags=cv2.INTER_CUBIC)
        got[..., 3] = np.clip(got[..., 3], 0, 255)
        got[..., :3] = np.clip(got[..., :3] * 255 / np.maximum(got[..., 3:], 1e-3), 0, 255)
        return got

    for k in range(4):
        over(turned(sail, 90 * k))
    over(turned(cap, 0))
    return out, rotor


# 黄昏时亮起来的窗户（原图里的方框）和摊棚里的灯火（大而淡的一团）
WINDOWS = [(347, 352, 366, 382), (539, 355, 559, 392), (537, 447, 567, 505), (346, 460, 365, 502), (415, 461, 431, 497), (662, 463, 686, 505),
           (61, 614, 80, 648), (341, 620, 360, 657), (168, 416, 189, 444), (861, 408, 875, 434), (918, 501, 934, 531),
           (1222, 321, 1245, 354), (1270, 323, 1287, 354), (1232, 243, 1246, 276), (1267, 243, 1280, 276), (1227, 436, 1242, 470), (1272, 441, 1287, 470),
           (1365, 413, 1386, 459), (1368, 363, 1384, 390), (1151, 446, 1171, 474), (1550, 416, 1576, 468), (1661, 416, 1683, 460), (1832, 425, 1856, 470),
           (1746, 451, 1763, 489), (1553, 336, 1569, 369), (1561, 616, 1575, 646)]
WINDOWS2 = [(49, 510, 69, 540), (176, 513, 193, 545), (223, 516, 239, 544), (203, 433, 216, 456), (51, 606, 69, 634), (653, 348, 671, 376),
            (653, 428, 671, 454), (1120, 430, 1143, 460), (1118, 493, 1143, 524), (1703, 438, 1720, 468), (1828, 501, 1846, 533), (1833, 601, 1851, 624)]
STALLS = [(596, 652, 60, 26)]
STALLS2 = [(718, 612, 46, 30), (900, 612, 100, 34), (1250, 624, 80, 30)]


def lamps(shape, windows, stalls):
    """窗子：框里偏暗偏蓝的玻璃点成暖黄，窗棂还看得见；外头一圈柔光"""
    h, w = shape[:2]
    core = np.zeros((h, w), np.float32)
    soft = np.zeros((h, w), np.float32)
    for x0, y0, x1, y1 in windows:
        a, b, c, d = x0 + 2, y0 + 2, x1 - 2, y1 - 2
        cx, half = (a + c) // 2, max(2, (c - a) // 2)
        if d - b > (c - a) * 1.3:  # 高窗：半圆拱顶接直框
            cv2.ellipse(core, (cx, b + half), (half, half), 0, 180, 360, 1.0, -1)
            cv2.rectangle(core, (cx - half, b + half), (cx + half, d), 1.0, -1)
        else:  # 方的矮的、圆的
            cv2.ellipse(core, (cx, (b + d) // 2), (half, max(2, (d - b) // 2)), 0, 0, 360, 1.0, -1)
        cv2.line(core, (cx, b), (cx, d), 0.25, 2)
        cv2.line(core, (cx - half, b + (d - b) * 11 // 20), (cx + half, b + (d - b) * 11 // 20), 0.25, 2)
    for cx, cy, rx, ry in stalls:
        cv2.ellipse(soft, (cx, cy), (rx, ry), 0, 0, 360, 1.0, -1)
    return core, cv2.GaussianBlur(soft, (0, 0), 16)


def glow_layer(src, alpha, windows, stalls, size):
    core, soft = lamps(src.shape, windows, stalls)
    lum = src[..., :3] @ np.array([0.30, 0.55, 0.15], np.float32)
    pane = core * np.clip((200 - lum) / 100, 0.30, 1)
    halo = cv2.GaussianBlur(core, (0, 0), 9)
    a = np.clip(pane * 0.95 + halo * 0.55 + soft * 0.45, 0, 1) * (alpha > 30)
    a = a.astype(np.float32)
    col = np.zeros(src.shape[:2] + (3,), np.float32)
    col[:] = (255, 158, 66)
    col += (np.array([255, 208, 132], np.float32) - col) * np.clip(pane, 0, 1)[..., None]
    im = np.dstack([col, a * 255])
    return shrink(im, size[0], size[1])


def clusters(boxes):
    """把挨在一起、框子相叠的灯并成一组：游戏里按框子一组组加色画上去，框子不能重叠"""
    boxes = [list(b) for b in boxes]
    again = True
    while again:
        again = False
        for i in range(len(boxes)):
            for j in range(i + 1, len(boxes)):
                a, b = boxes[i], boxes[j]
                if a[0] < b[2] and b[0] < a[2] and a[1] < b[3] and b[1] < a[3]:
                    boxes[i] = [min(a[0], b[0]), min(a[1], b[1]), max(a[2], b[2]), max(a[3], b[3])]
                    del boxes[j]
                    again = True
                    break
            if again:
                break
    return sorted(boxes)


def village_mid(name, out, glow_name, width, windows, stalls, chimneys, mill=False, slope=None):
    raw = load(name)
    rotor = None
    src = raw
    if mill:
        src, rotor = windmill(raw)
    mid = key_edge(src)
    y0, y1 = rows(mid)
    y0 = max(0, min(y0, int(HUB[1]) - 160) - 2) if mill else max(0, y0 - 2)
    mid = mid[y0:y1]
    h, w = mid.shape[:2]
    k = width / w
    out_h = round(h * k)
    glows = glow_layer(raw[y0:y1], mid[..., 3], [(a, b - y0, c, d - y0) for a, b, c, d in windows],
                       [(cx, cy - y0, rx, ry) for cx, cy, rx, ry in stalls], (width // 2, out_h // 2))
    mid = shrink(mid, width, out_h)
    if slope:  # 图边上被裁断的屋顶：削成一道坡，和另一张接起来才不见竖直的切口
        top, pitch = slope
        yy, xx = np.mgrid[0:out_h, 0:width]
        jag = 4 * ((xx // 9) % 2) + 3 * np.sin(xx * 0.7)
        mid[..., 3] *= np.clip(yy - (top - pitch * xx + jag) + 0.5, 0, 1)
    mid[..., :3] = grade(mid, *VILLAGE_AIR)
    save(out, bleed(mid), 90)
    save(glow_name, glows, 82)
    gk, gh, gw = k * (width // 2) / width, glows.shape[0], glows.shape[1]
    around = [(a - 22, b - 22, c + 22, d + 22) for a, b, c, d in windows] + \
             [(cx - rx - 40, cy - ry - 40, cx + rx + 40, cy + ry + 40) for cx, cy, rx, ry in stalls]
    lit = clusters([(max(0, a * gk), max(0, (b - y0) * gk), min(gw, c * gk), min(gh, (d - y0) * gk)) for a, b, c, d in around])
    smoke = [(x * k, (y - y0) * k) for x, y in chimneys]
    return rotor, y0, k, lit, smoke


VILLAGE_AIR = (0.90, 0.22, (150, 180, 206), 0.84)


def wheel(rgb):
    """物件表里的水车：拆成转的轮子和不动的架子。被架子挡住的那部分轮子，拿对面转过半圈来补"""
    cut = key_edge(rgb)
    x0, y0, x1, y1 = 434, 270, 796, 636
    cx, cy, r = 635, 441, 196
    stand = poly(rgb.shape, [(626, 425), (640, 420), (668, 425), (676, 440), (675, 472), (676, 578), (625, 578), (626, 470), (616, 455), (617, 432)])
    stand[574:640, 430:800] = 1
    part = cut.copy()
    part[..., 3] *= cv2.GaussianBlur(stand.astype(np.float32), (0, 0), 0.7)
    disc = cut[cy - r:cy + r, cx - r:cx + r].copy()
    hidden = stand[cy - r:cy + r, cx - r:cx + r].astype(bool)
    disc[hidden] = disc[::-1, ::-1][hidden]
    yy, xx = np.mgrid[-r:r, -r:r]
    disc[..., 3] *= np.clip(r - np.hypot(xx + 0.5, yy + 0.5), 0, 1)
    return part[y0:y1, x0:x1], disc, (cx - x0, cy - y0)


def village():
    far = load("village_far")
    far = cv2.resize(far, (1792, 768), interpolation=cv2.INTER_AREA)
    save("village_far", grade(far, 0.97, 0.03, (150, 186, 222), 0.96), 90)
    _, _, _, lit, smoke = village_mid("village_mid", "village_mid", "village_glow", 1918, WINDOWS, STALLS, [(607, 236), (883, 356), (1733, 236)], slope=(318, 2.3))
    rotor, top, k, lit2, smoke2 = village_mid("village_mid2", "village_mid2", "village_glow2", 1918, WINDOWS2, STALLS2, [(85, 344), (1820, 350)], mill=True)
    side = round(rotor.shape[0] * k)
    rotor = shrink(rotor, side, side)
    rotor[..., :3] = grade(rotor, *VILLAGE_AIR)
    save("village_mill", bleed(rotor), 92)
    mill = (HUB[0] * k, (HUB[1] - top) * k)

    ground = road("village", [(424, 500), (500, 728), (500, 728)], 1400, 40, 0.50, (4, 1912), keyer=key_edge)

    stand, disc, hub = wheel(load("village_items"))
    ks, unit = 0.8, 0.66
    pad = np.zeros((stand.shape[0] + 6, stand.shape[1] + 6, 4), np.float32)
    pad[3:-3, 3:-3] = stand
    sw, sh = round(pad.shape[1] * ks), round(pad.shape[0] * ks)
    ds = round(disc.shape[0] * ks)
    stand_cut = (shrink(pad, sw, sh), round(3 * ks), unit * pad.shape[1] / sw)
    disc_cut = (shrink(disc, ds, ds), 0, unit / ks)
    wheel_at = ((hub[0] + 3) * ks, (hub[1] + 3) * ks)
    # 浮台（石、木架、树根），垂挂（藤、根），摆件（喷泉、灯、花钵、蘑菇），末尾是水车架和轮子
    table = items("village",
                  [(40, 58, 456, 246), (528, 72, 944, 228), (1004, 38, 1500, 278),
                   (30, 662, 504, 955), (554, 672, 950, 920),
                   (40, 294, 410, 612), (848, 244, 996, 638), (1032, 440, 1192, 644), (978, 792, 1104, 916)],
                  [(0.8, 14, 0.8), (0.8, 14, 0.8), (0.8, 40, 0.8),
                   (0.6, 0, 0.55), (0.6, 0, 0.55),
                   (0.7, 0, 0.62), (0.8, 0, 0.72), (0.8, 0, 0.72), (0.8, 0, 0.68)],
                  keyer=key_edge, extra=[stand_cut, disc_cut])
    # items() 把现拼的两件排在表尾；游戏里摆件第二件要是水车架
    fountain, lamp, urn, shroom, stand_row, disc_row = table[5:]
    table = table[:5] + [fountain, stand_row, lamp, urn, shroom, disc_row]
    return ground, table, mill, wheel_at, (lit, lit2), (smoke, smoke2)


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

    ground5, village_items, mill, wheel_at, lit, smoke = village()
    roads.append(ground5)

    with open(JAVA, "w") as f:
        f.write("""package io.github.capsopasme.decay.game;

// 由 tools/art/make_lands.py 生成，别手改

/** 画好的五处地方（赤砂遗都、熔炉深渊、坠云港、禁页书库、水车镇）的素材表 */
final class LandCut {
    static final String[] LANDS = {"dunes", "forge", "dock", "library", "village"};
    /** 路那张图里脚踩线在第几行、多宽、多高（一个像素一个世界单位） */
    static final int[][] ROAD = {%s};
    static final int SMALL = 0, MID = 1, BIG = 2, HANG0 = 3, HANG1 = 4, PROP = 5, PROPS = 5;
    /** 图集里的 {u0, v0, u1, v1, 脚踩线在上沿往下几像素, 一个像素几个世界单位} */
    static final float[][][] ITEMS = {
""" % ", ".join("{%d, %d, %d}" % r for r in roads))
        for t in (dunes, forge, dock, library, village_items):
            f.write("            {" + ",\n             ".join(t) + "},\n")
        f.write("    };\n")
        f.write("    /** 水车镇：风车轴心在第二张中景里的位置；水车轴心在水车架那一件里的位置（都是图上的像素） */\n")
        f.write("    static final float MILL_X = %.1ff, MILL_Y = %.1ff, WHEEL_X = %.1ff, WHEEL_Y = %.1ff;\n" % (mill + wheel_at))
        f.write("    /** 水车轮子是图集里的第几件 */\n    static final int WHEEL = 10;\n")
        f.write("    /** 两张中景里黄昏时亮起来的灯：发光图上的方框，互不重叠 */\n    static final float[][][] LAMPS = {\n")
        for group in lit:
            f.write("            {" + ", ".join("{%.0f, %.0f, %.0f, %.0f}" % tuple(b) for b in group) + "},\n")
        f.write("    };\n    /** 两张中景里冒烟的烟囱口 */\n    static final float[][][] SMOKE = {\n")
        for group in smoke:
            f.write("            {" + ", ".join("{%.0f, %.0f}" % tuple(b) for b in group) + "},\n")
        f.write("    };\n}\n")


if __name__ == "__main__":
    main()
