#!/usr/bin/env python3
"""从人物立绘取下披风、领巾和长靴。用法: python3 tools/art/make_cloak.py，之后跑一遍 make_volume.py

原画（不入库）：tools/art/cloak.png
披风不展开：游戏里的布料网格静止时的形状就取自画里的五条流线（领口 -> 破边），
每个格点直接去画上对应的位置取色，所以怎么飘都还是画里那件披风。流线记在 game/CloakArt.java。
"""
import os

import cv2
import numpy as np
from PIL import Image

from make_foes import HERE, OUT, ROOT, curve, mask, matte, shrink

JAVA = os.path.join(ROOT, "app/src/main/java/io/github/capsopasme/decay/game/CloakArt.java")
N, ROWS = 24, 5

# 上缘 -> 下缘，都从肩头起笔。上下两条略微让出边外，勾边才不会被切掉
FLOW = [
    [(806, 312), (752, 366), (676, 390), (590, 420), (490, 404), (400, 414), (320, 418), (230, 434), (130, 468), (30, 540)],
    [(812, 340), (764, 414), (684, 464), (600, 504), (500, 516), (400, 522), (300, 536), (200, 560), (110, 596), (34, 640)],
    [(818, 368), (782, 452), (706, 536), (612, 592), (510, 628), (410, 654), (310, 676), (210, 706), (130, 744), (52, 790)],
    [(826, 398), (804, 494), (748, 590), (672, 668), (580, 714), (480, 742), (380, 776), (284, 816), (190, 858), (96, 884)],
    [(836, 424), (834, 530), (806, 620), (760, 700), (694, 784), (590, 808), (490, 826), (390, 868), (270, 914), (136, 968)],
]


def even(pts, n):
    c = curve(pts, 400)
    d = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(c, axis=0).T))])
    t = np.linspace(0, d[-1], n)
    return np.stack([np.interp(t, d, c[:, 0]), np.interp(t, d, c[:, 1])], 1)


