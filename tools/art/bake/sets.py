"""一件件摆件、一条条路面怎么搭。用法（要 Python 3.11 和 pip 装的 bpy）：
BAKE_OUT=图放哪儿 python3 tools/art/bake/sets.py [哪几件，不写就全烘]。风筝先跑 kite.py 画绢面。烘完跑 looks.py 和 pack.py。"""
import sys, json
from mats import *
from lib import _h
from ruins import column
W = 10.24                     # 一段能接上的路有多长（单位）
DO = {}
def job(f): DO[f.__name__] = f; return f
def tiles(fn):                # 左右接得上：同样的东西在两头各多摆一份
    for o in (-W, 0, W): fn(o)
STEM = lambda: flat((0.13, 0.08, 0.04))
WARM = dict(sky=(0.50, 0.60, 0.92), sk=0.55, sp=3.0, rp=1.4)

# ---- 遗迹
@job
def ruin_col0():
    light(**WARM); M = stone(); column(0, 0, 0, 5.2, 0.52, M, 3); rock((0.98, -0.2, 0.14), (0.42, 0.36, 0.30), M, 5); rock((-0.92, -0.3, 0.10), (0.30, 0.28, 0.22), M, 8)
    vine([(-0.55, -0.45, 0.1), (-0.35, -0.60, 1.2), (0.25, -0.62, 2.1), (0.45, -0.52, 3.0), (0.1, -0.58, 3.7)], 90, leaf(), STEM(), 0.16, seed=2); blades(-1.4, 1.4, -0.8, 0.2, 70, leaf((0.05, 0.12, 0.03), (0.28, 0.36, 0.10)), (0.2, 0.5), seed=3); shoot('ruin_col0', -1.6, 1.6, -0.1, 5.0, 96)
@job
def ruin_col1():
    light(**WARM); M = stone(); column(0, 0, 0, 4.7, 0.50, M, 9, False, True); dbox((0.55, 0, 5.55), (2.9, 1.0, 0.62), M, 4, (0, 0.035, 0), 0.05, 1.3); dbox((-0.1, 0, 6.0), (1.7, 1.15, 0.26), M, 7, (0, 0.03, 0), 0.05, 1.2)
    vine([(1.7, -0.5, 5.9), (1.75, -0.58, 5.2), (1.65, -0.55, 4.5), (1.78, -0.55, 3.8)], 46, leaf(), STEM(), 0.15, 0.14, 5); vine([(0.6, -0.55, 5.8), (0.55, -0.62, 5.0), (0.62, -0.6, 4.3)], 34, leaf(), STEM(), 0.14, 0.13, 8); vine([(-0.5, -0.5, 0.2), (-0.3, -0.6, 1.0), (0.1, -0.62, 1.7)], 40, leaf(), STEM(), 0.15, seed=12)
    rock((1.0, -0.25, 0.10), (0.34, 0.3, 0.24), M, 31); blades(-1.2, 1.6, -0.8, 0.2, 60, leaf((0.05, 0.12, 0.03), (0.28, 0.36, 0.10)), (0.2, 0.5), seed=5); shoot('ruin_col1', -1.5, 2.3, -0.1, 6.35, 92)
@job
def ruin_arch():
    light(**WARM); M = stone(); column(-2.3, 0, 0, 4.0, 0.46, M, 11, False, True); column(2.3, 0, 0, 4.0, 0.46, M, 17, False, True); g = np.random.default_rng(3)
    for k in range(13):
        if k in (3, 4): continue
        am = math.pi * (k + 0.5) / 13; R = 2.32; h = math.pi / 26 * 0.97; r0, r1 = R - 0.34, R + 0.36; P = []; n = 7
        base = [(r0, am - h), (r1, am - h), (r1, am + h), (r0, am + h)]
        o = dbox((math.cos(am) * R, 0.05 * g.normal(), 4.62 + math.sin(am) * R), (0.72, 0.88, 2 * R * math.sin(h) * 1.02), M, 40 + k, (0, -am, 0.02 * g.normal()), 0.05, 0.9)
    dbox((0.0, 0, 7.08), (0.62, 1.05, 0.95), M, 77, (0, 0.02, 0), 0.05, 0.6)
    vine([(2.3, -0.62, 0.2), (2.0, -0.62, 1.6), (2.5, -0.64, 2.8), (2.1, -0.66, 3.9), (2.0, -0.60, 5.2), (1.2, -0.60, 6.4), (0.3, -0.6, 7.0)], 210, leaf(), STEM(), 0.17, 0.26, 4); vine([(1.3, -0.55, 6.2), (1.2, -0.6, 5.4), (1.25, -0.6, 4.7)], 40, leaf(), STEM(), 0.14, 0.12, 6)
    rock((-1.1, -0.2, 0.2), (0.55, 0.45, 0.40), M, 21); rock((-0.45, -0.4, 0.08), (0.26, 0.24, 0.18), M, 23); blades(-3.1, 3.1, -0.8, 0.2, 130, leaf((0.05, 0.12, 0.03), (0.28, 0.36, 0.10)), (0.2, 0.5), seed=9); shoot('ruin_arch', -3.3, 3.3, -0.1, 7.75, 84)
@job
def ruin_pile():
    light(**WARM); M = stone()
    for x, y, z, r, a, sd in ((-1.0, 0, 0.55, 0.55, 0.2, 1), (0.35, 0.2, 0.52, 0.52, -0.5, 2), (-0.3, 0.1, 1.38, 0.50, 0.9, 3)):
        def fn(u, w, x=x, y=y, z=z, r=r, a=a, sd=sd):
            t = u * 2 * math.pi; q = r * (1 - 0.07 * (1 - np.abs(np.sin(t * 9)) ** 0.5)) * np.where((w < 0.03) | (w > 0.97), 0.0, 1); lx = np.cos(t) * q; lz = np.sin(t) * q; ly = (np.clip(w, 0.03, 0.97) - 0.5) * 1.05; k = 1 + 0.05 * fbm(np.stack([lx, ly, lz], -1) * 2 + sd, 4, sd); return np.stack([x + (lx * math.cos(a) - ly * math.sin(a)) * k, y + (lx * math.sin(a) + ly * math.cos(a)) * k, z + lz * k], -1)
        grid(110, 60, fn, True, M)
    dbox((1.6, -0.1, 0.42), (1.25, 1.1, 0.5), M, 6, (0.15, 0.42, 0.3), 0.05, 1.2); rock((-1.9, -0.3, 0.16), (0.40, 0.36, 0.30), M, 9); rock((0.9, -0.6, 0.10), (0.26, 0.24, 0.18), M, 10)
    vine([(-0.8, -0.45, 1.6), (-0.4, -0.62, 1.2), (0.1, -0.6, 0.8), (0.5, -0.6, 0.3)], 54, leaf(), STEM(), 0.16, 0.2, 5); blades(-2.3, 2.3, -0.9, 0.3, 120, leaf((0.05, 0.12, 0.03), (0.28, 0.36, 0.10)), (0.2, 0.55), seed=9); shoot('ruin_pile', -2.4, 2.4, -0.1, 2.2, 92)
@job
def road_ruins():
    light(**WARM); M = stone(moss=0.8, low=(-9, -8)); G = leaf((0.05, 0.12, 0.03), (0.28, 0.36, 0.10)); g = np.random.default_rng(5); rows = [(0.02, 0.34, [1.1, 0.9, 1.35, 0.8, 1.15, 1.05, 0.95, 1.3, 1.64], 0), (-0.36, 0.40, [1.5, 1.2, 1.75, 1.35, 1.6, 1.44, 1.4], 0.5), (-0.80, 0.46, [1.9, 1.6, 2.2, 1.7, 2.84], 0.2)]
    def row(o):
        for ri, (z, h, ws, off) in enumerate(rows):
            k = W / sum(ws); x = off
            for i, w in enumerate(ws):
                w *= k; r = np.random.default_rng(ri * 50 + i)
                dbox((o + x + w / 2, 0.02 * ri + 0.08 * r.normal() * (ri > 0), z - h / 2 + 0.02 * r.normal() * (ri == 0)), (w * 0.965, 1.6, h * 0.95), M, ri * 50 + i, (0.0, 0.012 * r.normal(), 0), 0.03, 0.75)
                x += w
    tiles(row); D = flat((0.10, 0.075, 0.06), 0.95, bumpk=0.6); box((W / 2, 0.6, -0.62), (W * 3, 0.8, 1.15), D, 0)
    blades(0, W, -0.80, -0.60, 170, G, (0.10, 0.30), seed=3, tile=W); blades(0, W, 0.1, 0.8, 150, G, (0.12, 0.34), seed=4, tile=W); shoot('road_ruins', 0, W, -1.35, 0.42, 100, 9)

# ---- 木栈道
def paperlamp(): m = N('paper'); c = m.ramp(m.height(0, 1), [(0, (0.95, 0.42, 0.14)), (1, (0.98, 0.50, 0.18))]); return flat((0.90, 0.32, 0.10), 0.6, emit=(1.0, 0.42, 0.12), ek=0.9, vary=0.15, scale=5)
@job
def dock_lamp():
    light(**WARM); P = wood(axis=2); H = wood(axis=0); I = flat((0.05, 0.045, 0.05), 0.4, 0.7); R = flat((0.42, 0.30, 0.17), 0.9, bumpk=0.5, scale=14)
    dbox((0, 0, 1.75), (0.24, 0.24, 3.5), P, 1, (0, 0.012, 0), 0.05, 0.7, 26); dbox((0.42, 0, 3.22), (1.25, 0.16, 0.15), H, 2, (0, 0, 0), 0.04, 0.6); tube([(0.05, -0.02, 2.55), (0.35, -0.02, 2.85), (0.62, -0.02, 3.15)], 0.05, I, 8)
    for k in range(4): tube([(0.15 * math.cos(a), 0.15 * math.sin(a), 1.2 + 0.055 * k + 0.02 * math.sin(a)) for a in np.linspace(0, 6.283, 13)], 0.032, R, 7, sub=2)
    box((0, 0, 3.54), (0.32, 0.32, 0.10), I, 0.03); lantern((0.88, 0, 2.52), 0.56, paperlamp(), I, flat((0.75, 0.5, 0.14))); shoot('dock_lamp', -0.4, 1.4, 0, 3.7, 100)
