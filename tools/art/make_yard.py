#!/usr/bin/env python3
"""芥子园：小院的地、墙、门、树、树屋、井、秋千、跷跷板、床单、杂物、放大的玩具、远景。
用法: ART=原图目录 python3 tools/art/make_yard.py
原图（不入库）：yard_far yard_far2 yard_mid yard_tree yard_ground yard_props kid_toys .png
产物：assets/art/y_*.webp 和 game/YardArt.java"""
import numpy as np, cv2
from sheets import *


def lone(im):
    """只留最大的一块"""
    return cut(im, (0, 0, im.shape[1], im.shape[0]), pad=0)


def poly(im, box, pts, inside=True, pad=3):
    """按原图坐标的多边形裁：inside 留里头，否则抹掉里头"""
    c = cut(im, box, only=False, pad=pad)
    q = [(x - max(0, box[0] - pad), y - max(0, box[1] - pad)) for x, y in pts]
    return keep(c, q) if inside else erase(c, q)


def shear(im, k):
    """竖着错切，把斜着画的顶面拉平"""
    h, w = im.shape[:2]
    up = int(abs(k) * w) + 2
    f = np.zeros((h + up, w, 4), np.float32)
    for x in range(w):
        d = k * x if k > 0 else k * (x - w)
        i = int(np.floor(d))
        t = d - i
        c = im[:, x].copy()
        c[:, :3] *= c[:, 3:] / 255
        f[i:i + h, x] += c * (1 - t)
        f[i + 1:i + 1 + h, x] += c * t
    f[..., :3] = np.clip(f[..., :3] * 255 / np.maximum(f[..., 3:], 1), 0, 255)
    return trim(f)[0]


