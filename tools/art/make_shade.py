#!/usr/bin/env python3
"""把「朔」（「晦」碎壳之后的真身）的立绘拆成一张图集。用法: python3 tools/art/make_shade.py

原画（不入库，放在 tools/art/ 下）：shade.png
产物：assets/art/shade.webp，以及 game/ShadeArt.java（每个部件：图集方框 u0 v0 u1 v1，原画方框 x0 y0 x1 y1）。
部件：袍身（头和抬着的那只手背后补画完整）、抬手的手臂连飘带、头冠、光环。黑日和碎片由着色器和代码画。
"""
import os

import cv2
import numpy as np
from PIL import Image

from make_boss import load, matte, shrink
from make_foes import mask, patch

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(ROOT, "app/src/main/assets/art/shade.webp")
JAVA = os.path.join(ROOT, "app/src/main/java/io/github/capsopasme/decay/game/ShadeArt.java")
WIDTH, SCALE = 1100, 0.62

ARM = [(400, 318), (487, 318), (506, 360), (530, 370), (570, 376), (606, 376), (608, 402), (599, 440), (577, 470), (549, 522), (520, 592),
       (430, 604), (330, 660), (235, 660), (235, 560), (330, 465), (466, 420), (466, 402), (400, 372)]
HEAD = [(556, 138), (750, 138), (750, 246), (716, 258), (692, 258), (678, 268), (670, 280), (652, 280), (640, 266), (612, 266), (560, 268)]
HALO = [(495, 10), (825, 10), (825, 140), (668, 142), (660, 176), (652, 176), (648, 142), (495, 140)]


def crop(col, alpha, margin=5):
    ys, xs = np.where(alpha > 0.03)
    x0, x1, y0, y1 = max(0, xs.min() - margin), xs.max() + margin, max(0, ys.min() - margin), ys.max() + margin
    return np.dstack([col, alpha * 255])[y0:y1, x0:x1], (x0, y0)


def largest(alpha):
    """只留连成一片的主体，飘着的碎片由代码另画"""
    n, lab, stats, _ = cv2.connectedComponentsWithStats((alpha > 0.08).astype(np.uint8), connectivity=8)
    big = 1 + int(np.argmax(stats[1:, cv2.CC_STAT_AREA]))
    near = cv2.dilate((lab == big).astype(np.uint8), np.ones((3, 3), np.uint8))
    return alpha * near


def main():
    col, a = matte(load("shade.png"))
    s = a.shape
    arm, head, halo = mask(s, ARM, 1.6), mask(s, HEAD, 1.2), mask(s, HALO, 0.8)
    body_a = largest(a * (1 - np.maximum(halo, mask(s, [(395, 190), (520, 190), (520, 322), (395, 322)]))))
    # 袍身：手臂、头挡着的地方照四周的颜色补上，再把肩头的轮廓续出来
    gone = np.maximum(arm, head)
    behind = mask(s, [(596, 372), (612, 330), (640, 292), (655, 262), (672, 262), (690, 300), (640, 420), (600, 452), (566, 480), (578, 430)], 2.0)
    robe = patch(col, cv2.dilate(gone * behind, np.ones((5, 5), np.uint8)), 7)
    robe_a = np.maximum(body_a * (1 - gone), np.minimum(behind, np.maximum(a, 0)) * np.clip(gone * 1.2, 0, 1))
    parts = [("ROBE", *crop(robe, largest(robe_a))), ("ARM", *crop(col, largest(a * arm))), ("HEAD", *crop(col, largest(a * head))), ("HALO", *crop(col, a * halo))]
    ims = [shrink(p, SCALE) for _, p, _ in parts]
    spots, x, y, row = {}, 3, 3, 0
    for i in sorted(range(len(ims)), key=lambda i: -ims[i].shape[0]):
        ih, iw = ims[i].shape[:2]
        if x + iw + 3 > WIDTH:
            x, y, row = 3, y + row + 4, 0
        spots[i] = (x, y)
        x += iw + 4
        row = max(row, ih)
    sheet = np.zeros((y + row + 3, WIDTH, 4), np.uint8)
    lines = []
    for i, (name, full, o) in enumerate(parts):
        sx, sy = spots[i]
        ih, iw = ims[i].shape[:2]
        sheet[sy:sy + ih, sx:sx + iw] = ims[i]
        lines.append("    static final int[] %s = {%d, %d, %d, %d, %d, %d, %d, %d};" % (
            name, sx, sy, sx + iw, sy + ih, o[0], o[1], o[0] + full.shape[1], o[1] + full.shape[0]))
    solid = sheet[..., 3] > 8
    _, lab = cv2.distanceTransformWithLabels((~solid).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
    ys, xs = np.where(solid)
    table = np.zeros((lab.max() + 1, 2), np.int32)
    table[lab[ys, xs]] = np.stack([ys, xs], 1)
    src = table[lab]
    sheet[..., :3] = sheet[src[..., 0], src[..., 1], :3]
    Image.fromarray(sheet, "RGBA").save(OUT, quality=91, alpha_quality=94, method=6, exact=True)
    print("shade %dx%d %d KB" % (sheet.shape[1], sheet.shape[0], os.path.getsize(OUT) // 1024))
    with open(JAVA, "w") as f:
        f.write("package io.github.capsopasme.decay.game;\n\n"
                "/** 由 tools/art/make_shade.py 生成。每个部件：图集方框 u0 v0 u1 v1，原画方框 x0 y0 x1 y1。别手改。 */\n"
                "final class ShadeArt {\n" + "\n".join(lines) + "\n\n    private ShadeArt() {\n    }\n}\n")


if __name__ == "__main__":
    main()
