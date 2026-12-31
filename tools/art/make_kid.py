#!/usr/bin/env python3
"""终极首领「芥子 / 须弥」：小孩的拆件、姿势、玻璃罐、十二颗弹珠、天上的巨脸巨手、登场特写。
用法: ART=原图目录 python3 tools/art/make_kid.py
原图（不入库）：kid_body kid_coat kid_head kid_jar kid_marbles kid_poses kid_star kid_face kid_hands kid_shot .png
产物：assets/art/k_*.webp 和 game/KidArt.java"""
import numpy as np, cv2
from sheets import *

U = 1.0                         # 表里的单位就是原图的像素，小孩多大由代码里定


def vivid(im, sat=1.35, gain=1.22, lift=5):
    """衣裳提亮、提鲜一点：缩到手机上那么小，原来的墨蓝会糊成一团灰"""
    c = im[..., :3]
    m = c.mean(-1, keepdims=True)
    dark = np.clip((190 - m) / 90, 0, 1)              # 只动深的，皮肤和玻璃不碰
    n = np.clip((m + (c - m) * sat) * gain + lift, 0, 255)
    im = im.copy()
    im[..., :3] = c * (1 - dark) + n * dark
    return im


def body():
    s = Sheet('k_body', 1536, U / 0.8)
    K = 0.8
    c, d, h, j, st = vivid(white(load('kid_body'), 246, holes=500)), vivid(white(load('kid_coat'))), load('kid_head'), white(load('kid_jar'), 250, holes=900, guard=((190, 280, 130),)), load('kid_star')
    hair, head = vivid(white(h, 238, holes=60), 1.5, 1.18, 4), white(h, 250)
    q = 0.6                      # 外套那张画得大，缩到和身子一个尺寸
    s.add('TORSO', cut(c, (58, 53, 239, 329)), (108.0, 262.0), K)
    s.add('ARM', cut(c, (307, 442, 422, 635)), (62.0, 26.0), K)
    s.add('SLEEVE', cut(c, (23, 391, 241, 663)), (150.0, 34.0), K)
    s.add('THIGH', cut(c, (122, 686, 277, 915)), (80.0, 26.0), K)
    s.add('SHIN', cut(c, (367, 689, 561, 915), flip=True), (150.0, 22.0), K)
    s.add('SCARF', cut(c, (1334, 453, 1651, 837)), (140.0, 100.0), K)
    s.add('BACK', erase(cut(d, (25, 78, 600, 852)), [(100, -9), (460, -9), (460, 104), (395, 128), (330, 150), (240, 108), (165, 86), (100, 84)]), (300.0, 120.0), K * q, 1 / K)
    near = [(902, 80), (1260, 80), (1260, 900), (985, 900), (935, 760), (972, 722), (958, 690), (944, 600), (929, 500), (914, 400), (905, 300), (902, 215)]
    s.add('NEAR', keep(cut(d, (853, 105, 1228, 866)), [(x - 850, y - 102) for x, y in near]), (90.0, 62.0), K * q, 1 / K)
    s.add('LINING', keep(cut(d, (853, 105, 1228, 866)), [(x - 850, y - 102) for x, y in [(853, 190), (902, 215), (905, 300), (914, 400), (929, 500), (944, 600), (958, 690), (972, 722), (935, 760), (850, 760)]]), (36.0, 100.0), K * q, 1 / K)
    far = [(590, 80), (790, 80), (786, 205), (772, 210), (770, 300), (762, 420), (750, 560), (736, 650), (724, 698), (806, 840), (806, 880), (590, 880)]
    s.add('FAR', keep(cut(d, (600, 90, 815, 868)), [(x - 597, y - 87) for x, y in far]), (110.0, 70.0), K * q, 1 / K)
    s.add('HOOD', cut(d, (1165, 57, 1570, 417)), (210.0, 300.0), K * q, 1 / K)
    for i, b in enumerate(((1264, 470, 1630, 571), (1266, 577, 1627, 688), (1266, 678, 1550, 880), (1437, 718, 1643, 835))):
        s.add('STRIP%d' % i, cut(d, b), ((16.0, 80.0), (18.0, 30.0), (28.0, 30.0), (12.0, 24.0))[i], K * q, 1 / K)
    for n, b, p in (('SIDE', (54, 41, 303, 320), (150, 262)), ('CALM', (319, 36, 571, 317), (140, 262)), ('GRIN', (589, 39, 829, 317), (140, 262)), ('POUT', (848, 35, 1094, 318), (136, 264)), ('GASP', (1119, 35, 1371, 317), (150, 262)), ('YAWN', (1400, 35, 1650, 330), (140, 264))):
        s.add('H_' + n, cut(head, b), (float(p[0]), float(p[1])), K)
    # 眨眼那一下：平静的那张脸把眼睛补成皮肤，再贴上打哈欠那张的睫毛
    f, y = cut(head, (319, 36, 571, 317)), cut(head, (1400, 35, 1650, 330))
    m = np.zeros(f.shape[:2], np.uint8)
    cv2.ellipse(m, (100, 151), (47, 44), 0, 0, 360, 255, -1)
    cv2.ellipse(m, (22, 152), (27, 42), 0, 0, 360, 255, -1)
    m[f[..., 3] < 250] = 0
    m[:, :9] = 0
    skin = cv2.GaussianBlur(cv2.inpaint(np.clip(f[..., :3], 0, 255).astype(np.uint8), m, 7, cv2.INPAINT_TELEA).astype(np.float32), (0, 0), 3)
    skin[:, :56] = np.median(f[60:110, 40:90, :3].reshape(-1, 3), 0)
    w = cv2.GaussianBlur(m.astype(np.float32) / 255, (0, 0), 1.5)[..., None]
    f[..., :3] = f[..., :3] * (1 - w) + skin * w
    for (x0, y0, x1, y1), (tx, ty) in (((70, 140, 160, 182), (54, 146)), ((8, 140, 46, 176), (6, 148))):
        q = y[y0:y1, x0:x1]
        dark = np.clip((205 - q[..., :3].mean(-1)) / 120, 0, 1)[..., None] * (q[..., 3:] / 255)
        r = f[ty:ty + y1 - y0, tx:tx + x1 - x0, :3]
        r[:] = r * (1 - dark) + q[..., :3] * dark
    s.add('H_SHUT', f, (143.0, 265.0), K)
    s.add('BANGS', cut(hair, (24, 366, 346, 650)), (160.0, 90.0), K * 0.92, U / K)
    s.add('BACKHAIR', cut(hair, (614, 343, 999, 685)), (190.0, 130.0), K * 0.86, U / K)
    s.add('TUFT', cut(hair, (1032, 362, 1265, 641)), (105.0, 92.0), K * 0.62, U / K)
    for i, b in enumerate(((1306, 533, 1408, 641), (1313, 430, 1452, 492), (1460, 491, 1637, 620), (1499, 413, 1597, 473))):
        s.add('LOCK%d' % i, cut(hair, b), ((20.0, 104.0), (130.0, 58.0), (20.0, 122.0), (10.0, 55.0))[i], K * 0.6, U / K)
    for n, b, p in (('PINCH', (43, 705, 188, 905), (74, 196)), ('FLICK', (291, 718, 409, 901), (86, 178)), ('FLUNG', (490, 715, 695, 869), (196, 124)), ('OPEN', (776, 711, 961, 891), (126, 172)), ('FIST', (1025, 730, 1147, 874), (70, 140)), ('POINT', (1212, 743, 1425, 847), (206, 34)), ('REST', (1500, 726, 1615, 916), (56, 12))):
        s.add('P_' + n, cut(head, b), (float(p[0]), float(p[1])), K * 0.42, U / K)
    # 玻璃罐拆成三层：后壁、（弹珠夹在中间）、前壁的反光，绳子和布另算
    e = cut(j, (37, 60, 419, 545))
    H, W = e.shape[:2]
    yy, xx = np.mgrid[0:H, 0:W]
    rgb = e[..., :3]
    lum, sat = rgb.mean(-1), rgb.max(-1) - rgb.min(-1)
    glass = np.zeros((H, W), np.uint8)
    cv2.ellipse(glass, (164, 228), (152, 168), 0, 0, 360, 255, -1)
    rope = cv2.morphologyEx(((rgb[..., 0] > rgb[..., 2] + 6) & (lum < 150) | (lum < 74)).astype(np.uint8), cv2.MORPH_CLOSE, np.ones((7, 7), np.uint8))
    rope[:, :58][60:330] = 0
    cloth = np.zeros((H, W), np.uint8)
    cv2.fillPoly(cloth, [np.array([(228, 84), (262, 84), (300, 200), (344, 330), (384, 400), (384, 490), (330, 490), (262, 350), (255, 240), (232, 130)], np.int32)], 1)
    hard = np.clip(cv2.GaussianBlur(((rope > 0) | (cloth > 0) | (glass == 0)).astype(np.float32), (0, 0), 0.8), 0, 1)
    shine = np.clip((lum - 168) / 80, 0, 1) ** 1.3 * 0.92 + 0.06
    rim = np.clip((np.hypot((xx - 164) / 152.0, (yy - 228) / 168.0) - 0.86) / 0.14, 0, 1)
    front = e.copy()
    front[..., 3] = e[..., 3] * np.clip(hard + (1 - hard) * np.maximum(shine, rim * 0.8), 0, 1)
    back = e.copy()
    back[..., :3] = rgb * np.array([0.42, 0.50, 0.72])
    back[..., 3] = e[..., 3] * (glass / 255.0) * 0.62
    s.add('JAR', front, (164.0, 228.0), K * 0.82, U / K)
    s.add('JARBACK', back, (164.0, 228.0), K * 0.82, U / K)
    s.add('CORK', turn(cut(j, (38, 620, 252, 783)), -13), (0.5, 0.72), K * 0.60, U / K)
    for i, b in enumerate(((880, 572, 1153, 714), (1181, 588, 1341, 720), (1397, 617, 1627, 744), (926, 754, 1084, 854), (1148, 739, 1276, 858), (1338, 773, 1508, 863))):
        g = cut(j, b)
        g[..., 3] *= 0.86
        s.add('SHARD%d' % i, g, (0.5, 0.5), K * 0.62, U / K)
    # 二阶段：飘起来的头发、张开的衣摆、星云、眼睛里的光
    t, tw = white(st, 246), white(st, 236, holes=80)
    s.add('FLARE', cut(tw, (655, 20, 1062, 325)), (170.0, 180.0), K * 0.78, U / K)
    for i, b in enumerate(((1107, 27, 1247, 243), (1253, 30, 1390, 238), (1374, 85, 1460, 243), (1484, 56, 1640, 238))):
        s.add('PLUME%d' % i, cut(tw, b), ((70.0, 206.0), (60.0, 200.0), (20.0, 150.0), (50.0, 172.0))[i], K * 0.62, U / K)
    s.add('WINGL', cut(t, (22, 281, 384, 560)), (210.0, 22.0), K * 0.72, U / K)
    s.add('WINGR', cut(t, (398, 268, 828, 588)), (36.0, 26.0), K * 0.72, U / K)
    for i, b in enumerate(((22, 573, 252, 774), (270, 576, 460, 772), (482, 595, 750, 775))):
        s.add('TAIL%d' % i, cut(t, b), ((120.0, 14.0), (34.0, 14.0), (26.0, 14.0))[i], K * 0.72, U / K)
    neb = white(st, 240, holes=400)
    for i, b in enumerate(((783, 556, 1240, 922), (1217, 440, 1650, 652), (1243, 610, 1652, 812))):
        s.add('NEB%d' % i, cut(neb, b), ((60.0, 80.0), (30.0, 180.0), (30.0, 110.0))[i], K * 0.72, U / K)
    s.add('STAR', cut(neb, (1306, 828, 1386, 915)), (0.5, 0.5), K, U / K)
    for i, b in enumerate(((797, 405, 885, 506), (930, 408, 1058, 508), (1100, 405, 1226, 506))):
        s.add('EYE%d' % i, cut(white(st, 251), b), (0.5, 0.5), K * 0.62, U / K)
    return s.save(93)


