#!/usr/bin/env python3
"""把后两位头目（负日甲皇、熔钟）的拆件图抠成图集。用法: python3 tools/art/make_titans2.py

原图（不入库，放在 tools/art/ 下，白底 2688x1512）：scarab.jpeg bell.jpeg
产物：
    assets/art/p_scarab.webp p_bell.webp   拼图集
    assets/art/p_sun.webp                  甲皇推的那轮小太阳
    assets/art/p_chain_t.webp              把一段弯链子拉直，左右接得上
    game/TitanArt.java                     部件表，格式同 PuppetArt
"""
import os

import cv2
import numpy as np
from PIL import Image

import make_elites as E

HERE, OUT = E.HERE, E.OUT
JAVA = os.path.join(E.ROOT, "app/src/main/java/io/github/capsopasme/decay/game/TitanArt.java")


class Sheet(E.Sheet):
    def __init__(self, name):
        rgb = np.asarray(Image.open(os.path.join(HERE, name + ".jpeg")).convert("RGB")).copy()
        self.rgb = rgb
        self.col, self.a = E.matte(rgb)
        holes = (rgb.min(axis=2) > 232).astype(np.uint8)  # 链环、钟纽里围住的小块白也是底
        n, lab, stats, _ = cv2.connectedComponentsWithStats(holes, 4)
        inner = [i for i in range(1, n) if stats[i, cv2.CC_STAT_AREA] > 40 and rgb[lab == i].min(axis=1).mean() > 244]
        gone = cv2.dilate(np.isin(lab, inner).astype(np.uint8), np.ones((3, 3), np.uint8))
        self.a = self.a * (1 - cv2.GaussianBlur(gone.astype(np.float32), (3, 3), 0.8))
        solid = (self.a > 0.25).astype(np.uint8)
        _, self.lab, self.stats, _ = cv2.connectedComponentsWithStats(solid, 8)


def gem(g, box):
    """琥珀核四周是一圈浅黄的光，白底抠法抠不干净：按轮廓实心取"""
    x0, y0, x1, y1 = box
    low = g.rgb[y0:y1, x0:x1].min(axis=2)
    m = (low < 185).astype(np.uint8) * 255
    m = cv2.morphologyEx(m, cv2.MORPH_CLOSE, np.ones((9, 9), np.uint8))
    cs, _ = cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    out = np.zeros(m.shape, np.uint8)
    cv2.drawContours(out, [max(cs, key=cv2.contourArea)], -1, 255, -1, cv2.LINE_AA)
    out = cv2.GaussianBlur(out, (3, 3), 0.8)
    a = np.zeros(g.a.shape, np.float32)
    a[y0:y1, x0:x1] = out / 255.0
    col = g.col.copy()
    col[y0:y1, x0:x1] = g.rgb[y0:y1, x0:x1]
    g.col = col
    return a


def sun(g, cx, cy, r, out_name):
    """小太阳：圆心以内实心，往外按“离白多远”化开，颜色从白底里还原"""
    half = int(r * 1.32)
    c = g.rgb[cy - half:cy + half, cx - half:cx + half].astype(np.float32)
    yy, xx = np.mgrid[-half:half, -half:half].astype(np.float32)
    d = np.sqrt(xx * xx + yy * yy) / r
    low = c.min(axis=2)
    a = np.clip((250 - low) / 130, 0, 1)
    a = np.where(d < 0.9, 1.0, a * np.clip((1.32 - d) / 0.3, 0, 1))
    safe = np.maximum(a, 1e-3)[..., None]
    col = np.clip((c - 255 * (1 - safe)) / safe, 0, 255)
    col = np.where(d[..., None] < 0.9, c, col)
    im = E.shrink(np.dstack([col, a * 255]).astype(np.float32), 256 / (2 * half))
    Image.fromarray(im, "RGBA").save(os.path.join(OUT, out_name + ".webp"), quality=94, method=6, exact=True)
    print(out_name, im.shape[1], im.shape[0], "半径占比", round(r / half, 3))
    return r / half


def chain(g):
    """沿着第 13 块弯链子的中线，按弧长取样拉直。只取一节正面环到下一节正面环（链环左右对称），
    再把镜像接在后头：两头都在环的正中，左右天然接得上"""
    pts = np.array([(1508, 1252), (1545, 1268), (1587, 1275.5), (1628, 1269), (1668, 1251)], np.float32)
    s = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(pts, axis=0).T))])
    ax, ay = np.polyfit(s, pts[:, 0], 4), np.polyfit(s, pts[:, 1], 4)
    fine = np.linspace(s[2], s[4], 300)
    xs, ys = np.polyval(ax, fine), np.polyval(ay, fine)
    ln = np.concatenate([[0], np.cumsum(np.hypot(np.diff(xs), np.diff(ys)))])
    wide, half = int(round(ln[-1])), 30
    u = np.linspace(0, ln[-1], wide + 1)
    px, py = np.interp(u, ln, xs), np.interp(u, ln, ys)
    tx, ty = np.gradient(px), np.gradient(py)
    norm = np.hypot(tx, ty)
    nx, ny = -ty / norm, tx / norm
    t = np.arange(-half, half, dtype=np.float32)[:, None]
    mx = (px[None, :] + nx[None, :] * t).astype(np.float32)
    my = (py[None, :] + ny[None, :] * t).astype(np.float32)
    rgba = np.dstack([g.col, g.a * 255]).astype(np.float32)
    rgba[..., :3] *= rgba[..., 3:] / 255
    out = cv2.remap(rgba, mx, my, cv2.INTER_LINEAR, borderValue=0)
    out = np.hstack([out, out[:, ::-1]])
    out[..., :3] = np.clip(out[..., :3] * 255 / np.maximum(out[..., 3:], 1e-3), 0, 255)
    out[0, :, 3] = out[-1, :, 3] = 0
    im = np.clip(out + 0.5, 0, 255).astype(np.uint8)
    Image.fromarray(im, "RGBA").save(os.path.join(OUT, "p_chain_t.webp"), quality=94, method=6, exact=True)
    print("p_chain_t", im.shape[1], im.shape[0])


