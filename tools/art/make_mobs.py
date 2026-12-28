#!/usr/bin/env python3
"""把三只小怪的设定图抠成图集。用法: python3 tools/art/make_mobs.py

原图（不入库，放在 tools/art/ 下，白底 1536x1024）：
    wraith.png 幽影  pig.png 猪魔（分件）  fish.png 幽鱼
产物：assets/art/p_{wraith,pig,fish}.webp 和 game/MobArt.java。格式同 PuppetArt。
"""
import os

import cv2
import numpy as np

import make_elites as E

JAVA = os.path.join(os.path.dirname(E.JAVA), "MobArt.java")


def matte(rgb):
    """这三张画里没有白色的东西：衣缝里被围住的小块白也一并当底"""
    low = rgb.min(axis=2)
    near = (low > 224).astype(np.uint8)
    n, lab, stats, _ = cv2.connectedComponentsWithStats(near, connectivity=4)
    means = np.bincount(lab.ravel(), weights=low.ravel(), minlength=n) / np.maximum(np.bincount(lab.ravel(), minlength=n), 1)
    rim = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    for i in range(1, n):
        if stats[i, cv2.CC_STAT_AREA] > 12 and means[i] > 236:
            rim.add(i)
    back = np.isin(lab, list(rim))
    band = cv2.dilate(back.astype(np.uint8), np.ones((5, 5), np.uint8)) > 0
    c = rgb.astype(np.float32)
    a = np.where(band, np.clip((244 - low.astype(np.float32)) / 110, 0, 1), 1.0)
    a = np.where(back, 0.0, a)
    safe = np.maximum(a, 1e-3)[..., None]
    col = np.where((a < 1)[..., None], np.clip((c - 255 * (1 - safe)) / safe, 0, 255), c)
    return col, a.astype(np.float32)


E.matte = matte


def loose(sheet, box):
    """连同飘在外头的碎片一起取：方框里的全要"""
    x0, y0, x1, y1 = box
    m = np.zeros(sheet.a.shape, np.float32)
    m[y0:y1, x0:x1] = 1
    return sheet.a * m


def wraith():
    g = E.Sheet("wraith")
    s, p = 400, E.part
    return E.atlas("wraith", 172, [
        p(g, "W_FLOAT", loose(g, (662, 70, 894, 542)), (772, 300), s=s),
        p(g, "W_CAST", loose(g, (352, 684, 700, 968)), (480, 830), s=s, flip=True),
        p(g, "W_ORB", loose(g, (1078, 560, 1484, 700)), (1135, 645), s=s),
        p(g, "W_SPIKES", loose(g, (690, 566, 1056, 974)), (874, 950), s=s),
    ])


def pig():
    g = E.Sheet("pig")
    s, p = 500, E.part
    return E.atlas("pig", 170, [
        p(g, "P_HEAD", g.piece((94, 27, 381, 260)), (290, 190), s=s),
        p(g, "P_TORSO", g.piece((17, 258, 601, 673)), (285, 475), s=s),
        p(g, "P_LEGS", g.piece((52, 667, 592, 1009)), (320, 700), s=s),
        p(g, "P_WING_L", g.piece((422, 12, 927, 364)), (900, 135), tip=(440, 245), s=s),
        p(g, "P_WING_R", g.piece((997, 12, 1521, 421)), (1022, 135), tip=(1500, 330), s=s),
        p(g, "P_ARM", g.piece((655, 351, 901, 699)), (820, 415), tip=(725, 650), s=s),
        p(g, "P_ARM_FAR", g.piece((1016, 342, 1277, 718)), (1085, 410), tip=(1200, 660), s=s),
        p(g, "P_CAPE", g.piece((634, 724, 1124, 1012)), (878, 745), s=s),
    ])


def fish():
    g = E.Sheet("fish")
    s, p = 400, E.part
    return E.atlas("fish", 140, [
        p(g, "F_SWIM", loose(g, (86, 40, 732, 592)), (290, 290), s=s),
        p(g, "F_CURL", loose(g, (450, 648, 748, 966)), (560, 800), s=s),
        p(g, "F_LUNGE", loose(g, (772, 630, 1208, 960)), (900, 740), s=s),
        p(g, "F_SPLASH", loose(g, (1188, 635, 1530, 964)), (1345, 900), s=s),
    ])


if __name__ == "__main__":
    body = "\n".join([wraith(), pig(), fish()])
    with open(JAVA, "w") as f:
        f.write("package io.github.capsopasme.decay.game;\n\n// 由 tools/art/make_mobs.py 生成，别手改\n\n"
                "/** 三只小怪的部件表，格式同 {@link PuppetArt} */\nfinal class MobArt {\n"
                "    static final String[] SHEETS = {\"p_wraith\", \"p_pig\", \"p_fish\"};\n\n" + body + "}\n")
    print("->", os.path.relpath(JAVA, E.ROOT))
