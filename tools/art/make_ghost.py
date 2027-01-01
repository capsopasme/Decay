#!/usr/bin/env python3
"""鬼域「纸扎的城」：远山是一位蒙着盖头的新娘，湖边一座纸糊的城，黑石板路底下埋着一扇扇旧木门。
用法: ART=原图目录 python3 tools/art/make_ghost.py [far|turn|mid|road|items]
原图（不入库）：G1 远景 G1b 掀起盖头 G2 中景 G3 路面 G4 平台摆件 G5 童男童女 G6 迎亲队伍 G7 花草飘物 .png
产物：assets/art 下的 ghost_far、ghost_turn、ghost_mid、ghost_road_t、ghost_rail、s_ghost，和 game/GhostCut.java"""
import sys, cv2
import numpy as np
from sheets import *
from sheets import _seen


def ss(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def calm(im, keepen=0.25):
    """带透明导出来的几张，纹理上有一层浮雕似的噪点：磨掉大半，留下笔触；透明度也归整到顶"""
    c = im[..., :3] / 255
    b = cv2.bilateralFilter(c, 7, 0.15, 2.2)
    b = cv2.bilateralFilter(b, 7, 0.10, 2.2)
    out = im.copy()
    out[..., :3] = (b * (1 - keepen) + c * keepen) * 255
    out[..., 3] = np.clip((im[..., 3] - 14) / 232, 0, 1) * 255
    return out


def faded(im, k=0.72):
    """亮红收成旧红"""
    c = im[..., :3]
    r = c[..., 0] - np.maximum(c[..., 1], c[..., 2])
    m = (ss(26, 90, r) * k)[..., None]
    y = c.mean(-1, keepdims=True)
    old = np.clip(y * np.array([1.42, 0.72, 0.70]), 0, 255)
    im = im.copy()
    im[..., :3] = c * (1 - m) + old * m
    return im


def checker(im, lo, hi, chroma=8, most=60, leaky=None, tough=(), shut=()):
    """画出来的“透明”棋盘格：没有颜色、亮度落在两档之间的算底。里头的小洞要比 most 大才算；
    leaky 那几块地方（枝叶之间）小洞也算；tough 里是 (框, 更高的颜色门槛)；shut 那几块（整幅的布）里头一个洞也不许有，边上的碎渣磨掉"""
    rgb = im[..., :3]
    c = cv2.GaussianBlur(rgb.max(-1) - rgb.min(-1), (0, 0), 0.8)
    l = rgb.mean(-1)
    m = ((c < chroma) & (l > lo) & (l < hi)).astype(np.uint8)
    for (x0, y0, x1, y1), q in tough:
        m[y0:y1, x0:x1] = ((c[y0:y1, x0:x1] < q) & (l[y0:y1, x0:x1] > lo - 22)).astype(np.uint8)
    n, lab, st, _ = cv2.connectedComponentsWithStats(m, connectivity=4)
    big = st[:, 4] > most
    small = st[:, 4] > 9
    big[0] = small[0] = False
    bg = big[lab]
    if leaky is not None:
        for x0, y0, x1, y1 in leaky:
            bg[y0:y1, x0:x1] |= small[lab[y0:y1, x0:x1]]
    for (x0, y0, x1, y1), hole in shut:
        q = bg[y0:y1, x0:x1].astype(np.uint8)
        cc, ll = c[y0:y1, x0:x1], l[y0:y1, x0:x1]
        k, lb, sq, _ = cv2.connectedComponentsWithStats(q, connectivity=4)
        rim = sq[:, 4] > hole                                     # 两条布之间露出来的大块格子
        rim[np.unique(np.r_[lb[0], lb[-1], lb[:, 0], lb[:, -1]])] = True
        rim[0] = False
        q = rim[lb].astype(np.uint8)
        loose = ((ll > 158) & (cc < 15)).astype(np.uint8)         # 墨线外头那圈碎渣：从底往里漫，碰到墨线、碰到有颜色的就停
        for _ in range(6):
            q |= cv2.dilate(q, np.ones((3, 3), np.uint8)) & loose
        body = cv2.morphologyEx(1 - q, cv2.MORPH_OPEN, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (3, 3)))
        bg[y0:y1, x0:x1] = ~((body > 0) | (ll < 120) & (q == 0))
    # 剩下的孤零零的小点也是底
    fg = (~bg).astype(np.uint8)
    n, lab, st, _ = cv2.connectedComponentsWithStats(fg, connectivity=8)
    bg |= (st[:, 4] < 46)[lab]
    a = 1 - bg.astype(np.float32)
    inner = cv2.erode(a, np.ones((3, 3), np.uint8))
    a = np.clip(cv2.GaussianBlur(a, (0, 0), 0.8) * 1.5 - 0.5, 0, 1)
    out = im.copy()
    # 边上那一圈混进了格子的灰：颜色从里头往外抄
    edge = (a > 0) & (inner < 0.5)
    lab = cv2.distanceTransformWithLabels((inner < 0.5).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)[1]
    ys, xs = np.where(inner >= 0.5)
    t = np.zeros((lab.max() + 1, 2), np.int32)
    t[lab[ys, xs]] = np.stack([ys, xs], 1)
    src = im[t[lab][..., 0], t[lab][..., 1], :3]
    w = (edge * 0.72)[..., None]
    out[..., :3] = im[..., :3] * (1 - w) + src * w
    out[..., 3] = a * 255
    return out