def ground():
    g = load('yard_ground')
    s = Sheet('y_yard', 2040, 1.0)
    band = g[680:882].copy()
    a, b, over = 170, 1370, 90                        # 一千二一循环，接头处九十个像素搭着
    loop = band[:, a:b].copy()
    t = np.linspace(0, 1, over)[None, :, None]
    t = t * t * (3 - 2 * t)
    tail = band[:, b:b + over]
    head = loop[:, :over]
    al = tail[..., 3:] * (1 - t) + head[..., 3:] * t
    loop[:, :over, :3] = (tail[..., :3] * tail[..., 3:] * (1 - t) + head[..., :3] * head[..., 3:] * t) / np.maximum(al, 1)
    loop[:, :over, 3:] = al
    ring = np.concatenate([loop, loop[:, :8]], 1)
    for i in range(3):
        c = ring[:, i * 400:i * 400 + 402]
        s.parts.append(('SOIL%d' % i, c, 0.0, 34.0, 1.0))
    for n, x0, x1, side in (('LIP_L', 10, 150, 1), ('LIP_R', 1530, 1664, -1)):
        c = band[:, x0:x1].copy()
        f = np.clip(np.arange(c.shape[1]) / 46.0, 0, 1)
        f = f[::-1] if side > 0 else f
        c[..., 3] *= (f * f * (3 - 2 * f))[None]
        s.parts.append((n, c, 34.0 if side > 0 else c.shape[1] - 34.0, 34.0, 1.0))
    s.add('WALL', cut(g, (15, 180, 742, 409)), (0.5, 226.0), 1.0)
    s.add('GATE_L', cut(g, (750, 85, 1051, 409)), (151.0, 320.0), 1.0, 1.28)
    s.add('GATE_R', cut(g, (1057, 85, 1358, 409)), (151.0, 320.0), 1.0, 1.28)
    s.add('WELL', cut(g, (1365, 183, 1655, 409)), (134.0, 222.0), 1.0, 1.12)
    s.add('STEPS', cut(g, (150, 470, 650, 600)), (0.5, 126.0), 0.8, 1.25)
    for i, b in enumerate(((760, 515, 912, 618), (963, 480, 1226, 636), (1283, 468, 1648, 660))):
        s.add('LUMP%d' % i, cut(g, b, only=i == 0), (0.5, 22.0), 1.0)
    # 树：右边那根横枝收短，断头藏在一簇叶子后面；树屋挪近
    t = load('yard_tree')
    s.add('TREE', lone(poly(t, (8, 10, 1160, 906), [(975, 462), (1036, 462), (1036, 374), (1200, 374), (1200, 640), (985, 640), (962, 600), (958, 520)], False)), (572.0, 890.0), 0.86, 1 / 0.86)
    s.add('HUT', lone(poly(t, (1040, 140, 1605, 632), [(1040, 330), (1148, 300), (1148, 200), (1180, 130), (1610, 130), (1610, 460), (1398, 566), (1398, 640), (1310, 640), (1290, 574), (1112, 466), (1040, 458)])), (3.0, 292.0), 0.92, 1 / 0.92)
    s.add('LEAF0', cut(t, (770, 645, 1115, 900)), (0.5, 0.5), 0.8, 1.25)
    s.add('LEAF1', cut(t, (1140, 705, 1400, 896)), (0.5, 0.5), 0.8, 1.25)
    s.add('LADDER', cut(t, (1468, 562, 1545, 908)), (0.5, 0.0), 1.0)
    s.add('LAMP', cut(t, (1567, 595, 1652, 720)), (20.0, 120.0), 1.0)
    # 院子里的家什
    p = load('yard_props')
    s.add('FRAME', cut(p, (26, 26, 434, 394)), (202.0, 366.0), 0.86, 1 / 0.86)
    s.add('ROPE', cut(p, (458, 46, 494, 326)), (0.5, 6.0), 1.0)
    s.add('SEAT', cut(p, (456, 334, 634, 380)), (0.5, 12.0), 0.8, 1.25)
    s.add('PLANK', turn(cut(p, (622, 40, 1088, 206)), -14.3), (0.5, 0.60), 1.0)
    s.add('STAND', cut(p, (740, 160, 970, 315)), (120.0, 152.0), 0.9, 1 / 0.9)
    s.add('POLE_L', poly(p, (1145, 26, 1200, 400), [(1140, 20), (1186, 20), (1182, 60), (1184, 110), (1174, 400), (1140, 400)]), (22.0, 366.0), 0.9, 1 / 0.9)
    s.add('POLE_R', poly(p, (1572, 22, 1638, 440), [(1583, 20), (1640, 20), (1640, 440), (1604, 440), (1586, 110), (1582, 60)]), (46.0, 408.0), 0.9, 1 / 0.9)
    for i, b in enumerate(((1204, 100, 1312, 326), (1330, 124, 1444, 342), (1462, 92, 1582, 332))):
        s.add('SHEET%d' % i, poly(p, b, [[(1204, 104), (1222, 100), (1296, 124), (1312, 126), (1312, 326), (1200, 326)], [(1330, 126), (1444, 124), (1444, 342), (1328, 342)], [(1462, 122), (1564, 94), (1584, 326), (1462, 334)]][i]), (0.5, 14.0), 1.0)
    for n, b in (('VAT0', (40, 430, 222, 650)), ('VAT1', (244, 430, 426, 650)), ('BASKET', (448, 483, 616, 650)), ('WOOD', (630, 375, 1118, 656)), ('TRIKE', (1150, 402, 1546, 658)), ('WRECK0', (28, 698, 362, 890)), ('WRECK1', (390, 698, 676, 892))):
        s.add(n, cut(p, b), (0.5, 0.985), 0.8, 1.25)
    for i, b in enumerate(((722, 718, 818, 788), (828, 728, 946, 788), (950, 708, 1050, 780), (724, 788, 824, 864), (834, 808, 946, 872), (948, 784, 1048, 866))):
        s.add('STICK%d' % i, cut(p, b), (0.5, 0.5), 0.6)
    for i, b in enumerate(((1110, 730, 1165, 780), (1178, 716, 1238, 764), (1236, 746, 1306, 798), (1318, 730, 1388, 788), (1110, 794, 1212, 864), (1236, 816, 1312, 870))):
        s.add('CLAY%d' % i, cut(p, b), (0.5, 0.5), 0.6)
    for i, b in enumerate(((1458, 724, 1558, 780), (1474, 796, 1560, 850), (1580, 774, 1640, 862))):
        s.add('FALL%d' % i, cut(p, b), (0.5, 0.5), 0.36)
    m = load('yard_mid')
    for i, b in enumerate(((1205, 525, 1272, 566), (1510, 572, 1592, 628), (1080, 590, 1140, 632))):
        s.add('PLANE%d' % i, cut(m, b), (0.5, 0.5), 1.0)
    return s.save(90)


