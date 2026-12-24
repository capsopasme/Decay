#!/usr/bin/env python3
"""把三只小怪的原画拆成可动的部件。用法: python3 tools/art/make_foes.py

原画（不入库，放在 tools/art/ 下）：drake.jpeg 三目龙  shroom.jpeg 怒菇  frost.jpeg 霜魄
产物：每只一张图集 assets/art/{drake,shroom,frost}.webp，以及 game/FoeArt.java。
FoeArt 里每个部件记着：在原画里的方框、在图集里的方框、转轴，全用原画像素，运行时按同一把尺子摆放。
"""
import os

import cv2
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(ROOT, "app/src/main/assets/art")
JAVA = os.path.join(ROOT, "app/src/main/java/io/github/capsopasme/decay/game/FoeArt.java")


def load(name):
    return np.asarray(Image.open(os.path.join(HERE, name)).convert("RGB")).copy()


def matte(rgb):
    """白底转透明：只抠和画边连通的白，眼白、牙齿这些里面的白留着。边缘按“白转透明”还原。"""
    low = rgb.min(axis=2)
    near = (low > 222).astype(np.uint8)
    lab = cv2.connectedComponents(near, connectivity=4)[1]
    rim = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    back = np.isin(lab, list(rim))
    band = cv2.dilate(back.astype(np.uint8), np.ones((9, 9), np.uint8)) > 0
    c = rgb.astype(np.float32)
    a = np.where(band, np.clip((246 - low.astype(np.float32)) / 150, 0, 1), 1.0)
    a = np.where(back, np.minimum(a, 0.0), a)
    safe = np.maximum(a, 1e-3)[..., None]
    col = np.where((a < 1)[..., None], np.clip((c - 255 * (1 - safe)) / safe, 0, 255), c)
    return col, a.astype(np.float32)


def mask(shape, pts, soft=1.0):
    m = np.zeros(shape[:2], np.uint8)
    cv2.fillPoly(m, [np.array(pts, np.int32)], 255, cv2.LINE_AA)
    return cv2.GaussianBlur(m, (0, 0), soft).astype(np.float32) / 255


def patch(col, area, radius=9):
    """把 area 里的东西抹掉，用四周的颜色补上（缩小了补，大面积也快）"""
    k = 4
    small = cv2.resize(col.astype(np.uint8), None, fx=1 / k, fy=1 / k, interpolation=cv2.INTER_AREA)
    hole = cv2.dilate((cv2.resize(area, (small.shape[1], small.shape[0]), interpolation=cv2.INTER_AREA) > 0.02).astype(np.uint8), np.ones((3, 3), np.uint8))
    done = cv2.inpaint(small, hole, radius, cv2.INPAINT_TELEA)
    done = cv2.GaussianBlur(done, (0, 0), 1.2)
    big = cv2.resize(done, (col.shape[1], col.shape[0]), interpolation=cv2.INTER_CUBIC).astype(np.float32)
    m = np.clip(cv2.GaussianBlur((area > 0.02).astype(np.float32), (0, 0), 3) * 1.6, 0, 1)[..., None]
    return col * (1 - m) + big * m