# ------------------------------------------------ 远景
SIDE, GRAFT = 500, 300          # 原图左右各接出去这么宽，用边上这么宽的一条镜过去、拉长


def wide(name):
    im = load(name)[..., :3]
    if im.shape[1] != 1672:
        im = cv2.resize(im, (1672, 941), interpolation=cv2.INTER_CUBIC)
    l = cv2.resize(im[:, :GRAFT][:, ::-1], (SIDE, 941), interpolation=cv2.INTER_CUBIC)
    r = cv2.resize(im[:, -GRAFT:][:, ::-1], (SIDE, 941), interpolation=cv2.INTER_CUBIC)
    out = np.concatenate([l, im, r], 1)
    # 接出去的山影越往外越化进雾里，看不出是镜过去的
    h, w = out.shape[:2]
    x = np.arange(w, dtype=np.float32)
    k = np.maximum(ss(SIDE + 30, 0, x), ss(w - SIDE - 30, w, x))[None, :, None]
    soft = cv2.GaussianBlur(out, (0, 0), sigmaX=60, sigmaY=5)
    y = np.arange(h)[:, None, None]
    land = ((y < 650) * 1.0)
    return out * (1 - 0.8 * k * land) + soft * 0.8 * k * land


def far():
    im = wide('G1')
    whole('ghost_far', im, 92)


TURN = (540, 14, 1390, 654)     # 掀起盖头的那一块（原图坐标），四边化开


