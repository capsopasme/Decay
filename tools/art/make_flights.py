#!/usr/bin/env python3
"""飞行道具：御剑的墨、墨龙、大雁、云鲲。用法: ART=原图目录 python3 tools/art/make_flights.py
原图（不入库）：fly_ink fly_dragon fly_goose fly_kun .png；产物：assets/art/f_ink f_beast .webp 和 game/FlightArt.java"""
import numpy as np, cv2
from sheets import *


def ink(im, box, k=1.0, gain=1.06):
    """白纸上的墨：浓淡全放进透明度，颜色留白，画的时候想染什么色染什么色"""
    x0, y0, x1, y1 = box
    c = im[y0:y1, x0:x1]
    lum = c[..., :3].mean(-1)
    a = np.clip((247 - lum) / (247 - 26.0) * gain, 0, 1)
    f = np.ones(a.shape, np.float32)                  # 框边上别留硬切口
    m = 10
    r = np.clip(np.arange(m) / m, 0, 1)
    f[:m] *= r[:, None]; f[-m:] *= r[::-1][:, None]; f[:, :m] *= r[None]; f[:, -m:] *= r[::-1][None]
    return np.dstack([np.full(c.shape, 255.0)[..., :3], a * f * 255]).astype(np.float32)


def level(im, keep_from=None):
    """把弯着的长条拉直：每一列按墨的重心对齐"""
    a = im[..., 3]
    h, w = a.shape
    yy = np.arange(h)[:, None]
    c = (a * yy).sum(0) / np.maximum(a.sum(0), 1)
    good = a.sum(0) > 255 * 6
    c = np.interp(np.arange(w), np.where(good)[0], c[good])
    c = cv2.GaussianBlur(np.pad(c, 200, mode='reflect', reflect_type='odd')[None].astype(np.float32), (0, 0), 26)[0][200:-200]
    if keep_from:
        c[keep_from:] = c[keep_from] + (c[keep_from:] - c[keep_from]) * 0.35
    out = np.zeros((h + 160, w, 4), np.float32)
    f = im.copy()
    f[..., :3] *= f[..., 3:] / 255
    mx, my = np.meshgrid(np.arange(w, dtype=np.float32), np.arange(h + 160, dtype=np.float32))
    my = my - (h / 2 + 80) + c[None].astype(np.float32)
    out = cv2.remap(f, mx, my, cv2.INTER_CUBIC, borderValue=0)
    out[..., 3] = np.clip(out[..., 3], 0, 255)
    out[..., :3] = np.clip(out[..., :3] * 255 / np.maximum(out[..., 3:], 1), 0, 255)
    return out, h / 2 + 80


def sheet_ink():
    p = load('fly_ink')
    s = Sheet('f_ink', 1400, 1.0)
    s.add('SWORD', ink(p, (24, 60, 790, 222), gain=1.1), (430.0, 90.0), 0.86, 1 / 0.86)
    s.add('GATHER', ink(p, (840, 60, 1630, 236)), (430.0, 98.0), 0.7, 1 / 0.7)
    s.add('MELT', ink(p, (24, 288, 860, 502)), (440.0, 118.0), 0.6, 1 / 0.6)
    for i, b in enumerate(((950, 306, 1640, 366), (960, 400, 1510, 448), (980, 474, 1390, 506))):
        s.add('DRY%d' % i, ink(p, b), (0.5, 0.5), 0.8, 1.25)
    for i, b in enumerate(((44, 540, 226, 856), (236, 552, 418, 856), (424, 560, 580, 856), (586, 552, 784, 856))):
        s.add('WISP%d' % i, ink(p, b), (0.5, 0.5), 0.6, 1 / 0.6)
    for i, b in enumerate(((860, 572, 1110, 744), (996, 760, 1112, 872), (1140, 690, 1256, 792))):
        s.add('SPLAT%d' % i, ink(p, b), (0.5, 0.5), 0.7, 1 / 0.7)
    s.add('RING', ink(p, (1315, 558, 1650, 876)), (0.5, 0.5), 0.8, 1.25)
    d = load('fly_dragon')
    for i, b in enumerate(((925, 745, 1350, 905), (1262, 694, 1625, 796), (1412, 800, 1645, 910))):
        s.add('CLOUD%d' % i, cut(ink(d, b), (0, 0, b[2] - b[0], b[3] - b[1]), pad=0)[:, ::-1], (0.5, 0.5), 0.6, 1 / 0.6)
    return s.save(90)


