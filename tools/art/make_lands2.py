#!/usr/bin/env python3
"""霁雪朱阙、残阳剑冢两处的素材。用法: python3 tools/art/make_lands2.py

原图是 Gemini 画的（不入库，放在 tools/art/ 下）：palace_far.jpeg palace_mid.png palace_ground.png palace_items.png、tomb_far.jpeg tomb_mid.png tomb_ground.png tomb_items.png，
除远景外都带透明底。产物：assets/art 下的 {land}_far、{land}_mid、{land}_road_t、s_{land}，和 game/LandCut2.java。
"""
import os, sys, math
import cv2
import numpy as np
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.environ.get('SKIM') or os.path.dirname(os.path.dirname(HERE))
SRC = os.environ.get('ART') or HERE
OUT = os.path.join(ROOT, 'app/src/main/assets/art')
JAVA = os.path.join(ROOT, 'app/src/main/java/io/github/capsopasme/decay/game/LandCut2.java')


def load(name):
    for ext in ('.png', '.jpeg', '.jpg'):
        p = os.path.join(SRC, name + ext)
        if os.path.exists(p):
            return np.asarray(Image.open(p).convert('RGBA')).astype(np.float32)
    raise FileNotFoundError(name)


def loop(im, over):
    """首尾搭上 over 那么宽的一段，在搭着的地方找一条最不显眼的缝切开：接着铺出去看不出接头，也用不着一正一反"""
    h, w = im.shape[:2]
    a, b = [np.dstack([q[..., :3] * (q[..., 3:4] / 255), q[..., 3:4]]).astype(np.float32) for q in (im[:, w - over:], im[:, :over])]
    c = cv2.GaussianBlur(np.abs(a - b).sum(-1), (0, 0), 2.0)
    c += 0.02 * np.sqrt(sum(cv2.Sobel(q.mean(-1), cv2.CV_32F, 1, 0) ** 2 for q in (a, b)))
    c[:, :12] += 1e4
    c[:, -12:] += 1e4
    for y in range(1, h):
        p = c[y - 1]
        c[y] += np.minimum(np.minimum(p, np.r_[1e9, p[:-1]] + 2), np.r_[p[1:], 1e9] + 2)
    x = int(c[-1].argmin())
    path = [x]
    for y in range(h - 2, -1, -1):
        lo = max(0, x - 1)
        x = lo + int(c[y, lo:x + 2].argmin())
        path.append(x)
    m = np.clip((np.arange(over)[None] - np.array(path[::-1])[:, None]) / 9 + 0.5, 0, 1)[..., None]
    j = a * (1 - m) + b * m
    j = np.dstack([j[..., :3] / np.maximum(j[..., 3:4], 1e-3) * 255, j[..., 3:4]])
    return np.hstack([im[:, over:w - over].astype(np.float32), np.clip(j, 0, 255)])


