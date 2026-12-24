#!/usr/bin/env python3
"""把 BOSS「晦」的三张原画拆成一张图集。用法: python3 tools/art/make_boss.py

原画（不入库，放在 tools/art/ 下）：boss_robe.png 躯干长袍  boss_limbs.png 双臂与双刃  boss_head.png 头与光环
产物：assets/art/boss.webp，以及 game/BossArt.java（每个部件：图集方框 u0 v0 u1 v1，原画方框 x0 y0 x1 y1）。
"""
import os

import cv2
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(ROOT, "app/src/main/assets/art/boss.webp")
JAVA = os.path.join(ROOT, "app/src/main/java/io/github/capsopasme/decay/game/BossArt.java")
WIDTH = 2048


def load(name):
    return np.asarray(Image.open(os.path.join(HERE, name)).convert("RGB")).copy()


def matte(rgb):
    """白底转透明。这只怪身上没有纯白，所以封在碎晶之间的白洞也一并抠掉；边缘按“白转透明”还原颜色"""
    low = cv2.min(cv2.min(rgb[..., 0], rgb[..., 1]), rgb[..., 2])
    white = (low > 240).astype(np.uint8)
    n, lab, stats, _ = cv2.connectedComponentsWithStats(white, connectivity=4)
    keep = stats[:, cv2.CC_STAT_AREA] > 10
    keep[0] = False
    back = keep[lab]
    band = cv2.dilate(back.astype(np.uint8), cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (7, 7))) > 0
    a = np.where(band, np.clip((249 - low.astype(np.float32)) / 120, 0, 1), 1.0)
    a[back] = 0
    c = rgb.astype(np.float32)
    safe = np.maximum(a, 0.02)[..., None]
    col = np.where((a < 1)[..., None], np.clip((c - 253 * (1 - safe)) / safe, 0, 255), c)
    # 纸上零星的脏点：不和大块相连的小渣去掉
    n, lab, stats, _ = cv2.connectedComponentsWithStats((a > 0.1).astype(np.uint8), connectivity=8)
    a = a * (stats[:, cv2.CC_STAT_AREA] > 60)[lab]
    return col, a.astype(np.float32)


def cut(col, a, box):
    """框里最大的一块，连同贴着它的碎片，裁到最小"""
    x0, y0, x1, y1 = box
    sub = a[y0:y1, x0:x1]
    near = cv2.dilate((sub > 0.1).astype(np.uint8), np.ones((9, 9), np.uint8))
    n, lab, stats, _ = cv2.connectedComponentsWithStats(near, connectivity=8)
    big = 1 + int(np.argmax(stats[1:, cv2.CC_STAT_AREA]))
    sub = sub * (lab == big)
    ys, xs = np.where(sub > 0.02)
    l, r, t, b = max(0, xs.min() - 4), xs.max() + 5, max(0, ys.min() - 4), ys.max() + 5
    rgba = np.dstack([col[y0:y1, x0:x1], sub * 255])[t:b, l:r]
    return rgba, (x0 + l, y0 + t)


def shrink(rgba, k):
    f = rgba.astype(np.float32)
    f[..., :3] *= f[..., 3:] / 255
    f = cv2.resize(f, (round(f.shape[1] * k), round(f.shape[0] * k)), interpolation=cv2.INTER_AREA)
    al = np.maximum(f[..., 3:], 1e-3)
    f[..., :3] = np.clip(f[..., :3] * 255 / al, 0, 255)
    return np.clip(f, 0, 255).astype(np.uint8)


def main():
    robe, limbs, head = (matte(load(n)) for n in ("boss_robe.png", "boss_limbs.png", "boss_head.png"))
    s, h = 1536 / 1400, 1774 / 1400

    def box(k, *v):
        return tuple(int(q * k) for q in v)
    # 右臂上方那弯长角跟着前臂走，单独切下来，肘一弯才不会被扯长
    horn = np.zeros(limbs[1].shape, np.uint8)
    cv2.fillPoly(horn, [(np.array([(1030, 40), (1130, 50), (1240, 140), (1330, 290), (1300, 480), (1262, 450), (1262, 330), (1236, 262), (1216, 214), (1190, 158), (1130, 98), (1030, 84)]) * s).astype(np.int32)], 255, cv2.LINE_AA)
    soft = cv2.GaussianBlur(horn, (0, 0), 3).astype(np.float32) / 255
    inner = cv2.GaussianBlur(cv2.erode(horn, np.ones((13, 13), np.uint8)), (0, 0), 3).astype(np.float32) / 255
    parts = [  # 名字、原画、大致的框、缩小几倍
        ("ROBE", *cut(*robe, (0, 0, robe[1].shape[1], robe[1].shape[0])), 0.66),
        ("ARM_L", *cut(*limbs, box(s, 100, 0, 620, 560)), 1.0),
        ("ARM_R", *cut(limbs[0], limbs[1] * (1 - inner), box(s, 800, 0, 1330, 600)), 1.0),
        ("HORN", *cut(limbs[0], limbs[1] * soft, box(s, 1020, 30, 1330, 480)), 1.0),
        ("BLADE_A", *cut(*limbs, box(s, 0, 500, 940, 770)), 0.92),
        ("BLADE_B", *cut(*limbs, box(s, 440, 630, 1400, 920)), 0.92),
        ("HEAD", *cut(*head, box(h, 0, 0, 700, 700)), 0.92),
        ("RING", *cut(*head, box(h, 705, 0, 1400, 700)), 0.86),
    ]
    ims = [shrink(p, k) for _, p, _, k in parts]
    order = sorted(range(len(ims)), key=lambda i: -ims[i].shape[0])
    spots, x, y, row = {}, 3, 3, 0
    for i in order:
        ih, iw = ims[i].shape[:2]
        if x + iw + 3 > WIDTH:
            x, y, row = 3, y + row + 4, 0
        spots[i] = (x, y)
        x += iw + 4
        row = max(row, ih)
    sheet = np.zeros((y + row + 3, WIDTH, 4), np.uint8)
    lines = []
    for i, (name, full, o, k) in enumerate(parts):
        sx, sy = spots[i]
        ih, iw = ims[i].shape[:2]
        sheet[sy:sy + ih, sx:sx + iw] = ims[i]
        lines.append("    static final int[] %s = {%d, %d, %d, %d, %d, %d, %d, %d};" % (
            name, sx, sy, sx + iw, sy + ih, o[0], o[1], o[0] + full.shape[1], o[1] + full.shape[0]))
    # 透明处填上邻近的颜色，双线性采样时边上不会带白带黑
    solid = sheet[..., 3] > 8
    _, lab = cv2.distanceTransformWithLabels((~solid).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
    ys, xs = np.where(solid)
    table = np.zeros((lab.max() + 1, 2), np.int32)
    table[lab[ys, xs]] = np.stack([ys, xs], 1)
    src = table[lab]
    sheet[..., :3] = sheet[src[..., 0], src[..., 1], :3]
    Image.fromarray(sheet, "RGBA").save(OUT, quality=90, alpha_quality=92, method=6, exact=True)
    print("boss %dx%d %d KB" % (sheet.shape[1], sheet.shape[0], os.path.getsize(OUT) // 1024))
    with open(JAVA, "w") as f:
        f.write("package io.github.capsopasme.decay.game;\n\n"
                "/** 由 tools/art/make_boss.py 生成。每个部件：图集方框 u0 v0 u1 v1，原画方框 x0 y0 x1 y1。别手改。 */\n"
                "final class BossArt {\n" + "\n".join(lines) + "\n\n    private BossArt() {\n    }\n}\n")


if __name__ == "__main__":
    main()
