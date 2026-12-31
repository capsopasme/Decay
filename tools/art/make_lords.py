#!/usr/bin/env python3
"""冰霜蠕虫、剑魔，和两位新精英（镇阙石狮、守冢碑傀）的拆件图集。用法: python3 tools/art/make_lords.py

原图（Gemini 画的，不入库，放在 tools/art/ 下）：worm_ref.jpeg worm.jpeg demon_ref.jpeg demon.jpeg（白底），palace_items.png tomb_items.png（透明底）；
gate_ball、snowball、icefall、surge_*、spire_* 这几张 png 是 tools/art/bake 里烘出来的石绣球、雪团、冰帘、贴地涌过来的冰棱和石板。产物：assets/art/p_worm、p_demon、p_lion、p_stele.webp 和 game/LordArt.java。
"""
import os, sys
import cv2
import numpy as np
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import make_lands2 as L
load, bleed, shrink = L.load, L.bleed, L.shrink
JAVA = os.path.join(L.ROOT, 'app/src/main/java/io/github/capsopasme/decay/game/LordArt.java')


def matte(rgba, bar=232, deep=60, grow=2, pockets=(), glow=0.0, solid=None):
    """去白底。从边上漫进来、比 bar 亮的都算底或者光晕，按亮度退成半透明、把白减掉；别处原样。deep 是光晕本色里最暗的那一路"""
    rgb = rgba[..., :3]
    low = rgb.min(-1)
    m = (low > bar).astype(np.uint8)
    pad = np.pad(m, 1, constant_values=1)
    fill = np.zeros((pad.shape[0] + 2, pad.shape[1] + 2), np.uint8)
    cv2.floodFill(pad, fill, (0, 0), 2)
    for x, y in pockets:
        if pad[y + 1, x + 1] == 1:
            cv2.floodFill(pad, fill, (x + 1, y + 1), 2)
    out = (pad[1:-1, 1:-1] == 2).astype(np.uint8)
    near = cv2.dilate(out, np.ones((2 * grow + 1, 2 * grow + 1), np.uint8)) > 0
    if solid is not None:
        q = np.zeros(low.shape, np.uint8)
        cv2.fillPoly(q, [np.array(solid, np.int32)], 1)
        near &= q == 0
    a = np.where(near, np.clip((255 - low - 4) / (251.0 - deep), 0, 1), 1.0).astype(np.float32)
    c = np.where(near[..., None], np.clip((rgb - (1 - a[..., None]) * 255) / np.maximum(a[..., None], 0.03), 0, 255), rgb)
    if glow:                                          # 光晕：一半留着原来的亮，压在暗处才像在发光
        c = np.where(near[..., None], c * (1 - glow) + rgb * glow, c)
    return np.dstack([c, a * 255 * (rgba[..., 3] / 255)]).astype(np.float32)


def only(im, x, y, r=1):
    """只留 (x,y) 所在的那一整块"""
    n, lab, st, _ = cv2.connectedComponentsWithStats(cv2.dilate((im[..., 3] > 60).astype(np.uint8), np.ones((r, r), np.uint8)))
    k = lab[y, x]
    keep = cv2.dilate((lab == k).astype(np.uint8), np.ones((5, 5), np.uint8)) > 0
    im = im.copy()
    im[~keep, 3] = 0
    return im


def biggest(im, box, more=0.0):
    """框里最大的那一块（more 大于 0 时，连同面积够它几成的几块一起留）"""
    x0, y0, x1, y1 = box
    n, lab, st, _ = cv2.connectedComponentsWithStats((im[..., 3] > 50).astype(np.uint8))
    best, area = 0, {}
    for i in range(1, n):
        x, y, w, h, a = st[i]
        ix, iy = min(x + w, x1 + 6) - max(x, x0 - 6), min(y + h, y1 + 6) - max(y, y0 - 6)
        if ix > 0 and iy > 0 and ix * iy > 0.85 * w * h:
            area[i] = a
    top = max(area.values())
    keep = np.isin(lab, [i for i, a in area.items() if a == top or more and a > more * top]).astype(np.uint8)
    im = im.copy()
    im[cv2.dilate(keep, np.ones((5, 5), np.uint8)) == 0, 3] = 0
    return im