@job
def dock_rail():
    light(**WARM); P = wood(axis=2); R = flat((0.46, 0.34, 0.20), 0.9, bumpk=0.6, scale=16)
    for i, x in enumerate((0, 2.4)): dbox((x, 0, 0.62), (0.20, 0.20, 1.24), P, 20 + i, (0, 0.02 * (1 if i else -1), 0), 0.05, 0.8, 18); rock((x, 0, 1.28), (0.15, 0.15, 0.09), P, 30 + i, 24, 0.1)
    for z, sag in ((1.02, 0.24), (0.62, 0.30)):
        t = np.linspace(0, 1, 26)
        for ph in (0, math.pi): tube([(2.4 * u, -0.13 + 0.026 * math.sin(u * 60 + ph), z - sag * 4 * u * (1 - u) + 0.026 * math.cos(u * 60 + ph)) for u in np.linspace(0, 1, 90)], 0.030, R, 6, sub=1)
        for x in (0, 2.4): tube([(x + 0.13 * math.cos(a), 0.13 * math.sin(a), z + 0.01 * math.sin(a)) for a in np.linspace(0, 6.283, 13)], 0.040, R, 7, sub=2)
    shoot('dock_rail', -0.2, 2.6, 0, 1.45, 100)
@job
def dock_crate():
    light(**WARM); X = wood(axis=0); Z = wood((0.12, 0.06, 0.035), (0.30, 0.16, 0.08), (0.46, 0.27, 0.13), 2); I = flat((0.07, 0.06, 0.06), 0.45, 0.7); R = flat((0.46, 0.34, 0.20), 0.9, bumpk=0.6, scale=16)
    def crate(x, y, z, s, a):
        for k in range(4): dbox((x, y - s / 2 * math.cos(a), z + s * (k + 0.5) / 4), (s, 0.07, s / 4 * 0.94), X, int(x * 10) + k + 60, (0, 0, a), 0.03, 0.4)
        box((x, y, z + s / 2), (s * 0.95, s * 0.9, s * 0.95), X, 0.02, rot=(0, 0, a))
        for q in (-1, 1): dbox((x + q * s * 0.44, y - s / 2 - 0.05, z + s / 2), (0.12, 0.08, s * 1.02), Z, 70 + q, (0, 0, a), 0.03, 0.4); dbox((x, y - s / 2 - 0.055, z + s / 2 + q * s * 0.44), (s * 1.0, 0.08, 0.12), X, 75 + q, (0, 0, a), 0.03, 0.4)
        dbox((x, y - s / 2 - 0.045, z + s / 2), (s * 1.12, 0.05, 0.10), X, 80, (0, 0.78, a), 0.03, 0.4)
    crate(-0.75, 0, 0, 1.05, 0); crate(-0.55, 0.05, 1.10, 0.72, 0.0)
    grid(64, 40, lambda u, w: np.stack([0.62 + (0.40 + 0.11 * np.sin(np.clip(w, .02, .98) * math.pi)) * (1 + 0.016 * np.abs(np.sin(u * 6.283 * 9)) ** 0.3) * np.cos(u * 6.283) * np.where((w < .02) | (w > .98), 0, 1), -0.05 + (0.40 + 0.11 * np.sin(np.clip(w, .02, .98) * math.pi)) * np.sin(u * 6.283) * np.where((w < .02) | (w > .98), 0, 1), 1.18 * np.clip(w, .02, .98)], -1), True, Z)
    for z in (0.16, 0.42, 0.78, 1.04): r = 0.41 + 0.11 * math.sin(z / 1.18 * math.pi); grid(48, 3, lambda u, w: np.stack([0.62 + (r + 0.012) * np.cos(u * 6.283), -0.05 + (r + 0.012) * np.sin(u * 6.283), z + 0.04 * (w * 2 - 1)], -1), True, I)
    for k in range(5): tube([(1.55 + (0.36 - 0.035 * k) * math.cos(a), -0.2 + (0.30 - 0.03 * k) * math.sin(a), 0.07 + 0.09 * k) for a in np.linspace(0, 6.283, 21)], 0.055, R, 8, sub=2)
    shoot('dock_crate', -1.5, 2.1, 0, 2.0, 100)
@job
def road_planks():
    light(**WARM); T = wood((0.14, 0.085, 0.05), (0.33, 0.21, 0.12), (0.52, 0.36, 0.20), 1); X = wood(axis=0); Z = wood((0.06, 0.035, 0.025), (0.16, 0.09, 0.05), (0.27, 0.16, 0.08), 2, moss=0.5); I = flat((0.06, 0.05, 0.05), 0.5, 0.7); g = np.random.default_rng(3); n = 28
    def one(o):
        for i in range(n): r = np.random.default_rng(i + 3); dbox((o + (i + 0.5) * W / n, 0.0 - 0.05 * r.random(), -0.055 + 0.018 * r.normal()), (W / n * 0.93, 1.7, 0.13), T, 100 + i, (0, 0.03 * r.normal(), 0.012 * r.normal()), 0.03, 0.6, 12); [rock((o + (i + 0.5) * W / n + q * 0.10, -0.80, 0.02), (0.022, 0.02, 0.02), I, i, 8, 0, 1, 0) for q in (-1, 1)]
        for i in range(2): dbox((o + (i + 0.5) * W / 2, -0.62, -0.24), (W / 2 * 0.995, 0.22, 0.26), X, 200 + i, (0, 0, 0), 0.02, 0.6, 30)
        for i in range(6):
            x = o + (i + 0.5) * W / 6; dbox((x, -0.55, -1.5), (0.26, 0.26, 2.5), Z, 300 + i, (0, 0, 0), 0.05, 0.6, 26); dbox((x, -0.74, -0.34), (0.42, 0.10, 0.16), X, 320 + i, (0, 0, 0), 0.03, 0.6)
            for q in (-1, 1): dbox((x + q * W / 12 * 0.93, -0.45, -0.98), (0.12, 0.10, 1.65), Z, 340 + i, (0, q * 0.88, 0), 0.03, 0.4, 16)
    tiles(one); shoot('road_planks', 0, W, -2.0, 0.12, 100, 8)

# ---- 盘根
def bark(): return wood((0.055, 0.035, 0.03), (0.17, 0.11, 0.075), (0.34, 0.24, 0.15), 2, (0.50, 0.38, 0.26), 0.95, 0.7)
def shrooms(c, k, cap, stem, seed=0):
    g = np.random.default_rng(seed)
    for i in range(5):
        x = c[0] + k * 0.42 * (i - 2) + 0.06 * g.normal(); h = k * (0.35 + 0.55 * g.random()); r = k * (0.20 + 0.16 * g.random()); y = c[1] - 0.12 * g.random(); lean = 0.10 * g.normal(); tube([(x, y, c[2]), (x + lean * 0.5, y, c[2] + h * 0.6), (x + lean, y, c[2] + h)], [r * 0.26, r * 0.20, r * 0.17], stem, 8)
        grid(28, 12, lambda u, w: np.stack([x + lean + r * np.sin(w * math.pi * 0.60) * np.cos(u * 6.283), y + r * np.sin(w * math.pi * 0.60) * np.sin(u * 6.283), c[2] + h + r * 0.95 * (np.cos(w * math.pi * 0.60) - 0.10)], -1), True, cap)
def fern(c, k, mat, seed=0, n=7):
    g = np.random.default_rng(seed); P = []; D = []
    for i in range(n):
        a = math.pi * (0.10 + 0.80 * (i + 0.5) / n) + 0.1 * g.normal(); l = k * (0.8 + 0.5 * g.random()); y = c[1] - 0.25 * g.random()
        for j in range(2, 17):
            u = j / 16; p = np.array([c[0] + math.cos(a) * l * u, y - 0.2 * u, c[2] + math.sin(a) * l * u - 0.55 * l * u * u * abs(math.cos(a)) - 0.12 * l * u * u]); t = np.array([math.cos(a), 0, math.sin(a) - 1.1 * u * abs(math.cos(a)) - 0.24 * u])
            for s in (-1, 1): P.append(p); D.append([t[0] * 0.5 - s * t[2], 0, t[2] * 0.5 + s * t[0]])
    leaves(P, mat, k * 0.17, seed, 0.12, 1, dirs=np.array(D))
@job
def root_arch():
    light(**WARM); B = bark(); L = leaf((0.03, 0.10, 0.035), (0.19, 0.31, 0.07), (0.42, 0.47, 0.14)); S = STEM(); g = np.random.default_rng(2)
    main = [(-3.1, 0, -0.4), (-2.9, 0, 1.6), (-2.3, 0, 3.6), (-1.0, 0, 5.2), (0.6, 0, 5.7), (2.1, 0, 4.9), (2.9, 0, 3.1), (3.2, 0, 1.2), (3.5, 0, -0.4)]
    tube(main, [0.72, 0.58, 0.50, 0.46, 0.44, 0.42, 0.44, 0.52, 0.66], B, 30, 0.42, 1.3, 1, 14)
    for q in range(4): off = 2 * math.pi * q / 4; tube([(x + 0.52 * math.sin(i * 0.9 + off), y - 0.30 + 0.40 * math.cos(i * 0.9 + off), z + 0.3 * math.cos(i * 0.9 + off)) for i, (x, y, z) in enumerate(main)], [0.24, 0.20, 0.17, 0.15, 0.15, 0.15, 0.16, 0.19, 0.24], B, 14, 0.35, 2.2, 5 + q, 12)
    for sx, x0 in ((-1, -3.0), (1, 3.3)):
        for q in range(5): a = -0.9 + 0.45 * q; tube([(x0, -0.1, 1.0), (x0 + a * 0.6, -0.4, 0.45), (x0 + a * 1.5, -0.5, 0.10), (x0 + a * 2.1, -0.5, -0.15)], [0.30, 0.20, 0.12, 0.05], B, 12, 0.3, 2, 20 + q, 8)
    tube([(-2.6, -0.2, 2.6), (-1.0, -0.4, 3.9), (0.9, -0.3, 3.8), (2.7, -0.2, 2.4)], [0.16, 0.11, 0.10, 0.14], B, 12, 0.3, 2, 31, 12)
    for i, (x, z, rx, rz) in enumerate(((-2.2, 4.3, 1.0, 0.65), (-1.1, 5.5, 1.25, 0.72), (0.4, 6.15, 1.45, 0.75), (1.8, 5.6, 1.15, 0.70), (2.7, 4.2, 0.85, 0.6), (-3.0, 2.5, 0.55, 0.4))): blob_leaves((x, -0.1, z), (rx, 0.8, rz), int(330 * rx), L, 0.27, 50 + i, 1)
    for i in range(9): x = -2.0 + 4.3 * (i + 0.5) / 9; z = 5.4 - 0.32 * (x - 0.2) ** 2; l = 0.7 + 1.5 * g.random(); vine([(x, -0.35, z), (x + 0.08, -0.4, z - l * 0.5), (x - 0.03, -0.4, z - l)], int(22 * l), L, S, 0.16, 0.10, 70 + i, 0.018, 1)
    fern((-2.3, -0.7, 0), 0.9, L, 3); fern((2.4, -0.7, 0), 0.8, L, 5); shrooms((-1.7, -0.7, 0), 0.6, flat((0.55, 0.20, 0.12), 0.5, vary=0.25), flat((0.62, 0.52, 0.40)), 4); shoot('root_arch', -4.6, 4.6, -0.1, 7.1, 78)
