"""把 Cycles 出的图收成手绘的样子：压对比、分笔触（Kuwahara）、勾深色的边。post(name, ...) 返回 RGBA uint8。"""
import os, numpy as np, cv2
from PIL import Image
IN = os.environ.get('BAKE_OUT', os.path.join(os.path.dirname(os.path.abspath(__file__)), 'out'))
def kuwa(img, r):
    """四象限取方差最小的那块均值；分通道预乘过的图"""
    f = img.astype(np.float32); k = r + 1; lum = f[..., :3].mean(-1); best = None; bv = None
    m = cv2.boxFilter(f, -1, (k, k), borderType=cv2.BORDER_REPLICATE); l = cv2.boxFilter(lum, -1, (k, k), borderType=cv2.BORDER_REPLICATE); l2 = cv2.boxFilter(lum * lum, -1, (k, k), borderType=cv2.BORDER_REPLICATE); v = l2 - l * l
    h = r // 2 + r % 2; num = 0; den = 0
    for dx, dy in ((-h, -h), (h, -h), (-h, h), (h, h), (0, -h), (0, h), (-h, 0), (h, 0)):
        mm = np.roll(m, (dy, dx), (0, 1)); vv = np.roll(v, (dy, dx), (0, 1)); w = 1.0 / (1e-5 + np.maximum(vv, 0)) ** 4; w = np.minimum(w, 1e18)[..., None]; num = num + mm * w; den = den + w
    return num / den
def post(name, r=3, ink=0.75, sat=1.12, gain=0.92, gamma=1.12, line=0.5, lift=(0, 0, 0), inkc=(0.10, 0.07, 0.12), raw=False, crease=0.55, tile=False):
    a = np.asarray(Image.open(f'{IN}/{name}.png').convert('RGBA')).astype(np.float32) / 255; n = np.asarray(Image.open(f'{IN}/{name}_n.png').convert('RGBA')).astype(np.float32) / 255
    pad = 32 if tile else 8; mode = 'wrap' if tile else 'constant'
    a = np.pad(a, ((8, 8), (pad, pad), (0, 0)), 'constant') if not tile else np.pad(np.pad(a, ((8, 8), (0, 0), (0, 0)), 'edge'), ((0, 0), (pad, pad), (0, 0)), 'wrap')
    n = np.pad(n, ((8, 8), (pad, pad), (0, 0)), 'constant') if not tile else np.pad(np.pad(n, ((8, 8), (0, 0), (0, 0)), 'edge'), ((0, 0), (pad, pad), (0, 0)), 'wrap')
    A = a[..., 3:4]; rgb = a[..., :3]; pre = np.concatenate([rgb * A, A], -1)
    q = kuwa(pre, r) if r else pre; AA = np.clip(q[..., 3:4], 0, 1); c = q[..., :3] / np.maximum(AA, 1e-3); c = np.clip(c, 0, 1)
    c = np.clip(c * gain, 0, 1) ** gamma; g = c @ np.array([0.3, 0.55, 0.15], np.float32); c = np.clip(g[..., None] + (c - g[..., None]) * sat, 0, 1); c = c * c * (3 - 2 * c) * 0.45 + c * 0.55
    nn = n[..., :3] * n[..., 3:4]; e = 0
    for dx, dy in ((1, 0), (0, 1), (1, 1), (1, -1)): d = np.abs(nn - np.roll(nn, (dy, dx), (0, 1))).sum(-1); e = np.maximum(e, d)
    e = cv2.GaussianBlur(np.clip((e - 0.34) * 2.2, 0, 1), (0, 0), line); al = A[..., 0]; er = cv2.erode(cv2.GaussianBlur(al, (0, 0), 0.6), np.ones((3, 3), np.uint8)); sil = np.clip(al - er, 0, 1); sil = cv2.GaussianBlur(np.clip(sil * 1.6, 0, 1), (0, 0), line)
    k = np.clip(np.maximum(e * crease, sil * ink) * 1.25, 0, 0.92)[..., None]; c = c * (1 - k) + np.array(inkc, np.float32) * k * 1.0 + np.array(lift, np.float32)
    al2 = np.clip(np.maximum(AA[..., 0], 0), 0, 1); out = np.dstack([np.clip(c, 0, 1), al2]); out = out[8:-8, pad:-pad]
    return (out * 255 + 0.5).astype(np.uint8)
if __name__ == '__main__':
    import sys
    for n in sys.argv[1:]: Image.fromarray(post(n)).save(f'{IN}/p_{n}.png')
