#!/usr/bin/env python3
"""把烘好的摆件、路面、风筝、飞剑、鹤羽收进图集，写出 game/DecorCut.java。先跑 sets.py 把图烘出来，再跑这个。
SKIM=仓库 BAKE_OUT=烘出来的图在哪儿 ART=原图在哪儿 python3 tools/art/bake/pack.py"""
import os, sys, math
import numpy as np, cv2
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE); sys.path.insert(0, os.path.dirname(HERE))
import post as P
ROOT = os.environ.get('SKIM') or os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
ART = ROOT + '/app/src/main/assets/art'
FEATHER = os.path.join(os.environ.get('ART') or os.path.dirname(HERE), 'demon.jpeg')          # 剑魔拆件图：鹤羽从里头那根散羽改色而来
def bleed(im):
    solid = im[..., 3] > 24; lab = cv2.distanceTransformWithLabels((~solid).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)[1]; ys, xs = np.where(solid); t = np.zeros((lab.max() + 1, 2), np.int32); t[lab[ys, xs]] = np.stack([ys, xs], 1); s = t[lab]; im = im.copy(); im[..., :3] = im[s[..., 0], s[..., 1], :3]; return im
def shrink(im, w, h):
    f = im.astype(np.float32); f[..., :3] *= f[..., 3:] / 255; f = cv2.resize(f, (w, h), interpolation=cv2.INTER_AREA); f[..., :3] = np.clip(f[..., :3] * 255 / np.maximum(f[..., 3:], 1e-3), 0, 255); return np.clip(f + .5, 0, 255).astype(np.uint8)