@job
def root_twist():
    light(**WARM); B = bark(); L = leaf((0.03, 0.10, 0.035), (0.19, 0.31, 0.07), (0.42, 0.47, 0.14)); S = STEM(); main = [(-1.0, 0, -0.3), (-0.9, 0, 1.0), (-0.1, 0, 2.1), (0.9, 0, 2.7), (1.35, 0, 3.7), (0.7, 0, 4.5), (-0.2, 0, 4.3), (-0.35, 0, 3.6)]
    tube(main, [0.55, 0.44, 0.38, 0.33, 0.28, 0.22, 0.16, 0.06], B, 26, 0.42, 1.5, 3, 14)
    for q in range(3): off = 2 * math.pi * q / 3; tube([(x + 0.38 * math.sin(i * 1.1 + off), -0.22 + 0.30 * math.cos(i * 1.1 + off), z + 0.2 * math.cos(i * 1.1 + off)) for i, (x, y, z) in enumerate(main[:7])], [0.18, 0.15, 0.13, 0.11, 0.09, 0.07, 0.04], B, 12, 0.35, 2.2, 15 + q, 12)
    for q in range(5): a = -1.0 + 0.5 * q; tube([(-0.95, -0.1, 0.8), (-0.95 + a * 0.5, -0.4, 0.35), (-0.95 + a * 1.4, -0.5, 0.05), (-0.95 + a * 1.9, -0.5, -0.12)], [0.22, 0.15, 0.09, 0.04], B, 12, 0.3, 2, 40 + q, 8)
    for i, (x, z, rx, rz) in enumerate(((1.4, 3.9, 0.8, 0.5), (0.6, 4.75, 0.95, 0.5), (-0.4, 4.5, 0.6, 0.4), (-1.1, 1.5, 0.45, 0.32))): blob_leaves((x, -0.1, z), (rx, 0.6, rz), int(300 * rx), L, 0.23, 60 + i, 1)
    for i, x in enumerate((-0.4, 0.2, 0.9, 1.6)): vine([(x, -0.4, 4.4), (x + 0.05, -0.45, 3.9), (x - 0.02, -0.45, 3.2 - 0.3 * (i % 2))], 24, L, S, 0.14, 0.08, 80 + i, 0.016, 1)
    fern((0.5, -0.6, 0), 0.8, L, 7); shrooms((0.0, -0.75, 0), 0.5, flat((0.55, 0.20, 0.12), 0.5, vary=0.25), flat((0.62, 0.52, 0.40)), 9); shoot('root_twist', -2.4, 2.4, -0.1, 5.4, 82)
@job
def root_log():
    light(**WARM); B = bark(); L = leaf((0.03, 0.10, 0.035), (0.19, 0.31, 0.07), (0.42, 0.47, 0.14)); tube([(-1.9, 0.1, 0.55), (-0.6, 0, 0.55), (0.8, 0, 0.6), (1.7, -0.05, 0.7)], [0.56, 0.52, 0.50, 0.46], wood((0.055, 0.035, 0.03), (0.17, 0.11, 0.075), (0.34, 0.24, 0.15), 0, (0.50, 0.38, 0.26), 0.95, 0.7), 34, 0.30, 1.6, 4, 16)
    E = N('ring'); vm = E.n('VectorMath', operation='DISTANCE'); E.l(E.pos(), vm.inputs[0]); vm.inputs[1].default_value = (1.72, -0.05, 0.7); w = E.math('SINE', E.math('ADD', E.math('MULTIPLY', vm.outputs['Value'], 62), E.math('MULTIPLY', E.noise(2.5), 6))); rock((1.70, -0.05, 0.7), (0.05, 0.40, 0.43), E.done(E.ramp(w, [(0.2, (0.30, 0.19, 0.10)), (0.8, (0.52, 0.36, 0.20))]), 0.8), 3, 40, 0.05, 1, 0)
    tube([(0.3, -0.1, 0.9), (0.5, -0.25, 1.3), (0.95, -0.3, 1.55)], [0.14, 0.09, 0.04], B, 12, 0.3, 2, 8); shrooms((-0.7, -0.45, 0.72), 0.55, flat((0.78, 0.46, 0.18), 0.5, vary=0.25), flat((0.70, 0.62, 0.48)), 14); fern((-1.5, -0.6, 0), 0.85, L, 1); fern((1.2, -0.7, 0), 0.75, L, 2); blades(-2.3, 2.2, -0.9, -0.3, 110, L, (0.2, 0.5), seed=4); shoot('root_log', -2.5, 2.4, -0.1, 1.75, 92)
@job
def road_roots():
    light(**WARM); B = wood((0.055, 0.035, 0.03), (0.17, 0.11, 0.075), (0.34, 0.24, 0.15), 0, (0.50, 0.38, 0.26), 0.7, 0.7); V = bark(); L = leaf((0.04, 0.12, 0.035), (0.24, 0.35, 0.09), (0.40, 0.45, 0.14)); k = 2 * math.pi / W
    for z0, amp, r, ph, y, m in ((-0.16, 0.10, 0.20, 0.0, -0.45, 2), (-0.36, 0.14, 0.15, 2.0, -0.55, 3), (-0.52, 0.10, 0.11, 4.0, -0.40, 2)):
        x = np.linspace(-1.2, W + 1.2, 76); pts = np.stack([x, y + 0.14 * np.sin(k * m * x + ph + 1), z0 + amp * np.sin(k * m * x + ph) + 0.05 * np.sin(k * 5 * x + ph * 2)], -1); tube(pts, r * (1 + 0.28 * np.sin(k * 4 * x + ph)), B, 20, 0.22, 0.0 + 2 * math.pi / W * 0, int(ph), 3)
    g = np.random.default_rng(6)
    for i in range(15):
        x = (i + 0.3 + 0.5 * g.random()) * W / 15; l = 0.5 + 0.9 * g.random(); b = 0.35 * g.normal()
        for o in (-W, 0, W):
            if -1 < x + o < W + 1: tube([(x + o, -0.45, -0.25), (x + o + b * 0.4, -0.62, -0.25 - l * 0.45), (x + o + b, -0.60, -0.3 - l)], [0.10, 0.06, 0.012], V, 10, 0.3, 2.0, i, 7); tube([(x + o + b * 0.3, -0.6, -0.25 - l * 0.35), (x + o + b * 0.3 + 0.25 * (1 if i % 2 else -1), -0.62, -0.5 - l * 0.6)], [0.045, 0.01], V, 7, 0.3, 2.0, i + 40, 6)
    M = N('moss'); mc = M.ramp(M.noise(3.0, 6), [(0.35, (0.045, 0.10, 0.03)), (0.65, (0.24, 0.31, 0.08))]); mm = M.done(mc, 0.95, M.noise(18, 5), 0.8); nx = 260
    grid(nx, 16, lambda u, w: np.stack([-0.6 + u * (W + 1.2), 0.75 - 1.35 * w, 0.0 - 0.30 * np.maximum(0, w - 0.72) / 0.28 * (0.55 + 0.6 * (0.5 + 0.5 * np.sin(k * 7 * (-0.6 + u * (W + 1.2)) + 2 * np.sin(k * 3 * (-0.6 + u * (W + 1.2)))))) + 0.03 * np.sin(k * 9 * (-0.6 + u * (W + 1.2)) + w * 5)], -1), False, mm)
    blades(0, W, -0.62, 0.5, 620, L, (0.10, 0.30), 0.022, 8, tile=W); P = [(o + x, -0.62 - 0.1 * g.random(), -0.02 - 0.25 * g.random()) for x in g.random(150) * W for o in (-W, 0, W) if -1 < o + x < W + 1]; leaves(P, L, 0.13, 3, 1.0, 1); shoot('road_roots', 0, W, -1.55, 0.34, 100, 8)

# ---- 晶矿
def cluster(name, c0, c1, spec, seed, frame, ppu=92):
    light(sky=(0.42, 0.50, 0.95), sk=0.55, sp=3.0, rp=2.4); M = crystal(c0, c1, 0.42, (0, frame[3] * 0.55)); R = stone((0.10, 0.09, 0.13), (0.22, 0.19, 0.24), (0.36, 0.32, 0.36), 0.0, wear=(0.5, 0.46, 0.52)); g = np.random.default_rng(seed)
    for i, (x, h, r, lx) in enumerate(spec): shardx((x, 0.12 * g.normal() + (0.25 if h > 2.4 else -0.15), 0), h, r, M, (lx, -0.06 + 0.08 * g.normal()), seed + i)
    for i in range(16): x = frame[0] * 0.8 + (frame[1] - frame[0]) * 0.8 * g.random(); shardx((x, -0.5 - 0.2 * g.random(), 0), 0.25 + 0.5 * g.random(), 0.07 + 0.07 * g.random(), M, (0.5 * g.normal(), -0.2), seed + 50 + i)
    for i in range(9): x = frame[0] * 0.85 + (frame[1] - frame[0]) * 0.85 * (i + 0.5) / 9; rock((x, -0.25 + 0.2 * g.normal(), 0.02), (0.30 + 0.2 * g.random(), 0.3, 0.18 + 0.14 * g.random()), R, seed + 80 + i, 30)
    shoot(name, *frame, ppu)
