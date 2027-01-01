#!/usr/bin/env python3
"""鬼域的素材收口：ghost.py 烘出来的颜色、法线、远近三张合起来，蒙雾、点月亮、过一遍手绘笔触，裁成游戏用的图。
BAKE_OUT=烘出来的图在哪儿 python3 tools/art/make_ghost.py [far|mid|road|items]
产物：assets/art 下的 ghost_far、ghost_eye、ghost_mid、ghost_road_t、s_ghost，和 game/GhostCut.java。"""
import os, sys
import numpy as np, cv2
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, os.path.join(HERE, 'bake'))
from post import kuwa
ROOT = os.path.dirname(os.path.dirname(HERE)); IN = os.environ.get('BAKE_OUT', os.path.join(HERE, 'bake', 'out')); OUT = os.environ.get('GHOST_OUT', os.path.join(ROOT, 'app/src/main/assets/art'))
def read(n): return np.asarray(Image.open(f'{IN}/{n}.png').convert('RGBA')).astype(np.float32) / 255
def ss(a, b, x): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
def noise(h, w, cell, seed, tile=False):
    """一层平滑的噪声；tile 左右接得上"""
    g = np.random.default_rng(seed); nx, ny = int(np.ceil(w / cell[0])) + (0 if tile else 3), int(np.ceil(h / cell[1])) + 3; a = g.random((ny, nx)).astype(np.float32); x = np.arange(w) / (w / nx if tile else cell[0]); y = np.arange(h) / cell[1]; i = x.astype(int); j = y.astype(int); u = x - i; v = (y - j)[:, None]; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v); p = lambda k: a[:, k % nx]
    r0 = p(i) * (1 - u) + p(i + 1) * u; return r0[j] * (1 - v) + r0[j + 1] * v
def fbm(h, w, cell, seed, o=5, tile=False): return sum(0.5 ** (k + 1) * noise(h, w, (max(2, cell[0] / 2 ** k), max(2, cell[1] / 2 ** k)), seed + k * 7, tile) for k in range(o)) / (1 - 0.5 ** o)
C = lambda c: np.array([c >> 16 & 255, c >> 8 & 255, c & 255], np.float32) / 255
def mix(a, b, t): return a * (1 - t) + b * t
def paint(rgb, a, r):
    """笔触：预乘以后过 Kuwahara"""
    q = kuwa(np.dstack([rgb * a[..., None], a]), r); al = np.clip(q[..., 3], 0, 1); return np.clip(q[..., :3] / np.maximum(al[..., None], 1e-3), 0, 1), al
def lines(n, a, line=0.6, crease=0.5, sil=0.7):
    nn = n[..., :3] * n[..., 3:4]; e = 0
    for dx, dy in ((1, 0), (0, 1), (1, 1), (1, -1)): e = np.maximum(e, np.abs(nn - np.roll(nn, (dy, dx), (0, 1))).sum(-1))
    e = cv2.GaussianBlur(np.clip((e - 0.30) * 2.0, 0, 1), (0, 0), line); er = cv2.erode(a, np.ones((3, 3), np.uint8)); s = cv2.GaussianBlur(np.clip((a - er) * 1.6, 0, 1), (0, 0), line); return np.clip(np.maximum(e * crease, s * sil), 0, 0.9)[..., None]