def holes(im, box, bar=246, least=40):
    """框里头封住的白底也抠掉"""
    x0, y0, x1, y1 = box
    q = im[y0:y1, x0:x1]
    w = (q[..., :3].min(-1) > bar).astype(np.uint8)
    n, lab, st, _ = cv2.connectedComponentsWithStats(w)
    big = np.isin(lab, [i for i in range(1, n) if st[i][4] > least]).astype(np.uint8)
    a = cv2.GaussianBlur((cv2.dilate(big, np.ones((5, 5), np.uint8)) == 0).astype(np.float32), (0, 0), 0.8)
    im = im.copy()
    im[y0:y1, x0:x1, 3] *= a
    return im


def poly(im, pts, inside=True, soft=0.8):
    """按多边形留下（或者抹掉）一块"""
    m = np.zeros(im.shape[:2], np.uint8)
    cv2.fillPoly(m, [np.array(pts, np.int32)], 255, cv2.LINE_AA)
    m = cv2.GaussianBlur(m, (0, 0), soft).astype(np.float32) / 255
    im = im.copy()
    im[..., 3] *= m if inside else 1 - m
    return im


def ink(im, w=3, k=0.75):
    """切出来的新边描一道墨"""
    d = cv2.distanceTransform((im[..., 3] > 128).astype(np.uint8), cv2.DIST_L2, 5)
    im = im.copy()
    im[..., :3] *= (1 - k * np.clip(1 - d / w, 0, 1))[..., None]
    return im


class Sheet:
    def __init__(s, name, table, scale, unit):
        s.name, s.table, s.scale, s.unit, s.parts = name, table, scale, unit, []

    def add(s, name, im, box, pivot, end=None, gain=1.0, own=None):
        """box、pivot、end 都是原图上的像素"""
        x0, y0, x1, y1 = box
        p = im[max(0, y0):y1, max(0, x0):x1].copy()
        ys, xs = np.where(p[..., 3] > 5)
        a, b, c, d = xs.min(), ys.min(), xs.max() + 1, ys.max() + 1
        p = p[b:d, a:c]
        p[..., :3] = np.clip(p[..., :3] * gain, 0, 255)
        k = own or s.scale
        w, h = max(2, round(p.shape[1] * k)), max(2, round(p.shape[0] * k))
        q = shrink(p, w, h)
        ox, oy = max(0, x0) + a, max(0, y0) + b
        end = end or (pivot[0], pivot[1] + 2)
        s.parts.append((name, q, (pivot[0] - ox) * k, (pivot[1] - oy) * k, (end[0] - ox) * k, (end[1] - oy) * k, s.unit * k))

    def write(s, width):
        order = sorted(range(len(s.parts)), key=lambda i: -s.parts[i][1].shape[0])
        spots, x, y, row = {}, 3, 3, 0
        for i in order:
            h, w = s.parts[i][1].shape[:2]
            if x + w + 3 > width:
                x, y, row = 3, y + row + 5, 0
            spots[i] = (x, y)
            x += w + 5
            row = max(row, h)
        sheet = np.zeros((y + row + 3, width, 4), np.float32)
        rows, names = [], []
        for i, (n, im, px, py, ex, ey, u) in enumerate(s.parts):
            x, y = spots[i]
            sheet[y:y + im.shape[0], x:x + im.shape[1]] = im
            rows.append('{%d, %d, %d, %d, %.1ff, %.1ff, %.1ff, %.1ff, %.2ff}' % (x, y, x + im.shape[1], y + im.shape[0], x + px, y + py, x + ex, y + ey, u))
            names.append('%s = %d' % (n, i))
        L.save(s.name, bleed(sheet), 91)
        return ['    static final int %s;' % ', '.join(names), '', '    static final float[][] %s = {' % s.table, '            ' + ',\n            '.join(rows) + '};', '']


def baked(s, name, f, pivot):
    """tools/art/bake 里烘好的一件，原样收进来"""
    im = np.asarray(Image.open(os.path.join(L.SRC, f + '.png')).convert('RGBA')).astype(np.float32)
    h, w = im.shape[:2]
    s.add(name, im, (0, 0, w, h), pivot(w, h), None, 1.0, 1.0)