@job
def cry_0(): cluster('cry_0', (0.10, 0.03, 0.32), (0.50, 0.26, 0.95), [(-0.1, 4.3, 0.42, 0.03), (0.62, 3.2, 0.34, 0.20), (-0.75, 3.0, 0.34, -0.20), (1.15, 2.1, 0.27, 0.38), (-1.25, 1.9, 0.25, -0.42), (0.25, 2.3, 0.28, 0.08), (-0.4, 1.8, 0.24, -0.1), (1.6, 1.2, 0.18, 0.6), (-1.7, 1.1, 0.17, -0.6)], 3, (-2.4, 2.4, -0.1, 4.5))
@job
def cry_1(): cluster('cry_1', (0.02, 0.13, 0.30), (0.16, 0.66, 0.92), [(0.3, 3.3, 0.40, 0.10), (-0.45, 2.7, 0.33, -0.10), (0.95, 2.2, 0.28, 0.30), (-1.0, 1.7, 0.24, -0.34), (0.0, 1.7, 0.26, 0.0), (1.5, 1.2, 0.18, 0.5)], 13, (-2.0, 2.2, -0.1, 3.5))
@job
def cry_2(): cluster('cry_2', (0.26, 0.03, 0.18), (0.95, 0.36, 0.62), [(-0.3, 2.6, 0.36, -0.06), (0.45, 2.2, 0.30, 0.16), (1.0, 1.5, 0.24, 0.40), (-1.0, 1.7, 0.25, -0.30), (-1.6, 1.0, 0.17, -0.55), (0.1, 1.3, 0.22, 0.05)], 23, (-2.2, 2.0, -0.1, 2.8))
@job
def road_crystal():
    light(sky=(0.42, 0.50, 0.95), sk=0.55, sp=2.8, rp=1.6); R = stone((0.09, 0.08, 0.12), (0.21, 0.18, 0.24), (0.36, 0.32, 0.37), 0.0, wear=(0.52, 0.48, 0.54)); g = np.random.default_rng(12); cols = [crystal((0.10, 0.03, 0.32), (0.50, 0.26, 0.95), 0.55, (-1.2, 0.3)), crystal((0.02, 0.13, 0.30), (0.16, 0.66, 0.92), 0.55, (-1.2, 0.3)), crystal((0.26, 0.03, 0.18), (0.95, 0.36, 0.62), 0.5, (-1.2, 0.3))]
    ws = [0.9, 1.3, 0.8, 1.1, 1.5, 0.75, 1.2, 1.0, 1.34]; ws = np.array(ws) * W / sum(ws)
    def one(o):
        x = 0
        for i, w in enumerate(ws): r = np.random.default_rng(i); dbox((o + x + w / 2, 0.0, -0.20 + 0.03 * r.normal()), (w * 1.02, 1.7, 0.42), R, 400 + i, (0, 0.02 * r.normal(), 0), 0.12, 1.6, 18, 0.2); x += w
        x = 0
        for i, w in enumerate(ws[::-1]): r = np.random.default_rng(i + 40); rock((o + x + w / 2, -0.15 + 0.1 * r.normal(), -0.62 - 0.1 * r.random()), (w * 0.62, 0.62, 0.40), R, 430 + i, 44, 0.25); x += w
        x = 0.3
        for i, w in enumerate(ws):
            r = np.random.default_rng(i + 90); rock((o + x + w / 2, -0.05, -1.12 - 0.1 * r.random()), (w * 0.55, 0.5, 0.34), R, 460 + i, 40, 0.25)
            if i % 2 == 0: c = cols[(i // 2) % 3]; [shardx((o + x + w * 0.5 + 0.12 * (q - 2.5), -0.72 - 0.05 * r.random(), -0.66 - 0.2 * r.random()), 0.26 + 0.34 * r.random(), 0.075 + 0.05 * r.random(), c, (0.28 * (q - 2.5) + 0.1 * r.normal(), -0.5), 500 + i * 7 + q) for q in range(6)]
            if i % 3 == 1: c = cols[i % 3]; [shardx((o + x + w * 0.4 + 0.1 * (q - 1), -0.72, 0.0), 0.16 + 0.2 * r.random(), 0.05, c, (0.4 * (q - 1), -0.2), 600 + i * 7 + q) for q in range(3)]
            x += w
    tiles(one); shoot('road_crystal', 0, W, -1.45, 0.36, 100, 8)

# ---- 花甸
PET = {'pink': ((0.55, 0.14, 0.26), (0.92, 0.42, 0.55)), 'white': ((0.62, 0.60, 0.62), (0.95, 0.93, 0.90)), 'gold': ((0.72, 0.36, 0.04), (0.98, 0.72, 0.16)), 'blue': ((0.18, 0.16, 0.55), (0.46, 0.44, 0.92)), 'red': ((0.45, 0.04, 0.05), (0.88, 0.16, 0.10))}
def petal(k): a, b = PET[k]; m = N(k); return m.done(m.ramp(m.noise(4, 4), [(0.3, a), (0.65, b)]), 0.55, sss=0.25)
def clump(name, specs, frame, seed, grass=150, gh=(0.6, 1.5), ppu=92, spikes=()):
    light(sky=(0.55, 0.66, 0.95), sk=0.65, sp=3.1, rp=1.8); G = leaf((0.04, 0.12, 0.035), (0.22, 0.34, 0.08), (0.44, 0.50, 0.16)); H = flat((0.80, 0.52, 0.10)); g = np.random.default_rng(seed); w = frame[1] - frame[0]
    blades(frame[0] + 0.15 * w, frame[1] - 0.15 * w, -0.5, 0.4, grass, G, gh, 0.036, seed, 0.7)
    for i, (x, z, r, c) in enumerate(specs): b = 0.25 * g.normal(); y = -0.35 - 0.3 * g.random(); tube([(x - b, y + 0.2, 0), (x - b * 0.2, y + 0.1, z * 0.55), (x, y + 0.03, z)], [0.030, 0.024, 0.018], G, 6); flower((x, y, z), r, petal(c), H, seed + i, 5 if c == 'red' else 8 if c == 'white' else 6, 0.55 if c == 'red' else 0.25, 0.62 if c == 'red' else 0.42); leaves([(x - b * 0.5, y + 0.05, z * q) for q in (0.3, 0.45, 0.6)], G, 0.26, seed + i, 0.9, 1, True)
    for i, (x, z, c) in enumerate(spikes):
        P = petal(c); tube([(x, -0.2, 0), (x + 0.05, -0.2, z)], [0.03, 0.012], G, 6)
        for j in range(34): u = j / 33; a = j * 2.4; rr = 0.17 * (1 - 0.72 * u); rock((x + 0.05 * u + rr * math.cos(a), -0.2 + rr * math.sin(a), z * (0.36 + 0.64 * u)), (0.075 * (1.2 - u * 0.6),) * 3, P, j, 10, 0.1, 1, 0)
    shoot(name, *frame, ppu)
@job
def flo_0(): clump('flo_0', [(-1.0, 1.75, 0.34, 'pink'), (-0.35, 2.2, 0.38, 'pink'), (0.35, 1.7, 0.32, 'white'), (0.95, 2.05, 0.36, 'pink'), (1.35, 1.35, 0.28, 'white'), (-1.4, 1.2, 0.26, 'white'), (0.1, 1.1, 0.24, 'pink')], (-2.0, 2.0, -0.05, 2.75), 1)
@job
def flo_1(): clump('flo_1', [(-0.9, 1.15, 0.27, 'gold'), (0.7, 1.05, 0.25, 'gold'), (1.3, 1.25, 0.24, 'white')], (-1.9, 1.9, -0.05, 2.9), 21, 150, (0.6, 1.4), 92, [(-1.2, 2.0, 'blue'), (-0.55, 2.65, 'blue'), (0.05, 2.25, 'blue'), (0.6, 2.45, 'blue'), (1.05, 1.8, 'blue')])
@job
def flo_2(): clump('flo_2', [(-1.7, 0.80, 0.27, 'red'), (-1.0, 1.05, 0.30, 'red'), (-0.3, 0.75, 0.25, 'gold'), (0.35, 1.05, 0.31, 'red'), (1.05, 0.80, 0.26, 'red'), (1.7, 0.98, 0.27, 'gold'), (0.7, 0.5, 0.18, 'white'), (-1.4, 0.45, 0.17, 'white')], (-2.4, 2.4, -0.05, 1.55), 41, 190, (0.35, 0.95))
@job
def road_bloom():
    light(sky=(0.55, 0.66, 0.95), sk=0.65, sp=3.1, rp=1.8); G = leaf((0.04, 0.12, 0.035), (0.22, 0.34, 0.08), (0.44, 0.50, 0.16)); H = flat((0.80, 0.52, 0.10)); D = N('soil'); dm = D.done(D.ramp(D.noise(3, 7), [(0.35, (0.06, 0.04, 0.03)), (0.65, (0.16, 0.10, 0.06))]), 0.95, D.noise(12, 6), 0.8); k = 2 * math.pi / W; X = lambda u: -0.6 + u * (W + 1.2); g = np.random.default_rng(4)
    grid(240, 14, lambda u, w: np.stack([X(u), 0.8 - 1.4 * w, -0.26 * ss(0.72, 1.0, w) * (0.75 + 0.35 * np.sin(k * 8 * X(u) + 2 * np.sin(k * 3 * X(u)))) + 0.02 * np.sin(k * 11 * X(u) + w * 4)], -1), False, flat((0.10, 0.17, 0.05), 0.95, bumpk=0.7, vary=0.3))
    blades(0, W, -0.66, 0.6, 1500, G, (0.12, 0.42), 0.022, 8, tile=W); P = [(o + x, -0.60 - 0.08 * g.random(), -0.05 - 0.3 * g.random()) for x in g.random(330) * W for o in (-W, 0, W) if -1 < o + x < W + 1]; leaves(P, G, 0.17, 3, 0.8, 1)
    for i in range(34):
        x = (i + g.random()) * W / 34; z = 0.16 + 0.24 * g.random(); c = list(PET)[int(g.random() * 5)]; y = -0.66 - 0.05 * g.random(); r = 0.085 + 0.05 * g.random()
        for o in (-W, 0, W):
            if -0.6 < x + o < W + 0.6: flower((x + o, y, z), r, petal(c), H, i, 6, 0.3, 0.45)
    shoot('road_bloom', 0, W, -0.62, 0.55, 100, 9)

# ---- 飞檐
def glaze(c0=(0.02, 0.06, 0.09), c1=(0.07, 0.20, 0.25), c2=(0.22, 0.42, 0.44)): m = N('glaze'); n = m.noise(2.2, 6); c = m.mix(m.edge(0.505, 0.57), m.ramp(n, [(0.3, c0), (0.55, c1), (0.8, c2)]), (0.55, 0.74, 0.74)); c = m.mix(m.ramp(m.ao(0.2), [(0.3, (0.8, 0.8, 0.8)), (0.8, (0, 0, 0))]), c, (0.01, 0.015, 0.03)); return m.done(c, 0.28, n, 0.1, coat=0.5)
def eave(cx, z, half, depth, rise, mat, trim, gold, seed=0, curl=0.55, n=None):
    """一层挑檐：中间平、两角翘。一垄垄筒瓦顺坡铺下来"""
    n = n or int(half * 2 / 0.17); c = lambda q: curl * abs(q) ** 3.2
    grid(60, 14, lambda u, w: np.stack([cx + (u * 2 - 1) * half * (0.50 + 0.50 * w), -depth * w + 0 * u, z + rise * (1 - w) ** 1.7 + curl * np.abs(u * 2 - 1) ** 3.2 * w ** 1.5], -1), False, mat)
    for i in range(n + 1):
        q = 2 * i / n - 1; pts = [(cx + q * half * (0.50 + 0.50 * w), -depth * w - 0.02, z + rise * (1 - w) ** 1.7 + c(q) * w ** 1.5 + 0.045) for w in np.linspace(0, 1, 9)]; tube(pts, 0.052, mat, 8, sub=3); x, y, zz = pts[-1]; rock((x, y - 0.03, zz - 0.01), (0.066, 0.03, 0.066), trim, i, 12, 0, 1, 0)
    for s in (-1, 1): tube([(cx + s * half * (0.50 + 0.50 * w), -depth * w - 0.02, z + rise * (1 - w) ** 1.7 + curl * w ** 1.5 + 0.11 + 0.10 * w ** 6) for w in np.linspace(0, 1.05, 12)], 0.085, trim, 10, sub=3)
def storey(cx, z, half, h, red, dark, paper, gold, bays=3):
    box((cx, 0.35, z + h / 2), (half * 2, 0.7, h), dark, 0.02)
    for i in range(bays + 1): x = cx - half + 2 * half * i / bays; tube([(x, -0.10, z), (x, -0.10, z + h)], 0.085, red, 14); rock((x, -0.10, z + 0.04), (0.13, 0.13, 0.07), flat((0.4, 0.38, 0.36)), i, 16, 0.05, 1, 0)
    for i in range(bays):
        x = cx - half + 2 * half * (i + 0.5) / bays; bw = 2 * half / bays - 0.24; box((x, -0.02, z + h * 0.50), (bw, 0.04, h * 0.74), paper, 0)
        for q in np.linspace(-0.5, 0.5, 5): box((x + q * bw, -0.06, z + h * 0.50), (0.035, 0.05, h * 0.76), red, 0.005)
        for q in np.linspace(-0.5, 0.5, 6): box((x, -0.06, z + h * 0.50 + q * h * 0.74), (bw, 0.05, 0.030), red, 0.005)
    box((cx, -0.10, z + h * 0.93), (half * 2.06, 0.14, 0.15), red, 0.02); box((cx, -0.12, z + h * 0.93), (half * 2.0, 0.14, 0.035), gold, 0.005); box((cx, -0.05, z + 0.05), (half * 2.1, 0.5, 0.10), red, 0.02)
def redwood(): return flat((0.36, 0.055, 0.04), 0.42, vary=0.22, scale=2.5, bumpk=0.15)
def windowlight(): return flat((0.92, 0.55, 0.20), 0.6, emit=(1.0, 0.55, 0.18), ek=0.55, vary=0.3, scale=1.4)
@job
def pav_0():
    light(**WARM); G = glaze(); T = glaze((0.04, 0.08, 0.09), (0.14, 0.28, 0.30), (0.34, 0.52, 0.50)); R = redwood(); D = flat((0.10, 0.04, 0.04), 0.7); P = windowlight(); O = flat((0.72, 0.48, 0.12), 0.35, 0.6); S = stone(moss=0.6, low=(0, 0.6))
    dbox((0, 0.2, 0.22), (5.0, 1.9, 0.46), S, 3, amp=0.02, n=40); storey(0, 0.46, 1.85, 1.45, R, D, P, O, 5); eave(0, 1.95, 2.75, 1.15, 0.75, G, T, O, 1, 0.55); storey(0, 2.62, 1.25, 1.15, R, D, P, O, 3); eave(0, 3.80, 2.05, 0.95, 1.05, G, T, O, 2, 0.55)
    tube([(-1.05, 0, 4.92), (-0.5, 0, 4.86), (0.5, 0, 4.86), (1.05, 0, 4.92)], 0.12, T, 10); [tube([(s * 1.0, 0, 4.90), (s * 1.22, 0, 5.12), (s * 1.02, 0, 5.40)], [0.12, 0.10, 0.03], T, 10) for s in (-1, 1)]; rock((0, 0, 5.10), (0.17, 0.17, 0.22), O, 1, 20, 0, 1, 0)
    for s in (-1, 1): lantern((s * 2.30, -0.95, 1.52), 0.36, paperlamp(), O, O); tube([(s * 2.30, -0.95, 1.80), (s * 2.30, -0.95, 2.35)], 0.014, O, 5)
    shoot('pav_0', -3.1, 3.1, 0, 5.55, 84, 3)
@job
def pav_1():
    light(**WARM); G = glaze(); T = glaze((0.04, 0.08, 0.09), (0.14, 0.28, 0.30), (0.34, 0.52, 0.50)); R = redwood(); D = flat((0.10, 0.04, 0.04), 0.7); P = windowlight(); O = flat((0.72, 0.48, 0.12), 0.35, 0.6); S = stone(moss=0.6, low=(0, 0.6)); dbox((0, 0.2, 0.2), (3.4, 1.7, 0.42), S, 5, amp=0.02, n=30); z = 0.42
    for i, (hw, h, ew) in enumerate(((1.15, 1.20, 1.85), (0.92, 1.0, 1.55), (0.72, 0.9, 1.28), (0.54, 0.8, 1.02))): storey(0, z, hw, h, R, D, P, O, 3 if i < 2 else 2); eave(0, z + h + 0.02, ew, 0.85 - 0.1 * i, 0.46 if i < 3 else 0.8, G, T, O, i, 0.40); z += h + 0.42
    z += 0.35; tube([(0, 0, z - 0.2), (0, 0, z + 0.9)], [0.07, 0.02], O, 10); [rock((0, 0, z + 0.12 + 0.17 * k), (0.17 - 0.03 * k, 0.17 - 0.03 * k, 0.06), O, k, 18, 0, 1, 0) for k in range(4)]; [(lantern((s * 1.58, -0.72, 1.12), 0.28, paperlamp(), O, O), tube([(s * 1.58, -0.72, 1.35), (s * 1.58, -0.72, 1.85)], 0.012, O, 5)) for s in (-1, 1)]; shoot('pav_1', -2.2, 2.2, 0, 7.0, 82, 3)
@job
def lampion(): light(**WARM); O = flat((0.72, 0.48, 0.12), 0.35, 0.6); lantern((0, 0, 0), 1.0, paperlamp(), O, O); shoot('lampion', -0.62, 0.62, -1.25, 1.0, 64)
@job
def road_tiles():
    light(**WARM); G = glaze(); T = glaze((0.04, 0.08, 0.09), (0.14, 0.28, 0.30), (0.34, 0.52, 0.50)); R = redwood(); D = flat((0.05, 0.03, 0.04), 0.8); P = windowlight(); O = flat((0.72, 0.48, 0.12), 0.35, 0.6); n = 44
    def one(o):
        box((o + W / 2, 0, -0.03), (W * 1.001, 0.34, 0.16), T, 0.0); box((o + W / 2, 0, 0.07), (W * 1.001, 0.24, 0.09), T, 0.0)
        for i in range(n):
            x = o + (i + 0.5) * W / n; tube([(x, -0.12, -0.06), (x, -0.45, -0.24), (x, -0.80, -0.36), (x, -1.0, -0.41)], 0.060, G, 9, sub=3); rock((x, -1.04, -0.42), (0.085, 0.03, 0.085), T, i, 14, 0, 1, 0); x2 = o + i * W / n; mesh([(x2 - 0.09, -1.02, -0.43), (x2 + 0.09, -1.02, -0.43), (x2, -1.02, -0.58)], [(0, 1, 2)], T, False)
        for i in range(14):
            x = o + (i + 0.5) * W / 14; box((x, -0.62, -0.60), (0.16, 0.34, 0.12), O, 0.01); box((x, -0.54, -0.72), (0.34, 0.24, 0.10), R, 0.02); box((x, -0.50, -0.82), (0.52, 0.18, 0.09), R, 0.02)
        box((o + W / 2, -0.40, -0.93), (W * 1.001, 0.16, 0.15), R, 0); box((o + W / 2, -0.485, -0.93), (W * 1.001, 0.03, 0.04), O, 0)
        for i in range(7):
            x = o + i * W / 7; tube([(x, -0.42, -1.0), (x, -0.42, -2.3)], 0.12, R, 16); xm = x + W / 14; box((xm, -0.28, -1.55), (W / 7 * 0.70, 0.04, 0.85), P, 0)
            for q in np.linspace(-0.5, 0.5, 8): box((xm + q * W / 7 * 0.72, -0.33, -1.55), (0.035, 0.05, 0.88), R, 0.004)
            for q in np.linspace(-0.5, 0.5, 5): box((xm, -0.33, -1.55 + q * 0.86), (W / 7 * 0.74, 0.05, 0.03), R, 0.004)
    tiles(one); grid(2, 6, lambda u, w: np.stack([-W + u * W * 3, -0.10 - 0.95 * w, -0.10 - 0.36 * w ** 0.7], -1), False, D); box((W / 2, 0.1, -1.6), (W * 3, 0.5, 1.6), D, 0); shoot('road_tiles', 0, W, -2.05, 0.16, 100, 9)

# ---- 幽洞
CR = lambda k=1.0, m=0.0: stone((0.045 * k, 0.045 * k, 0.085 * k), (0.12 * k, 0.115 * k, 0.19 * k), (0.23 * k, 0.21 * k, 0.30 * k), m, wear=(0.40 * k, 0.40 * k, 0.55 * k), scale=0.7, bs=0.7)
CAVE = dict(sky=(0.30, 0.42, 0.95), sk=0.45, sun=(0.72, 0.84, 1.0), sp=2.6, rim=(0.35, 0.95, 0.95), rp=1.8, frm=(0.55, -0.85, 0.70))
def drip(x, y, z, h, r, mat, seed, down=False):
    """钟乳、石笋：一节节的，带竖棱"""
    s = -1 if down else 1; o = np.random.default_rng(seed); a0 = o.random() * 6; b = 0.10 * o.normal(size=2) * h * 0.25
    def fn(u, w):
        a = u * 6.283; t = w; q = r * (1 - t) ** 0.72 * (1 + 0.16 * np.sin(t * 21 + 2 * np.sin(a + a0)) * (1 - t) + 0.13 * np.sin(a * 5 + a0 + t * 3)) + 0.012; q = q + r * (0.0 if down else 0.5) * np.exp(-t * 11); p = np.stack([np.cos(a), np.sin(a), t * h / r * 0.6], -1); q = q * (1 + 0.32 * fbm(p * 1.3 + seed, 4, seed)); return np.stack([x + np.cos(a) * q + b[0] * t * t, y + np.sin(a) * q + b[1] * t * t, z + s * h * t], -1)
    return grid(40, 70, fn, True, mat)
@job
def cave_wall():
    light(**CAVE); M = CR(0.85); k = 2 * math.pi / W
    def fn(u, w):
        x = -0.4 + u * (W + 0.8); z = -0.2 + w * 7.6; a = x * k; p = np.stack([np.cos(a) * 1.9, np.sin(a) * 1.9, z * 0.62], -1); wob = fbm(p * 0.7, 4, 8)
        f1, f2, idd = cells(np.stack([p[..., 0], p[..., 1], p[..., 2] * 0.55], -1) * 0.95 + 0.55 * wob[..., None], 4); lay = z * 0.95 + 1.6 * wob; fr = lay - np.floor(lay); hard = _h(np.floor(lay).astype(np.int64), 3 * np.ones(lay.shape, np.int64), np.ones(lay.shape, np.int64), 5)
        rid = 1 - np.abs(fbm(np.stack([p[..., 0] * 1.6, p[..., 1] * 1.6, p[..., 2] * 0.35], -1), 5, 21)) * 2.2
        d = 1.5 * fbm(p * 0.75, 7, 2) + 0.55 * rid + 0.42 * (idd - 0.5) * ss(0.0, 0.5, f2 - f1) - 0.10 * (1 - ss(0, 0.10, f2 - f1)) + (0.10 + 0.22 * hard) * ss(0, 0.45, fr) * (1 - ss(0.62, 1, fr)); return np.stack([x, 0.2 - d, z], -1)
    grid(620, 460, fn, False, M); shoot('cave_wall', 0, W, 0, 7.2, 72, 0)
@job
def cave_ceil():
    light(**CAVE); M = CR(1.0); k = 2 * math.pi / W; g = np.random.default_rng(4); low = lambda x: 0.50 * np.sin(k * 2 * x + 0.4) + 0.30 * np.sin(k * 5 * x + 2) + 0.16 * np.sin(k * 9 * x + 1)
    def fn(u, w):
        x = -0.5 + u * (W + 1.0); a = x * k; b = low(x); z = b + 3.4 * w ** 1.1; y = 0.6 - 1.5 * ss(0, 0.16, w); p = np.stack([np.cos(a) * 1.7, np.sin(a) * 1.7, z * 0.6], -1); wob = fbm(p * 0.9, 4, 3); f1, f2, idd = cells(p * 1.1 + 0.5 * wob[..., None], 7); rid = 1 - np.abs(fbm(np.stack([p[..., 0] * 1.8, p[..., 1] * 1.8, p[..., 2] * 0.3], -1), 5, 11)) * 2.2
        d = 0.75 * fbm(p * 1.0, 6, 5) + 0.40 * rid + 0.30 * (idd - 0.5) * ss(0.0, 0.4, f2 - f1); return np.stack([x, y - d * ss(0, 0.12, w), z + 0.30 * fbm(p * 2.1, 4, 9) * (1 - w)], -1)
    grid(560, 190, fn, False, M)
    for i in range(34):
        x = (i + g.random()) * W / 34; h = 0.40 + 1.30 * g.random() ** 1.8 + (0.6 if i % 7 == 0 else 0); r = 0.10 + 0.13 * h * (0.7 + 0.5 * g.random()); y = 0.05 - 0.55 * g.random()
        for o in (-W, 0, W):
            if -0.6 < x + o < W + 0.6: drip(x + o, y, float(low(np.array(x))) + 0.42, h + 0.42, r, M, i, True)
    shoot('cave_ceil', 0, W, -2.9, 1.9, 88, 0)
def pillar(name, seed, w, lean):
    light(**CAVE); M = CR(1.1, 0.25); o = np.random.default_rng(seed)
    def fn(u, q):
        a = u * 6.283; z = -0.2 + q * 9.0; t = (z - 4.3) / 4.6; r = w * (0.62 + 1.15 * np.abs(t) ** 2.4); r = r * (1 + 0.13 * np.sin(a * 6 + seed + 0.8 * np.sin(z * 0.9)) + 0.10 * np.sin(z * 4.6 + 1.5 * np.sin(a + seed))); p = np.stack([np.cos(a), np.sin(a), z * 0.45], -1); r = r * (1 + 0.42 * fbm(p * 1.4 + seed, 5, seed)); return np.stack([lean * t + 0.16 * np.sin(z * 0.7 + seed) + np.cos(a) * r, np.sin(a) * r, z], -1)
    grid(120, 420, fn, True, M)
    for i in range(7): x = w * 2.0 * (o.random() * 2 - 1); drip(x, -w * 0.9, 0, 0.5 + 1.2 * o.random(), 0.16 + 0.14 * o.random(), M, seed + i)
    shoot(name, -w * 3.0 - abs(lean) / 2, w * 3.0 + abs(lean) / 2, 0, 8.6, 72, 0)
@job
def cave_pil0(): pillar('cave_pil0', 4, 0.62, 0.5)
@job
def cave_pil1(): pillar('cave_pil1', 9, 0.46, -0.4)
def mites(name, spec, seed, frame):
    light(**CAVE); M = CR(1.15, 0.3); o = np.random.default_rng(seed); [drip(x, y, -0.05, h, r, M, seed + i) for i, (x, y, h, r) in enumerate(spec)]; [rock((frame[0] * 0.7 + (frame[1] - frame[0]) * 0.7 * o.random(), -0.4, 0.04), (0.3, 0.26, 0.17), M, seed + 50 + i, 28) for i in range(5)]; C = crystal((0.02, 0.14, 0.26), (0.12, 0.72, 0.82), 0.8, (0, 1.0)); [shardx((frame[1] * 0.62 + 0.16 * (q - 2), -0.55, 0), 0.35 + 0.4 * o.random(), 0.08, C, (0.3 * (q - 2), -0.2), seed + 90 + q) for q in range(5)]; shoot(name, *frame, 86)
@job
def cave_mite0(): mites('cave_mite0', [(-0.1, 0, 3.6, 0.46), (0.75, -0.2, 2.1, 0.34), (-0.9, -0.15, 1.7, 0.32), (0.35, -0.5, 1.1, 0.24), (-0.5, -0.5, 0.8, 0.2)], 5, (-1.8, 2.0, -0.05, 3.7))
@job
def cave_mite1(): mites('cave_mite1', [(-0.5, 0, 2.2, 0.38), (0.3, -0.1, 1.6, 0.32), (1.0, -0.3, 1.0, 0.24), (-1.2, -0.3, 0.9, 0.24)], 25, (-1.9, 2.0, -0.05, 2.3))
@job
def cave_shroom():
    light(**CAVE); cap = flat((0.06, 0.42, 0.50), 0.4, emit=(0.05, 0.50, 0.52), ek=0.32, vary=0.35, scale=6); st = flat((0.38, 0.50, 0.58), 0.6, emit=(0.1, 0.4, 0.5), ek=0.10); shrooms((-0.2, 0, 0), 1.35, cap, st, 5); shrooms((0.5, -0.5, 0), 0.7, cap, st, 8); shrooms((-1.0, -0.4, 0), 0.55, cap, st, 2); [rock((x, 0.1, 0.0), (0.4, 0.3, 0.15), CR(1.1, 0.5), int(x * 9) + 40, 28) for x in (-0.9, -0.1, 0.7, 1.3)]; shoot('cave_shroom', -1.8, 1.9, -0.05, 1.9, 92)

# ---- 自己飞的三样
@job
def fly_sword():
    """御剑：剑尖朝右，剑面微微朝上，好让人踩着"""
    light(sky=(0.45, 0.60, 1.0), sk=0.7, sp=3.2, rp=2.6, soft=0.05); tl = math.radians(38)
    def bl(u, w):                                     # 剑身：菱形截面，中间一道血槽
        x = -1.55 + 5.35 * u; hw = 0.235 * (1 - 0.18 * u) * np.where(u > 0.90, np.sqrt(np.maximum(0, 1 - ((u - 0.90) / 0.10) ** 1.5)), 1); a = w * 6.283; c, s = np.cos(a), np.sin(a); q = 1 / (np.abs(c) + np.abs(s)); y = c * q * hw; z = s * q * 0.060 * (1 - 0.5 * u); z = z * (1 - 0.55 * np.exp(-(y / 0.045) ** 2) * (u < 0.80)); return np.stack([x, y * math.sin(tl) - z * math.cos(tl), y * math.cos(tl) + z * math.sin(tl)], -1)
    st = N('steel'); mp = st.n('Mapping'); st.l(st.pos(), mp.inputs[0]); mp.inputs['Scale'].default_value = (0.5, 5, 9); n = st.noise(3.2, 8, 0.65, mp.outputs[0], 0.6); c = st.ramp(n, [(0.30, (0.16, 0.26, 0.42)), (0.52, (0.46, 0.60, 0.76)), (0.72, (0.84, 0.92, 0.98))]); c = st.mix(st.math('MULTIPLY', st.edge(0.505, 0.56), 0.9), c, (0.96, 0.99, 1.0)); grid(220, 48, bl, False, st.done(c, 0.24, n, 0.05, 0.55, coat=0.4))
    J = flat((0.10, 0.62, 0.52), 0.18, emit=(0.10, 0.9, 0.75), ek=0.35, vary=0.25, coat=0.8); O = flat((0.62, 0.40, 0.12), 0.30, 0.75, vary=0.25, bumpk=0.2); G = flat((0.10, 0.075, 0.13), 0.7, vary=0.3); run = flat((0.35, 0.95, 1.0), 0.3, emit=(0.30, 0.95, 1.0), ek=2.6)
    P = lambda x, y, h=0.0: (x, y * math.sin(tl) - h * math.cos(tl), y * math.cos(tl) + h * math.sin(tl))
    for i in range(7):                                # 剑脊上刻的云篆
        x = -1.05 + 0.50 * i; k = 0.105 * (1 - 0.05 * i); [tube([P(x + a[0] * k, a[1] * k, 0.062) for a in q], 0.0125, run, 5, sub=3) for q in (((-1, 0), (0, 0.72), (1, 0), (0, -0.72), (-1, 0)), ((-0.45, 0), (0.45, 0)))]; tube([P(x + 0.16, 0, 0.052), P(x + 0.34, 0, 0.050)], 0.0085, run, 5)
    tube([P(-1.55, -0.52), P(-1.74, -0.36), P(-1.66, 0), P(-1.74, 0.36), P(-1.55, 0.52)], [0.05, 0.10, 0.17, 0.10, 0.05], O, 16, sub=8); [tube([P(-1.55, s * 0.52), P(-1.42, s * 0.62), P(-1.30, s * 0.54), P(-1.36, s * 0.44)], [0.055, 0.05, 0.035, 0.012], O, 10) for s in (-1, 1)]; rock(P(-1.66, 0, 0.14), (0.15, 0.09, 0.15), J, 1, 26, 0, 1, 0); tube([P(-1.62, 0), P(-1.36, 0)], [0.21, 0.10], O, 14)
    tube([P(-1.8, 0), P(-2.75, 0)], [0.105, 0.095], G, 14); [tube([P(-1.84 - 0.11 * i + 0.045 * math.sin(a), 0.108 * math.cos(a), 0.108 * math.sin(a)) for a in np.linspace(0, 6.283, 13)], 0.020, O, 6, sub=1) for i in range(9)]; tube([P(-2.70, 0), P(-2.82, 0), P(-2.98, 0), P(-3.10, 0)], [0.10, 0.17, 0.16, 0.05], O, 16); rock(P(-2.90, 0, 0.13), (0.09, 0.06, 0.09), J, 2, 20, 0, 1, 0)
    shoot('fly_sword', -3.2, 3.95, -0.62, 0.62, 96, 0)
@job
def fly_kite():
    """风鸢：一只沙燕。绢面绷在竹骨上，背光的地方透亮"""
    light(sky=(0.62, 0.70, 0.95), sk=0.8, sun=(1.0, 0.92, 0.78), sp=3.0, frm=(0.45, -0.8, 0.75), rp=3.4)
    im = bpy.data.images.load(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'kite.png')); W2, H2 = im.size; m = N('silk'); t = m.n('TexImage', image=im, extension='CLIP'); uv = m.n('UVMap'); m.l(uv.outputs[0], t.inputs[0]); pr = m.n('BsdfPrincipled'); m.l(t.outputs[0], pr.inputs['Base Color']); pr.inputs['Roughness'].default_value = 0.6; tr = m.n('BsdfTranslucent'); m.l(t.outputs[0], tr.inputs[0]); mx = m.n('MixShader'); mx.inputs[0].default_value = 0.42; m.l(pr.outputs[0], mx.inputs[1]); m.l(tr.outputs[0], mx.inputs[2]); tp = m.n('BsdfTransparent'); m2 = m.n('MixShader'); m.l(t.outputs[1], m2.inputs[0]); m.l(tp.outputs[0], m2.inputs[1]); m.l(mx.outputs[0], m2.inputs[2]); m.l(m2.outputs[0], m.out.inputs[0])
    hw = 2.6; hh = hw * H2 / W2; nx, ny = 90, 90; U, V = np.meshgrid(np.linspace(0, 1, nx), np.linspace(0, 1, ny), indexing='ij'); X = (U * 2 - 1) * hw; Z = (V * 2 - 1) * hh; Y = 0.10 * X * X - 0.22 * np.cos(np.clip(np.abs(X) - 0.9, -0.9, 9) * 1.6) * 0.5 - 0.05 * np.cos(Z * 3)
    v = np.stack([X, Y, Z], -1).reshape(-1, 3); f = [(i * ny + j, (i + 1) * ny + j, (i + 1) * ny + j + 1, i * ny + j + 1) for i in range(nx - 1) for j in range(ny - 1)]; o = mesh(v, f, m.m); l = o.data.uv_layers.new(name='UVMap'); vi = np.empty(len(o.data.loops), np.int64); o.data.loops.foreach_get('vertex_index', vi); l.data.foreach_set('uv', np.stack([U, V], -1).reshape(-1, 2)[vi].astype(np.float32).ravel())
    B = flat((0.50, 0.34, 0.16), 0.5, vary=0.2); y = lambda x, z: 0.10 * x * x - 0.11 * math.cos(max(abs(x) - 0.9, -0.9) * 1.6) - 0.05 * math.cos(z * 3) - 0.035
    for q in json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'kite.json'))): tube([(a * hw, y(a * hw, b * hh), b * hh) for a, b in q], 0.028, B, 7, sub=5)
    shoot('fly_kite', -2.7, 2.7, -hh - 0.05, hh + 0.05, 78, 0)