def toys():
    t = white(load('kid_toys'), 236, holes=24)
    dusk = np.array([0.93, 0.88, 0.90], np.float32)
    t[..., :3] *= dusk
    s = Sheet('y_toys', 1400, 1.0)
    s.add('BRICK', shear(cut(t, (30, 62, 342, 204)), 0.066), (0.5, 12.0), 0.9, 1 / 0.9)
    s.add('CUBE', cut(t, (395, 52, 558, 202)), (0.5, 14.0), 0.9, 1 / 0.9)
    s.add('ARCH', shear(cut(t, (34, 226, 346, 414)), 0.05), (0.5, 12.0), 0.9, 1 / 0.9)
    s.add('DRUM', cut(t, (410, 236, 552, 422)), (0.5, 12.0), 0.9, 1 / 0.9)
    s.add('WEDGE', cut(t, (605, 54, 804, 204)), (0.5, 0.98), 0.9, 1 / 0.9)
    s.add('TOP', turn(cut(t, (618, 214, 814, 430)), 20.0), (0.5, 0.985), 1.0)
    e = cut(t, (854, 140, 1238, 432))
    s.add('LOCO', erase(e, [(1194 - 851, 246 - 137), (1246 - 851, 246 - 137), (1246 - 851, 322 - 137), (1194 - 851, 322 - 137)]), (190.0, 288.0), 1.0)
    s.add('KEY', cut(t, (1196, 256, 1238, 314), only=True, pad=0), (0.0, 0.5), 1.0)
    s.add('CAR0', cut(t, (1236, 178, 1442, 386)), (0.5, 0.985), 1.0)
    s.add('CAR1', cut(t, (1452, 178, 1652, 374)), (0.5, 0.985), 1.0)
    s.add('GLOVE', cut(t, (36, 490, 336, 868)), (0.5, 0.9), 0.62)
    s.add('SPRING', cut(t, (380, 570, 508, 822)), (0.5, 0.985), 0.62)
    s.add('BOX', cut(t, (576, 472, 1164, 890)), (0.5, 0.985), 0.52)
    s.add('TUB', cut(t, (1240, 500, 1628, 868)), (0.5, 0.985), 0.52)
    return s.save(90)


def mid():
    m = load('yard_mid')
    for x0, y0, x1, y1 in ((1200, 518, 1278, 572), (1504, 566, 1598, 634), (1074, 584, 1146, 638)):
        m[y0:y1, x0:x1, 3] = 0
    m = m[404:]
    p = os.path.join(OUT, 'y_mid.webp')
    Image.fromarray(np.clip(bleed(m) + .5, 0, 255).astype(np.uint8), 'RGBA').save(p, quality=88, method=6, exact=True)
    print('y_mid', m.shape, os.path.getsize(p) // 1024, 'KB')


if __name__ == '__main__':
    a, b = ground(), toys()
    mid()
    whole('y_far', load('yard_far'), 86)
    whole('y_far2', load('yard_far2'), 86)
    java('YardArt', '芥子园的素材表', [('', 'YARD', a), ('T_', 'TOYS', b)])