def worm():
    s = Sheet('p_worm', 'WORM', 0.50, 100.0)
    ref = matte(load('worm_ref'), 236, 40, 2)
    ref = poly(ref, [(600, 560), (905, 560), (890, 610), (893, 660), (884, 690), (866, 740), (884, 780), (858, 790), (600, 830)], False)   # 口里呵出来的那团气不要
    s.add('W_BODY', only(ref, 1200, 900, 3), (820, 160, 1900, 1420), (1330, 1385))
    im = matte(load('worm'), 238, 40, 2)
    for name, box, seed, piv in (('W_HEAD', (249, 86, 862, 520), (600, 300), (600, 330)), ('W_CAP', (1339, 73, 2100, 640), (1700, 250), (1720, 330)), ('W_NECK', (955, 316, 1472, 756), (1400, 500), (1210, 540)), ('W_BELLY', (926, 804, 1428, 1266), (1150, 1000), (1180, 1030)),
                                 ('W_BACK', (1430, 476, 1760, 1198), (1650, 800), (1600, 830)), ('W_SIDE', (1786, 576, 2057, 1024), (1980, 800), (1930, 800)), ('W_TAIL', (1924, 990, 2319, 1407), (2150, 1200), (2130, 1210)), ('W_TIP', (2350, 1117, 2594, 1385), (2440, 1260), (2460, 1260)),
                                 ('W_JAW', (283, 477, 630, 699), (400, 540), (450, 590)), ('W_ARM', (723, 1163, 960, 1397), (820, 1280), (900, 1230)), ('W_FOOT', (1344, 1224, 1564, 1435), (1450, 1330), (1450, 1290))):
        s.add(name, only(im, *seed, 3), box, piv)
    for name, box, seed in (('W_ICE0', (2027, 145, 2200, 303), (2110, 230)), ('W_ICE1', (2122, 650, 2261, 764), (2180, 710)), ('W_ICE2', (2132, 400, 2271, 481), (2190, 445)), ('W_ICE3', (2310, 1000, 2407, 1107), (2360, 1060)), ('W_ICE4', (2503, 847, 2566, 936), (2535, 890))):
        s.add(name, only(im, *seed, 3), box, ((box[0] + box[2]) / 2, (box[1] + box[3]) / 2))
    for name, box, seed in (('W_DRIP0', (2298, 161, 2423, 399), (2365, 230)), ('W_DRIP1', (2461, 171, 2593, 403), (2530, 240)), ('W_DRIP2', (2292, 438, 2455, 700), (2350, 560)), ('W_DRIP3', (2499, 443, 2596, 698), (2560, 600))):
        s.add(name, only(im, *seed, 3), box, ((box[0] + box[2]) / 2, box[1] + 4), None, 1.0, 0.72)
    s.add('W_CLUMP', only(im, 2300, 830, 3), (2267, 766, 2420, 888), (2343, 828))
    baked(s, 'W_BALL', 'snowball', lambda w, h: (w / 2, h / 2))
    baked(s, 'W_FALL', 'icefall', lambda w, h: (w / 2, h - 4))
    baked(s, 'W_SURGE', 'surge_ice', lambda w, h: (84, h - 11))
    baked(s, 'W_SPIRE', 'spire_ice', lambda w, h: (100, h - 11))
    return s.write(1500)


