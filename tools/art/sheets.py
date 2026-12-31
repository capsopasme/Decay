"""拆件图通用的几样：去白底、抠一件、排图集、写 Java 表。make_kid.py、make_yard.py、make_flights.py 都用它。"""
import os
import numpy as np, cv2
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.environ.get('SKIM') or os.path.dirname(os.path.dirname(HERE))
SRC = os.environ.get('ART') or HERE
OUT = os.path.join(ROOT, 'app/src/main/assets/art')
JAVA = os.path.join(ROOT, 'app/src/main/java/io/github/capsopasme/decay/game')
_seen = {}


def load(name):
    """float RGBA；同一张只读一回"""
    if name not in _seen:
        _seen[name] = np.asarray(Image.open(os.path.join(SRC, name + '.png')).convert('RGBA')).astype(np.float32)
    return _seen[name].copy()


def white(im, bar=247, holes=0, guard=()):
    """白底变透明：从四边漫进来的白都算底；holes 大于 0 时，里头比它大的白窟窿也算（guard 里那几个 (横, 竖, 半径) 除外，眼白在那儿）。边上那圈发白的先吃掉一点，再把混进去的白减掉"""
    low = im[..., :3].min(-1)
    w = (low >= bar).astype(np.uint8)
    n, lab, st, _ = cv2.connectedComponentsWithStats(w, connectivity=4)
    edge = np.zeros(n, bool)
    edge[np.unique(np.r_[lab[0], lab[-1], lab[:, 0], lab[:, -1]])] = True
    if holes:
        hole = st[:, 4] >= holes
        for x, y, r in guard:
            hole[np.unique(lab[max(0, y - r):y + r, max(0, x - r):x + r])] = False
        edge |= hole
    edge[0] = False
    bg = edge[lab]
    near = cv2.dilate(bg.astype(np.uint8), np.ones((5, 5), np.uint8)) > 0
    a = np.where(bg, 0, 1).astype(np.float32)
    ramp = np.clip((252 - low) / 120.0, 0, 1)
    a = np.where(near & ~bg, np.minimum(a, ramp), a)
    c = im[..., :3]
    c = np.where((near & ~bg)[..., None], np.clip((c - (1 - a[..., None]) * 255) / np.maximum(a[..., None], 0.12), 0, 255), c)
    return np.dstack([c, a * 255])


def cut(im, box, only=True, flip=False, pad=3):
    """抠出框里的一件；only 时只留框里最大的那一块（连着的小碎片一起留）"""
    x0, y0, x1, y1 = box
    c = im[max(0, y0 - pad):y1 + pad, max(0, x0 - pad):x1 + pad].copy()
    if only:
        m = cv2.dilate((c[..., 3] > 24).astype(np.uint8), np.ones((3, 3), np.uint8))
        n, lab, st, _ = cv2.connectedComponentsWithStats(m)
        if n > 2:
            c[lab != 1 + st[1:, 4].argmax(), 3] = 0
    return c[:, ::-1].copy() if flip else c


def bleed(im):
    """把边上的颜色往外渗，缩小、取多级纹理时不带黑边"""
    solid = im[..., 3] > 24
    if not solid.any():
        return im
    lab = cv2.distanceTransformWithLabels((~solid).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)[1]
    ys, xs = np.where(solid)
    t = np.zeros((lab.max() + 1, 2), np.int32)
    t[lab[ys, xs]] = np.stack([ys, xs], 1)
    s = t[lab]
    out = im.copy()
    out[..., :3] = im[s[..., 0], s[..., 1], :3]
    return out


def scale(im, k):
    if abs(k - 1) < 1e-3:
        return im
    h, w = im.shape[:2]
    f = im.copy()
    f[..., :3] *= f[..., 3:] / 255
    f = cv2.resize(f, (max(2, round(w * k)), max(2, round(h * k))), interpolation=cv2.INTER_AREA if k < 1 else cv2.INTER_CUBIC)
    f[..., 3] = np.clip(f[..., 3], 0, 255)
    f[..., :3] = np.clip(f[..., :3] * 255 / np.maximum(f[..., 3:], 1), 0, 255)
    return f


def turn(im, deg, grow=True):
    """逆时针转 deg 度"""
    h, w = im.shape[:2]
    m = cv2.getRotationMatrix2D((w / 2, h / 2), deg, 1)
    c, s = abs(m[0, 0]), abs(m[0, 1])
    W, H = (int(h * s + w * c) + 2, int(h * c + w * s) + 2) if grow else (w, h)
    m[0, 2] += W / 2 - w / 2
    m[1, 2] += H / 2 - h / 2
    f = im.copy()
    f[..., :3] *= f[..., 3:] / 255
    f = cv2.warpAffine(f, m, (W, H), flags=cv2.INTER_CUBIC)
    f[..., 3] = np.clip(f[..., 3], 0, 255)
    f[..., :3] = np.clip(f[..., :3] * 255 / np.maximum(f[..., 3:], 1), 0, 255)
    return f


