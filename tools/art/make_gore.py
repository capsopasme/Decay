#!/usr/bin/env python3
"""终极首领「血魔老祖」：两个阶段的身形、气浪、黑棺，和他的场子「血海祖庭」。
用法: ART=原图目录 python3 tools/art/make_gore.py [body|gale|casket|altar|shots]
原图（不入库）：B1–B12 人物 F1–F6 气浪和黑棺 C1–C4 场地 .png（编号和提示词里的一样）
产物：assets/art 下的 g_elder g_prime g_gale g_casket g_altar gore_far gore_surge gore_mid gore_floor_t g_shot*.webp，和 game/GoreArt.java"""
import math
import sys
import numpy as np, cv2
from sheets import *


def ss(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def ink(im, bar=249, holes=26):
    """白底变透明。白头发也在白底上，不能照墨线那样一刀切：每个边上的点拿它旁边最深的颜色当本色，算它被白底兑淡了几成"""
    c = im[..., :3]
    low = c.min(-1)
    w = (low >= bar).astype(np.uint8)
    n, lab, st, _ = cv2.connectedComponentsWithStats(w, connectivity=4)
    edge = st[:, 4] >= holes
    edge[np.unique(np.r_[lab[0], lab[-1], lab[:, 0], lab[:, -1]])] = True
    edge[0] = False
    bg = edge[lab]
    grey = (c.max(-1) - low < 12) & (low > bar - 14)               # 图边上那圈发白的光晕：没有颜色、够亮，就再往里吃两层
    for _ in range(2):
        bg |= (cv2.dilate(bg.astype(np.uint8), np.ones((3, 3), np.uint8)) > 0) & grey
    near = cv2.dilate(bg.astype(np.uint8), np.ones((5, 5), np.uint8)) > 0
    deep = cv2.erode(low, np.ones((5, 5), np.uint8))
    a = np.clip((254 - low) / np.maximum(254 - np.minimum(deep, 244), 8), 0, 1)
    a = np.where(bg, 0, np.where(near, a, 1))
    f = np.where((near & ~bg)[..., None], np.clip((c - (1 - a[..., None]) * 254) / np.maximum(a[..., None], 0.10), 0, 255), c)
    return np.dstack([f, a * 255])


def dense(im, line=0.10):
    """缩小以后颜色会发灰：暗的再沉一点、红的再艳一点"""
    c = im[..., :3] / 255
    m = c.mean(-1, keepdims=True)
    red = ss(0.06, 0.25, c[..., :1] - c[..., 1:].max(-1, keepdims=True))
    n = np.clip(m + (c - m) * (1 + 0.30 * red), 0, 1)
    n = np.clip((n - 0.5) * (1 + line) + 0.5, 0, 1)
    im = im.copy()
    im[..., :3] = n * 255
    return im


K, UNIT = 0.72, 0.385           # 进图集缩多少；原图一个像素合多少世界单位（站直了一百七十来高）

ELDER = [('STAND', 'B2', (151, 9, 450, 456), (248, 449)), ('DASH', 'B2', (574, 75, 1102, 463), (760, 457)), ('BACK', 'B2', (1176, 20, 1609, 469), (1330, 470)),
         ('AIR', 'B2', (66, 469, 506, 906), (215, 890)), ('BLOCK', 'B2', (636, 487, 1090, 933), (790, 922)), ('HIT', 'B2', (1173, 498, 1628, 926), (1370, 916)),
         ('PALM', 'B3', (32, 28, 622, 426), (300, 418)), ('ELBOW', 'B3', (663, 24, 1140, 452), (830, 443)), ('KICK', 'B3', (1107, 24, 1655, 466), (1440, 460)),
         ('CLAW', 'B3', (71, 445, 526, 921), (255, 912)), ('TREAD', 'B3', (589, 458, 1060, 922), (770, 915)), ('SWEEP', 'B3', (1009, 540, 1652, 914), (1350, 905)),
         ('CHARGE', 'B4', (65, 35, 572, 456), (290, 449)), ('THRUST', 'B4', (593, 28, 1148, 464), (850, 457)), ('STOMP', 'B4', (1164, 16, 1635, 456), (1395, 449)),
         ('GRASP', 'B4', (44, 491, 597, 928), (290, 920)), ('SEAL', 'B4', (679, 462, 1032, 932), (838, 925)), ('CRUSH', 'B4', (1156, 488, 1653, 928), (1395, 920)),
         ('FLY', 'B5', (26, 31, 554, 394), (262, 330)), ('LIE', 'B5', (522, 124, 1160, 411), (830, 392)), ('KNEEL', 'B5', (1159, 62, 1659, 428), (1330, 412)),
         ('LOOK', 'B5', (140, 422, 546, 923), (265, 912)), ('LEFT', 'B5', (611, 429, 1079, 925), (790, 918)), ('TURN', 'B5', (1082, 446, 1657, 914), (1330, 908))]
PRIME = [('STAND', 'B7', (87, 17, 499, 473), (235, 463)), ('DASH', 'B7', (559, 85, 1092, 443), (790, 438)), ('BRAKE', 'B7', (1168, 104, 1647, 467), (1380, 460)),
         ('BLOCK', 'B7', (27, 496, 474, 929), (235, 920)), ('HIT', 'B7', (550, 480, 1037, 929), (790, 920)), ('FLY', 'B7', (1083, 511, 1661, 886), (1350, 790)),
         ('PALM', 'B8', (17, 49, 573, 445), (270, 437)), ('CLAW', 'B8', (570, 31, 1184, 442), (870, 437)), ('KICK', 'B8', (1128, 14, 1663, 475), (1480, 470)),
         ('LIFT', 'B8', (30, 438, 512, 926), (230, 920)), ('HAMMER', 'B8', (591, 438, 1036, 930), (800, 925)), ('LOW', 'B8', (1026, 591, 1660, 925), (1350, 918)),
         ('PUSH', 'B9', (19, 44, 507, 458), (250, 451)), ('HOLD', 'B9', (529, 39, 1133, 454), (810, 447)), ('ROAR', 'B9', (1184, 15, 1644, 459), (1390, 452)),
         ('CHANT', 'B9', (68, 462, 503, 933), (250, 926)), ('OPEN', 'B9', (573, 465, 1125, 934), (810, 926)), ('ASH', 'B9', (1241, 474, 1641, 932), (1400, 924))]


def fixed():
    """原图里几处小毛病"""
    s = {n: ink(load(n), 247, 14) for n in ('B1', 'B2', 'B3', 'B4', 'B5')}
    s.update({n: ink(load(n), 236, 8) for n in ('B6', 'B7', 'B8', 'B9')})      # 黑头发，底子可以抠得狠些：第二阶段天是黑的，一点白渣都扎眼
    # B2 第一张脚底下那道地平线
    s['B2'] = erase(s['B2'], [(140, 430), (203, 430), (203, 462), (140, 462)], [(306, 430), (450, 430), (450, 462), (306, 462)], [(203, 443), (262, 447), (262, 462), (203, 462)])
    # B5 第一张：袍子底下多出来的那条腿。袍子里头的补成袍子，露在外头的抹掉，再描一道边
    b = s['B5']
    m = np.zeros(b.shape[:2], np.uint8)
    cv2.fillPoly(m, [np.array([(146, 206), (172, 208), (214, 232), (216, 250), (194, 268), (186, 282), (190, 310), (192, 330), (176, 382), (140, 382), (138, 318), (143, 262), (150, 240)], np.int32)], 255)
    rgb = np.clip(b[..., :3], 0, 255).astype(np.uint8)
    hole = cv2.dilate(m, np.ones((3, 3), np.uint8))
    fill = cv2.inpaint(rgb, hole, 9, cv2.INPAINT_TELEA).astype(np.float32)
    dark = np.array([58, 24, 32], np.float32)
    yy, xx = np.mgrid[0:b.shape[0], 0:b.shape[1]].astype(np.float32)
    fold = 0.5 + 0.5 * np.sin(xx * 0.16 - yy * 0.05)
    robe = dark * (0.82 + 0.30 * fold)[..., None]
    w = cv2.GaussianBlur((m > 0).astype(np.float32), (0, 0), 1.2)[..., None]
    b[..., :3] = b[..., :3] * (1 - w) + (0.25 * fill + 0.75 * robe) * w
    hem = [(134, 282), (141, 296), (150, 300), (158, 313), (170, 316), (182, 327), (196, 330)]
    b = erase(b, hem + [(196, 392), (128, 392)])
    line = np.zeros(b.shape[:2], np.uint8)
    cv2.polylines(line, [np.array(hem, np.int32)], False, 255, 2, cv2.LINE_AA)
    k = (line / 255.0)[..., None]
    b[..., :3] = b[..., :3] * (1 - k) + np.array([22, 12, 16]) * k
    b[..., 3] = np.maximum(b[..., 3], line)
    s['B5'] = b
    # B8 第四张：脑后多出来的爪子
    s['B8'] = erase(s['B8'], [(272, 500), (318, 500), (318, 541), (303, 540), (292, 536), (278, 540), (266, 536)])
    # B8 第一张：后手没画手掌，把 B9 第三张的拳头接上
    f = s['B9'][150:228, 1408:1480].copy()
    f = keep(f, [(8, 14), (30, 6), (52, 16), (66, 40), (60, 72), (20, 74), (4, 50)])
    f = turn(f, 52)
    fh, fw = f.shape[:2]
    x0, y0 = 334 - fw // 2, 208 - fh // 2
    d = s['B8'][y0:y0 + fh, x0:x0 + fw]
    a = f[..., 3:] / 255
    d[..., :3] = d[..., :3] * (1 - a) + f[..., :3] * a
    d[..., 3:] = np.maximum(d[..., 3:], f[..., 3:])
    return s


UP = 1
RISING = ('LIFT', 'HAMMER')


def spots(c, px, py, up):
    """出招的手（脚）尖和近处那只眼睛，离转轴多远（世界单位，朝左画，往左是负的）：气浪、眼里的光从那儿出"""
    a = c[..., 3] > 120
    ys, xs = np.where(a)
    if up > 0:
        i = ys.argmin()
    else:
        i = xs.argmin()
    tx, ty = xs[i], ys[i]
    near = a[max(0, ty - 26):ty + 26, max(0, tx - 30):tx + 30]
    q = np.where(near)
    tx, ty = q[1].mean() + max(0, tx - 30), q[0].mean() + max(0, ty - 26)
    r, g, b = c[..., 0], c[..., 1], c[..., 2]
    top = ys.min()
    red = ((r > 150) & (g < 90) & (b < 100) & (r > g + 80) & a).astype(np.uint8)
    red[top + 150:] = 0                                           # 只在头那一截里找
    n, lab, st, mid = cv2.connectedComponentsWithStats(cv2.dilate(red, np.ones((2, 2), np.uint8)))
    eye = (0.0, 0.0)
    if n > 1:
        k = 1 + st[1:, 4].argmax()
        if st[k, 4] >= 10:
            eye = ((mid[k][0] - px) * UNIT, (py - mid[k][1]) * UNIT)
    return ((tx - px) * UNIT, (py - ty) * UNIT) + eye


def body():
    s = fixed()
    out = []
    for sheet, table, big in (('g_elder', ELDER, ('B1', (485, 5, 1266, 939), (880, 920))), ('g_prime', PRIME, ('B6', (484, 10, 1294, 941), (820, 925)))):
        t, marks = Sheet(sheet, 2048, UNIT / K), []
        for n, src, box, (px, py) in table:
            x0, y0 = box[0] - 3, box[1] - 3
            c = cut(dense(s[src]), box)
            x0, y0 = max(0, x0), max(0, y0)
            if n == 'ASH':
                c = cut(dense(s[src]), box, only=False)
            t.add(n, c, (float(px - x0), float(py - y0)), K)
            marks.append((n,) + spots(c, px - x0, py - y0, UP if n in RISING or n == 'CLAW' and sheet == 'g_elder' else -1))
        src, box, (px, py) = big
        c = cut(dense(s[src]), box)
        t.add('WHOLE', c, (float(px - box[0] + 3), float(py - max(0, box[1] - 3))), 0.62, UNIT * 0.48 / 0.62)
        out.append(t.save(93))
        out.append(marks)
    return out


# ------------------------------------------------ 气浪
def flare(im):
    """黑底变透明：形状里头是实的，只有边上那一圈化开"""
    c = im[..., :3]
    top = c.max(-1)
    a = np.clip((top - 10) / 62, 0, 1)
    f = np.clip(c / np.maximum(a[..., None], 0.12), 0, 255)
    return np.dstack([np.where((a < 1)[..., None], f, c), a * 255])


def violet(im):
    """主角那一边的气：红换成堇紫"""
    c = im[..., :3] / 255
    w = c[..., 1:].min(-1, keepdims=True)         # 白的那部分
    r = np.clip(c[..., :1] - w, 0, 1)
    out = np.clip(w + r * np.array([0.60, 0.36, 1.18]), 0, 1)
    im = im.copy()
    im[..., :3] = out * 255
    return im


def puff(kind, age):
    """一团贴地滚开的尘：许多球摞在一起，上头受光下头暗，分几层色；越往后越散越薄，从里头化开。灰的，用的时候再染"""
    r = np.random.default_rng(40 + kind)
    q = 2
    h, w = 230 * q, 300 * q
    y, x = np.mgrid[0:h, 0:w].astype(np.float32) / q
    x = x + 5 * noise(h, w, 2.3, 50 + kind, lo=5) + 1.2 * noise(h, w, 1.9, 55 + kind, lo=18)
    y = y + 4 * noise(h, w, 2.3, 60 + kind, lo=5) + 1.2 * noise(h, w, 1.9, 65 + kind, lo=18)
    grow = (0.50, 0.84, 1.06, 1.22)[age]
    col, cov = np.zeros((h, w), np.float32), np.zeros((h, w), np.float32)
    for i in range(34):                                         # 从后往前一层层盖：后头的高、暗，前头的矮、亮
        f = i / 33
        u, v = np.clip(r.normal(0, 0.46), -1.1, 1.1), (1 - f) * r.uniform(0.35, 1.0)
        cx, cy = 150 + 112 * grow * u, 196 - 96 * grow * v * (1 - 0.7 * min(1, abs(u)))
        rad = r.uniform(13, 33) * (1 - 0.40 * abs(u)) * (0.74, 1.0, 1.0, 0.84)[age]
        d = np.sqrt((x - cx) ** 2 + (y - cy) ** 2) / rad
        ny, nx = (y - cy) / rad, (x - cx) / rad
        lit = -0.40 * nx - 0.86 * ny
        t = 0.60 + 0.15 * ss(-0.55, -0.15, lit) + 0.20 * ss(0.10, 0.60, lit)
        t = t * (0.90 + 0.10 * f)
        m = ss(1.0, 0.90, d) * (1 - 0.55 * ss(0.1, 1.0, ny))    # 底下不封口，跟后一层化在一起
        col = col * (1 - m) + t * m
        cov = cov + (1 - cov) * m
    a = cov * ss(222, 196, y)
    hole = noise(h, w, 2.0, 70 + kind, lo=4)
    a = a * (1, 0.96, 0.25 + 0.75 * ss(-0.7, 0.5, hole), ss(-0.1, 1.1, hole))[age] * (0.95, 0.90, 0.78, 0.60)[age]
    c = np.stack([col * 244, col * 236, col * 246, a * 255], -1).astype(np.float32)
    return cv2.resize(c, (w // q, h // q), interpolation=cv2.INTER_AREA)


def wave():
    """远景里那道血浪单独抠出来，给「推海」用：浪身按轮廓圈实，水花按颜色留，右边和底下化开"""
    im = load('C1b')[40:700, 600:1500].copy()
    h, w = im.shape[:2]
    lum, red = im[..., :3].mean(-1), im[..., 0] - np.maximum(im[..., 1], im[..., 2])
    key = np.maximum(ss(18, 46, red), ss(104, 146, lum))
    ring = np.array([(222, 300), (196, 262), (196, 222), (232, 184), (300, 132), (372, 92), (452, 74), (560, 98), (650, 156), (720, 226), (900, 300), (900, 660), (30, 660), (150, 566), (250, 486), (330, 440), (392, 404), (436, 360), (444, 318), (420, 280), (372, 252), (308, 246), (252, 262)], np.int32)
    body = np.zeros((h, w), np.uint8)
    cv2.fillPoly(body, [ring], 255)
    near = cv2.GaussianBlur(cv2.dilate(body, np.ones((61, 61))).astype(np.float32) / 255, (0, 0), 14)
    body = cv2.GaussianBlur(cv2.erode(body, np.ones((7, 7))).astype(np.float32) / 255, (0, 0), 4)
    a = np.maximum(body, key * near)
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    a *= ss(890, 640, x + 0.30 * (y - 300)) * ss(655, 560, y + 26 * noise(h, w, 1.9, 5, lo=3)) * ss(0, 40, x)
    c = im[..., :3] * 1.30 + np.array([16, 2, 4], np.float32)
    k = ss(70, 20, im[..., 0])[..., None]                       # 太黑的地方垫一层暗红，压在场上才看得见
    c = c * (1 - 0.5 * k) + np.array([86, 14, 24], np.float32) * 0.5 * k
    return np.concatenate([np.clip(c, 0, 255), a[..., None] * 255], -1).astype(np.float32)


def gale():
    s = Sheet('g_gale', 2048, 1)
    f1, f2, f3, f4, f5 = (flare(load(n)) for n in ('F1', 'F2', 'F3', 'F4', 'F5'))
    f1[470:, :60, 3] *= ss(0, 60, np.arange(60, dtype=np.float32))[None]
    cells = (((0, 80, 470, 440), (430, 268)), ((490, 80, 1040, 450), (1024, 268)), ((1066, 80, 1660, 440), (1634, 268)), ((0, 480, 566, 850), (560, 672)), ((580, 500, 1108, 850), (1096, 683)), ((1112, 520, 1660, 850), (1643, 690)))
    for i, (b, (px, py)) in enumerate(cells):
        c = f1[b[1]:b[3], b[0]:b[2]].copy()
        s.add('BEAM%d' % i, c, (float(px - b[0]), float(py - b[1])), 0.72)
        if i in (2, 3):
            s.add('VIOLET%d' % (i - 2), violet(c), (float(px - b[0]), float(py - b[1])), 0.72)
    for i, (b, (px, py)) in enumerate((((0, 280, 556, 366), (272, 352)), ((557, 230, 1112, 366), (836, 353)), ((1122, 90, 1672, 366), (1404, 355)), ((0, 460, 556, 832), (274, 820)), ((557, 490, 1112, 832), (838, 820)), ((1122, 640, 1672, 832), (1404, 820)))):
        s.add('BLAST%d' % i, f2[b[1]:b[3], b[0]:b[2]].copy(), (float(px - b[0]), float(py - b[1])), 0.72)
    for n, b, pv in (('RAKE', (20, 85, 548, 362), (284, 224)), ('RIP', (655, 28, 985, 388), (820, 214)), ('ARC0', (1085, 155, 1252, 354), (1130, 250)), ('ARC1', (1218, 118, 1418, 362), (1270, 240)), ('ARC2', (1348, 65, 1648, 386), (1430, 226)),
                     ('SPIKE', (95, 412, 436, 874), (270, 866)), ('COIL', (642, 458, 980, 886), (812, 672)), ('CROSS', (1040, 505, 1662, 878), (1404, 682))):
        s.add(n, cut(f3, b, only=n not in ('RAKE', 'RIP')), (float(pv[0] - b[0] + 3), float(pv[1] - b[1] + 3)), 0.72)
    for i, (b, px) in enumerate((((26, 36, 284, 516), 158), ((298, 142, 458, 508), 375), ((508, 36, 652, 508), 585), ((712, 192, 848, 508), 780))):
        s.add('FLAME%d' % i, f4[b[1]:b[3], b[0]:b[2]].copy(), (float(px - b[0]), float(500 - b[1])), 0.66)
    s.add('NOVA', f4[16:552, 900:1656].copy(), (365.0, 324.0), 0.72)
    s.add('WISP', f4[560:894, 26:812].copy(), (390.0, 190.0), 0.66)
    s.add('STREAK', f4[652:858, 840:1660].copy(), (410.0, 116.0), 0.72)
    for i, (b, pv) in enumerate((((16, 28, 492, 276), (226, 262)), ((512, 10, 1042, 276), (766, 262)), ((1048, 8, 1662, 276), (1318, 256)), ((40, 340, 452, 512), (240, 498)), ((510, 300, 1016, 530), (752, 502)), ((1048, 284, 1662, 536), (1340, 510)))):
        s.add('HIT%d' % i, f5[b[1]:b[3], b[0]:b[2]].copy(), (float(pv[0] - b[0]), float(pv[1] - b[1])), 0.5)
    s.add('GUARD', f5[545:896, 540:1000].copy(), (226.0, 338.0), 0.6)
    s.add('SHATTER', f5[575:912, 1048:1656].copy(), (308.0, 200.0), 0.62)
    for i in range(8):
        s.add('SMOKE%d' % i, puff(i // 4, i % 4), (150.0, 205.0), 0.62)
    s.add('WAVE', wave(), (320.0, 600.0), 0.72)
    return s.save(92)


# ------------------------------------------------ 黑棺
def casket():
    s = Sheet('g_casket', 1600, 1)
    c = ink(load('F6'), 249, 60)
    g = c[..., :3]
    c[..., :3] = np.clip(g * np.array([1.30, 1.22, 1.55]) + np.array([5, 3, 11]), 0, 255)      # 太黑了看不出雕纹：紫的那一点提起来
    edge = cv2.distanceTransform((c[..., 3] > 120).astype(np.uint8), cv2.DIST_L2, 5) < 9      # 抠下来的边上蹭着几截白
    pale = edge & (c[..., :3].min(-1) > 92)
    pale = cv2.GaussianBlur(cv2.dilate(pale.astype(np.float32), np.ones((3, 3))), (0, 0), 1.0)[..., None]
    c[..., :3] = c[..., :3] * (1 - pale) + np.array([58, 46, 92], np.float32) * pale
    for n, b in (('FACE', (102, 18, 362, 594)), ('LID', (465, 17, 698, 599)), ('SIDE', (782, 11, 895, 588)), ('CRACKED', (993, 18, 1215, 578))):
        s.add(n, cut(c, b), (0.5, 1.0), 0.8)
    for i, b in enumerate(((1347, 199, 1402, 434), (1433, 163, 1490, 439), (1515, 126, 1572, 448))):
        s.add('NAIL%d' % i, cut(c, b), (0.5, 1.0), 0.8)
    for i, b in enumerate(((40, 622, 285, 781), (305, 622, 503, 800), (495, 628, 582, 744), (615, 665, 746, 751), (201, 750, 461, 890), (500, 767, 649, 897), (675, 767, 752, 878), (48, 801, 176, 892))):
        s.add('CHIP%d' % i, cut(c, b), (0.5, 0.5), 0.8)
    for i, b in enumerate(((860, 592, 1082, 919), (1111, 586, 1255, 922), (1268, 500, 1421, 925), (1436, 483, 1604, 921))):
        s.add('RIBBON%d' % i, cut(c, b), (0.5, 1.0), 0.8)
    return s.save(93)


# ------------------------------------------------ 场地
def calm(im, keepen=0.30):
    c = im[..., :3] / 255
    b = cv2.bilateralFilter(c, 7, 0.10, 2.2)
    b = cv2.bilateralFilter(b, 5, 0.07, 2.0)
    out = im.copy()
    out[..., :3] = (b * (1 - keepen) + c * keepen) * 255
    out[..., 3] = np.clip((im[..., 3] - 14) / 232, 0, 1) * 255
    return out


LEFT = 430                       # 远景左边接出去这么宽（天和远处的海）


def sky(name, out):
    im = load(name)[..., :3]
    l = cv2.resize(im[:, :330][:, ::-1], (LEFT, 941), interpolation=cv2.INTER_CUBIC)
    w = np.concatenate([l, im], 1)
    x = np.arange(w.shape[1], dtype=np.float32)[None, :, None]
    k = ss(LEFT * 0.8, 0, x)
    y = np.arange(941)[:, None, None]
    soft = cv2.GaussianBlur(w, (0, 0), sigmaX=40, sigmaY=6)
    w = w * (1 - 0.7 * k * (y > 700)) + soft * 0.7 * k * (y > 700)
    whole(out, w, 91)


def mid():
    im = calm(load('C2'))
    e = 150
    w = np.concatenate([im[:, 1:e + 1][:, ::-1], im, im[:, -e - 1:-1][:, ::-1]], 1)[196:900]
    h = w.shape[0]
    y = np.arange(h, dtype=np.float32)[:, None]
    c = w[..., :3]
    fog = np.array([150, 144, 152], np.float32)
    k = (0.20 + 0.34 * ss(430, 640, y) * ss(704, 640, y))[..., None]
    w[..., :3] = c * 1.05 * (1 - k) + fog * k
    n, lab, st, _ = cv2.connectedComponentsWithStats((w[..., 3] < 128).astype(np.uint8), connectivity=4)
    for i in range(1, n):                                       # 檐下那几个小洞：天一亮就成了几颗白牙，拿雾填上
        if 60 < st[i][4] < 9000 and st[i][1] > 300:
            m = cv2.GaussianBlur(cv2.dilate((lab == i).astype(np.float32), np.ones((5, 5))), (0, 0), 1.5)[..., None]
            u = np.clip((np.arange(h, dtype=np.float32)[:, None] - st[i][1]) / st[i][3], 0, 1)[..., None]
            mist = fog * (0.66 + 0.30 * u) + 7 * noise(h, w.shape[1], 1.9, 30 + i, lo=3)[..., None]
            w[..., :3] = w[..., :3] * (1 - m) + mist * m
            w[..., 3:] = np.maximum(w[..., 3:], 210 * m)
    w[..., 3] *= ss(h - 1, h - 46, y)
    p = os.path.join(OUT, 'gore_mid.webp')
    Image.fromarray(np.clip(bleed(w) + 0.5, 0, 255).astype(np.uint8), 'RGBA').save(p, quality=90, method=6, exact=True)
    print('gore_mid', w.shape, os.path.getsize(p) // 1024, 'KB')


def noise(h, w, slope, seed, sx=1.0, sy=1.0, lo=0):
    """左右首尾相接的杂纹：高频按 1/f^slope 衰减，均值 0、标准差 1"""
    r = np.random.default_rng(seed)
    f = np.fft.rfft2(r.standard_normal((h, w)))
    ky, kx = np.fft.fftfreq(h)[:, None] * h / sy, np.fft.rfftfreq(w)[None, :] * w / sx
    k = np.hypot(ky * (w / h), kx)
    k[0, 0] = 1
    f /= k ** slope
    f[k < lo] = 0
    f[0, 0] = 0
    n = np.fft.irfft2(f, (h, w)).astype(np.float32)
    return n / n.std()


def wander(r, x, y, ang, length, turn, step=9):
    """一道裂：一截一截地拐"""
    pts = [(x, y)]
    for _ in range(int(length / step)):
        ang += r.normal(0, turn)
        x += math.cos(ang) * step
        y += math.sin(ang) * step
        pts.append((x, y))
    return pts


def strokes(shape, lines):
    """画到首尾相接的底子上，给出每一点离最近的线有多远（线有粗细，粗的先往里占）"""
    h, w = shape
    pad = 400
    m = np.full((h, w + 2 * pad), 255, np.uint8)
    for pts, wide in lines:
        p = np.array(pts, np.float32)
        for off in (-w, 0, w):
            q = np.round((p + [off + pad, 0]) * 8).astype(np.int32)
            cv2.polylines(m, [q.reshape(-1, 1, 2)], False, 0, max(1, int(wide)), cv2.LINE_AA, 3)
    return cv2.distanceTransform((m > 127).astype(np.uint8), cv2.DIST_L2, 5)[:, pad:pad + w]


def floor():
    """石坪。画稿上那层台面只有一百来行，还朝正中间收拢，铺开就糊了。台面照着它的样子重排：先从正上方铺一片砖
    （砖缝、碎角、裂、积水），打上从后面来的天光，再按远近压扁；前脸还用画稿的"""
    W, D, T = 2400, 860, 186
    r = np.random.default_rng(17)
    across, along, rows = [], [], [0, 250, 480, 690, 860]                   # 正上方看：0 最远，860 是台口
    for i, y in enumerate(rows[1:-1]):
        x = np.arange(0, W + 1, 12)
        jit = 5 * np.sin(x * 2 * np.pi * 3 / W + i) + r.normal(0, 1.6, len(x))
        jit[-1] = jit[0]
        across.append((np.stack([x, y + jit], 1), 5))
    marks = [[330, 1010, 1630, 2210], [120, 700, 1340, 1980], [420, 1120, 1700, 2260], [60, 760, 1460, 2080]]
    for i, xs in enumerate(marks):
        for x in xs:
            n = np.linspace(rows[i], rows[i + 1], 16)
            along.append((np.stack([x + r.normal(0, 1.3, 16) + 3 * np.sin(n * 0.03 + x), n], 1), 2))
    cracks, hair = [], []
    for k in range(11):
        x, y, a = r.uniform(0, W), r.uniform(120, 800), r.uniform(-0.5, 0.5) + (math.pi if r.random() < .5 else 0)
        main = wander(r, x, y, a, r.uniform(220, 560), 0.33)
        cracks.append((main, 3))
        for j in range(3):
            q = main[int(r.uniform(0.2, 0.9) * len(main))]
            hair.append((wander(r, q[0], q[1], a + r.choice([-1, 1]) * r.uniform(0.6, 1.3), r.uniform(60, 190), 0.4), 1))
    grain, lump, big = noise(D, W, 1.15, 1, 1, 0.5), noise(D, W, 1.7, 2), noise(D, W, 2.6, 3, lo=7)
    bite = noise(D, W, 1.35, 5)
    dx, dy = strokes((D, W), along), strokes((D, W), across)    # 竖着看的缝细，横着的缝压扁了还得看得见，所以宽些
    ds = np.minimum(dx, dy / 3.2) - 2.6 * np.clip(bite - 0.5, 0, 2)   # 砖边啃掉一点，不是尺子画的
    dc = strokes((D, W), cracks) + 0.8 * grain
    dh = strokes((D, W), hair)
    # 每块砖自己的深浅和歪斜
    tone, tilt = np.zeros((D, W), np.float32), np.zeros((D, W), np.float32)
    gx = np.arange(W)[None, :].astype(np.float32)
    for i, xs in enumerate(marks):
        xs = sorted(xs)
        for j, x0 in enumerate(xs):
            x1 = xs[(j + 1) % len(xs)] + (W if j == len(xs) - 1 else 0)
            for off in (0, -W):
                m = (gx >= x0 + off) & (gx < x1 + off)
                v, s = r.normal(0, 1), r.normal(0, 1)
                if off == 0:
                    keep_v, keep_s = v, s
                sel = np.broadcast_to(m, (rows[i + 1] - rows[i], W))
                tone[rows[i]:rows[i + 1]][sel] = keep_v
                tilt[rows[i]:rows[i + 1]][sel] = keep_s * (((gx - x0 - off) / (x1 - x0) - 0.5) * np.ones((rows[i + 1] - rows[i], 1), np.float32))[sel]
    H = 6 * ss(0, 6, ds) + 2.6 * ss(0, 6, dc) + 1.0 * ss(0, 3, dh) + 1.1 * lump + 0.45 * grain + 1.5 * ss(0.2, 0.9, np.abs(noise(D, W, 1.5, 4)))
    gy_, gx_ = np.gradient(cv2.GaussianBlur(H, (0, 0), 1.0))
    lit = -0.55 * gx_ + 1.0 * gy_                               # 天光从后头来：朝后的那条棱亮，朝前的暗
    low = big + 0.16 * bite + 0.10 * lump + 0.30 * (1 - ss(0, 14, ds))
    pool = ss(1.28, 1.38, low)   # 低处汪着一层水
    wet = cv2.GaussianBlur(pool, (0, 0), 1.2)
    base = 72 + 8 * tone + 12 * tilt + 9 * lump + 6 * grain
    v = base + 46 * np.clip(lit, -1.1, 1.5) * (1 - 0.75 * wet)
    v *= 0.22 + 0.78 * ss(0, 3.4, ds)
    v *= 0.36 + 0.64 * ss(0, 2.6, dc)
    v *= 0.66 + 0.34 * ss(0, 1.8, dh)
    damp = ss(0.75, 1.3, low) * (1 - wet)                       # 水边上一圈潮的
    far = np.linspace(1, 0, D, dtype=np.float32)[:, None]
    sky = 112 + 46 * far + 24 * noise(D, W, 1.5, 7, 0.35, 5) + 30 * ss(1.28, 1.34, low) * ss(1.46, 1.35, low)     # 水里映着天
    v = v * (1 - 0.30 * damp) * (1 - 0.74 * wet) + sky * 0.74 * wet
    rgb = np.stack([v * 1.0, v * 0.965, v * 1.04], -1)
    gore = np.clip(0.8 * ss(5, 0.5, ds) * ss(0.0, 1.0, noise(D, W, 1.5, 9)) + 0.8 * ss(3, 0.3, dc) * ss(0.1, 0.9, noise(D, W, 1.5, 10)) , 0, 1)[..., None]
    red = np.array([112, 14, 24], np.float32) * (0.40 + 0.62 * np.clip(v / 100, 0, 1.3))[..., None]
    pond = (0.94 * wet * ss(0.45, 0.95, noise(D, W, 1.6, 11)))[..., None]   # 积的要是血，就是沉沉的一洼，只在高光处映一点天
    deep = np.array([46, 7, 13], np.float32) + np.array([44, 24, 28], np.float32) * ss(140, 205, sky)[..., None]
    rgb = rgb * (1 - gore) + red * gore
    rgb = rgb * (1 - pond) + deep * pond
    # 按远近压扁：越远一行顶的纵深越多
    y = np.arange(T, dtype=np.float32) / (T - 1)
    depth = (D - 1) * (1 - (1 - y) ** 1.0 * (0.40 + 0.60 * (1 - y))) ** 1.0
    step = np.gradient(depth)
    top = np.empty((T, W, 3), np.float32)
    for i in range(T):                                          # 一行里揉进它盖住的那几行，远处不闪
        q = np.arange(max(0, int(depth[i] - step[i] / 2)), min(D, int(depth[i] + step[i] / 2) + 1))
        top[i] = rgb[q].mean(0)
    top = top + 1.3 * (top - cv2.GaussianBlur(top, (0, 0), 1.4))  # 压扁了会发闷，提一下
    fog = np.array([150, 144, 152], np.float32)
    k = (0.42 * ss(0.42, 0, y))[:, None, None]
    top = top * (1 - k) + fog * k
    # 前脸：画稿的石壁，横着接好
    im = calm(load('C3'), 0.4)[538:720]
    w = im.shape[1]
    lap = 90
    t = ss(0, 1, np.arange(lap, dtype=np.float32) / lap)[None, :, None]
    im[:, :lap] = im[:, :lap] * t + im[:, w - lap:] * (1 - t)
    face = cv2.resize(im[:, :w - lap, :3], (W, 272), interpolation=cv2.INTER_LANCZOS4)
    n = noise(272, W, 1.3, 21)[..., None]
    face = face * (1.28 - 0.5 * ss(60, 272, np.arange(272, dtype=np.float32))[:, None, None]) * (1 + 0.055 * n)
    lip = ss(9, 0, np.abs(np.arange(272, dtype=np.float32)[:, None] - 2 - 2.0 * noise(272, W, 1.6, 22)[:1]))[..., None]
    face = face * (1 - 0.5 * lip) + np.array([196, 188, 198], np.float32) * 0.5 * lip * (0.7 + 0.3 * n)
    q = np.concatenate([top, face], 0)
    q = np.clip(q, 0, 255).astype(np.uint8)
    for _ in range(2): q = cv2.bilateralFilter(q, 5, 16, 2.2)     # 收成一笔一笔的块面，跟别处的画法一样
    q = q.astype(np.float32)
    for i in range(-3, 4):                                      # 台口揉一下，别像一刀切的
        q[T + i] = q[T + i - 4] * 0.35 + q[T + i] * 0.65
    a = np.full(q.shape[:2] + (1,), 255, np.float32)
    a[:6, :, 0] = 255 * ss(0, 5, np.arange(6, dtype=np.float32))[:, None]
    q = np.clip(np.concatenate([q, a], -1) + 0.5, 0, 255).astype(np.uint8)
    p = os.path.join(OUT, 'gore_floor_t.webp')
    Image.fromarray(q, 'RGBA').save(p, quality=90, method=6, exact=True)
    print('gore_floor_t', q.shape, os.path.getsize(p) // 1024, 'KB')


def lone(im, box):
    """挨得近的几件：只留实心的最大那一块，旁边蹭进来的去掉"""
    x0, y0, x1, y1 = box
    c = im[y0:y1, x0:x1].copy()
    n, lab, st, _ = cv2.connectedComponentsWithStats((c[..., 3] > 150).astype(np.uint8), connectivity=4)
    m = (lab == 1 + st[1:, 4].argmax()).astype(np.uint8)
    c[..., 3] *= cv2.dilate(m, np.ones((3, 3), np.uint8))
    return c


def altar():
    s = Sheet('g_altar', 2048, 1)
    a = calm(load('C4'))
    a[..., :3] = np.clip(a[..., :3] * 1.22 + 5, 0, 255)
    s.add('DAIS', cut(a, (18, 212, 698, 365)), (343.0, 152.0))
    s.add('PALM', cut(a, (746, 169, 1367, 448)), (310.0, 264.0))
    col = [cut(a, (1456, 18, 1591, 196)), cut(a, (1456, 200, 1591, 308)), cut(a, (1456, 314, 1591, 468))]
    for i, c in enumerate(col):
        s.add('DRUM%d' % i, c, (0.5, 0.5))
    # 完整的柱子：三截叠起来，中间那截用两回
    w = max(c.shape[1] for c in col)
    rows = [col[0], col[1], col[1][:, ::-1], col[2]]
    lap = (14, 14, 14, 0)
    H = sum(c.shape[0] - l for c, l in zip(rows, lap))
    pole = np.zeros((H, w, 4), np.float32)
    y = 0
    for c, l in zip(rows, lap):
        h, cw = c.shape[:2]
        x = (w - cw) // 2
        d = pole[y:y + h, x:x + cw]
        al = c[..., 3:] / 255
        d[..., :3] = d[..., :3] * (1 - al) + c[..., :3] * al
        d[..., 3:] = np.maximum(d[..., 3:], c[..., 3:])
        y += h - l
    s.add('PILLAR', pole, (0.5, 1.0))
    wall = cut(a, (12, 455, 698, 858))
    s.add('BROKEN', wall, (345.0, 392.0))
    # 完整的屏风：破洞拿两边的花纹补上，正中嵌一块中景照壁上的圆雕
    full = wall.copy()
    ox, oy = 9, 452
    bx0, bx1, by0, by1 = 240 - ox, 452 - ox, 544 - oy, 806 - oy
    for x0, x1, sx in ((bx0, (bx0 + bx1) // 2, 120 - ox), ((bx0 + bx1) // 2, bx1, 478 - ox)):
        ww = x1 - x0
        patch = full[by0:by1, sx:sx + ww].copy()
        m = 1 - full[by0:by1, x0:x1, 3:] / 255
        rough = cv2.dilate((m[..., 0] > 0.02).astype(np.uint8), np.ones((31, 31), np.uint8)).astype(np.float32)
        m = np.maximum(m, cv2.GaussianBlur(rough, (0, 0), 5)[..., None])
        full[by0:by1, x0:x1] = full[by0:by1, x0:x1] * (1 - m) + patch * m
    full[by1 - 2:, :] = np.where((full[by1 - 2:, :, 3:] > 0), full[by1 - 2:, :], 0)
    med = calm(load('C2'))[524:612, 1502:1590]                 # 只取左上四分之一，翻成一整圆：下半截罩着雾
    med = np.concatenate([med, med[:, ::-1]], 1)
    med = cv2.resize(np.concatenate([med, med[::-1]], 0), (210, 210), interpolation=cv2.INTER_CUBIC)
    gy, gx = np.mgrid[0:210, 0:210].astype(np.float32)
    disc = ss(103, 97, np.hypot(gx - 105, gy - 105))[..., None]
    cy, cx = (by0 + by1) // 2 - 8, (bx0 + bx1) // 2
    d = full[cy - 105:cy + 105, cx - 105:cx + 105]
    tone = d[..., :3].mean((0, 1)) / np.maximum(med[..., :3].mean((0, 1)), 1)
    d[..., :3] = d[..., :3] * (1 - disc) + np.clip(med[..., :3] * tone * 1.12, 0, 255) * disc
    base = full[744 - oy:846 - oy, 112 - ox:226 - ox].copy()     # 脚下那堆碎石不要：拿左边那截墙根接过去
    for x in range(226 - ox, 598 - ox, 114):
        e = min(114, 598 - ox - x)
        full[744 - oy:846 - oy, x:x + e] = base[:, ::-1][:, :e] if (x // 114) % 2 else base[:, :e]
    full[846 - oy:, 112:592] = 0
    s.add('SCREEN', full, (345.0, 392.0))
    s.add('CENSER', cut(a, (730, 547, 1159, 875)), (200.0, 312.0))
    for i, b in enumerate(((1250, 596, 1372, 812), (1366, 544, 1478, 800), (1472, 644, 1600, 808))):
        s.add('SLAB%d' % i, lone(a, b), (0.5, 1.0))
    for i, b in enumerate(((1196, 780, 1292, 832), (1564, 762, 1660, 826), (1462, 822, 1562, 870), (1248, 818, 1332, 864), (1362, 832, 1432, 868), (1300, 810, 1384, 840))):
        s.add('ROCK%d' % i, lone(a, b), (0.5, 0.5))
    return s.save(91)


def rage():
    """二阶段的特写还没画：先拿定稿的上半身放大，后头衬一层撕开的黑红速度线"""
    h, w = 941, 1672
    gy, gx = np.mgrid[0:h, 0:w].astype(np.float32)
    cx, cy = 640.0, 330.0
    ang, r = np.arctan2(gy - cy, gx - cx), np.hypot(gx - cx, gy - cy)
    g = np.random.default_rng(7)
    line = cv2.GaussianBlur(np.repeat(g.random((1, 900)).astype(np.float32), 3, 0), (0, 0), 1.1)[1]
    line = (line - line.min()) / (line.max() - line.min())
    k = line[((ang + np.pi) / (2 * np.pi) * 899).astype(int)]
    ray = ss(0.52, 0.70, k + 0.10 * ss(200, 900, r)) * ss(170, 620, r)
    hot = ss(0.72, 0.90, k) * ss(300, 900, r)
    c = np.array([10, 4, 8]) + ray[..., None] * np.array([150, 10, 26]) + hot[..., None] * np.array([90, 60, 60])
    f = dense(ink(load('B6'), 236, 8))[0:520, 430:1330]
    f = cv2.resize(f, None, fx=1.82, fy=1.82, interpolation=cv2.INTER_CUBIC)
    f = np.clip(f, 0, 255)
    lo, hi = f[..., :3].min(-1), f[..., :3].max(-1)             # 发梢上蹭着的一点点白：小块的、没颜色的亮斑，染成头发的暗红
    spot = ((lo > 84) & (hi - lo < 62) & (f[..., 3] > 20)).astype(np.uint8)
    n, lab, st, _ = cv2.connectedComponentsWithStats(spot, connectivity=8)
    small = np.isin(lab, [i for i in range(1, n) if st[i][4] < 420]).astype(np.float32)
    small = cv2.GaussianBlur(cv2.dilate(small, np.ones((5, 5))), (0, 0), 1.3)[..., None]
    f[..., :3] = f[..., :3] * (1 - small) + np.array([74, 22, 32], np.float32) * small
    fh, fw = f.shape[:2]
    x0 = 40
    f = f[:h, :w - x0]
    a = f[..., 3:] / 255
    d = c[:f.shape[0], x0:x0 + f.shape[1]]
    d[:] = d * (1 - a) + f[..., :3] * a
    edge = ss(h, h - 200, gy)[..., None]
    return np.clip(c * (0.35 + 0.65 * edge), 0, 255)


def shots():
    whole('g_shot0', load('B10'), 90)
    whole('g_shot1', load('B11') if os.path.exists(os.path.join(SRC, 'B11.png')) else rage(), 90)
    whole('g_shot2', load('B12'), 88)


if __name__ == '__main__':
    import json
    what = sys.argv[1:] or ['body', 'gale', 'casket', 'altar', 'shots']
    memo = os.path.join(HERE, '.gore.json')
    rows = json.load(open(memo)) if os.path.exists(memo) else {}
    if 'body' in what: rows['ELDER'], rows['E_MARK'], rows['PRIME'], rows['P_MARK'] = body()
    if 'gale' in what: rows['GALE'] = gale()
    if 'casket' in what: rows['CASKET'] = casket()
    if 'mid' in what: mid()
    if 'altar' in what:
        rows['ALTAR'] = altar()
        sky('C1', 'gore_far')
        sky('C1b', 'gore_surge')
        mid()
    if 'altar' in what or 'floor' in what: floor()
    if 'shots' in what: shots()
    json.dump(rows, open(memo, 'w'), default=float)
    marks = []
    for k in ('E_MARK', 'P_MARK'):
        marks.append('    /** 各个姿势出招的那只手（脚）尖、近处那只眼睛离脚底中间多远（世界单位；眼睛是 0 的就是闭着、挡着） */\n    static final float[][] %s = {%s};' % (k, ', '.join('{%.1ff, %.1ff, %.1ff, %.1ff}' % tuple(r[1:]) for r in rows[k])))
    java('GoreArt', '血魔老祖的素材表', [({'ELDER': 'E_', 'PRIME': 'P_', 'GALE': '', 'CASKET': 'C_', 'ALTAR': 'A_'}[k], k, [tuple([r[0]] + [int(v) for v in r[1:5]] + list(r[5:])) for r in rows[k]]) for k in ('ELDER', 'PRIME', 'GALE', 'CASKET', 'ALTAR') if k in rows])
    f = os.path.join(JAVA, 'GoreArt.java')
    t = open(f).read().rstrip()
    assert t.endswith('}')
    open(f, 'w').write(t[:-1] + '\n'.join(marks) + '\n}\n')
