# 怪物零件拼图集：每组两张（_n 法线、_m 料子），写 webp 和 game/Limb.java
import os, sys, numpy as np
from PIL import Image
from sheet import load
import cv2
ROOT = os.environ.get('SKIM') or os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../..'))
ART = ROOT + '/app/src/main/assets/art'
SETS = [('m_foe', ['rag','w_helm','w_chest','w_paul','w_arm','w_fore','w_glaive','r_hood','r_ribs','r_claw','r_scythe','l_lamp','b_plate','b_head','k_body','k_wing','k_tail'], 1536),
        ('m_moth', ['m_body','m_abdo','m_ant','m_arm','m_claw','m_fore','m_hind'], 1024),
        ('m_wyrm', ['s_skull','s_jaw','s_vert','s_tail'], 1024),
        ('m_ring', ['c_mask','c_palm','c_fist','c_flick','c_grasp','c_blade','c_seg'], 1536)]
def grow(im, a):
    m = (a < 8).astype(np.uint8); o = im.astype(np.float32); w = (a[..., None] / 255.).astype(np.float32); c = o * w; w0 = w.copy()
    for k in (3, 5, 9, 17): c2 = cv2.blur(c, (k, k)); w2 = cv2.blur(w0[..., 0], (k, k))[..., None]; sel = (w[..., 0] < .02) & (w2[..., 0] > 1e-3); o[sel] = (c2 / np.maximum(w2, 1e-4))[sel]; c[sel] = o[sel] * .05; w[sel] = .05; w0 = w.copy()
    return np.clip(o + .5, 0, 255).astype(np.uint8)
rows, names, total = [], [], 0
for ai, (atlas, parts, W) in enumerate(SETS):
    items = []
    for p in parts:
        n = (load(p + '_n.pam') * 255 + .5).astype(np.uint8); m = (load(p + '_m.pam') * 255 + .5).astype(np.uint8); ax, ay, w, h = [float(v) for v in open(p + '.txt').read().split()]; a = n[..., 3] > 3
        ys = np.where(a.any(1))[0]; xs = np.where(a.any(0))[0]; y0, y1, x0, x1 = ys[0], ys[-1] + 1, xs[0], xs[-1] + 1; items.append((p, n[y0:y1, x0:x1], m[y0:y1, x0:x1], ax - x0, ay - y0))
    items.sort(key=lambda t: -t[1].shape[0]); P = 4; pos = []; shelf = []  # 一排排摆，矮的见缝插针
    H = 0; free = []
    for it in items:
        h, w = it[1].shape[0] + 2 * P, it[1].shape[1] + 2 * P; best = None
        for f in free:
            if f[2] >= w and f[3] >= h and (best is None or f[3] < best[3]): best = f
        if best is None: free.append([0, H, W, h]); best = free[-1]; H += h
        x, y, fw, fh = best; free.remove(best); pos.append((it, x + P, y + P)); free.append([x + w, y, fw - w, h]);
        if fh - h > 20: free.append([x, y + h, fw, fh - h]); 
    H = (H + 63) // 64 * 64; N = np.zeros((H, W, 4), np.uint8); M = np.zeros((H, W, 3), np.uint8); N[..., :3] = (128, 128, 255)
    for (p, n, m, ax, ay), x, y in pos:
        h, w = n.shape[:2]; pn = np.pad(n, ((P, P), (P, P), (0, 0))); pm = np.pad(m, ((P, P), (P, P), (0, 0))); N[y-P:y+h+P, x-P:x+w+P, :3] = grow(pn[..., :3], pn[..., 3]); N[y-P:y+h+P, x-P:x+w+P, 3] = pn[..., 3]; M[y-P:y+h+P, x-P:x+w+P] = grow(pm[..., :3], pm[..., 3])
        rows.append((p, ai, x, y, w, h, ax, ay))
    Image.fromarray(N, 'RGBA').save(f'{ART}/{atlas}.webp', quality=95, method=6, exact=True, alpha_quality=95); Image.fromarray(M, 'RGB').save(f'{ART}/{atlas}_v.webp', quality=88, method=6)
    s = [os.path.getsize(f'{ART}/{atlas}{t}.webp') // 1024 for t in ('', '_v')]; total += sum(s); print(atlas, W, H, s, 'KB')
order = {p: i for i, (_, ps, _) in enumerate(SETS) for p in ps}; ppu = float(os.environ.get('PPU', 54)); rows.sort(key=lambda r: (r[1], SETS[r[1]][1].index(r[0])))
o = ['package io.github.capsopasme.decay.game;', '', '/** 怪物的零件在图集里的位置，由 tools/sculpt/mpack.py 写出来，别手改。{@link #AT} 每行：图集、x、y、宽、高、转轴 x、y、每个单位几个图素 */', 'final class Limb {']
for i, r in enumerate(rows): o.append(f'    static final int {r[0].upper()} = {i};')
o += ['    static final String[] SHEETS = {%s};' % ', '.join('"%s"' % s[0] for s in SETS), '    static final float[][] AT = {', ',\n'.join('            {%d, %d, %d, %d, %d, %.1ff, %.1ff, %.2ff}' % (r[1], r[2], r[3], r[4], r[5], r[6], r[7], ppu * (.92 if r[0] in ('m_fore', 'm_hind') else 1)) for r in rows) + '};', '', '    private Limb() {', '    }', '}', '']
open(ROOT + '/app/src/main/java/io/github/capsopasme/decay/game/Limb.java', 'w').write('\n'.join(o)); print('total', total, 'KB')