def turn():
    a, b = load('G1')[..., :3], load('G1b')[..., :3]
    b = cv2.resize(b, (1672, 941), interpolation=cv2.INTER_CUBIC)
    x0, y0, x1, y1 = TURN
    gy, gx = np.mgrid[y0:y1, x0:x1].astype(np.float32)
    m = ss(0, 70, np.minimum(np.minimum(gx - x0, x1 - gx), np.minimum(gy - y0, y1 - gy)))
    # 两张的天色差一点：按大块的平均色对齐
    f = lambda q: cv2.GaussianBlur(q, (0, 0), 90)
    d = (f(a) - f(b))[y0:y1, x0:x1] * 0.6
    out = np.dstack([b[y0:y1, x0:x1] + d, m * 255])
    p = os.path.join(OUT, 'ghost_turn.webp')
    Image.fromarray(np.clip(out + 0.5, 0, 255).astype(np.uint8), 'RGBA').save(p, quality=92, method=6)
    print('ghost_turn', out.shape, os.path.getsize(p) // 1024, 'KB')


# ------------------------------------------------ 中景
MID_TOP, MID_LOW, MID_FADE = 404, 874, 120


def mid():
    im = faded(calm(load('G2')), 0.5)[MID_TOP:MID_LOW]
    h, w = im.shape[:2]
    c = im[..., :3]
    y = np.arange(h, dtype=np.float32)[:, None]
    # 退到雾后头：压一点反差，越往下越融进湖气
    fog = np.array([86, 88, 124], np.float32)
    k = (0.16 + 0.42 * ss(250, 440, y))[..., None]
    c = c * 0.90 * (1 - k) + fog * k
    a = im[..., 3] / 255 * ss(h - 2, h - 78, y)
    x = np.arange(w, dtype=np.float32)[None]
    a = a * ss(0, MID_FADE, x) * ss(w, w - MID_FADE, x)  # 两头化进雾里：一段一段的城，中间隔着水
    out = bleed(np.dstack([c, a * 255]))
    p = os.path.join(OUT, 'ghost_mid.webp')
    Image.fromarray(np.clip(out + 0.5, 0, 255).astype(np.uint8), 'RGBA').save(p, quality=90, method=6, exact=True)
    print('ghost_mid', w, h, os.path.getsize(p) // 1024, 'KB')


# ------------------------------------------------ 路
ROAD_TOP, ROAD_LOW, ROAD_W, LAP, WALK = 410, 866, 2800, 72, 540


def strip(im, top, low):
    """左右接成一圈：右头往左头上叠一段，慢慢换过去；再放大到 2800 宽"""
    c = im[top:low].copy()
    c[..., :3] *= c[..., 3:] / 255
    w = c.shape[1]
    t = ss(0, 1, np.arange(LAP, dtype=np.float32) / LAP)[None, :, None]
    c[:, :LAP] = c[:, :LAP] * t + c[:, w - LAP:] * (1 - t)
    c = c[:, :w - LAP]
    k = ROAD_W / c.shape[1]
    c = cv2.resize(np.concatenate([c[:, -8:], c, c[:, :8]], 1), None, fx=k, fy=k, interpolation=cv2.INTER_CUBIC)
    e = (c.shape[1] - ROAD_W) // 2
    c = c[:, e:e + ROAD_W]
    c[..., :3] = np.clip(c[..., :3] * 255 / np.maximum(c[..., 3:], 1), 0, 255)
    c[..., 3] = np.clip(c[..., 3], 0, 255)
    return c, k


def road():
    im = load('G3')
    m = checker(im, 126, 206, 9, 40)
    m[510:866, :, 3] = 255
    m[866:, :, 3] = 0
    rail, stone = m.copy(), m.copy()
    # 栏杆另存一张，路上一段有一段没有；柱子脚还留在石头堆里
    y = np.arange(941, dtype=np.float32)[:, None]
    stone[..., 3] *= ss(478, 486, y)
    rail[..., 3] *= ss(490, 482, y)
    c = stone[..., :3]
    low = ss(600, 640, y)[..., None]
    stone[..., :3] = np.clip(c * (1.10 * (1 - low) + 1.30 * low) + low * np.array([2, 3, 9]), 0, 255)   # 底下的门提亮些，看得清
    s, k = strip(stone, ROAD_TOP, ROAD_LOW)
    p = os.path.join(OUT, 'ghost_road_t.webp')
    Image.fromarray(np.clip(bleed(s) + 0.5, 0, 255).astype(np.uint8), 'RGBA').save(p, quality=91, method=6, exact=True)
    print('ghost_road_t', s.shape, 'k=%.4f' % k, os.path.getsize(p) // 1024, 'KB')
    r, _ = strip(rail, ROAD_TOP, 492)
    r = scale(r, 0.6)
    p = os.path.join(OUT, 'ghost_rail.webp')
    Image.fromarray(np.clip(bleed(r) + 0.5, 0, 255).astype(np.uint8), 'RGBA').save(p, quality=91, method=6, exact=True)
    print('ghost_rail', r.shape, os.path.getsize(p) // 1024, 'KB')
    return k


# 门缝透光的那几道：横、上、下（原图坐标）
SLITS = ((189, 645, 778), (644, 640, 790), (1149, 640, 766), (1442, 640, 800), (1583, 690, 712))


# ------------------------------------------------ 摆件
def items():
    s = Sheet('s_ghost', 2048)
    g = faded(calm(load('G4')))
    f = calm(load('G4'))
    def base(im, y0, y1):       # 底下往雾里化
        im = im.copy()
        im[..., 3] *= ss(y1, y0, np.arange(im.shape[0], dtype=np.float32)[:, None])
        return im
    s.add('ISLE_BIG', base(cut(g, (19, 31, 692, 259)), 150, 229), (335.0, 20.0))
    s.add('ISLE_MID', base(cut(g, (766, 51, 1229, 277)), 150, 226), (230.0, 18.0))
    s.add('ISLE_SMALL', cut(g, (1338, 57, 1611, 229)), (136.0, 16.0))
    s.add('LAMP_POLE', cut(g, (1241, 304, 1401, 660)), (42.0, 350.0))
    s.add('BANNER', cut(g, (1478, 281, 1636, 669)), (68.0, 380.0))
    s.add('DOOR', cut(g, (22, 292, 352, 629)), (168.0, 330.0))
    s.add('SEDAN', cut(g, (362, 298, 731, 626)), (185.0, 322.0))
    s.add('DRESSER', cut(g, (749, 367, 971, 651)), (110.0, 276.0))
    s.add('CHAIR', cut(g, (1024, 387, 1222, 646)), (100.0, 252.0))
    s.add('HORSE', cut(g, (29, 652, 306, 903)), (132.0, 243.0))
    s.add('PARASOL', cut(g, (394, 673, 714, 915)), (222.0, 150.0))
    s.add('SHOE0', cut(g, (896, 793, 1011, 881)), (56.0, 82.0), 0.62)
    s.add('SHOE1', cut(g, (1065, 788, 1184, 876)), (60.0, 82.0), 0.62)
    # 烧了一半的纸钱：火另外用代码画成冷色，这里只留灰堆
    p = cut(f, (1257, 699, 1642, 904))
    c = p[..., :3]
    fire = ss(50, 120, c[..., 0] - c[..., 2]) * ss(96, 60, np.arange(p.shape[0], dtype=np.float32))[:, None]
    lum = c.mean(-1, keepdims=True)
    cold = np.clip(lum * np.array([0.62, 1.02, 1.12]), 0, 255)
    warm = ss(18, 70, c[..., 0] - c[..., 2])[..., None]
    p[..., :3] = c * (1 - warm) + cold * warm
    p[..., 3] *= 1 - fire * 0.9
    s.add('HEAP', p, (190.0, 190.0), 0.9)
    # 花草、飘着的
    leaky = ((15, 322, 293, 739), (271, 437, 498, 749), (513, 522, 659, 741), (695, 384, 1144, 911))
    tough = (((695, 384, 1144, 911), 15), ((15, 322, 660, 749), 9.5))
    shut = (((25, 8, 548, 312), 120), ((579, 8, 1049, 378), 9999), ((1075, 8, 1653, 342), 120), ((1171, 575, 1660, 740), 9999), ((30, 760, 635, 930), 9999))
    q = checker(load('G7'), 186, 238, 8, 90, leaky, tough, shut)
    q[:, :, 3][255:313, 920:960] = 0
    for i, (b, pv) in enumerate((((15, 322, 293, 739), (123.0, 412.0)), ((271, 437, 498, 749), (110.0, 307.0)), ((513, 522, 659, 741), (62.0, 214.0)))):
        s.add('LILY%d' % i, cut(q, b), pv, 0.72)
    for i, (b, pv) in enumerate((((695, 388, 836, 911), (74.0, 6.0)), ((882, 384, 1007, 909), (62.0, 4.0)), ((1054, 392, 1144, 898), (32.0, 4.0)))):
        s.add('WILLOW%d' % i, cut(q, b), pv, 0.8)
    for i, b in enumerate(((1201, 384, 1351, 534), (1386, 383, 1514, 538), (1572, 385, 1637, 538))):
        im = cut(q, b)
        # 铜钱改成纸钱：方孔留着，颜色换成发黄的白纸
        c = im[..., :3]
        l = np.clip((c.mean(-1, keepdims=True) - 30) / 110, 0, 1)
        im[..., :3] = (np.array([112, 100, 100]) * (1 - l) + np.array([255, 248, 228]) * np.minimum(l * 1.25, 1))
        s.add('COIN%d' % i, im, (0.5, 0.5), 0.46)
    for i, (b, pv) in enumerate((((1171, 589, 1385, 715), (104.0, 62.0)), ((1400, 577, 1530, 734), (28.0, 82.0)), ((1552, 588, 1655, 733), (20.0, 78.0)))):
        s.add('MOTH%d' % i, cut(q, b), pv, 0.5)
    for i, b in enumerate(((37, 764, 328, 927), (384, 790, 629, 925))):
        s.add('ASH%d' % i, cut(q, b), (0.5, 0.5), 0.34)
    for n, b, pv in (('BELLS', (25, 12, 548, 308), (262.0, 2.0)), ('VEIL', (579, 12, 1049, 376), (234.0, 2.0)), ('STRIPS', (1075, 14, 1653, 339), (288.0, 2.0))):
        s.add(n, cut(q, b), pv, 0.9)
    # 童男童女：身子和头分开；眼睛一律不点，回头那一下才由代码点上
    d = white(load('G5'), 249)
    s.add('BOY', cut(d, (39, 151, 401, 721)), (182.0, 562.0), 0.42)
    s.add('GIRL', cut(d, (406, 151, 765, 727)), (179.0, 566.0), 0.42)
    for n, b, pv in (('BOY_A', (860, 1, 1044, 240), (96, 222)), ('BOY_B', (1119, 2, 1307, 238), (102, 222)), ('BOY_C', (1387, 1, 1586, 237), (99, 222)),
                     ('GIRL_A', (855, 495, 1045, 715), (96, 206)), ('GIRL_B', (1114, 501, 1324, 715), (96, 200)), ('GIRL_C', (1383, 501, 1613, 714), (115, 200))):
        s.add(n, cut(d, b), (float(pv[0]), float(pv[1])), 0.42)
    # 迎亲的队伍
    w = white(load('G6'), 249, holes=30)
    s.add('W_LAMP', cut(w, (27, 135, 303, 537)), (176.0, 398.0), 0.46)
    s.add('W_HORN', cut(w, (329, 143, 565, 539)), (144.0, 392.0), 0.46)
    s.add('W_SEDAN', cut(w, (614, 63, 1236, 537)), (310.0, 470.0), 0.46)
    s.add('W_MATCH', cut(w, (1161, 57, 1462, 537)), (206.0, 474.0), 0.46)
    s.add('W_BRIDE', cut(w, (1469, 161, 1672, 539)), (72.0, 374.0), 0.46)
    return s.save(92)


if __name__ == '__main__':
    what = sys.argv[1:] or ['far', 'turn', 'mid', 'road', 'items']
    k = (ROAD_W) / (1672 - LAP)
    if 'far' in what: far()
    if 'turn' in what: turn()
    if 'mid' in what: mid()
    if 'road' in what: road()
    if 'items' in what:
        rows = items()
        names = ', '.join('%s = %d' % (r[0], i) for i, r in enumerate(rows))
        body = ',\n'.join('            {%d, %d, %d, %d, %.1ff, %.1ff}' % (r[1], r[2], r[3], r[4], r[5] - r[1], r[6] - r[2]) for r in rows)
        slits = ', '.join('{%.0f, %.0f, %.0f}' % ((x - 0) * k, (a - WALK) * k, (b - WALK) * k) for x, a, b in SLITS)
        open(os.path.join(JAVA, 'GhostCut.java'), 'w').write('''package io.github.capsopasme.decay.game;

// 由 tools/art/make_ghost.py 生成，别手改

/** 鬼域的素材表 */
final class GhostCut {
    static final int %s;
    /** {左, 上, 右, 下, 脚踩（或悬挂）的那一点离左边多远、离顶多远} */
    static final float[][] ITEMS = {
%s};
    /** 路面那张图：脚踩的那一行离顶多远；栏杆那张比它缩了几成、多高 */
    static final float WALK = %.1ff, RAIL = 0.6f;
    /** 路底下那些门，门缝透光的几道：{横, 上, 下}，竖着的从脚踩那一行算起 */
    static final float[][] SLITS = {%s};
    /** 远景两边各接出去多宽；掀起盖头的那一块摆在哪儿（都按远景那张图的像素） */
    static final float[] TURN = {%d, %d, %d, %d};
}
''' % (names, body, (WALK - ROAD_TOP) * k, slits, TURN[0] + SIDE, TURN[1], TURN[2] + SIDE, TURN[3]))
