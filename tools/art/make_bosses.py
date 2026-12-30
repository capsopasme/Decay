#!/usr/bin/env python3
"""把提线偶师、渡雷号、摹影书吏的拆件和两块布景板抠成图集。用法: python3 -I tools/art/make_bosses.py

原图（不入库，放在 tools/art/ 下，绿底 1536x1024）：puppeteer.png airship.png scribe.png flats.png
产物：assets/art/p_{puppeteer,flats,ship,scribe}.webp 和 game/ChiefArt.java。格式同 make_elites.py。
"""
import os
import sys

import cv2
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.append(HERE)
import make_elites as E  # noqa: E402

JAVA = os.path.join(E.ROOT, "app/src/main/java/io/github/capsopasme/decay/game/ChiefArt.java")


class Green(E.Sheet):
    """绿底：按“绿得多过红蓝多少”抠，边缘把底色减回去，再把泛到画上的绿压掉"""

    def __init__(self, name):
        rgb = np.asarray(Image.open(os.path.join(HERE, name + ".png")).convert("RGB")).astype(np.float32)
        key = rgb[..., 1] - np.maximum(rgb[..., 0], rgb[..., 2])
        a = np.clip((150 - key) / 110, 0, 1)
        bg = np.median(rgb[:6].reshape(-1, 3), axis=0)
        safe = np.maximum(a, 0.08)[..., None]
        col = np.where((a < 0.999)[..., None], np.clip((rgb - bg * (1 - safe)) / safe, 0, 255), rgb)
        col[..., 1] = np.minimum(col[..., 1], np.maximum(col[..., 0], col[..., 2]) + 2)
        self.col, self.a = col.astype(np.float32), a.astype(np.float32)
        solid = (self.a > 0.25).astype(np.uint8)
        _, self.lab, self.stats, _ = cv2.connectedComponentsWithStats(solid, 8)

    def whole(self, box):
        """方框里不管几块全要（链子、分岔的布条）"""
        m = np.zeros(self.a.shape, np.float32)
        m[box[1]:box[3], box[0]:box[2]] = 1
        return self.a * m


def puppeteer():
    g = Green("puppeteer")
    p = lambda name, a, pivot, tip=None, s=100.0, **kw: E.part(g, name, a, pivot, tip, s=s, **kw)
    coat = g.piece((66, 216, 759, 985))
    torso, skirt = coat.copy(), coat.copy()
    torso[566:] = 0
    skirt[:486] = 0
    return E.atlas("puppeteer", 58, [
        p("P_SMILE", g.piece((137, 37, 252, 205)), (192, 196)),
        p("P_CRY", g.piece((416, 37, 532, 204)), (470, 196)),
        p("P_TORSO", torso, (347, 236)),
        p("P_SKIRT", skirt, (338, 500)),
        p("P_UPPER_L", g.piece((653, 106, 754, 330)), (706, 122), (700, 306)),
        p("P_UPPER_R", g.piece((870, 107, 969, 337)), (912, 122), (920, 306)),
        p("P_FORE_L", g.piece((689, 350, 767, 545)), (723, 364), (728, 534)),
        p("P_FORE_R", g.piece((873, 355, 946, 551)), (914, 369), (908, 540)),
        p("P_CLAW", g.piece((657, 569, 788, 732)), (728, 576), (716, 690)),
        p("P_FIST", g.piece((873, 580, 939, 687)), (910, 587)),
        p("P_CROSS", g.piece((1047, 32, 1446, 544)), (1246, 176), (1246, 530)),
        p("D_HEAD", g.piece((1187, 580, 1258, 673)), (1221, 664)),
        p("D_TORSO", g.piece((1169, 687, 1271, 791)), (1215, 697)),
        p("D_ARM", g.piece((1310, 700, 1390, 811)), (1322, 711), (1382, 800)),
        p("D_LEG", g.piece((1170, 824, 1224, 989)), (1208, 832), (1192, 980)),
        p("D_SWORD", g.piece((1299, 810, 1474, 954)), (1444, 832), (1302, 950)),
    ], width=1024)


def stack(g, name, x0, x1, rows, pivot_x, unit=100.0):
    """把几截横条竖着摞起来：rows = [(上, 下, 拉长几倍), ...]。转轴在下沿 pivot_x 处"""
    a = g.whole((x0, 0, x1, g.a.shape[0]))
    rgba = np.dstack([g.col, a * 255])
    parts = []
    for top, bottom, k in rows:
        s = rgba[top:bottom, x0:x1].astype(np.float32)
        if k != 1:
            s = cv2.resize(s, (s.shape[1], int(round(s.shape[0] * k))), interpolation=cv2.INTER_LINEAR)
        parts.append(s)
    im = np.ascontiguousarray(np.vstack(parts))
    return name, im, [(pivot_x - x0, im.shape[0] - 1), None], unit