def curve(pts, n=80):
    """过点的平滑曲线"""
    p = np.array(pts, np.float32)
    q = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    out = []
    for i in range(1, len(q) - 2):
        for t in np.linspace(0, 1, n // (len(q) - 3) + 1, endpoint=False):
            a, b, c, d = q[i - 1], q[i], q[i + 1], q[i + 2]
            out.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    out.append(p[-1])
    return np.array(out)


def ink(col, a, pts, width, color):
    """补一段勾边"""
    line = np.zeros(a.shape, np.uint8)
    cv2.polylines(line, [np.round(curve(pts)).astype(np.int32)], False, 255, width, cv2.LINE_AA)
    k = (cv2.GaussianBlur(line, (0, 0), 1).astype(np.float32) / 255)
    return col * (1 - k[..., None]) + np.array(color, np.float32) * k[..., None], np.maximum(a, k)


def part(col, a, m, margin=6):
    """按蒙版取下一块，裁到最小"""
    alpha = a * m
    ys, xs = np.where(alpha > 0.02)
    x0, x1, y0, y1 = xs.min() - margin, xs.max() + margin, ys.min() - margin, ys.max() + margin
    x0, y0 = max(0, x0), max(0, y0)
    return np.dstack([col, alpha * 255])[y0:y1, x0:x1], (x0, y0)


def shrink(rgba, k):
    f = rgba.astype(np.float32)
    f[..., :3] *= f[..., 3:] / 255
    f = cv2.resize(f, (max(1, round(f.shape[1] * k)), max(1, round(f.shape[0] * k))), interpolation=cv2.INTER_AREA)
    al = np.maximum(f[..., 3:], 1e-3)
    f[..., :3] = np.clip(f[..., :3] * 255 / al, 0, 255)
    return np.clip(f, 0, 255).astype(np.uint8)


def atlas(name, k, parts):
    """parts: [(名字, rgba, (x0,y0), 转轴)]，从高到矮一排排码放"""
    ims = [(n, shrink(p, k), o, pv, p.shape) for n, p, o, pv in parts]
    order = sorted(range(len(ims)), key=lambda i: -ims[i][1].shape[0])
    W, x, y, row, spots = 600, 2, 2, 0, {}
    for i in order:
        h, w = ims[i][1].shape[:2]
        if x + w + 2 > W:
            x, y, row = 2, y + row + 3, 0
        spots[i] = (x, y)
        x += w + 3
        row = max(row, h)
    sheet = np.zeros((y + row + 2, W, 4), np.uint8)
    lines = []
    for i, (n, im, o, pv, full) in enumerate(ims):
        sx, sy = spots[i]
        h, w = im.shape[:2]
        sheet[sy:sy + h, sx:sx + w] = im
        lines.append("            {%d, %d, %d, %d, %d, %d, %d, %d, %d, %d}, // %d %s" % (
            o[0], o[1], o[0] + full[1], o[1] + full[0], sx, sy, sx + w, sy + h, pv[0], pv[1], i, n))
    # 透明处填上邻近的颜色，双线性采样时边上不会带黑
    solid = sheet[..., 3] > 8
    lab, idx = cv2.distanceTransformWithLabels((~solid).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)[::-1][:2]
    ys, xs = np.where(solid)
    table = np.zeros((lab.max() + 1, 2), np.int32)
    table[lab[ys, xs]] = np.stack([ys, xs], 1)
    src = table[lab]
    sheet[..., :3] = sheet[src[..., 0], src[..., 1], :3]
    Image.fromarray(sheet, "RGBA").save(os.path.join(OUT, name + ".webp"), quality=93, method=6, exact=True)
    print("%-7s %dx%d %d KB" % (name, sheet.shape[1], sheet.shape[0], os.path.getsize(os.path.join(OUT, name + ".webp")) // 1024))
    return "    static final int[][] %s = {\n%s\n    };\n" % (name.upper(), "\n".join(lines))


# ---------------------------------------------------------------- 三目龙：正面朝左，迎着主角飞过来

def drake():
    col, a = matte(load("drake.jpeg"))
    s = a.shape
    dark = (30, 40, 32)
    wing_l = mask(s, [(60, 280), (760, 280), (790, 470), (862, 560), (838, 600), (836, 650), (856, 690), (862, 770), (760, 880), (60, 900)])
    wing_r = mask(s, [(1500, 612), (1560, 588), (1690, 470), (1660, 240), (2460, 240), (2460, 900), (1800, 900), (1760, 756), (1622, 736), (1600, 724), (1560, 726), (1545, 700), (1520, 640)], 4)
    ant_l = mask(s, [(800, 90), (1000, 90), (1130, 280), (1106, 336), (1080, 352), (1038, 372), (1020, 300), (800, 260)], 2)
    ant_r = mask(s, [(1200, 0), (1450, 0), (1450, 250), (1384, 356), (1354, 404), (1284, 376), (1310, 330), (1330, 240), (1200, 160)], 3)
    arm_l = mask(s, [(740, 880), (884, 884), (905, 935), (936, 985), (944, 1015), (900, 1140), (740, 1140)])
    arm_r = mask(s, [(1400, 1000), (1452, 936), (1466, 864), (1530, 826), (1590, 862), (1602, 950), (1576, 1022), (1512, 1060), (1504, 1112), (1484, 1158), (1460, 1150),
                     (1450, 1112), (1434, 1106), (1426, 1130), (1402, 1160), (1380, 1130), (1370, 1106), (1352, 1120), (1334, 1096), (1342, 1048)], 2)
    leg_l = mask(s, [(1204, 1286), (1330, 1306), (1352, 1312), (1420, 1320), (1450, 1530), (1204, 1530)])
    leg_r = mask(s, [(1486, 1290), (1478, 1200), (1500, 1120), (1570, 1066), (1650, 1076), (1694, 1160), (1684, 1240), (1700, 1290), (1800, 1330), (1800, 1570), (1590, 1570), (1590, 1400)], 5)
    tail = mask(s, [(1706, 900), (1960, 880), (1960, 1290), (1706, 1290)], 14)
    # 身子：把前面这些部件盖住的地方补成一片绿，再续上断掉的勾边
    gone = np.maximum.reduce([wing_r, arm_r, ant_r, leg_r])
    body = patch(col, cv2.dilate(gone, np.ones((9, 9), np.uint8)))
    shape = mask(s, curve([(930, 540), (1000, 420), (1100, 350), (1230, 326), (1360, 372), (1470, 470), (1560, 600), (1612, 740), (1652, 860), (1710, 960), (1800, 1000),
                           (1800, 1160), (1700, 1230), (1610, 1262), (1500, 1292), (1380, 1300), (1200, 1270), (1060, 1180), (950, 1030), (880, 880), (850, 740), (846, 640)]), 1)
    spikes = mask(s, [(1140, 240), (1270, 240), (1270, 360), (1400, 380), (1520, 340), (1590, 470), (1600, 600), (1720, 740), (1780, 900), (1800, 900), (1800, 1010), (1640, 860), (1560, 640), (1400, 420), (1140, 360)])
    eyes = np.maximum.reduce([mask(s, cv2.ellipse2Poly((c[0], c[1]), (c[2], c[2]), 0, 0, 360, 6)) for c in [(934, 628, 92), (1112, 490, 102), (1305, 595, 104)]])
    ba = np.maximum(np.minimum(np.maximum(a, gone), shape), np.maximum(a * spikes * (1 - wing_r), a * eyes))
    body, ba = ink(body, ba, [(1562, 596), (1590, 660), (1612, 740)], 15, dark)
    body, ba = ink(body, ba, [(1478, 1296), (1560, 1286), (1640, 1262), (1720, 1230)], 15, dark)
    # 眼珠单独画，眼白补干净
    pupils = np.maximum.reduce([mask(s, cv2.ellipse2Poly((x, y), (36, 45), 0, 0, 360, 6)) for x, y in [(911, 627), (1087, 492), (1277, 594)]])
    body = patch(body, pupils, 5)
    pupil = mask(s, cv2.ellipse2Poly((1087, 492), (34, 41), 0, 0, 360, 6))
    far = patch(col, cv2.dilate((np.maximum(shape, eyes) > 0.5).astype(np.float32), np.ones((9, 9), np.uint8)) * (1 - 0))
    root = mask(s, [(846, 604), (900, 616), (910, 730), (856, 752), (846, 700)], 3)
    cl = np.where((a * wing_l > 0.4)[..., None], col, far)
    legs = np.where((a * leg_l > 0.4)[..., None], col, np.array((60, 118, 82), np.float32))
    lm = np.maximum(a * leg_l, mask(s, [(1226, 1230), (1340, 1230), (1338, 1316), (1226, 1300)]))
    armc = np.where((a * arm_l > 0.4)[..., None], col, np.array((112, 176, 110), np.float32))
    am = np.maximum(a * arm_l, mask(s, [(890, 915), (980, 930), (985, 990), (925, 990)]))
    one = np.ones(s, np.float32)
    return "drake", 0.27, [
        ("远翅", *part(cl, np.maximum(a * wing_l, root), one), (872, 668)),
        ("近翅", *part(col, a, wing_r), (1556, 664)),
        ("左触角", *part(col, a, ant_l), (1072, 356)),
        ("右触角", *part(col, a, ant_r), (1328, 384)),
        ("远臂", *part(armc, am, one), (940, 950)),
        ("近臂", *part(col, a, arm_r), (1532, 896)),
        ("远腿", *part(legs, lm, one), (1290, 1286)),
        ("近腿", *part(col, a, leg_r), (1590, 1170)),
        ("尾", *part(col, a, tail), (1740, 1080)),
        ("身", *part(body, ba * (1 - mask(s, [(1760, 880), (1990, 880), (1990, 1300), (1760, 1300)], 14)), one), (1230, 830)),
        ("瞳", *part(col, a, pupil), (1087, 492)),
    ]


# ---------------------------------------------------------------- 怒菇：原画朝右走，运行时水平翻过来

def shroom():
    col, a = matte(load("shroom.jpeg"))
    s = a.shape
    dark = (44, 28, 22)
    skin = (196, 160, 112)
    cap = mask(s, [(480, 100), (1820, 100), (1820, 700), (1620, 850), (1440, 872), (1466, 800), (1462, 726), (1438, 696), (1300, 712), (1180, 752), (1010, 806), (884, 838),
                   (882, 880), (866, 950), (700, 950), (480, 900)], 1.4)
    arm_l = mask(s, [(620, 990), (700, 990), (790, 1000), (880, 952), (912, 958), (930, 1030), (918, 1100), (830, 1122), (800, 1300), (620, 1300)], 3)
    arm_r = mask(s, [(1452, 920), (1700, 940), (1700, 1220), (1560, 1220), (1500, 1120), (1470, 1010)])
    leg_l = mask(s, [(770, 1400), (890, 1330), (960, 1330), (1090, 1410), (1060, 1470), (1030, 1640), (770, 1640)])
    leg_r = mask(s, [(1300, 1424), (1460, 1310), (1540, 1360), (1660, 1400), (1660, 1620), (1330, 1620), (1330, 1500), (1370, 1470)])
    shape = mask(s, curve([(880, 700), (1000, 640), (1160, 620), (1330, 640), (1448, 700), (1454, 840), (1462, 960), (1490, 1080), (1502, 1200), (1478, 1300), (1400, 1394),
                           (1290, 1436), (1180, 1446), (1060, 1430), (950, 1386), (870, 1310), (824, 1210), (828, 1110), (862, 990), (874, 860), (880, 760)]), 1)
    gone = np.maximum.reduce([cap, arm_l * 0.99, leg_l * mask(s, [(860, 1300), (1100, 1300), (1100, 1480), (860, 1480)])])
    body = patch(col, cv2.dilate(gone, np.ones((9, 9), np.uint8)))
    ba = shape
    body, ba = ink(body, ba, [(872, 930), (862, 990), (842, 1056), (828, 1120), (822, 1180)], 15, dark)
    body, ba = ink(body, ba, [(884, 1330), (950, 1386), (1030, 1420), (1096, 1436)], 15, dark)
    # 眯眼／吃痛：同一块皮肤盖住眼睛，再画两道弯
    lid = np.maximum(mask(s, curve([(1052, 784), (1120, 776), (1200, 794), (1216, 830), (1190, 860), (1110, 872), (1060, 840)]), 3),
                     mask(s, curve([(1312, 800), (1360, 776), (1420, 768), (1434, 800), (1400, 848), (1346, 850)]), 3))
    shut = np.zeros_like(col) + np.array((168, 126, 88), np.float32)
    sa = lid
    shut, sa = ink(shut, sa, [(1056, 800), (1100, 836), (1150, 846), (1206, 826)], 13, dark)
    shut, sa = ink(shut, sa, [(1318, 812), (1356, 834), (1396, 830), (1428, 798)], 13, dark)
    lc = np.where((a * leg_l > 0.4)[..., None], col, np.array(skin, np.float32) * 0.72)
    lm = np.maximum(a * leg_l, mask(s, [(925, 1290), (1040, 1290), (1060, 1420), (900, 1420)]))
    rc = np.where((a * leg_r > 0.4)[..., None], col, np.array(skin, np.float32) * 0.60)
    rm = np.maximum(a * leg_r, mask(s, [(1330, 1310), (1450, 1300), (1470, 1400), (1340, 1440)]))
    ac = np.where((a * arm_r > 0.4)[..., None], col, np.array(skin, np.float32) * 0.8)
    am = np.maximum(a * arm_r, mask(s, [(1400, 960), (1470, 960), (1490, 1080), (1410, 1080)]))
    one = np.ones(s, np.float32)
    return "shroom", 0.24, [
        ("远臂", *part(ac, am, one), (1450, 1010)),
        ("远腿", *part(rc, rm, one), (1396, 1376)),
        ("近腿", *part(lc, lm, one), (978, 1366)),
        ("身", *part(body, ba, one), (1170, 1440)),
        ("闭眼", *part(shut, sa, one), (1170, 1440)),
        ("近臂", *part(col, a, arm_l), (892, 1030)),
        ("伞", *part(col, a, cap), (1170, 760)),
    ]


# ---------------------------------------------------------------- 霜魄：躯干、两只浮着的拳头、几片碎冰

def frost():
    col, a = matte(load("frost.jpeg"))
    s = a.shape
    lab = cv2.connectedComponents((a > 0.12).astype(np.uint8), connectivity=8)[1]

    def piece(x, y):
        m = (lab == lab[y, x]).astype(np.uint8)
        return cv2.GaussianBlur(cv2.dilate(m, np.ones((5, 5), np.uint8)).astype(np.float32), (0, 0), 0.8)
    return "frost", 0.25, [
        ("躯", *part(col, a, piece(1150, 1250)), (1150, 760)),
        ("左拳", *part(col, a, piece(570, 1250)), (590, 1200)),
        ("右拳", *part(col, a, piece(1690, 1250)), (1700, 1220)),
        ("碎冰", *part(col, a, piece(1900, 870)), (1902, 868)),
        ("碎冰", *part(col, a, piece(485, 820)), (485, 822)),
    ]


if __name__ == "__main__":
    body = "".join(atlas(*f()) for f in (drake, shroom, frost))
    with open(JAVA, "w") as f:
        f.write("package io.github.capsopasme.decay.game;\n\n"
                "/** 由 tools/art/make_foes.py 生成。每行：原画方框 x0 y0 x1 y1，图集方框 u0 v0 u1 v1，转轴 x y。别手改。 */\n"
                "final class FoeArt {\n" + body + "\n    private FoeArt() {\n    }\n}\n")