def sheet_beast():
    s = Sheet('f_beast', 1600, 1.0)
    d = white(load('fly_dragon'), 244, holes=60, guard=((445, 165, 30),))
    s.add('HEAD', cut(d, (25, 28, 582, 366)), (300.0, 190.0), 0.62, 0.5 / 0.62)
    s.add('JAW', cut(d, (470, 276, 668, 358)), (12.0, 30.0), 0.62, 0.5 / 0.62)
    b, mid = level(cut(d, (163, 358, 1548, 558))[:, 6:-6])
    b = b[:, ::-1]
    over = 110                                        # 首尾搭上，身子要多长有多长
    t = np.linspace(0, 1, over)[None, :, None]
    t = t * t * (3 - 2 * t)
    head, tail = b[:, :over], b[:, -over:]
    al = tail[..., 3:] * (1 - t) + head[..., 3:] * t
    b2 = b[:, :-over].copy()
    b2[:, :over, :3] = (tail[..., :3] * tail[..., 3:] * (1 - t) + head[..., :3] * head[..., 3:] * t) / np.maximum(al, 1)
    b2[:, :over, 3:] = al
    ys = np.where(b2[..., 3].max(1) > 10)[0]
    s.parts.append(('BODY', scale(b2[ys[0]:ys[-1] + 1], 0.62), 0.0, (mid - ys[0]) * 0.62, 0.5 / 0.62))
    q, mid = level(cut(d, (37, 548, 1210, 718)), 760)
    q = q[:, ::-1]
    s.add('TAIL', q, (q.shape[1] - 8.0, mid), 0.62, 0.5 / 0.62)
    for i, bx in enumerate(((44, 690, 278, 858), (252, 716, 504, 896), (506, 712, 716, 896), (692, 706, 882, 912))):
        s.add('CLAW%d' % i, cut(d, bx), ((190.0, 22.0), (210.0, 22.0), (160.0, 22.0), (120.0, 18.0))[i], 0.5, 0.5 / 0.5)
    s.add('WHISK0', cut(d, (655, 98, 995, 196)), (8.0, 88.0), 0.6, 0.5 / 0.6)
    s.add('WHISK1', cut(d, (636, 178, 1030, 264)), (8.0, 50.0), 0.6, 0.5 / 0.6)
    s.add('MANE0', cut(d, (1066, 50, 1345, 380))[:, ::-1], (258.0, 190.0), 0.5, 0.5 / 0.5)
    s.add('MANE1', cut(d, (1388, 50, 1648, 364))[:, ::-1], (238.0, 100.0), 0.5, 0.5 / 0.5)
    g = white(load('fly_goose'), 244, holes=40)
    body = cut(g, (20, 95, 725, 268))
    x, y = 610, 28                                    # 白脸颊压暗些，不然像张贴纸
    r = np.hypot(np.mgrid[0:body.shape[0], 0:body.shape[1]][1] - 628, (np.mgrid[0:body.shape[0], 0:body.shape[1]][0] - 42) * 1.2)
    k = np.clip((40 - r) / 14, 0, 1)[..., None] * np.clip((body[..., :3].mean(-1, keepdims=True) - 120) / 60, 0, 1)
    body[..., :3] *= 1 - 0.34 * k
    s.add('GOOSE', body, (400.0, 62.0), 0.56, 0.42 / 0.56)
    s.add('WING0', cut(g, (1252, 40, 1658, 222))[:, ::-1], (382.0, 74.0), 0.6, 0.5 / 0.6)
    s.add('WING1', cut(g, (744, 20, 1252, 250))[:, ::-1], (458.0, 84.0), 0.56, 0.42 / 0.56)
    s.add('FAN', cut(g, (56, 314, 312, 442)), (128.0, 12.0), 0.5, 0.42 / 0.5)
    for i, b in enumerate(((370, 316, 456, 476), (480, 256, 574, 464), (634, 288, 702, 474))):
        s.add('PLUME%d' % i, cut(g, b), (0.5, 0.5), 0.36)
    w = white(load('fly_kun'), 246, holes=10, guard=((160, 330, 130), (330, 360, 90), (560, 350, 80), (860, 320, 200), (1060, 300, 110)))
    f, m, t = cut(w, (20, 18, 648, 424), pad=0), cut(w, (656, 140, 1162, 380), pad=0), cut(w, (1172, 38, 1660, 380), pad=0)
    L = np.zeros((420, 1640, 4), np.float32)

    def lay(im, x, y):
        a = im[..., 3:] / 255
        r = L[y:y + im.shape[0], x:x + im.shape[1]]
        na = a + r[..., 3:] / 255 * (1 - a)
        r[..., :3] = (im[..., :3] * a + r[..., :3] * r[..., 3:] / 255 * (1 - a)) / np.maximum(na, 1e-3)
        r[..., 3:] = na * 255
    def fade(im, n=34):                               # 右边那道切口化开，接缝和描边就都看不见了
        a = (im[..., 3] > 40).astype(np.uint8)
        last = np.where(a.any(1), a.shape[1] - 1 - a[:, ::-1].argmax(1), 0).astype(np.float32)
        last = np.where((last > a.shape[1] - 60) & (np.arange(a.shape[0]) < 366), last, a.shape[1] + 200)
        x = np.arange(a.shape[1])[None]
        im = im.copy()
        im[..., 3] *= np.clip((last[:, None] - 5 - x) / n, 0, 1) ** 1.2
        return im
    f, m = fade(f), fade(m)
    lay(t, 1172 - 20 - 102 - 104, 38 - 18 - 7)
    lay(m, 656 - 20 - 102, 140 - 18)
    lay(f, 0, 0)
    L = trim(L)[0][:, ::-1]
    print('kun', L.shape)
    s.add('KUN', L, (L.shape[1] - 330.0, 235.0), 0.9, 0.62 / 0.9)
    wv = white(load('fly_kun'), 250)
    for i, b in enumerate(((38, 680, 370, 885), (378, 695, 716, 878), (730, 706, 968, 850))):
        s.add('WAVE%d' % i, cut(wv, b), (0.5, 0.72), 0.8, 1.0)
    for i, b in enumerate(((1012, 720, 1165, 872), (1200, 718, 1406, 850), (1440, 706, 1642, 870))):
        s.add('PUFF%d' % i, cut(wv, b), (0.5, 0.5), 0.8, 1.0)
    return s.save(91)


if __name__ == '__main__':
    java('FlightArt', '飞行道具的素材表', [('', 'INK', sheet_ink()), ('', 'BEAST', sheet_beast())])