def lay(under, over, x, y):
    """把一小块按透明度盖到大图上（原地改）"""
    h, w = over.shape[:2]
    d = under[y:y + h, x:x + w]
    a = over[..., 3:] / 255
    out_a = a + d[..., 3:] / 255 * (1 - a)
    d[..., :3] = (over[..., :3] * a + d[..., :3] * d[..., 3:] / 255 * (1 - a)) / np.maximum(out_a, 1e-3)
    d[..., 3:] = out_a * 255


def flats():
    g = Green("flats")
    # 窗景：墙裙截掉，窗台压低到跳得过；门景：门洞截矮到只能滑过去
    window = stack(g, "F_WINDOW", 96, 692, [(36, 245, 1), (245, 521, 1.1), (888, 978, 1)], 420)
    door = stack(g, "F_DOOR", 800, 1438, [(14, 688, 1), (920, 980, 1)], 1122)
    # 门洞两侧的接缝各压一根地栿（从窗景底下那根横梁上截来）
    beam = np.dstack([g.col, g.a * 255])[888:920, 160:640].astype(np.float32)
    for x0, x1 in ((810, 1003), (1236, 1434)):
        lay(door[1], cv2.resize(beam, (x1 - x0, 34), interpolation=cv2.INTER_AREA), x0 - 800, 674 - 14 - 12)
    return E.atlas("flats", 100, [window, door], width=1300)


def ship():
    g = Green("airship")
    p = lambda name, a, pivot, tip=None, s=100.0, **kw: E.part(g, name, a, pivot, tip, s=s, **kw)
    core = g.piece((1328, 728, 1463, 970))
    c = g.col[728:970, 1328:1463]
    violet = (c[..., 2] - c[..., 1] > 46)[..., None]  # 雷心：紫的换成青白
    lit = np.dstack([c[..., 0] * 0.62, c[..., 1] + (c[..., 2] - c[..., 1]) * 0.86, c[..., 2]])
    g.col[728:970, 1328:1463] = np.where(violet, lit, c)
    return E.atlas("ship", 70, [
        p("A_SAIL", g.piece((22, 10, 740, 418)), (392, 414)),
        p("A_SAIL2", g.piece((783, 10, 1278, 418)), (931, 414)),
        p("A_HULL", g.piece((12, 428, 945, 675)), (480, 560)),
        p("A_HEAD", g.piece((997, 425, 1188, 548)), (1150, 500)),
        p("A_ROAR", g.piece((997, 568, 1190, 733)), (1150, 650)),
        p("A_WHEEL", g.piece((1240, 375, 1535, 698)), (1388, 540)),
        p("A_PORT", g.piece((47, 733, 210, 892)), (128, 814)),
        p("A_GUN", g.piece((270, 738, 522, 892)), (346, 814), flip=True),
        p("A_ANCHOR", g.piece((587, 680, 783, 972)), (685, 690), (685, 960)),
        p("A_CHAIN", g.whole((823, 826, 1280, 860)), (826, 842), (1276, 842)),
        p("A_CORE", core, (1395, 965)),
    ], width=1024)


def scribe():
    g = Green("scribe")
    p = lambda name, a, pivot, tip=None, s=100.0, **kw: E.part(g, name, a, pivot, tip, s=s, **kw)
    robe = g.piece((530, 75, 930, 720))
    top, skirt = robe.copy(), robe.copy()
    top[400:] = 0
    skirt[:340] = 0
    return E.atlas("scribe", 62, [
        p("S_HOOD", g.piece((95, 86, 297, 308)), (175, 290)),
        p("S_CRACK", g.piece((337, 86, 538, 308)), (417, 290)),
        p("S_ROBE", top, (694, 130)),
        p("S_SKIRT", skirt, (708, 350)),
        p("S_SLEEVE", g.piece((915, 142, 1042, 608)), (968, 152), (980, 590)),
        p("S_QHAND", g.piece((1085, 27, 1270, 515)), (1224, 292), (1122, 286)),
        p("S_PALM", g.piece((1312, 238, 1510, 520)), (1366, 262), (1455, 400)),
        p("S_QUILL", g.piece((58, 598, 482, 658)), (270, 632), (62, 648)),
        p("S_BOOK", g.piece((107, 745, 595, 963)), (352, 925)),
        p("S_PAGE", g.piece((716, 798, 912, 942)), (814, 870)),
        p("S_RIB1", g.piece((1105, 603, 1245, 980)), (1212, 610), (1180, 975)),
        p("S_RIB2", g.piece((1350, 601, 1452, 982)), (1376, 608), (1400, 975)),
    ], width=1024)


def main():
    tables = [puppeteer(), flats(), ship(), scribe()]
    with open(JAVA, "w") as f:
        f.write("package io.github.capsopasme.decay.game;\n\n// 由 tools/art/make_bosses.py 生成，别手改\n\n"
                "/** 提线偶师、布景板、渡雷号、摹影书吏的部件表，格式同 {@link PuppetArt} */\nfinal class ChiefArt {\n")
        f.write("    static final String[] SHEETS = {\"p_puppeteer\", \"p_flats\", \"p_ship\", \"p_scribe\"};\n")
        f.write("\n".join(tables))
        f.write("}\n")


if __name__ == "__main__":
    main()