@job
def beam():
    """甬道顶上那道石梁：上下两道线脚，中间一格格浅浮雕"""
    light(**WARM); M = stone((0.12, 0.12, 0.15), (0.28, 0.27, 0.30), (0.46, 0.43, 0.42), 0.55, (-9, -8), wear=(0.70, 0.66, 0.60)); n = 8
    def one(o):
        for i in range(5): dbox((o + (i + 0.5) * W / 5, 0.1, 0.0), (W / 5 * 0.992, 1.0, 1.02), M, 700 + i, (0, 0, 0), 0.02, 0.6, 30)
        for z, h, d in ((0.56, 0.20, 1.34), (-0.56, 0.20, 1.34), (0.42, 0.08, 1.20), (-0.42, 0.08, 1.20)):
            for i in range(4): dbox((o + (i + 0.5) * W / 4 + z, 0.1, z), (W / 4 * 0.994, d, h), M, 720 + i + int(z * 9), (0, 0, 0), 0.02, 0.7, 30)
        for i in range(n):
            x = o + (i + 0.5) * W / n; q = np.linspace(0, 6.283, 33); tube([(x + 0.27 * math.cos(a), -0.40, 0.27 * math.sin(a)) for a in q], 0.034, M, 8, sub=1)
            for r in range(4): a = r * math.pi / 2; tube([(x + 0.27 * math.cos(a + t), -0.41, 0.27 * math.sin(a + t)) for t in (0,)] + [(x + 0.10 * math.cos(a + 0.78), -0.43, 0.10 * math.sin(a + 0.78)), (x + 0.27 * math.cos(a + 1.571), -0.41, 0.27 * math.sin(a + 1.571))], 0.026, M, 8, sub=6)
            rock((x, -0.42, 0), (0.06, 0.05, 0.06), M, i, 16, 0.05, 1, 0)
            xm = o + i * W / n; [tube([(xm + s * 0.30, -0.40, k * 0.06), (xm + s * 0.30, -0.40, k * 0.25), (xm + s * 0.08, -0.40, k * 0.25), (xm + s * 0.08, -0.40, k * 0.10), (xm + s * 0.19, -0.40, k * 0.10)], 0.026, M, 8, sub=4) for s in (-1, 1) for k in (-1, 1)]
    tiles(one); shoot('beam', 0, W, -0.72, 0.72, 100, 4)