def weld(r, reach=520, bend=130):
    """左右两头接上：先把两头的明暗拉平（越靠头改得越多），再照着纹路上下挪几个像素，让石缝、草皮对得上"""
    r = r.copy()
    h, w = r.shape[:2]
    a = r[..., 3:4] / 255
    def tint(q, m):                                 # 每一行的平均色，上下抹匀
        k = lambda z: cv2.GaussianBlur(z.astype(np.float32), (0, 0), sigmaX=0.01, sigmaY=26)
        return k((q * m).sum(1, keepdims=True).reshape(h, 1, -1)) / np.maximum(k(m.sum(1, keepdims=True).reshape(h, 1, 1)).reshape(h, 1, 1), 0.02)
    lo, hi = tint(r[:, :36, :3], a[:, :36]), tint(r[:, -36:, :3], a[:, -36:])
    mid = np.sqrt((lo + 4) * (hi + 4))
    f = np.clip(1 - np.arange(reach) / reach, 0, 1)
    f = (f * f * (3 - 2 * f))[None, :, None]
    r[:, :reach, :3] *= (mid / (lo + 4)) ** f
    r[:, -reach:, :3] *= (mid / (hi + 4)) ** f[:, ::-1]
    x, y = [cv2.GaussianBlur(np.dstack([q[..., :3] * (q[..., 3:4] / 255), q[..., 3]]).mean(1).astype(np.float32), (0, 0), sigmaX=0.01, sigmaY=1.2) for q in (r[:, :3], r[:, -3:])]
    most = 14
    cost = np.stack([np.abs(x - np.roll(y, d, 0)).sum(-1) + 0.6 * abs(d) for d in range(-most, most + 1)], 1)
    cost = cv2.GaussianBlur(cost.astype(np.float32), (0, 0), sigmaX=0.01, sigmaY=5)
    best, back = cost[0].copy(), []                 # 动态规划：相邻两行挪的差不超过一格
    step = np.abs(np.arange(2 * most + 1)[:, None] - np.arange(2 * most + 1)[None]) * 30.0
    for i in range(1, h):
        t = best[None] + step
        k = t.argmin(1)
        back.append(k)
        best = t[np.arange(2 * most + 1), k] + cost[i]
    d = [int(best.argmin())]
    for k in back[::-1]:
        d.append(int(k[d[-1]]))
    d = cv2.GaussianBlur((np.array(d[::-1], np.float32) - most)[:, None], (0, 0), sigmaX=0.01, sigmaY=8)[:, 0]
    g = np.clip(1 - np.arange(bend) / bend, 0, 1)
    g = g * g * (3 - 2 * g)
    gx, gy = np.meshgrid(np.arange(w, dtype=np.float32), np.arange(h, dtype=np.float32))
    gy[:, :bend] += 0.5 * d[:, None] * g[None]
    gy[:, -bend:] -= 0.5 * d[:, None] * g[None, ::-1]
    r = cv2.remap(r.astype(np.float32), gx, gy, cv2.INTER_CUBIC, borderMode=cv2.BORDER_REPLICATE)
    n = 10                                          # 最后几列两边各掺一半对面的
    e = (0.5 * (1 - np.arange(n) / n))[None, :, None]
    l0, r0 = r[:, :n].copy(), r[:, -n:].copy()
    r[:, :n] = l0 * (1 - e) + r0[:, ::-1] * e
    r[:, -n:] = r0 * (1 - e[:, ::-1]) + l0[:, ::-1] * e[:, ::-1]
    return np.clip(r, 0, 255)


def bleed(rgba):
    """透明处填上邻近的颜色，双线性采样时边上不带杂色"""
    im = np.clip(rgba + 0.5, 0, 255).astype(np.uint8)
    solid = im[..., 3] > 24
    lab = cv2.distanceTransformWithLabels((~solid).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)[1]
    ys, xs = np.where(solid)
    table = np.zeros((lab.max() + 1, 2), np.int32)
    table[lab[ys, xs]] = np.stack([ys, xs], 1)
    src = table[lab]
    im[..., :3] = im[src[..., 0], src[..., 1], :3]
    return im


def shrink(rgba, w, h):
    f = rgba.astype(np.float32).copy()
    f[..., :3] *= f[..., 3:] / 255
    f = cv2.resize(f, (w, h), interpolation=cv2.INTER_AREA)
    f[..., :3] = np.clip(f[..., :3] * 255 / np.maximum(f[..., 3:], 1e-3), 0, 255)
    return f