def demon():
    s = Sheet('p_demon', 'DEMON', 0.60, 100.0)
    raw = load('demon')
    hard = matte(raw, 236, 60, 2)
    fire = matte(raw, 200, 60, 2, (), 0.55)
    wing = matte(raw, 236, 80, 2)
    blade = [(232, 850), (246, 830), (292, 830), (306, 850), (307, 1290), (301, 1360), (270, 1470), (264, 1470), (237, 1360), (231, 1290)]
    steel = matte(raw, 150, 60, 2, ((262, 900), (205, 1000), (330, 1050), (320, 940), (215, 1180), (324, 1130)), 0.62, blade)
    mist = matte(raw, 60, 30, 2, (), 0.25)

    def put(name, im, box, piv, end=None, more=0.0):
        s.add(name, biggest(im, box, more), box, piv, end)

    put('M_MASK', hard, (121, 120, 292, 376), (222, 340))
    put('M_HAIR', holes(hard, (650, 50, 1082, 372), 244, 12), (650, 50, 1082, 372), (700, 300), (1060, 80))
    put('M_FRINGE', hard, (422, 136, 633, 392), (530, 330))
    cut = [(592, 380), (592, 440), (574, 470), (568, 520), (560, 640), (560, 700)]
    put('M_TORSO', poly(hard, cut + [(830, 700), (830, 380)]), (555, 385, 815, 690), (690, 660), (690, 430))
    put('M_PAUL_FAR', poly(fire, cut + [(430, 700), (430, 380)]), (430, 380, 600, 640), (560, 470), None, 0.03)
    put('M_PAUL', fire, (803, 354, 1010, 604), (870, 470), None, 0.03)
    put('M_WAIST', hard, (580, 685, 760, 898), (668, 880), (668, 700))
    put('M_SKIRT', holes(hard, (392, 894, 1177, 1457), 236, 12), (392, 894, 1177, 1457), (640, 940), (640, 1400))
    put('M_ARM_FAR', fire, (86, 439, 295, 863), (240, 486), (126, 826), 0.03)
    put('M_ARM', fire, (1081, 437, 1279, 866), (1128, 486), (1212, 826), 0.03)
    s.add('M_SWORD', poly(steel, [(226, 625), (310, 625), (310, 780), (365, 780), (365, 1480), (172, 1480), (172, 880), (180, 790), (226, 780)]), (174, 628, 362, 1476), (268, 735), (268, 1466))
    s.add('M_SABER', poly(matte(raw, 175, 60, 2, (), 0.6, [(2096, 1230), (2200, 1206), (2300, 1160), (2400, 1090), (2468, 1032), (2485, 1045), (2420, 1120), (2320, 1180), (2230, 1212)]), [(2080, 1130), (2180, 1050), (2300, 1000), (2430, 1000), (2470, 960), (2600, 925), (2632, 950), (2570, 1090), (2470, 1095), (2380, 1140), (2270, 1205), (2160, 1248), (2080, 1248)]), (2078, 926, 2632, 1248), (2552, 990), (2092, 1232))
    put('M_WING', wing, (1296, 164, 2010, 756), (1345, 560), (1960, 190))
    put('M_PRIMARY', wing, (1830, 49, 2604, 600), (1862, 410), (2590, 210))
    put('M_SECOND', wing, (1825, 649, 2550, 1035), (1870, 700), (2540, 830))
    put('M_COVERT', wing, (1596, 461, 1932, 736), (1760, 510), (1800, 720))
    put('M_SMOKE', mist, (1254, 1107, 2005, 1446), (1330, 1160), (1990, 1170))
    put('M_WISP', mist, (1976, 1285, 2340, 1434), (1990, 1390), (2330, 1300))
    put('M_RIB0', holes(hard, (800, 648, 1135, 762), 236, 10), (800, 648, 1135, 762), (812, 735), (1128, 690))
    put('M_RIB1', holes(hard, (796, 811, 1097, 874)), (796, 811, 1097, 874), (806, 850), (1090, 850))
    put('M_RIB2', holes(hard, (818, 885, 1382, 1130), 232, 10), (818, 885, 1382, 1130), (830, 935), (1375, 1010))
    for n, b in (('M_PLUME0', (2248, 608, 2510, 754)), ('M_PLUME1', (2341, 578, 2622, 638)), ('M_PLUME2', (1655, 778, 1735, 1031))):
        put(n, wing, b, ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2))
    s.add('M_BOLT', poly(matte(raw, 120, 40, 2, (), 0.7), [(2275, 1450), (2275, 1400), (2340, 1330), (2440, 1300), (2480, 1200), (2560, 1090), (2605, 1085), (2600, 1150), (2520, 1260), (2500, 1350), (2380, 1400)]), (2275, 1085, 2605, 1450), (2290, 1440), (2592, 1100))
    ref = matte(load('demon_ref'), 236, 60, 2)        # 拆件图里没画腿，从整张图上取：裙摆底下露出来的两条小腿
    at = lambda pts: [(950 + x / 2, 880 + y / 2) for x, y in pts]
    near = poly(ref, at([(566, 250), (600, 190), (690, 220), (742, 262), (800, 288), (838, 300), (852, 425), (866, 408), (888, 470), (930, 560), (945, 690), (1004, 806), (1006, 850), (1020, 885), (1040, 982), (966, 1094), (906, 1004), (898, 880), (878, 850), (868, 756), (800, 645), (742, 570), (730, 525), (716, 500), (640, 416), (604, 330)]))
    near[..., 3] *= np.clip((np.arange(near.shape[0]) - 975) / 75.0, 0, 1)[:, None]
    s.add('M_LEG', near, (1220, 960, 1480, 1440), (1300, 1010), (1432, 1426))
    far = poly(ref, at([(378, 412), (460, 446), (490, 500), (510, 545), (604, 632), (624, 655), (672, 690), (656, 846), (644, 882), (580, 960), (552, 872), (532, 762), (512, 726), (420, 622), (322, 552), (312, 508), (342, 470)]))
    s.add('M_LEG_FAR', far, (1100, 1080, 1300, 1370), (1140, 1090), (1240, 1358))
    return s.write(1640)