@job
def gate_ball():
    """石绣球：镂着钱纹的石球，石狮追着玩的那颗"""
    light(**WARM); M = stone((0.16, 0.16, 0.17), (0.36, 0.35, 0.34), (0.56, 0.54, 0.49), 0.0, wear=(0.80, 0.77, 0.69), scale=1.4)
    u, w = np.meshgrid(np.linspace(0, 1, 420, endpoint=False), np.linspace(0, 1, 210), indexing='ij'); th = w * math.pi; ph = u * 6.28318; d = np.stack([np.sin(th) * np.cos(ph), np.sin(th) * np.sin(ph), np.cos(th)], -1); g = (1 + 5 ** 0.5) / 2; ic = np.array([(0, a, b * g) for a in (-1, 1) for b in (-1, 1)] + [(a, b * g, 0) for a in (-1, 1) for b in (-1, 1)] + [(b * g, 0, a) for a in (-1, 1) for b in (-1, 1)], float); ic /= np.linalg.norm(ic[0]); q = np.arccos(np.clip(d @ ic.T, -1, 1)); s = np.sort(q, -1); n = s[..., 0]; r = 1 + 0.050 * np.exp(-((n - 0.50) / 0.045) ** 2) + 0.045 * np.exp(-((s[..., 1] - s[..., 0]) / 0.055) ** 2) + 0.075 * ss(0.20, 0.13, n) - 0.055 * ss(0.075, 0.055, n) - 0.03 * ss(0.42, 0.36, n) * ss(0.20, 0.26, n) + 0.018 * fbm(d * 5, 4)
    v = (d * r[..., None]).reshape(-1, 3); f = [(i * 210 + j, i * 210 + j + 1, (i + 1) % 420 * 210 + j + 1, (i + 1) % 420 * 210 + j) for i in range(420) for j in range(209)]; o = mesh(v, f, M); o.rotation_euler = (0.5, 0.3, 0.4); shoot('gate_ball', -1.16, 1.16, -1.16, 1.16, 90, 0)