def save(im, name, q=90):
    im = np.clip(im, 0, 1); Image.fromarray((im * 255 + 0.5).astype(np.uint8)).save(f'{OUT}/{name}.webp', quality=q, method=6); print(name, im.shape[1], im.shape[0], os.path.getsize(f'{OUT}/{name}.webp') // 1024, 'KB')
def see(im, name): Image.fromarray((np.clip(im, 0, 1) * 255).astype(np.uint8)).convert('RGB').save(f'/tmp/o/{name}.jpg', quality=92)

# ------------------------------------------------ 远景
ZEN, SKYM, LOW, FOG, DEEP = C(0x060D16), C(0x123039), C(0x5F9188), C(0x6E9C92), C(0x0A161B)
def heaven(h, w, k):
    """天：往下越来越惨绿；一轮白得发青的月亮悬在她唇上"""
    y = np.linspace(0, 1, h)[:, None, None]; c = mix(ZEN, SKYM, ss(0.05, 0.36, y)); c = mix(c, LOW, ss(0.26, 0.66, y)) * np.ones((1, w, 1), np.float32)
    f = fbm(h, w, (520 * k, 90 * k), 3); g = fbm(h, w, (260 * k, 46 * k), 19); cl = ss(0.50, 0.74, f)[..., None]; c = mix(c, mix(C(0x0B1B25), C(0x2A5057), ss(0.3, 0.75, g)[..., None]), cl * 0.75 * ss(0.75, 0.25, y))
    gx, gy = np.meshgrid(np.arange(w, dtype=np.float32), np.arange(h, dtype=np.float32)); mx, my, r = MOON[0] * k, MOON[1] * k, MOON[2] * k; d = np.hypot(gx - mx, gy - my)[..., None]
    c = c + C(0x9CD0BE) * (0.46 * np.exp(-np.maximum(d - r, 0) / (70 * k)) + 0.30 * np.exp(-np.maximum(d - r, 0) / (260 * k))) * (1 - 0.35 * cl)
    u, v = (gx - mx) / r, (gy - my) / r; z = np.sqrt(np.maximum(0, 1 - u * u - v * v)); m = fbm(h, w, (120 * k, 100 * k), 41); m2 = fbm(h, w, (38 * k, 34 * k), 57); disc = mix(C(0xEDF4E4), C(0x9DB8A8), ss(0.44, 0.72, m)[..., None] * 0.62); disc = mix(disc, C(0xF8FBEF), ss(0.55, 0.75, m2)[..., None] * 0.3) * (0.66 + 0.20 * z[..., None])
    on = ss(1.0, 1 - 1.6 / r, d / r); veil = ss(0.46, 0.70, fbm(h, w, (420 * k, 26 * k), 77))[..., None] * ss(0.1, 0.9, v)[..., None]; c = mix(c, mix(disc, C(0x86B5A8), veil * 0.55), on)
    return c, d, r
MOON = (985, 176, 82)
def far(tag='far_shut'):
    a, n, d = read(tag), read(tag + '_n'), read(tag + '_d')[..., 0]; h, w = a.shape[:2]; k = w / 1792; sky, md, mr = heaven(h, w, k); al = a[..., 3]; rgb = np.clip(a[..., :3] * 1.20, 0, 1) ** 1.05; lit = np.exp(-md / (620 * k)); rgb = rgb * (0.62 + 0.75 * lit) * C(0xE6FFF2)
    rgb, al = paint(rgb, np.maximum(al, ss(0.50, 0.57, np.linspace(0, 1, h)[:, None])), max(2, round(3 * k))); ink = lines(n, al, 0.7, 0.35, 0.25); rgb = mix(rgb, C(0x08131A), ink)
    y = np.linspace(0, 1, h)[:, None]; fg = fbm(h, w, (420 * k, 70 * k), 5); fg2 = fbm(h, w, (190 * k, 40 * k), 23)
    air = np.clip((d - 0.06) * 0.95, 0, 0.72); low = ss(0.36, 0.80, y + 0.16 * (fg - 0.5) + 0.06 * (fg2 - 0.5)); fogc = mix(C(0x31575A), FOG, ss(0.2, 0.9, lit + 0.25 * (fg[..., None] - 0.5)))
    hot = (a[..., 0] > 0.8) & (a[..., 2] < 0.55) & (a[..., 1] < 0.8); hot = cv2.GaussianBlur(hot.astype(np.float32), (0, 0), 1.0 * k + 0.3)[..., None]
    c = mix(rgb, fogc, np.clip(air[..., None] + low[..., None] * 0.94, 0, 0.97)); c = mix(c, C(0xF0432C), hot * 0.95); c = mix(sky, c, al[..., None])
    c = mix(c, fogc * mix(1.0, 0.42, ss(0.62, 1.0, y))[..., None], (ss(0.50, 0.78, y + 0.22 * (fg - 0.5)) * 0.96)[..., None]); hg = cv2.GaussianBlur(hot[..., 0], (0, 0), 14 * k)[..., None]; c = c + C(0xC83A28) * hg * 0.8
    for i, (yy, s, t) in enumerate(((0.47, 88, 0.30), (0.56, 131, 0.42), (0.66, 197, 0.5))): b = ss(0.50, 0.78, fbm(h, w, (560 * k, 34 * k), s)) * np.exp(-((y - yy) / 0.045) ** 2); c = mix(c, mix(fogc, C(0xA8CFC0), 0.35), (b * t)[..., None])
    return np.clip(c + (np.random.default_rng(1).random((h, w, 1)).astype(np.float32) - 0.5) * 0.012, 0, 1)           # 一点颗粒：暗处的过渡不断层
# ------------------------------------------------ 山的眼睛
EYE = (610, 236, 900, 556)                                     # 在 1792 宽的远景里
def eye():
    """合着、半睁、睁开三张都走一遍同样的工序，只裁眼睛那一块，四边化开；游戏里叠在远景上"""
    shut = far('far_shut'); h, w = shut.shape[:2]; k = w / 1792; x0, y0, x1, y1 = (int(round(q * k)) for q in EYE); out = []
    for tag in ('far_half', 'far_open'):
        c = far(tag); d = np.abs(c - shut).max(-1); m = ss(0.012, 0.05, cv2.GaussianBlur(cv2.dilate(d, np.ones((9, 9), np.uint8)), (0, 0), 4)); gy, gx = np.mgrid[0:h, 0:w]; b = ss(0, 26, np.minimum(np.minimum(gx - x0, x1 - gx), np.minimum(gy - y0, y1 - gy))); out.append(np.dstack([c, m * b])[y0:y1, x0:x1])
    return np.vstack(out)
# ------------------------------------------------ 中景：湖岸和倒影
def mid():
    a, n, d = read('mid'), read('mid_n'), read('mid_d')[..., 0]; h, w = a.shape[:2]; al = a[..., 3]; d = cv2.GaussianBlur(d * al, (0, 0), 5) / np.maximum(cv2.GaussianBlur(al, (0, 0), 5), 1e-3); rgb = np.clip(a[..., :3] * 1.25, 0, 1); yy = np.arange(h)[:, None] / h; Y0 = WATER / 520 * h; T = 3
    tile = lambda q: np.tile(q, (1, T) + (1,) * (q.ndim - 2)); hot = (a[..., 0] > 0.55) & (a[..., 2] < a[..., 0] * 0.45); hot = hot.astype(np.float32); lamp = ((a[..., :3].min(-1) > 0.62) & (al > 0.5)).astype(np.float32)
    R, A = paint(tile(rgb), tile(al), 2); ink = lines(tile(n), tile(al), 0.6, 0.35, 0.3); R = mix(R, C(0x050D12), ink); R, A = R[:, w:2 * w], A[:, w:2 * w]; fg = fbm(h, w, (300, 60), 9, tile=True)
    land = (np.arange(h)[:, None] < Y0).astype(np.float32); air = np.clip((d - 0.10) * 1.15, 0, 0.66) * land; fogc = C(0x5A8880); R = mix(R, mix(C(0x35595A), fogc, fg[..., None]), air[..., None]); shore = np.exp(-((np.arange(h)[:, None] - Y0 + 6) / 46) ** 2) * (0.25 + 0.5 * ss(0.4, 0.7, fg)); R = mix(R, fogc, shore[..., None] * land[..., None] * 0.8)
    red = mix(C(0x8A1F18), C(0xE8402A), ss(0.3, 0.9, a[..., 0])[..., None]); R = mix(R, red, (cv2.GaussianBlur(hot, (0, 0), 0.8) * mix(0.55, 1, land))[..., None]); halo = np.roll(cv2.GaussianBlur(np.tile(lamp, (1, 3)), (0, 0), 16)[:, w:2 * w], 0)
    water = 1 - land; dep = np.clip((np.arange(h)[:, None] - Y0) / (h - Y0), 0, 1); tone = R.mean(-1, keepdims=True); R = mix(R, R * C(0xB8E0D8) * 0.92, water[..., None]); Aw = A * (1 - ss(0.42, 1.0, dep)) ; rip = 0.5 + 0.5 * np.sin(np.arange(h)[:, None] * 0.9 + 3 * fbm(h, w, (80, 8), 15, tile=True)); R = R * (1 + water[..., None] * 0.10 * (rip[..., None] - 0.5)); A = np.where(land > 0, A, Aw); R = np.where((water > 0)[..., None], np.clip((R - 0.17) * 1.55 + 0.17, 0, 1), R); R = R + C(0xD8F0DC) * halo[..., None] * np.array([0.9]) * (0.6 * land + 0.25 * water)[..., None]
    A = np.maximum(A, np.clip(halo * 1.1, 0, 0.5) * land); return np.dstack([np.clip(R, 0, 1), np.clip(A, 0, 1)])
WATER = 311
# ------------------------------------------------ 路
def rust(rgb, k=1.0):
    """红只留暗红：绸子、漆都像放旧了的血"""
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]; m = ss(0.06, 0.28, r - np.maximum(g, b))[..., None] * k; y = (0.5 * r + 0.3 * g + 0.2 * b)[..., None]; return mix(rgb, np.clip(y * C(0xF04438) * 1.15, 0, 1), m * 0.55)
def road():
    a, n = read('road'), read('road_n'); h, w = a.shape[:2]; rgb = np.clip(a[..., :3] * 1.22, 0, 1); al = a[..., 3]; tile = lambda q: np.concatenate([q[:, -64:], q, q[:, :64]], 1); R, A = paint(tile(rgb), tile(al), 2); R = mix(R, C(0x050C10), lines(tile(n), tile(al), 0.55, 0.45, 0.3)); R, A = R[:, 64:-64], A[:, 64:-64]
    return np.dstack([rust(R), A])