def erase(im, *polys):
    """把几块多边形里的抹掉（坐标是这一件自己的像素）"""
    m = np.zeros(im.shape[:2], np.uint8)
    for p in polys:
        cv2.fillPoly(m, [np.array(p, np.int32)], 255, cv2.LINE_AA)
    im = im.copy()
    im[..., 3] *= 1 - m / 255.0
    return im


def keep(im, *polys):
    m = np.zeros(im.shape[:2], np.uint8)
    for p in polys:
        cv2.fillPoly(m, [np.array(p, np.int32)], 255, cv2.LINE_AA)
    im = im.copy()
    im[..., 3] *= m / 255.0
    return im


def trim(im):
    ys, xs = np.where(im[..., 3] > 10)
    return im[ys.min():ys.max() + 1, xs.min():xs.max() + 1], xs.min(), ys.min()


class Sheet:
    """一张图集。add 时给转轴（这一件自己的像素），排好以后换算成图集里的坐标；units 是一个图集像素合多少世界单位"""

    def __init__(self, name, width, units=1.0):
        self.name, self.width, self.units, self.parts = name, width, units, []

    def add(self, name, im, pivot=(0.5, 0.5), k=1.0, units=None):
        """pivot 小于等于 1 的按比例算；k 是进图集之前缩多少；units 不给就按图集的"""
        im, ox, oy = trim(im) if not callable(pivot) else (im, 0, 0)
        h, w = im.shape[:2]
        px, py = pivot
        px = px * w if isinstance(px, float) and -1 <= px <= 1.001 else px - ox
        py = py * h if isinstance(py, float) and -1 <= py <= 1.001 else py - oy
        self.parts.append((name, scale(im, k), px * k, py * k, units or self.units))

    def pack(self, gap=4):
        order = sorted(range(len(self.parts)), key=lambda i: -self.parts[i][1].shape[0])
        shelf, at = [], {}
        for i in order:
            h, w = self.parts[i][1].shape[:2]
            for s in shelf:
                if s[2] + w + gap <= self.width and h <= s[1]:
                    at[i] = (s[2], s[0])
                    s[2] += w + gap
                    break
            else:
                y = shelf[-1][0] + shelf[-1][1] + gap if shelf else gap
                shelf.append([y, h, gap + w + gap])
                at[i] = (gap, y)
        H = shelf[-1][0] + shelf[-1][1] + gap
        big = np.zeros((H, self.width, 4), np.float32)
        rows = []
        for i, (n, im, px, py, u) in enumerate(self.parts):
            x, y = at[i]
            h, w = im.shape[:2]
            big[y:y + h, x:x + w] = im
            rows.append((n, x, y, x + w, y + h, x + px, y + py, u))
        return big, rows

    def save(self, quality=92):
        big, rows = self.pack()
        big = np.clip(bleed(big) + 0.5, 0, 255).astype(np.uint8)
        p = os.path.join(OUT, self.name + '.webp')
        Image.fromarray(big, 'RGBA').save(p, quality=quality, method=6, exact=True)
        print('%-10s %dx%d %d KB, %d 件' % (self.name, big.shape[1], big.shape[0], os.path.getsize(p) // 1024, len(rows)))
        return rows


def whole(name, im, quality=90):
    """整张的图，不带透明"""
    p = os.path.join(OUT, name + '.webp')
    Image.fromarray(np.clip(im[..., :3] + 0.5, 0, 255).astype(np.uint8), 'RGB').save(p, quality=quality, method=6)
    print('%-10s %dx%d %d KB' % (name, im.shape[1], im.shape[0], os.path.getsize(p) // 1024))


def java(cls, doc, sheets):
    """sheets: [(常量前缀, 表名, 行)]。每行 {u0, v0, u1, v1, 转轴 x, 转轴 y, 一个像素几个世界单位}"""
    o = ['package io.github.capsopasme.decay.game;', '', '// 由 tools/art 下的脚本生成，别手改', '', '/** ' + doc + ' */', 'final class ' + cls + ' {']
    for pre, table, rows in sheets:
        o.append('    static final int ' + ', '.join('%s%s = %d' % (pre, r[0], i) for i, r in enumerate(rows)) + ';')
        o.append('    /** {左, 上, 右, 下, 转轴横, 转轴竖, 一个像素几个世界单位} */')
        o.append('    static final float[][] %s = {' % table)
        o.append(',\n'.join('            {%d, %d, %d, %d, %.1ff, %.1ff, %.4ff}' % r[1:] for r in rows) + '};')
    o += ['}', '']
    open(os.path.join(JAVA, cls + '.java'), 'w').write('\n'.join(o))