def lion():
    s = Sheet('p_lion', 'LION', 1.0, 100.0)
    im = load('palace_items')
    whole = L.comp(im, L.COMPS['palace'][4])
    x0, y0 = 1481, 144
    full = im.copy()
    # 狮子沿着自己的墨线从石座上抠下来（爪下那颗绣球另画）
    out = [(1500, 100), (1760, 100), (1760, 388), (1741, 390), (1734, 397), (1709, 398), (1704, 405), (1690, 408), (1672, 404), (1666, 396), (1652, 396), (1651, 410), (1641, 417), (1626, 418), (1612, 414), (1597, 412), (1588, 404), (1589, 396), (1600, 385), (1608, 376), (1600, 366), (1600, 353), (1584, 356), (1572, 372), (1566, 377), (1557, 378), (1546, 376), (1536, 377), (1525, 372), (1517, 366), (1500, 360)]
    body = poly(full, out)
    s.add('L_BODY', body, (1500, 140, 1760, 420), (1640, 412))
    ped = poly(full, [(1480, 396), (1518, 398), (1530, 408), (1548, 411), (1566, 405), (1576, 394), (1588, 396), (1590, 408), (1610, 416), (1632, 420), (1650, 414), (1654, 398), (1666, 398), (1674, 407), (1692, 410), (1708, 402), (1738, 398), (1744, 392), (1775, 392), (1830, 460), (1830, 560), (1470, 560)])
    s.add('L_BASE', ped, (1470, 380, 1800, 556), (1636, 536))
    p = os.path.join(L.SRC, 'gate_ball.png')
    ball = np.asarray(Image.open(p).convert('RGBA')).astype(np.float32)
    h, w = ball.shape[:2]
    s.add('L_BALL', ball, (0, 0, w, h), (w / 2, h / 2), None, 1.0, 96.0 / w)
    s.parts[-1] = s.parts[-1][:6] + (100.0,)
    for n, i in (('L_DRIP', 19),):
        b = L.COMPS['palace'][i]
        s.add(n, L.comp_full(im, b), (b[0], b[1], b[2], b[3]), ((b[0] + b[2]) / 2, b[1] + 3))
    return s.write(700)


def stele():
    s = Sheet('p_stele', 'STELE', 1.0, 100.0)
    im = load('tomb_items')
    b = L.COMPS['tomb']
    head = poly(im, [(600, 590), (840, 590), (840, 720), (778, 740), (770, 800), (654, 800), (646, 740), (600, 720)])
    s.add('S_LAMP', ink(head), (600, 595, 840, 802), (712, 792), (712, 610))
    s.add('S_BLADE', poly(im, [(180, 60), (400, 60), (400, 300), (330, 500), (296, 492), (262, 498), (230, 502), (178, 488), (210, 250)]), (170, 60, 392, 505), (352, 130), (212, 486))
    s.add('S_BLADE2', poly(im, [(480, 130), (870, 130), (870, 380), (700, 370), (640, 280), (606, 506), (580, 498), (552, 502), (560, 250)]), (540, 130, 865, 508), (652, 190), (580, 494))
    s.add('S_STUMP', L.comp_full(im, b[15]), b[15], (1078, 1200), (1078, 1440))
    s.add('S_CAIRN', poly(L.comp_full(im, b[11]), [(1800, 760), (2120, 760), (2260, 1010), (1800, 1010)]), b[11], (2030, 980))
    s.add('S_STONE', poly(L.comp_full(im, b[9]), [(985, 740), (1150, 740), (1150, 950), (1130, 985), (1000, 985), (985, 940)]), b[9], (1070, 975))
    s.add('S_TABLET', L.comp_full(im, b[10]), b[10], (1510, 960))
    s.add('S_ROCK', poly(im, [(1318, 860), (1400, 855), (1452, 890), (1440, 920), (1350, 945), (1310, 930)]), (1300, 850, 1460, 950), (1385, 900))
    s.add('S_LEAVES', L.comp_full(im, b[18]), b[18], (2070, 1430))
    baked(s, 'S_SURGE', 'surge_stone', lambda w, h: (84, h - 11))
    baked(s, 'S_SPIRE', 'spire_stone', lambda w, h: (100, h - 11))
    return s.write(1100)


def main():
    o = ['package io.github.capsopasme.decay.game;', '', '// 由 tools/art/make_lords.py 生成，别手改', '', '/** 冰霜蠕虫、剑魔、石狮、碑傀的部件表，格式同 {@link PuppetArt} */', 'final class LordArt {', '    static final String[] SHEETS = {"p_worm", "p_demon", "p_lion", "p_stele"};', '']
    for f in (worm, demon, lion, stele):
        o += f()
    open(JAVA, 'w').write('\n'.join(o[:-1] + ['}', '']))


if __name__ == '__main__':
    main()