# ------------------------------------------------ 摆件
ITEMS = ['isle_big', 'isle_mid', 'isle_small', 'lamp_pole', 'banner', 'willow', 'lily_a', 'lily_b', 'chair', 'dresser', 'door', 'rocks', 'parasol', 'slipper', 'doll_girl', 'doll_boy', 'head_girl_a', 'head_girl_b', 'head_girl_c', 'head_boy_a', 'head_boy_b', 'head_boy_c', 'w_bearer', 'w_lamp', 'w_horn', 'w_sedan', 'reach', 'bits']
def item(name):
    a, n = read(name), read(name + '_n'); al = a[..., 3]; rgb = np.clip(a[..., :3] * 1.18, 0, 1); small = name.startswith(('head', 'w_', 'bits', 'slipper')); R, A = paint(rgb, al, 1 if small else 2); R = mix(R, C(0x060D12), lines(n, al, 0.5, 0.5, 0.45)); R = rust(R)
    if name.startswith(('isle', 'reach')): h = A.shape[0]; A = A * ss(h - 1, h - 80, np.arange(h))[:, None]    # 手腕往下化进雾里
    return np.dstack([R, A])
def pack(parts, W):
    """一排一排地码：高的先放"""
    order = sorted(range(len(parts)), key=lambda i: -parts[i].shape[0]); pos = [None] * len(parts); shelves = []; H = 2
    for i in order:
        h, w = parts[i].shape[:2]
        for s_ in shelves:
            if s_[1] + w + 4 <= W and h <= s_[2]: pos[i] = (s_[1], s_[0]); s_[1] += w + 4; break
        else: shelves.append([H, 2 + w + 4, h]); pos[i] = (2, H); H += h + 4
    sheet = np.zeros((H, W, 4), np.float32)
    for (x, y), p in zip(pos, parts): sheet[y:y + p.shape[0], x:x + p.shape[1]] = p
    return sheet, pos