def ice():
    """老冰：深处发青，薄处透白，竖着一缕缕的纹"""
    m = N('ice'); lw = m.n('LayerWeight'); lw.inputs[0].default_value = 0.40; st = m.n('Mapping'); m.l(m.pos(), st.inputs[0]); st.inputs['Scale'].default_value = (5.0, 5.0, 0.55); g = m.noise(1.6, 7, 0.62, st.outputs[0], 0.7)
    v = m.math('ADD', m.math('MULTIPLY', lw.outputs['Facing'], 0.42), m.math('MULTIPLY', g, 0.62)); c = m.ramp(v, [(0.22, (0.11, 0.24, 0.38)), (0.36, (0.30, 0.50, 0.66)), (0.50, (0.60, 0.79, 0.90)), (0.64, (0.92, 0.97, 1.0))])
    c = m.mix(m.math('MULTIPLY', m.math('MULTIPLY', m.up(0.15, 0.75), m.ramp(m.noise(1.7, 6), [(0.34, (0, 0, 0)), (0.5, (1, 1, 1))])), 0.95), c, (0.92, 0.96, 1.0)); return m.done(c, 0.22, g, 0.25, sss=0.05, spec=0.6, coat=0.3)
@job
def icefall():
    """冰帘：一整片冻住的水帘，底下一排长短不一的冰棱，顶上接着雪檐"""
    light(sky=(0.62, 0.74, 1.0), sk=0.95, sun=(1.0, 0.96, 0.90), sp=3.4, frm=(-0.75, -0.55, 0.55), rp=2.6); I = ice(); g = np.random.default_rng(17); xs = np.linspace(-2.35, 2.35, 13)
    for i, x in enumerate(xs):                         # 前排：粗的，棱尖差不多齐
        h = 5.0 + 0.9 * g.random(); lo = 0.05 + 0.55 * g.random() * (i % 2); r = 0.27 + 0.10 * g.random(); xx = x + 0.12 * g.normal()
        fn = lambda u, w, xx=xx, lo=lo, r=r, sd=i, y=-0.25 * g.random(): (lambda q: np.stack([xx + 0.05 * np.sin(w * 7 + sd) + q * np.cos(u * 6.28318), y + q * np.sin(u * 6.28318), lo + w * (6.9 - lo)], -1))((r * (0.04 + 0.96 * np.minimum(1, (w * 2.1) ** 0.75)) + 0.10 * w * w) * (1 + 0.16 * np.sin(u * 6.28318 * 3 + sd * 2 + 1.5 * np.sin(w * 5)) + 0.22 * noise(np.stack([np.cos(u * 6.28318) * 1.2 + sd * 7, np.sin(u * 6.28318) * 1.2, w * 8.0], -1), sd)))
        grid(26, 90, fn, True, I)
    for i in range(12):                                # 后排：细的，补在缝里
        x = -2.2 + 0.4 * i + 0.1 * g.normal(); lo = 0.8 + 1.6 * g.random(); r = 0.15 + 0.06 * g.random()
        fn = lambda u, w, x=x, lo=lo, r=r, sd=40 + i: (lambda q: np.stack([x + q * np.cos(u * 6.28318), 0.35 + q * np.sin(u * 6.28318), lo + w * (6.9 - lo)], -1))(r * (0.05 + 0.95 * np.minimum(1, (w * 2.2) ** 0.8)) * (1 + 0.25 * noise(np.stack([np.cos(u * 6.28318) + sd * 3, np.sin(u * 6.28318), w * 7.0], -1), sd)))
        grid(18, 60, fn, True, I)
    def web(u, w):                                     # 冰棱之间连着的薄冰，越往上越满
        x = -2.55 + 5.1 * u; z = 2.7 + 4.2 * w + 0.7 * noise(np.stack([x * 1.6, 0 * x, 0 * x + 3], -1), 5) * (1 - w); return np.stack([x, 0.12 - 0.22 * np.abs(np.sin(x * 4.1 + 0.6 * np.sin(z))) - 0.10 * fbm(np.stack([x * 2, 0 * x, z * 0.6], -1), 4, 3), z], -1)
    grid(120, 60, web, False, I)
    shoot('icefall', -2.6, 2.6, -0.02, 6.5, 92, 0)