def save(n, im, q=90): p = f'{ART}/{n}.webp'; Image.fromarray(im, 'RGBA').save(p, quality=q, method=6, exact=True); print(n, im.shape[1], im.shape[0], os.path.getsize(p) // 1024, 'KB')
def trim(im): ys, xs = np.where(im[..., 3] > 6); return im[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
def crane():
    """鹤羽三种：初级飞羽（梢上发黑）、次级飞羽、覆羽。羽根在左"""
    a = np.asarray(Image.open(FEATHER).convert('RGBA')).astype(np.float32); f = a[570:646, 2335:2628]; low = f[..., :3].min(-1); m = (low > 238).astype(np.uint8); n, lab, st, _ = cv2.connectedComponentsWithStats((1 - m).astype(np.uint8)); k = 1 + st[1:, 4].argmax(); al = cv2.GaussianBlur((lab == k).astype(np.float32), (0, 0), 0.8); g = f[..., :3] @ np.array([0.3, 0.55, 0.15]); g = np.clip((g - g[lab == k].min()) / (np.percentile(g[lab == k], 96) - g[lab == k].min()), 0, 1); u = np.linspace(0, 1, f.shape[1])[None]; out = {}
    def tone(k0): c0 = np.array([118, 112, 150.]); c1 = np.array([255, 253, 255.]); t = (g ** 0.62)[..., None]; return c0 * (1 - t) + c1 * t
    w = tone(0); dark = np.array([30, 24, 44.]) * (0.55 + 1.3 * g[..., None]); t = np.clip((u - 0.50) / 0.20, 0, 1)[..., None]; t = t * t * (3 - 2 * t); r = trim(np.dstack([w * (1 - t) + dark * t, al * 255]).clip(0, 255).astype(np.uint8)); out['crane_prim'] = shrink(r, 168, round(r.shape[0] * 168 / r.shape[1] * 1.15)); s = trim(np.dstack([w, al * 255]).clip(0, 255).astype(np.uint8)); out['crane_sec'] = shrink(s, 132, round(s.shape[0] * 132 / s.shape[1] * 1.45)); out['crane_cov'] = shrink(s, 72, 27); return out
# 名字：世界里多高（飞剑按多长）
TALL = dict(ruin_col0=400, ruin_col1=500, ruin_arch=600, ruin_pile=165, dock_lamp=300, dock_rail=116, dock_crate=158, root_arch=610, root_twist=440, root_log=146, cry_0=370, cry_1=290, cry_2=232, flo_0=205, flo_1=225, flo_2=120, pav_0=470, pav_1=600, lampion=66, cave_pil0=900, cave_pil1=880, cave_mite0=290, cave_mite1=185, cave_shroom=132, fly_sword=62, fly_kite=250, crane_prim=0, crane_sec=0, crane_cov=0)
R = dict(cry_0=2, fly_sword=1); STAND = lambda n: not n.startswith(('fly', 'lamp', 'crane', 'cave_pil'))
def main():
    extra = crane(); k = Image.open(os.path.join(HERE, 'kite.png')).convert('RGBA'); extra['fly_kite'] = trim(np.asarray(k)); parts = []
    for n, tall in TALL.items():
        im = extra.get(n) if n in extra else P.post(n, R.get(n, 2), **(dict(gamma=1.45, gain=1.0, sat=1.25, ink=0.9) if n == 'fly_sword' else {}))
        if not n in extra: im = trim(im)
        if STAND(n): h = im.shape[0]; f = np.clip((h - 1 - np.arange(h)) / 9.0, 0, 1); im = im.copy(); im[..., 3] = (im[..., 3] * f[:, None]).astype(np.uint8)
        k = tall * 1.18 / im.shape[0] if tall else 1
        if k < 1: im = shrink(im, max(4, round(im.shape[1] * k)), round(im.shape[0] * k))
        parts.append((n, im, tall / im.shape[0] if tall else 1.0))
    order = sorted(range(len(parts)), key=lambda i: -parts[i][1].shape[0]); W = 2040; x = y = 3; row = 0; at = {}
    # 一排排放；矮的往前头的空里塞
    shelf = []
    for i in order:
        h, w = parts[i][1].shape[:2]
        for s in shelf:
            if s[2] + w + 4 <= W and h <= s[1]: at[i] = (s[2], s[0]); s[2] += w + 5; break
        else: yy = shelf[-1][0] + shelf[-1][1] + 5 if shelf else 3; shelf.append([yy, h, 3 + w + 5]); at[i] = (3, yy)
    H = shelf[-1][0] + shelf[-1][1] + 3; sheet = np.zeros((H, W, 4), np.uint8); rows = []
    for i, (n, im, k) in enumerate(parts): x, y = at[i]; sheet[y:y + im.shape[0], x:x + im.shape[1]] = im; rows.append('{%d, %d, %d, %d, %.3ff}' % (x, y, x + im.shape[1], y + im.shape[0], k))
    save('d_props', bleed(sheet), 90)
    # 长条：都收进一张 1024 宽、左右接得上的图里。脚踩线在第几行
    STRIPS = [('road_ruins', 42), ('road_planks', 12), ('road_roots', 34), ('road_crystal', 36), ('road_bloom', 55), ('road_tiles', 6), ('beam', 0), ('cave_ceil', 0), ('cave_wall', 0)]
    ims = []; tab = []; y = 6
    for n, walk in STRIPS:
        im = P.post(n, 2, tile=True)
        if im.shape[1] != 1024:
            h = round(im.shape[0] * 1024 / im.shape[1]); wide = np.concatenate([im[:, -8:], im, im[:, :8]], 1); q = shrink(wide, round(wide.shape[1] * 1024 / im.shape[1]), h) if im.shape[1] > 1024 else cv2.resize(wide, (round(wide.shape[1] * 1024 / im.shape[1]), h), interpolation=cv2.INTER_CUBIC); o = (q.shape[1] - 1024) // 2; im = q[:, o:o + 1024]
        pad = np.zeros((im.shape[0] + 16, 1024, 4), np.uint8); pad[8:-8] = im
        if n in ('cave_wall', 'cave_ceil', 'road_tiles', 'road_planks'): pad[:8] = im[0]
        if n == 'cave_wall': pad[-8:] = im[-1]
        ims.append(pad); tab.append((y + 8, y + 8 + im.shape[0], walk)); y += pad.shape[0]
    big = np.zeros((y + 6, 1024, 4), np.uint8); yy = 6
    for im in ims: big[yy:yy + im.shape[0]] = im; yy += im.shape[0]
    solid = big[..., 3] > 24; b3 = np.concatenate([big[:, -40:], big, big[:, :40]], 1); b3 = bleed(b3); save('d_strips_t', b3[:, 40:-40], 90)
    o = ['package io.github.capsopasme.decay.game;', '', '// 由 tools/art/bake/pack.py 生成，别手改', '', '/** 地貌、幽洞、飞行道具的素材表 */', 'final class DecorCut {', '    static final int ' + ', '.join('%s = %d' % (n.upper(), i) for i, n in enumerate(TALL)) + ';', '    /** {u0, v0, u1, v1, 一个像素几个世界单位} */', '    static final float[][] AT = {', '            ' + ',\n            '.join(rows) + '};', '    static final int ' + ', '.join('S_%s = %d' % (n.split('_')[-1].upper(), i) for i, (n, _) in enumerate(STRIPS)) + ';', '    /** 长条那张图里：从第几行到第几行、脚踩线在它里头第几行 */', '    static final int[][] STRIP = {' + ', '.join('{%d, %d, %d}' % t for t in tab) + '};', '}', '']
    open(ROOT + '/app/src/main/java/io/github/capsopasme/decay/game/DecorCut.java', 'w').write('\n'.join(o))
if __name__ == '__main__': main()