def bleed(im):
    """透明的地方把颜色往外延几像素，缩小了边上不发黑"""
    c = im[..., :3].copy(); a = (im[..., 3] > 0.02).astype(np.float32)
    for r in (1.2, 2.5, 5): b = cv2.GaussianBlur(c * a[..., None], (0, 0), r); m = cv2.GaussianBlur(a, (0, 0), r); fill = b / np.maximum(m, 1e-4)[..., None]; c = np.where((a > 0)[..., None], c, np.where((m > 1e-3)[..., None], fill, c)); a = np.maximum(a, (m > 1e-3).astype(np.float32))
    return np.dstack([c, im[..., 3]])
def atlas():
    import json
    parts, rows = [], []
    for name in ITEMS + ['ash']:
        im = item('bits' if name == 'ash' else name); im = im * ((np.arange(im.shape[1]) < im.shape[1] * 0.5) == (name != 'ash'))[None, :, None] if name in ('bits', 'ash') else im; x0, x1, z0, z1, ppu, tilt = json.load(open(f"{IN}/{'bits' if name == 'ash' else name}.json")); h, w = im.shape[:2]; ys, xs = np.where(im[..., 3] > 0.02); t, b, l, r = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1
        foot = ((z1 - z0) / 2 + (z0 + z1) / 2 * np.cos(np.radians(tilt))) * ppu; parts.append(im[t:b, l:r]); rows.append((name, w / 2 * 0 + (0 - x0) * ppu - l, foot - t))
    sheet, pos = pack(parts, 2048); save_a(bleed(sheet), 's_ghost'); out = []
    for (name, ax, ay), (x, y), p in zip(rows, pos, parts): out.append((name.upper(), x, y, x + p.shape[1], y + p.shape[0], ay, ax))
    return out, sheet