@job
def snowball():
    """雪团：一层层裹出来的，嵌着碎冰和冻土"""
    light(sky=(0.34, 0.48, 0.92), sk=0.70, sun=(1.0, 0.93, 0.80), sp=2.5, frm=(-0.45, -0.75, 0.85), rp=0.8); m = N('snow'); n = m.noise(2.4, 8, 0.62); c = m.ramp(n, [(0.30, (0.42, 0.55, 0.78)), (0.52, (0.76, 0.85, 0.95)), (0.72, (0.94, 0.96, 1.0))]); c = m.mix(m.ramp(m.ao(0.35), [(0.40, (0.9, 0.9, 0.9)), (0.88, (0, 0, 0))]), c, (0.16, 0.27, 0.52)); M = m.done(c, 0.8, m.noise(8, 7), 0.5, sss=0.05)
    u, w = np.meshgrid(np.linspace(0, 1, 300, endpoint=False), np.linspace(0, 1, 150), indexing='ij'); th = w * math.pi; ph = u * 6.28318; d = np.stack([np.sin(th) * np.cos(ph), np.sin(th) * np.sin(ph), np.cos(th)], -1)
    f1, f2, idd = cells(d * 1.9 + 4, 3); tw = 0.5 + 0.5 * np.sin(np.arctan2(d[..., 2], d[..., 0]) * 2 + 6.5 * np.sqrt(d[..., 0] ** 2 + d[..., 2] ** 2) + 1.6 * fbm(d * 1.5, 4, 8)); r = 1 + 0.07 * fbm(d * 1.6, 5, 2) + 0.12 * (0.45 - f1) + 0.075 * tw * (d[..., 1] < 0.4) + 0.02 * fbm(d * 7, 4, 7)
    mesh((d * r[..., None]).reshape(-1, 3), [(i * 150 + j, i * 150 + j + 1, (i + 1) % 300 * 150 + j + 1, (i + 1) % 300 * 150 + j) for i in range(300) for j in range(149)], M); C = ice(); D = stone((0.16, 0.15, 0.18), (0.30, 0.28, 0.30), (0.46, 0.43, 0.42), 0)
    g = np.random.default_rng(8)
    for i in range(13):                                # 嵌进去的，只露半截
        a = i * 0.483 * 2 + 0.4 * g.random(); k = 0.35 + 0.62 * g.random(); q = np.array([math.cos(a) * k, -math.sqrt(max(0.02, 1 - k * k)), math.sin(a) * k]); s = 0.12 + 0.11 * g.random(); rock(tuple(q * 1.0), (s, s * 0.8, s * 0.75), D if i % 3 == 0 else C, 80 + i, 24, 0.10, 1.2, 0.95)
    shoot('snowball', -1.30, 1.30, -1.30, 1.30, 100, 0)

def heave(name, kind, spec, frame, seed):
    """贴着地往左涌的一排：冰棱，或者掀起来的石板。左边是浪头，往右一路矮下去"""
    light(sky=(0.52, 0.64, 1.0), sk=0.80, sun=(1.0, 0.95, 0.86), sp=3.0, frm=(-0.6, -0.6, 0.7), rp=2.4); g = np.random.default_rng(seed); I = ice() if kind == 'ice' else stone((0.11, 0.11, 0.15), (0.29, 0.28, 0.32), (0.52, 0.49, 0.48), 0.35, (0, 1.4), scale=1.9, bs=0.9)
    S = flat((0.84, 0.90, 0.98), 0.75, vary=0.06, sss=0.12) if kind == 'ice' else stone((0.12, 0.09, 0.07), (0.24, 0.18, 0.13), (0.36, 0.28, 0.20), 0.0)
    for i, (x, h, r, lean) in enumerate(spec):
        y = 0.25 * g.normal() * (i % 3 > 0)
        if kind == 'ice': shardx((x, y, -0.12), h * 1.06, r * (1.45 if h < 1.2 else 1.0), I, (-lean, -0.06), seed + i, 0.62 + 0.14 * g.random())
        else: dbox((x - lean * h * 0.42, y, h * 0.40), (r * 2.0, r * 0.9, h * (0.85 + 0.2 * g.random())), I, seed + i, (0.16 * g.normal(), -lean + 0.05 * g.normal(), 0.30 * g.normal()), 0.10, 1.6, 26, 0.035)
    x0, x1 = frame[0] + 0.25, frame[1] - 0.2
    for i in range(16): t = g.random(); q = 0.08 + 0.11 * g.random() * (1 - 0.5 * t); rock((x0 + (x1 - x0) * t, -0.35 - 0.25 * g.random(), 0.02 + 0.05 * g.random()), (q * 1.5, q, q), S if i % 3 else I, seed + 30 + i, 24, 0.2, 1.4, 0.3 if kind == 'ice' else 0.8)
    shoot(name, *frame, 92, 0)
LOWS = [(-0.95, 1.12, 0.17, 0.52), (-0.62, 0.95, 0.20, 0.36), (-0.25, 1.05, 0.19, 0.44), (0.12, 0.78, 0.17, 0.30), (0.45, 0.84, 0.15, 0.38), (0.78, 0.58, 0.14, 0.26), (1.08, 0.60, 0.12, 0.34), (1.36, 0.38, 0.11, 0.2), (-1.15, 0.62, 0.12, 0.62)]
TALLS = [(-0.10, 2.95, 0.34, 0.10), (0.42, 2.45, 0.32, 0.02), (-0.50, 2.10, 0.27, 0.22), (0.86, 1.80, 0.28, -0.06), (0.15, 1.65, 0.26, 0.12), (1.22, 1.20, 0.22, -0.16), (-0.80, 1.25, 0.20, 0.34), (0.60, 1.10, 0.22, 0.0), (1.52, 0.70, 0.16, -0.22)]
@job
def surge_ice(): heave('surge_ice', 'ice', LOWS, (-1.75, 1.7, -0.12, 1.12), 5)
@job
def spire_ice(): heave('spire_ice', 'ice', TALLS, (-1.35, 1.85, -0.12, 2.95), 9)
@job
def surge_stone(): heave('surge_stone', 'stone', LOWS, (-1.75, 1.7, -0.12, 1.12), 15)
@job
def spire_stone(): heave('spire_stone', 'stone', TALLS, (-1.35, 1.85, -0.12, 2.95), 19)

if __name__ == '__main__':
    for w in (sys.argv[1:] or list(DO)):
        reset(); np.random.seed(1)
        try: DO[w]()
        except Exception:
            import traceback; traceback.print_exc(); print('FAILED', w, flush=True)