def scarab():
    g = Sheet("scarab")
    p = lambda name, a, pivot, tip=None, s=72.5: E.part(g, name, a, pivot, tip, s=s)
    front = g.piece((300, 960, 880, 1450))
    parts = [
        p("B_HEAD", g.piece((60, 60, 600, 620)), (548, 445), (65, 57)),
        p("B_PRONOTUM", g.piece((700, 90, 1120, 470)), (912, 290)),
        p("B_COLLAR", g.piece((1180, 215, 1440, 455)), (1312, 330)),
        p("B_SHELL_FAR", g.piece((1520, 55, 1930, 395)), (1550, 372), (1925, 75)),
        p("B_SHELL", g.piece((1745, 250, 2295, 620)), (1790, 525), (2285, 290)),
        p("B_GEM", gem(g, (2325, 280, 2625, 545)), (2474, 413), s=80),
        p("B_BELLY", g.piece((940, 530, 1780, 975)), (1357, 753), s=82),
        p("B_MOUTH", g.piece((610, 550, 795, 720)), (700, 560)),
        p("B_ARM", g.piece((300, 960, 880, 1450), drop=[(250, 1205), (700, 1200), (900, 1172), (930, 1512), (250, 1512)]), (780, 1007), (800, 1180)),
        p("B_CLAW", g.piece((300, 960, 880, 1450), drop=[(600, 900), (960, 900), (960, 1150), (600, 1192)]), (800, 1180), (320, 1330)),
        p("B_ARM_FAR", g.piece((100, 915, 600, 1280)), (557, 967), (147, 1280), s=80),
        p("B_LEG_MID", g.piece((975, 1060, 1250, 1485)), (1100, 1100), (1047, 1480), s=85),
        p("B_LEG_HIND", g.piece((1335, 1040, 1800, 1480)), (1373, 1073), (1763, 1460), s=98),
        p("B_LEG_MID_FAR", g.piece((1780, 1025, 2230, 1480)), (1820, 1057), (2210, 1460), s=100),
        p("B_LEG_HIND_FAR", g.piece((2085, 995, 2630, 1355)), (2130, 1047), (2617, 1340), s=90),
    ]
    del front
    table = E.atlas("scarab", 56, parts)
    k = sun(g, 2231, 775, 150, "p_sun")
    return table, k


def bell():
    g = Sheet("bell")
    p = lambda name, a, pivot, tip=None, s=95.0: E.part(g, name, a, pivot, tip, s=s)
    parts = [
        p("Z_BODY", g.piece((950, 170, 1760, 1060)), (1343, 611)),
        p("Z_CROWN", g.piece((140, 110, 570, 560), clip=(0, 0, 700, 318)), (370, 300)),
        p("Z_PAD_L", g.piece((740, 120, 1010, 355)), (876, 240)),
        p("Z_PAD_R", g.piece((1775, 105, 2035, 355)), (1904, 228)),
        p("Z_UPPER_L", g.piece((715, 420, 1005, 665)), (944, 459), (746, 642)),
        p("Z_UPPER_R", g.piece((1775, 435, 2085, 680)), (1826, 490), (2045, 647)),
        p("Z_FORE_L", g.piece((100, 610, 710, 1080)), (668, 668), (262, 918)),
        p("Z_FORE_R", g.piece((2075, 625, 2380, 875)), (2118, 678), (2337, 845)),
        p("Z_FIST", g.piece((2385, 830, 2590, 1035)), (2420, 872), (2505, 960)),
        p("Z_MACE", g.piece((325, 1120, 685, 1445)), (663, 1137), (501, 1294)),
        p("Z_CLAPPER", g.piece((2075, 895, 2320, 1430)), (2103, 913), (2207, 1237)),
    ]
    table = E.atlas("bell", 56, parts)
    chain(g)
    return table


def main():
    s, k = scarab()
    b = bell()
    with open(JAVA, "w") as f:
        f.write("package io.github.capsopasme.decay.game;\n\n// 由 tools/art/make_titans2.py 生成，别手改\n\n"
                "/** 负日甲皇和熔钟的部件表，格式同 {@link PuppetArt} */\nfinal class TitanArt {\n")
        f.write("    static final String[] SHEETS = {\"p_scarab\", \"p_bell\"};\n")
        f.write("    /** 小太阳那张图里，太阳本体的半径占半边的几成 */\n    static final float SUN_R = %.3ff;\n\n" % k)
        f.write(s.replace("float[][] SCARAB", "float[][] SCARAB") + "\n" + b)
        f.write("}\n")


if __name__ == "__main__":
    main()