# 姿势图上的眼睛、玻璃罐：这里头的白是画上去的，不能抠掉
EYES = ((190, 270, 40), (262, 262, 34), (345, 190, 72), (660, 100, 46), (712, 98, 36), (560, 62, 36), (738, 200, 66), (985, 122, 60), (1420, 125, 50), (1530, 190, 60), (185, 640, 60), (300, 640, 60), (590, 660, 60), (680, 800, 60), (1035, 600, 60), (1430, 800, 70), (1410, 680, 40), (1490, 670, 40))


def poses():
    p = vivid(white(load('kid_poses'), 243, holes=14, guard=EYES), 1.25, 1.16, 4)
    s = Sheet('k_pose', 1200, 1.93 / 0.78)
    a = p.copy()
    r, g, b = a[..., 0], a[..., 1], a[..., 2]         # 棕色的鞋调成拆件上那双的墨底金纹
    brown = (r > b + 26) & (r > 70) & (r < 190) & (g < r - 6)
    k = cv2.GaussianBlur(brown.astype(np.float32), (0, 0), 1.0)[..., None]
    foot = np.zeros(a.shape[:2], np.float32)
    for x0, y0, x1, y1 in ((250, 395, 345, 445), (545, 395, 745, 455), (945, 395, 1165, 455), (1330, 255, 1480, 335), (395, 775, 590, 920), (905, 755, 985, 830), (1060, 860, 1130, 920), (1325, 815, 1520, 920)):
        foot[y0:y1, x0:x1] = 1
    dark = a[..., :3] * np.array([0.52, 0.50, 0.56]) + np.array([4, 4, 10])
    gold = np.clip((r - 150) / 50, 0, 1)[..., None]
    a[..., :3] = a[..., :3] * (1 - k * foot[..., None]) + (dark * (1 - gold) + a[..., :3] * 0.86 * gold) * k * foot[..., None]
    s.add('CROUCH', erase(cut(a, (75, 78, 440, 442)), [(-9, 316), (44, 316), (44, 372), (-9, 372)]), (225.0, 356.0), 0.78)
    s.add('HANG', cut(a, (30, 560, 388, 725)), (180.0, 20.0), 0.78)
    s.add('RIDE', cut(erase(a, [(1345, 300), (1395, 312), (1425, 330), (1470, 332), (1512, 318), (1560, 300), (1615, 330), (1615, 470), (1335, 470)]), (1335, 8, 1614, 334)), (125.0, 300.0), 0.78)
    s.add('DIZZY', cut(erase(a, [(515, 512), (600, 512), (600, 582), (590, 616), (545, 616)]), (383, 535, 830, 916)), (235.0, 366.0), 0.78)
    s.add('STOMP', cut(erase(a, [(925, 512), (975, 512), (975, 586), (925, 586)]), (905, 475, 1242, 918)), (190.0, 436.0), 0.78)
    s.add('SLEEP', cut(erase(a, [(1522, 655), (1626, 655), (1626, 812), (1594, 812), (1574, 790), (1558, 752), (1546, 722), (1519, 698)], [(1312, 590), (1362, 590), (1362, 700), (1312, 700)]), (1326, 495, 1664, 918)), (180.0, 408.0), 0.78)
    s.add('LIFT', cut(a, (488, 25, 794, 455)), (150.0, 424.0), 0.78)
    s.add('COAT', cut(a, (860, 20, 1274, 455)), (205.0, 428.0), 0.78)
    return s.save(92)