def bleed(rgba):
    """透明处填上最近的颜色，放大时边上不发白"""
    solid = rgba[..., 3] > 200
    _, lab = cv2.distanceTransformWithLabels((~solid).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
    ys, xs = np.where(solid)
    table = np.zeros((lab.max() + 1, 2), np.int32)
    table[lab[ys, xs]] = np.stack([ys, xs], 1)
    src = table[lab]
    out = rgba.copy()
    out[..., :3] = rgba[src[..., 0], src[..., 1], :3]
    return out


def crop(name, col, a, box, k):
    x0, y0, x1, y1 = box
    rgba = np.dstack([np.clip(col, 0, 255), a * 255]).astype(np.uint8)[y0:y1, x0:x1]
    im = bleed(shrink(rgba, k) if k <= 1 else np.clip(cv2.resize(rgba, None, fx=k, fy=k, interpolation=cv2.INTER_CUBIC), 0, 255))
    Image.fromarray(im, "RGBA").save(os.path.join(OUT, name + ".webp"), quality=94, method=6, exact=True)
    print("%-6s %dx%d %d KB" % (name, im.shape[1], im.shape[0], os.path.getsize(os.path.join(OUT, name + ".webp")) // 1024))
    return im


if __name__ == "__main__":
    col, a = matte(np.asarray(Image.open(os.path.join(HERE, "cloak.png")).convert("RGB")).copy())
    s = a.shape
    # 画里没有真正的白：被布围住的破洞也是透的
    low = cv2.GaussianBlur(col.min(axis=2).astype(np.float32), (0, 0), 0.7)
    a = np.minimum(a, np.clip((236 - low) / 40, 0, 1)).astype(np.float32)
    # 披风：右边沿着领巾和手臂切开，头发和腰后的飘带不要
    cloak = mask(s, [(0, 400), (440, 405), (500, 412), (560, 444), (610, 438), (640, 420), (668, 398), (700, 387), (748, 376), (766, 356), (784, 336), (806, 306),
                     (850, 330), (846, 420), (838, 500), (824, 556), (808, 590), (764, 636), (742, 676), (700, 762), (650, 780), (560, 806), (470, 806), (470, 1000), (0, 1000)])
    box = (24, 400 - 100, 860, 976)
    K = 0.5  # 贴图按屏幕上的实际大小出，缩太多会起锯齿
    cape = crop("cape", col, a * cloak, box, K)
    # 领巾：立领、搭在肩上的一圈和胸前两条系带
    shawl = mask(s, [(842, 268), (870, 266), (900, 280), (948, 300), (952, 312), (936, 336), (940, 352), (962, 372), (972, 392), (1004, 476), (992, 480), (960, 420), (952, 446), (936, 436),
                     (916, 408), (882, 398), (850, 408), (800, 436), (776, 452), (790, 420), (806, 380), (792, 350), (800, 330), (826, 300)])
    crop("shawl", col, a * shawl, (768, 256, 1012, 488), 0.5)
    # 靴子分两截：靴筒随小腿伸缩，靴面跟着脚
    shaft = mask(s, [(836, 924), (862, 938), (900, 936), (906, 944), (921, 972), (900, 1000), (886, 1024), (881, 1046), (881, 1068), (888, 1090), (872, 1100), (836, 1092), (834, 1070), (846, 1052), (846, 1008), (841, 985)])
    foot = mask(s, [(830, 1064), (846, 1060), (880, 1062), (892, 1084), (930, 1116), (952, 1132), (930, 1144), (860, 1134), (828, 1124), (834, 1096)])
    crop("shaft", col, a * shaft, (828, 918, 930, 1104), 0.7)
    crop("foot", col, a * foot, (824, 1058, 956, 1148), 0.7)
    rows = [even(f, N) for f in FLOW]
    uv, mids = [], rows[ROWS // 2]
    for i in range(N):
        for r in range(ROWS):
            uv += ["%.1ff" % ((rows[r][i][0] - box[0]) * K), "%.1ff" % ((rows[r][i][1] - box[1]) * K)]
    seg = np.hypot(*np.diff(mids, axis=0).T).sum()
    wide = [np.hypot(*(rows[-1][i] - rows[0][i])) for i in range(N)]
    with open(JAVA, "w") as f:
        f.write("package io.github.capsopasme.decay.game;\n\n/** 由 tools/art/make_cloak.py 生成：披风网格各格点在画上的位置，和版型（原画像素）。别手改。 */\nfinal class CloakArt {\n")
        f.write("    static final int N = %d, ROWS = %d;\n    /** 从领口到梢的长度 */\n    static final float LENGTH = %.1ff;\n" % (N, ROWS, seg))
        f.write("    /** 每一截的宽度 */\n    static final float[] WIDTH = {%s};\n" % ", ".join("%.1ff" % w for w in wide))
        f.write("    static final float[] UV = {\n")
        for i in range(0, len(uv), 10):
            f.write("            " + ", ".join(uv[i:i + 10]) + ",\n")
        f.write("    };\n\n    private CloakArt() {\n    }\n}\n")
    # 自查图：网格压在披风上
    dbg = np.full(cape.shape[:2] + (3,), 225, np.float32)
    k = cape[..., 3:] / 255.0
    dbg = (dbg * (1 - k) + cape[..., :3] * k).astype(np.uint8).copy()
    for r in rows:
        cv2.polylines(dbg, [np.round((r - np.array(box[:2])) * K).astype(np.int32)], False, (255, 60, 60), 1, cv2.LINE_AA)
    for i in range(N):
        cv2.polylines(dbg, [np.round((np.array([r[i] for r in rows]) - np.array(box[:2])) * K).astype(np.int32)], False, (60, 160, 60), 1, cv2.LINE_AA)
    Image.fromarray(dbg).save("/tmp/cloak_grid.png")
