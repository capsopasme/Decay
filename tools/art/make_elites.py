#!/usr/bin/env python3
"""把精英和头目的拆件图抠成图集。用法: python3 tools/art/make_elites.py

原图（不入库，放在 tools/art/ 下，白底 1536x1024）：
    knight.png 戟卫  reaper.png 镰  moth.png 月蛾  wyrm.png 骸  ring.png 天环
产物：assets/art/p_{knight,reaper,moth,wyrm,ring}.webp 和 game/PuppetArt.java。
每个部件记着：图集里的方框、转轴、末端（两节肢体和飘带用）、图集里几个像素算一个单位。
"""
import os

import cv2
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(ROOT, "app/src/main/assets/art")
JAVA = os.path.join(ROOT, "app/src/main/java/io/github/capsopasme/decay/game/PuppetArt.java")


def matte(rgb):
    """白底转透明：只抠和画边连通的白（环中间那块也算），里面的高光留着。边缘按“白转透明”还原。"""
    low = rgb.min(axis=2)
    near = (low > 222).astype(np.uint8)
    n, lab, stats, _ = cv2.connectedComponentsWithStats(near, connectivity=4)
    rim = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    for i in range(1, n):  # 被部件围住的大块白（环心、手指缝、飘带之间）也是底
        if stats[i, cv2.CC_STAT_AREA] > 500 and low[lab == i].mean() > 244:
            rim.add(i)
    back = np.isin(lab, list(rim))
    band = cv2.dilate(back.astype(np.uint8), np.ones((5, 5), np.uint8)) > 0
    c = rgb.astype(np.float32)
    a = np.where(band, np.clip((244 - low.astype(np.float32)) / 120, 0, 1), 1.0)
    a = np.where(back, 0.0, a)
    safe = np.maximum(a, 1e-3)[..., None]
    col = np.where((a < 1)[..., None], np.clip((c - 255 * (1 - safe)) / safe, 0, 255), c)
    return col, a.astype(np.float32)


class Sheet:
    def __init__(self, name):
        rgb = np.asarray(Image.open(os.path.join(HERE, name + ".png")).convert("RGB")).copy()
        self.col, self.a = matte(rgb)
        solid = (self.a > 0.25).astype(np.uint8)
        _, self.lab, self.stats, _ = cv2.connectedComponentsWithStats(solid, 8)

    def piece(self, at, box=None, drop=None, clip=None):
        """取出盖住 at 这一点所在方框里最大的那一块。box 进一步限定范围；clip 只留这一块矩形；drop 抠掉一个多边形"""
        x0, y0, x1, y1 = at
        inside = self.lab[y0:y1, x0:x1]
        ids, n = np.unique(inside[inside > 0], return_counts=True)
        keep = self.lab == ids[np.argmax(n)]
        near = cv2.dilate(keep.astype(np.uint8), np.ones((5, 5), np.uint8)) > 0
        alpha = self.a * (near & ((self.lab == 0) | keep))
        if clip is not None:
            m = np.zeros(alpha.shape, np.float32)
            m[clip[1]:clip[3], clip[0]:clip[2]] = 1
            alpha = alpha * m
        if drop is not None:
            m = np.zeros(alpha.shape, np.uint8)
            cv2.fillPoly(m, [np.array(drop, np.int32)], 255, cv2.LINE_AA)
            alpha = alpha * (1 - m.astype(np.float32) / 255)
        return alpha


def part(sheet, name, alpha, pivot, tip=None, s=100.0, flip=False, turn=False):
    ys, xs = np.where(alpha > 0.03)
    x0, y0, x1, y1 = max(0, xs.min() - 2), max(0, ys.min() - 2), xs.max() + 3, ys.max() + 3
    rgba = np.dstack([sheet.col, alpha * 255])[y0:y1, x0:x1].astype(np.float32)
    pts = [(pivot[0] - x0, pivot[1] - y0), None if tip is None else (tip[0] - x0, tip[1] - y0)]
    h, w = rgba.shape[:2]
    if flip:  # 左右翻
        rgba = rgba[:, ::-1]
        pts = [None if p is None else (w - p[0], p[1]) for p in pts]
    if turn:  # 逆时针转 90 度：朝右的尖变成朝上
        rgba = np.rot90(rgba)
        pts = [None if p is None else (p[1], w - p[0]) for p in pts]
    return name, np.ascontiguousarray(rgba), pts, float(s)


def shrink(rgba, k):
    f = rgba.copy()
    f[..., :3] *= f[..., 3:] / 255
    if k < 1:
        f = cv2.resize(f, (max(1, round(f.shape[1] * k)), max(1, round(f.shape[0] * k))), interpolation=cv2.INTER_AREA)
    al = np.maximum(f[..., 3:], 1e-3)
    f[..., :3] = np.clip(f[..., :3] * 255 / al, 0, 255)
    return np.clip(f + 0.5, 0, 255).astype(np.uint8)