def marbles():
    m = load('kid_marbles')
    big = np.zeros((768, 1024, 4), np.float32)
    C = [(232, 155), (637, 155), (1038, 157), (1440, 157), (232, 465), (637, 465), (1038, 465), (1440, 465), (237, 779), (640, 777), (1040, 776), (1443, 779)]
    for i, (cx, cy) in enumerate(C):
        r = 157
        x0, y0 = max(0, cx - r), max(0, cy - r)
        c = np.full((2 * r, 2 * r, 4), 255.0, np.float32)
        part = m[y0:min(941, cy + r), x0:cx + r]
        c[y0 - (cy - r):y0 - (cy - r) + part.shape[0], x0 - (cx - r):x0 - (cx - r) + part.shape[1]] = part
        yy, xx = np.mgrid[0:2 * r, 0:2 * r]
        c[..., 3] = 255 * np.clip(154.5 - np.hypot(xx - r + .5, yy - r + .5), 0, 1)
        c = scale(c, 248 / (2 * r))
        X, Y = i % 4 * 256 + 4, i // 4 * 256 + 4
        big[Y:Y + 248, X:X + 248] = c
    big = np.clip(bleed(big) + .5, 0, 255).astype(np.uint8)
    p = os.path.join(OUT, 'k_marbles.webp')
    Image.fromarray(big, 'RGBA').save(p, quality=92, method=6, exact=True)
    print('k_marbles', os.path.getsize(p) // 1024, 'KB')


def giant():
    f = load('kid_face')
    s = Sheet('k_giant', 2040, 1.0)
    a = white(f, 249, holes=26, guard=((385, 612, 92), (738, 536, 104), (570, 700, 150), (1200, 160, 110), (1140, 845, 50), (1360, 850, 60), (1560, 850, 60)))
    face = cut(a, (0, 0, 1140, 941))
    rgb = face[..., :3]                               # 嘴抹掉，露出底下的皮肤，另外画的嘴才贴得上
    hole = np.zeros(face.shape[:2], np.uint8)
    cv2.ellipse(hole, (586, 763), (60, 60), 0, 0, 360, 255, -1)
    skin = cv2.inpaint(np.clip(rgb, 0, 255).astype(np.uint8), hole, 9, cv2.INPAINT_TELEA).astype(np.float32)
    w = cv2.GaussianBlur(hole.astype(np.float32) / 255, (0, 0), 7)[..., None]
    skin = cv2.GaussianBlur(skin, (0, 0), 6) * w + skin * (1 - w)
    face[..., :3] = rgb * (1 - np.clip(w * 3, 0, 1)) + skin * np.clip(w * 3, 0, 1)
    fade = np.clip(np.arange(face.shape[1]) / 34.0, 0, 1)[None] * np.clip(np.arange(face.shape[0]) / 26.0, 0, 1)[:, None] * np.clip((face.shape[0] - 1 - np.arange(face.shape[0])) / 26.0, 0, 1)[:, None]
    face[..., 3] *= fade                              # 原图左、上、下三边切掉了一点头发，化开
    s.add('FACE', face, (550.0, 560.0), 1.0)
    s.add('IRIS', cut(a, (1098, 58, 1306, 264)), (0.5, 0.5), 0.86)
    s.add('LID_L', cut(white(f, 253), (1135, 360, 1360, 545)), (101.0, 118.0), 1.0)
    s.add('LID_R', cut(white(f, 253), (1437, 360, 1655, 545)), (90.0, 118.0), 1.0)
    for n, bx in (('SHUT_L', (1155, 592, 1362, 748)), ('SHUT_R', (1445, 592, 1645, 748))):   # 闭眼只要睫毛那一弯，皮肤用脸上自己的颜色补
        q = f[bx[1]:bx[3], bx[0]:bx[2]].copy()
        q[..., 3] = 255 * np.clip((196 - q[..., :3].mean(-1)) / 110, 0, 1)
        q[:60, :, 3] = 0
        s.add(n, q, (96.0, 104.0), 1.0)
    tone = np.median(face[640:720, 540:620, :3].reshape(-1, 3), 0)
    yy, xx = np.mgrid[0:240, 0:240]
    r = np.hypot((xx - 120) / 108.0, (yy - 120) / 106.0)
    s.add('SKIN', np.dstack([np.broadcast_to(tone, (240, 240, 3)), 255 * np.clip((1 - r) / 0.10, 0, 1)]).astype(np.float32), (0.5, 0.5), 0.5)
    s.add('M_SHY', cut(a, (1088, 828, 1182, 864)), (0.5, 0.5), 1.0)
    s.add('M_GRIN', cut(a, (1292, 818, 1420, 888)), (0.5, 0.5), 1.0)
    s.add('M_OH', cut(a, (1506, 796, 1616, 912)), (0.5, 0.5), 1.0)
    h = white(load('kid_hands'), 238, holes=60)
    for n, b, p in (('CUP', (20, 54, 576, 420), (420, 230)), ('HOLD', (616, 30, 1074, 480), (300, 330)), ('PRESS', (1050, 84, 1658, 422), (440, 150)), ('READY', (95, 468, 460, 908), (240, 330)), ('SNAP', (588, 510, 1136, 912), (380, 230)), ('SPREAD', (1140, 428, 1648, 888), (330, 110))):
        s.add(n, cut(h, b), (float(p[0]), float(p[1])), 0.9)
    return s.save(90)


if __name__ == '__main__':
    b, p = body(), poses()
    marbles()
    g = giant()
    whole('k_shot', load('kid_shot'), 86)
    java('KidArt', '芥子 / 须弥的素材表', [('', 'BODY', b), ('S_', 'POSE', p), ('G_', 'GIANT', g)])