def save_a(im, name, q=92):
    im = np.clip(im, 0, 1); Image.fromarray((im * 255 + 0.5).astype(np.uint8)).save(f'{OUT}/{name}.webp', quality=q, method=6, exact=True); print(name, im.shape[1], im.shape[0], os.path.getsize(f'{OUT}/{name}.webp') // 1024, 'KB')
def over(im, bg=0x35575A): return im[..., :3] * im[..., 3:] + C(bg) * (1 - im[..., 3:])
JAVA = os.path.join(ROOT, 'app/src/main/java/io/github/capsopasme/decay/game/GhostCut.java')
if __name__ == '__main__':
    what = sys.argv[1:] or ['far', 'eye', 'mid', 'road', 'items']; os.makedirs(OUT, exist_ok=True)
    if 'far' in what: c = far(); see(c, 'gfar'); save(c, 'ghost_far', 88)
    if 'eye' in what: c = eye(); see(over(c, 0x000000), 'geye'); save_a(c, 'ghost_eye')
    if 'mid' in what: c = mid(); see(over(c), 'gmid'); save_a(bleed(c), 'ghost_mid', 90)
    if 'road' in what: c = road(); see(over(c), 'groad'); save_a(bleed(c), 'ghost_road_t', 90)
    if 'items' in what:
        out, sheet = atlas(); see(over(sheet), 'gitems'); names = ', '.join(f'{r[0]} = {i}' for i, r in enumerate(out)); walk = (7.31 / 2 + (-5.35 + 1.96) / 2 * np.cos(np.radians(25))) * 100
        body = ',\n'.join('            {%d, %d, %d, %d, %.1ff, 1f, %.1ff}' % r[1:] for r in out)
        open(JAVA, 'w').write('package io.github.capsopasme.decay.game;\n\n// 由 tools/art/make_ghost.py 生成，别手改\n\n/** 鬼域的素材表 */\nfinal class GhostCut {\n    static final int ' + names + ';\n    /** {左, 上, 右, 下, 脚踩的那一行离顶多远, 放大几倍, 脚踩的那一点离左边多远} */\n    static final float[][] ITEMS = {\n' + body + '};\n    /** 路面那张图：脚踩的那一行、宽、高 */\n    static final float[] ROAD = {%.1ff, 2800, 731};\n    /** 山的眼睛在远景里的位置（按 1792 宽）；上半张半睁、下半张全睁 */\n    static final float[] EYE = {%d, %d, %d, %d};\n    /** 中景里水岸那一行 */\n    static final int WATER = %d;\n}\n' % ((walk,) + EYE + (WATER,)))
        print(names)