def atlas(name, ppu, parts, width=1024):
    """ppu：图集里一个单位最多几个像素（原图比这细就缩下来）"""
    ims = []
    for n, rgba, pts, s in parts:
        k = min(1.0, ppu / s)
        im = shrink(rgba, k)
        kx, ky = im.shape[1] / rgba.shape[1], im.shape[0] / rgba.shape[0]
        ims.append((n, im, [None if p is None else (p[0] * kx, p[1] * ky) for p in pts], s * k))
    order = sorted(range(len(ims)), key=lambda i: -ims[i][1].shape[0])
    x, y, row, spots, used = 3, 3, 0, {}, 0
    for i in order:
        h, w = ims[i][1].shape[:2]
        if x + w + 3 > width:
            x, y, row = 3, y + row + 4, 0
        spots[i] = (x, y)
        x += w + 4
        used = max(used, x)
        row = max(row, h)
    sheet = np.zeros((y + row + 3, used, 4), np.uint8)
    rows, ids = [], []
    for i, (n, im, pts, unit) in enumerate(ims):
        sx, sy = spots[i]
        h, w = im.shape[:2]
        sheet[sy:sy + h, sx:sx + w] = im
        piv = pts[0]
        tip = pts[1] or (piv[0], piv[1] + 1)
        rows.append("            {%d, %d, %d, %d, %.1ff, %.1ff, %.1ff, %.1ff, %.2ff}," % (sx, sy, sx + w, sy + h, sx + piv[0], sy + piv[1], sx + tip[0], sy + tip[1], unit))
        ids.append("%s = %d" % (n, i))
    # 透明处填上邻近的颜色，双线性采样时边上不会带黑
    solid = sheet[..., 3] > 8
    lab = cv2.distanceTransformWithLabels((~solid).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)[1]
    ys, xs = np.where(solid)
    table = np.zeros((lab.max() + 1, 2), np.int32)
    table[lab[ys, xs]] = np.stack([ys, xs], 1)
    src = table[lab]
    sheet[..., :3] = sheet[src[..., 0], src[..., 1], :3]
    path = os.path.join(OUT, "p_" + name + ".webp")
    Image.fromarray(sheet, "RGBA").save(path, quality=92, method=6, exact=True)
    print("%-7s %dx%d %d KB" % (name, sheet.shape[1], sheet.shape[0], os.path.getsize(path) // 1024))
    return "    static final int %s;\n\n    static final float[][] %s = {\n%s\n    };\n" % (", ".join(ids), name.upper(), "\n".join(rows))


def knight():
    g = Sheet("knight")
    blade = g.piece((420, 90, 1500, 180))
    legs, leg2 = g.piece((60, 560, 180, 900)), g.piece((270, 560, 400, 900))
    return atlas("knight", 64, [
        part(g, "K_HEAD", g.piece((60, 200, 180, 320)), (140, 322), s=145),
        part(g, "K_TORSO", g.piece((290, 260, 420, 450)), (350, 470), s=140),
        part(g, "K_PAUL", g.piece((550, 250, 660, 370)), (600, 306), s=150),
        part(g, "K_UARM", g.piece((750, 260, 830, 460), clip=(700, 200, 900, 378)), (778, 262), (800, 362), s=122),
        part(g, "K_FARM", g.piece((890, 260, 950, 480)), (915, 268), (920, 458), s=122),
        part(g, "K_THIGH", g.piece((60, 560, 180, 900), clip=(0, 0, 300, 752)), (150, 528), (108, 728), s=145),
        part(g, "K_SHIN", g.piece((60, 560, 180, 900), clip=(0, 708, 300, 1024)), (108, 728), (112, 918), s=145),
        part(g, "K_THIGH2", g.piece((270, 560, 400, 900), clip=(200, 0, 450, 752)), (318, 560), (292, 722), s=145),
        part(g, "K_SHIN2", g.piece((270, 560, 400, 900), clip=(200, 706, 450, 1024)), (294, 722), (376, 912), s=145),
        part(g, "K_SKIRT", g.piece((500, 550, 700, 700)), (590, 522), s=150),
        part(g, "K_CLOTH", g.piece((840, 560, 960, 900)), (866, 545), (950, 955), s=140),
        part(g, "K_BANNER", g.piece((1130, 300, 1450, 900)), (1115, 780), (1115, 200), s=165),
        part(g, "K_GLAIVE", blade, (1076, 129), s=130, flip=True),
    ])


def reaper():
    g = Sheet("reaper")
    return atlas("reaper", 66, [
        part(g, "R_HOOD", g.piece((130, 320, 300, 500)), (203, 448), s=100),
        part(g, "R_BODY", g.piece((430, 300, 640, 560)), (527, 576), s=140),
        part(g, "R_SKIRT", g.piece((200, 700, 500, 900)), (296, 586), (330, 1000), s=140),
        part(g, "R_SLEEVE", g.piece((750, 320, 900, 650)), (795, 300), (800, 510), s=150),
        part(g, "R_GRIP", g.piece((970, 340, 1080, 440)), (1026, 388), s=150),
        part(g, "R_OPEN", g.piece((1200, 310, 1300, 470)), (1234, 305), (1252, 462), s=150),
        part(g, "R_RIBBON", g.piece((1040, 560, 1180, 960), clip=(1000, 500, 1200, 1024)), (1056, 548), (1108, 975), s=140),
        part(g, "R_CLOTH", g.piece((1240, 650, 1440, 990)), (1226, 562), (1418, 1002), s=140),
        part(g, "R_SCYTHE", g.piece((200, 40, 1400, 200)), (893, 155), s=208, flip=True),
    ])


def moth():
    g = Sheet("moth")
    wings, under = g.piece((700, 150, 1450, 450)), g.piece((750, 650, 1400, 900))
    return atlas("moth", 76, [
        part(g, "M_HEAD", g.piece((100, 100, 220, 260)), (155, 262), s=100),
        part(g, "M_BODY", g.piece((330, 150, 540, 400)), (437, 330), s=100),
        part(g, "M_TAIL", g.piece((340, 500, 540, 900)), (432, 452), (433, 988), s=115),
        part(g, "M_UARM", g.piece((90, 380, 180, 600)), (130, 388), (152, 592), s=135),
        part(g, "M_FARM", g.piece((80, 640, 170, 880)), (162, 636), (112, 802), s=135),
        part(g, "M_FORE", wings * clip_x(wings, 1049), (1050, 296), (1285, 246), s=78),
        part(g, "M_HIND", under * clip_x(under, 1077), (1078, 715), (1302, 691), s=82),
    ])


def clip_x(a, x):
    m = np.zeros(a.shape, np.float32)
    m[:, x:] = 1
    return m


def wyrm():
    g = Sheet("wyrm")
    # 头那一块连着张开的下巴：下巴另有单独的一件，这里抠掉
    jaw = [(40, 397), (106, 394), (126, 380), (146, 360), (168, 343), (190, 334), (206, 322), (240, 311), (296, 302), (268, 340), (246, 356), (264, 397), (232, 397), (202, 410), (182, 430), (152, 490), (40, 490)]
    return atlas("wyrm", 74, [
        part(g, "S_SKULL", g.piece((80, 200, 400, 340), drop=jaw), (248, 330), (164, 294), s=74),
        part(g, "S_JAW", g.piece((100, 600, 350, 720)), (335, 614), (96, 714), s=74),
        part(g, "S_SPINE", g.piece((600, 250, 900, 350)), (482, 300), (1064, 352), s=74),
        part(g, "S_SPINE2", g.piece((1150, 280, 1450, 380)), (1122, 330), (1478, 356), s=74),
        part(g, "S_TAIL", g.piece((700, 700, 1400, 900)), (1420, 645), (652, 946), s=135, flip=True),
    ])


def ring():
    g = Sheet("ring")
    return atlas("ring", 68, [
        part(g, "C_MASK", g.piece((100, 150, 330, 400)), (215, 265), s=75),
        part(g, "C_EYES", g.piece((500, 150, 720, 400)), (605, 265), s=75),
        part(g, "C_RING", g.piece((900, 100, 1350, 450)), (1126, 277), s=49),
        part(g, "C_BLADE", g.piece((200, 530, 1100, 610)), (398, 569), s=270, turn=True),
        part(g, "C_PALM", g.piece((120, 700, 330, 900)), (205, 940), s=90),
        part(g, "C_FIST", g.piece((470, 720, 640, 940)), (553, 940), s=90),
        part(g, "C_FLICK", g.piece((780, 700, 960, 940)), (902, 935), s=90),
        part(g, "C_GRASP", g.piece((1100, 720, 1300, 940)), (1185, 935), s=90),
    ])


def main():
    tables = [knight(), reaper(), moth(), wyrm(), ring()]
    with open(JAVA, "w") as f:
        f.write("""package io.github.capsopasme.decay.game;

// 由 tools/art/make_elites.py 生成，别手改

/** 精英和头目的部件表：{u0, v0, u1, v1, 转轴 u, v, 末端 u, v, 几个像素一个单位} */
final class PuppetArt {
    static final String[] SHEETS = {"p_knight", "p_reaper", "p_moth", "p_wyrm", "p_ring"};

""")
        f.write("\n".join(tables))
        f.write("}\n")


if __name__ == "__main__":
    main()