def save(name, im, quality=90):
    path = os.path.join(OUT, name + '.webp')
    im = np.clip(im + 0.5, 0, 255).astype(np.uint8)
    if im.shape[2] == 4:
        Image.fromarray(im, 'RGBA').save(path, quality=quality, method=6, exact=True)
    else:
        Image.fromarray(im, 'RGB').save(path, quality=quality, method=6)
    print('%-14s %dx%d %d KB' % (name, im.shape[1], im.shape[0], os.path.getsize(path) // 1024))


def grade(rgba, gain, haze, colour, sat=1.0):
    """压亮度、掺一层空气色、收一点饱和：景得比人和敌人退后"""
    c = rgba[..., :3]
    grey = c @ np.array([0.30, 0.55, 0.15], np.float32)
    c = (grey[..., None] + (c - grey[..., None]) * sat) * gain
    c = c * (1 - haze) + np.array(colour, np.float32) * haze
    return np.dstack([c, rgba[..., 3]]) if rgba.shape[2] == 4 else c


# ---------------------------------------------------------------- 浮台：从路面那张图里裁一段，底下顺着石头的裂缝收圆

def isle(ground, x0, wide, top, deep, seed, taper=1.0):
    """x0 起 wide 宽：台面是路的前半截，底下的石头按裂缝一块块取舍，外形就跟着画里的石头走"""
    h = deep
    im = ground[top:top + h, x0:x0 + wide].copy()
    rgb = np.clip(im[..., :3], 0, 255).astype(np.uint8)
    lum = cv2.cvtColor(rgb, cv2.COLOR_RGB2GRAY)
    g = cv2.GaussianBlur(lum, (0, 0), 2.2)
    grad = cv2.morphologyEx(g, cv2.MORPH_GRADIENT, np.ones((5, 5), np.uint8))
    mark = np.zeros(lum.shape, np.int32)
    rng = np.random.default_rng(seed)
    n = 1
    step = 40
    for y in range(step // 2, h, step):
        for x in range(step // 2, wide, step):
            yy, xx = min(h - 2, max(1, int(y + rng.integers(-9, 9)))), min(wide - 2, max(1, int(x + rng.integers(-9, 9))))
            win = grad[max(0, yy - 12):yy + 12, max(0, xx - 12):xx + 12]
            a, b = np.unravel_index(win.argmin(), win.shape)
            n += 1
            cv2.circle(mark, (max(0, xx - 12) + int(b), max(0, yy - 12) + int(a)), 4, n, -1)
    cv2.watershed(cv2.cvtColor(np.maximum(grad, 255 - g // 2 * 0 - 255), cv2.COLOR_GRAY2BGR), mark)
    ys, xs = np.mgrid[0:h, 0:wide].astype(np.float32)
    u = (xs / wide) * 2 - 1
    lip = 141                                     # 台面这一截两头齐着切，只磨掉角
    keep = np.zeros((h, wide), np.float32)
    low = lip + 16 + (h - lip - 16) * (np.clip(1 - np.abs(u) ** 1.9, 0, 1) ** 0.9) * (0.80 + 0.20 * np.sin(u * 4 + seed)) * taper
    for i in range(2, n + 1):
        m = mark == i
        if not m.any():
            continue
        cy, cx = ys[m].mean(), xs[m].mean()
        cu = abs(cx / wide * 2 - 1)
        if cy < low[int(cy), int(cx)] - 8 and cu < 0.985:
            keep[m] = 1
    keep[ys < np.minimum(lip + 14, low - 6)] = 1
    keep = cv2.morphologyEx(keep, cv2.MORPH_CLOSE, np.ones((15, 15), np.uint8))
    side = 7 + 5 * np.floor(2.5 + 2.4 * np.sin(np.floor(ys / 23) * 2.1 + seed)) * (ys < lip) + np.maximum(0, ys - lip) * 0.30 + 3 * np.sin(ys * 0.21 + seed)
    keep[(xs < side) | (xs > wide - side)] = 0
    keep = (cv2.GaussianBlur(keep, (0, 0), 1.6) > 0.5).astype(np.uint8)
    cnt, lab, st, _ = cv2.connectedComponentsWithStats(keep)
    keep = (lab == 1 + st[1:, 4].argmax()).astype(np.uint8)
    d = cv2.distanceTransform(keep, cv2.DIST_L2, 5)
    a = cv2.GaussianBlur(keep.astype(np.float32), (0, 0), 0.8)
    dark = 1 - 0.80 * np.clip(1 - d / 5, 0, 1)      # 描一道墨边
    shade = 1 - 0.42 * np.clip((ys - lip) / (h - lip), 0, 1) * (0.5 + 0.5 * np.clip(1 - d / 60, 0, 1))
    im[..., :3] *= (dark * shade)[..., None]
    im[..., 3] = im[..., 3] * a
    return im


def comp(sheet, box):
    im = comp_full(sheet, box)
    ys, xs = np.where(im[..., 3] > 6)
    return im[ys.min():ys.max() + 1, xs.min():xs.max() + 1]


def comp_full(sheet, box):
    """摆件里的一件：整张图上先分块，只留整块都落在框里的那几块"""
    global LABEL
    if LABEL is None or LABEL[0] is not sheet:
        n, lab, st, _ = cv2.connectedComponentsWithStats(cv2.dilate((sheet[..., 3] > 10).astype(np.uint8), np.ones((5, 5), np.uint8)))
        LABEL = (sheet, n, lab, st)
    _, n, lab, st = LABEL
    x0, y0, x1, y1 = box
    keep = np.zeros(n, bool)
    for i in range(1, n):
        x, y, w, h, _ = st[i]
        ix, iy = min(x + w, x1 + 8) - max(x, x0 - 8), min(y + h, y1 + 8) - max(y, y0 - 8)
        keep[i] = ix > 0 and iy > 0 and ix * iy > 0.8 * w * h
    im = sheet.copy()
    im[~keep[lab], 3] = 0
    return im


LABEL = None


def biggest_in(sheet, box):
    """框里完整的几小块里最大的那一块"""
    x0, y0, x1, y1 = box
    im = sheet[y0:y1, x0:x1]
    n, lab, st, _ = cv2.connectedComponentsWithStats((im[..., 3] > 60).astype(np.uint8))
    ok = [i for i in range(1, n) if st[i][0] > 0 and st[i][1] > 0 and st[i][0] + st[i][2] < x1 - x0 and st[i][1] + st[i][3] < y1 - y0]
    i = max(ok, key=lambda k: st[k][4])
    x, y, w, h, _ = st[i]
    q = im[y:y + h, x:x + w].copy()
    q[lab[y:y + h, x:x + w] != i, 3] = 0
    return q


def pack(parts, width):
    """一排排往里放：[(名字, 图, 脚踩线, 每像素几个世界单位)]"""
    order = sorted(range(len(parts)), key=lambda i: -parts[i][1].shape[0])
    spots, x, y, row = {}, 3, 3, 0
    for i in order:
        h, w = parts[i][1].shape[:2]
        if x + w + 3 > width:
            x, y, row = 3, y + row + 4, 0
        spots[i] = (x, y)
        x += w + 4
        row = max(row, h)
    sheet = np.zeros((y + row + 3, width, 4), np.float32)
    cuts = []
    for i in range(len(parts)):
        x, y = spots[i]
        im = parts[i][1]
        sheet[y:y + im.shape[0], x:x + im.shape[1]] = im
        cuts.append((x, y, x + im.shape[1], y + im.shape[0], parts[i][2], parts[i][3]))
    return sheet, cuts


# ---------------------------------------------------------------- 两处各自的单子

LANDS = {
    'palace': dict(
        far=((1792, 1008), (0.97, 0.03, (190, 205, 225), 0.96)), mid=(1960, (0.97, 0.10, (196, 212, 232), 0.94)), road=(2800, 1052, 0.97),
        isles=((180, 250, 1), (700, 470, 7), (1180, 760, 5)), isle_top=1012, hang=(17, 19), bits=((2340, 1290, 2420, 1400), (2560, 1290, 2640, 1400)),
        # (第几件, 世界里多高)
        items=[(0, 430), (1, 250), (2, 165), (3, 165), (5, 210), (6, 200), (7, 262), (8, 290), (9, 205), (10, 120), (11, 170), (12, 150), (13, 86), (14, 235), (15, 235), (16, 270), (18, 190), (21, 118), (22, 60)]),
    'tomb': dict(
        far=((1792, 1008), (0.94, 0.04, (150, 120, 130), 0.98)), mid=(1960, (0.92, 0.10, (170, 130, 120), 0.96)), road=(2800, 1052, 0.96),
        isles=((760, 250, 2), (560, 470, 3), (1500, 760, 9)), isle_top=1012, hang=(), bits=((1870, 1330, 1960, 1460), (2140, 1330, 2240, 1460)),
        items=[(0, 300), (1, 250), (2, 230), (3, 190), (4, 300), (5, 175), (6, 205), (7, 270), (8, 270), (9, 160), (10, 135), (11, 200), (12, 140), (13, 215), (14, 140), (15, 175), (16, 250), (17, 280), (18, 62), (19, 130)]),
}


def main():
    sys.path.insert(0, HERE)
    java = {}
    for land, c in LANDS.items():
        far = load(land + '_far')[..., :3]
        save(land + '_far', grade(cv2.resize(far, c['far'][0], interpolation=cv2.INTER_AREA), *c['far'][1]), 90)
        mid = load(land + '_mid')
        ys = np.where((mid[..., 3] > 30).sum(1) > 4)[0]
        mid = mid[ys.min():ys.max() + 1]
        w = c['mid'][0]
        mid = shrink(mid, w, round(mid.shape[0] * w / mid.shape[1]))
        save(land + '_mid', bleed(loop(grade(mid, *c['mid'][1]), {'palace': 320, 'tomb': 210}[land])), 90)
        java[land] = {'mid': mid.shape[0]}
        ground = load(land + '_ground')
        width, walk, gain = c['road']
        ys = np.where((ground[..., 3] > 30).sum(1) > 4)[0]
        g = ground[ys.min():]
        k = width / g.shape[1]
        r = shrink(g, width, round(g.shape[0] * k))
        r[..., :3] *= gain
        save(land + '_road_t', bleed(weld(r)), 90)
        java[land]['road'] = (round((walk - ys.min()) * k), width, r.shape[0])
        parts = []
        for i, (x0, wide, seed) in enumerate(c['isles']):
            deep = (270, 336, 376)[i]
            im = isle(ground, x0, wide, c['isle_top'], deep, seed)
            parts.append(('isle%d' % i, im, 40, 1.0))
        sheet = load(land + '_items')
        boxes = COMPS[land]
        for i in c['hang']:
            im = comp(sheet, boxes[i])
            parts.append(('hang', im, 0, 0.9))
        first = len(parts)
        for i, tall in c['items']:
            im = comp(sheet, boxes[i])
            k2 = tall * 1.14 / im.shape[0]
            if k2 < 1:
                im = shrink(im, max(8, round(im.shape[1] * k2)), round(im.shape[0] * k2))
            im[..., :3] *= 0.98
            parts.append(('p%d' % i, im, 0, tall / im.shape[0]))
        for x0, y0, x1, y1 in c['bits']:                # 散在地上的一片花瓣、一片叶子：拿来在风里飘
            q = biggest_in(sheet, (x0, y0, x1, y1))
            parts.append(('bit', q, q.shape[0] // 2, 1.0))
        atlas, cuts = pack(parts, 2040)
        save('s_' + land, bleed(atlas), 90)
        java[land].update(cuts=cuts, hang=len(c['hang']), first=first, names=[p[0] for p in parts])
    o = ['package io.github.capsopasme.decay.game;', '', '// 由 tools/art/make_lands2.py 生成，别手改', '', '/** 霁雪朱阙、残阳剑冢的素材表，格式同 {@link LandCut} */', 'final class LandCut2 {']
    o.append('    static final String[] LANDS = {%s};' % ', '.join('"%s"' % l for l in LANDS))
    o.append('    static final int[][] ROAD = {%s};' % ', '.join('{%d, %d, %d}' % java[l]['road'] for l in LANDS))
    o.append('    /** 每处垂挂的有几件、摆件从第几件起 */')
    o.append('    static final int[] HANGS = {%s}, FIRST = {%s};' % (', '.join(str(java[l]['hang']) for l in LANDS), ', '.join(str(java[l]['first']) for l in LANDS)))
    o.append('    static final float[][][] ITEMS = {')
    for l in LANDS:
        rows = ['{%d, %d, %d, %d, %d, %.3ff}' % c for c in java[l]['cuts']]
        o.append('            {' + ',\n             '.join(rows) + '},')
    o += ['    };', '}', '']
    open(JAVA, 'w').write('\n'.join(o))
    for l in LANDS:
        print(l, java[l]['road'], java[l]['mid'], list(enumerate(java[l]['names'])))


COMPS = {
    'palace': [(61, 71, 570, 551), (595, 110, 841, 548), (891, 264, 1106, 546), (1168, 254, 1436, 539), (1481, 144, 1790, 550), (1824, 202, 2102, 549), (2140, 204, 2307, 547), (2366, 151, 2622, 547), (72, 627, 486, 1005), (522, 678, 713, 1002), (750, 784, 1026, 1003), (1043, 733, 1498, 1003), (1534, 735, 1918, 1002), (1965, 818, 2321, 1002), (2364, 668, 2606, 1005), (65, 1103, 418, 1432), (463, 1082, 845, 1442), (882, 1117, 1306, 1415), (1336, 1158, 1630, 1437), (1629, 1136, 1939, 1389), (1749, 1306, 1878, 1440), (1927, 1217, 2310, 1424), (2338, 1271, 2638, 1407)],
    'tomb': [(82, 70, 388, 532), (486, 139, 862, 524), (817, 138, 1116, 530), (1244, 213, 1483, 528), (1598, 69, 1855, 525), (1899, 229, 2139, 528), (2228, 175, 2601, 532), (71, 589, 486, 1014), (564, 604, 867, 1009), (945, 745, 1213, 999), (1285, 775, 1744, 1010), (1821, 662, 2242, 1006), (2316, 768, 2574, 1003), (66, 1067, 499, 1459), (506, 1185, 851, 1451), (880, 1165, 1272, 1454), (1312, 1114, 1651, 1446), (1655, 1071, 1993, 1447), (1872, 1296, 2273, 1460), (2313, 1202, 2626, 1454)],
}

if __name__ == '__main__':
    main()
