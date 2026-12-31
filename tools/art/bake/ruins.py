"""石头料子和柱子：遗迹那一套、石绣球都用它。"""
from lib import *
def marble():
    m = N('marble'); big = m.noise(0.9, 8, 0.62, dist=0.6); fine = m.noise(7, 8, 0.65)
    c = m.ramp(big, [(0.25, (0.36, 0.33, 0.33)), (0.5, (0.62, 0.57, 0.50)), (0.75, (0.80, 0.75, 0.66))])
    c = m.mix(0.35, c, m.ramp(fine, [(0.35, (0.35, 0.32, 0.30)), (0.65, (0.92, 0.88, 0.80))]), 'OVERLAY')
    st = m.n('Mapping'); m.l(m.pos(), st.inputs[0]); st.inputs['Scale'].default_value = (3.5, 3.5, 0.35); streak = m.noise(1.6, 5, 0.6, st.outputs[0])
    c = m.mix(m.ramp(streak, [(0.50, (0, 0, 0)), (0.72, (0.75, 0.75, 0.75))]), c, (0.24, 0.22, 0.23))
    c = m.mix(m.ramp(m.ao(0.35), [(0.35, (0.85, 0.85, 0.85)), (0.85, (0, 0, 0))]), c, (0.10, 0.08, 0.11))
    c = m.mix(m.edge(0.505, 0.56), c, (0.95, 0.91, 0.82))
    moss = m.math('MULTIPLY', m.up(0.35, 0.8), m.ramp(m.noise(2.6, 6), [(0.42, (0, 0, 0)), (0.56, (1, 1, 1))]))
    low = m.math('MULTIPLY', m.math('SUBTRACT', 1, m.height(0.0, 1.3)), m.ramp(m.noise(1.9, 6), [(0.42, (0, 0, 0)), (0.6, (0.9, 0.9, 0.9))]))
    g = m.ramp(m.noise(9, 4), [(0.3, (0.07, 0.13, 0.04)), (0.7, (0.24, 0.32, 0.09))])
    c = m.mix(m.math('MAXIMUM', moss, low), c, g)
    h = m.math('ADD', m.math('MULTIPLY', fine, 0.6), m.math('MULTIPLY', m.noise(22, 5), 0.3))
    return m.done(c, 0.86, h, 0.55)
def leafy(c0=(0.05, 0.12, 0.03), c1=(0.26, 0.36, 0.09)):
    m = N('leaf'); i = m.n('ObjectInfo'); r = m.ramp(m.noise(1.7, 3), [(0.3, c0), (0.7, c1)]); return m.done(r, 0.55, sss=0.2)
def ivy(path, n, mat, stem, size=0.13, spread=0.22, seed=0):
    g = np.random.default_rng(seed); path = np.asarray(path, float); tube(path, 0.028, stem, 6); V = []; F = []
    seg = np.linalg.norm(np.diff(path, axis=0), axis=1); cum = np.r_[0, np.cumsum(seg)]
    for k in range(n):
        t = g.random() * cum[-1]; i = min(np.searchsorted(cum, t) - 1, len(path) - 2); i = max(i, 0); f = (t - cum[i]) / (seg[i] + 1e-9); p = path[i] * (1 - f) + path[i + 1] * f
        p = p + g.normal(size=3) * spread * np.array([1, 0.5, 1]) * 0.6; p[1] -= 0.05 + 0.1 * g.random(); s = size * (0.6 + 0.8 * g.random()); a = -math.pi / 2 + g.normal() * 0.8; tl = g.normal() * 0.5
        ax = np.array([math.cos(a), -0.35 + 0.3 * g.random(), math.sin(a)]); ax /= np.linalg.norm(ax); sd = np.cross(ax, [math.sin(tl) * 0.5, -1, 0.35]); sd /= np.linalg.norm(sd); nr = np.cross(sd, ax)
        o = [(0, 0, 0), (0.30, 0.42, 0.06), (0.52, 0.62, -0.04), (0.62, 0.30, 0.05), (1.05, 0, -0.08), (0.62, -0.30, 0.05), (0.52, -0.62, -0.04), (0.30, -0.42, 0.06), (0.5, 0, 0.0)]; b = len(V)
        V += [tuple(p + s * (x * ax + y * sd + z * nr)) for x, y, z in o]; F += [(b + 8, b + j, b + (j + 1) % 8) for j in range(8)]
    return mesh(V, F, mat, True)
def column(x, y, z0, tall, r, mat, seed=0, broken=True, cap=False, lean=0.0):
    nu, nv = 160, 220
    def fn(u, w):
        a = u * 2 * math.pi; z = z0 + w * tall; ent = r * (1 - 0.13 * w + 0.03 * np.sin(w * math.pi)); fl = 0.055 * r * (1 - np.abs(np.sin(a * 10)) ** 0.5) * 2.0
        base = np.where(z - z0 < 0.42, 0, 1); q = ent - fl * base
        q = np.where(z - z0 < 0.42, r * (1.18 + 0.10 * np.sin((z - z0) / 0.42 * math.pi * 2.0)), q)
        dr = np.stack([np.cos(a), np.sin(a), z * 0.0], -1); p = np.stack([np.cos(a) * r, np.sin(a) * r, z], -1); f1, f2, idd = cells(p * 1.5 + seed, seed); q = q * (1 + 0.05 * fbm(p * 1.6 + seed, 5, seed)) - 0.10 * r * ss(0.62, 0.80, idd) * ss(0.02, 0.2, f2 - f1)
        for k in range(1, 5):
            zj = z0 + tall * k / 4.6; q = q - 0.05 * r * np.exp(-((z - zj) / 0.018) ** 2) - 0.0 * u
        zz = z.copy()
        if broken: top = tall * (0.80 + 0.13 * noise(np.stack([np.cos(a) * 1.4 + seed, np.sin(a) * 1.4, 0 * a], -1), seed) + 0.10 * noise(np.stack([np.cos(a) * 4 + seed, np.sin(a) * 4, 0 * a], -1), seed + 3)); zz = z0 + np.minimum(z - z0, top); q = np.where(z - z0 > top, q * np.maximum(0.0, 1 - (z - z0 - top) / (tall - top + 1e-6)), q); zz = zz + np.where(z - z0 > top, 0.12 * fbm(np.stack([np.cos(a) * q * 5, np.sin(a) * q * 5, 0 * a + seed], -1), 4), 0)
        return np.stack([x + np.cos(a) * q + lean * (zz - z0), y + np.sin(a) * q, zz], -1)
    o = grid(nu, nv, fn, True, mat)
    box((x, y, z0 - 0.10), (r * 2.9, r * 2.9, 0.30), mat, 0.04)
    if cap:
        t = z0 + tall; grid(96, 24, lambda u, w: np.stack([x + lean * tall + np.cos(u * 6.283) * r * (0.86 + 0.52 * w ** 1.6 + 0.05 * np.sin(u * 6.283 * 8) * w), y + np.sin(u * 6.283) * r * (0.86 + 0.52 * w ** 1.6), t - 0.06 + 0.36 * w], -1), True, mat)
        box((x + lean * tall, y, t + 0.40), (r * 3.0, r * 3.0, 0.22), mat, 0.03)
    return o
if __name__ == '__main__':
    what = sys.argv[1:] or ['col0', 'col1', 'arch', 'pile']
    for w in what:
        reset(); light(); M = marble(); L = leafy(); S = flat((0.16, 0.10, 0.05))
        if w == 'col0':
            column(0, 0, 0, 5.2, 0.52, M, 3); rock((0.95, -0.2, 0.12), (0.42, 0.36, 0.30), M, 5); rock((-0.9, -0.3, 0.08), (0.30, 0.28, 0.22), M, 8)
            ivy([(-0.55, -0.45, 0.1), (-0.35, -0.60, 1.2), (0.25, -0.62, 2.1), (0.45, -0.52, 3.0), (0.1, -0.58, 3.7)], 90, L, S, seed=2); shoot('ruin_col0', -1.6, 1.6, -0.2, 5.0, 110)
        if w == 'arch':
            column(-2.3, 0, 0, 4.0, 0.46, M, 11, False, True); column(2.3, 0, 0, 4.0, 0.46, M, 17, False, True)
            R = 2.3
            for k in range(13):
                a0 = math.pi * k / 13; a1 = math.pi * (k + 1) / 13
                if k in (3, 4): continue
                def fn(u, ww, a0=a0, a1=a1, k=k):
                    pass
                am = (a0 + a1) / 2; j = np.random.default_rng(k); o = box((math.cos(am) * (R + 0.02), 0, 4.62 + math.sin(am) * R), (0.62, 0.86, R * math.pi / 13 * 0.985), M, 0.05, 2, (0, -am, 0.0)); o.location.y += 0.05 * j.normal()
            ivy([(2.3, -0.62, 0.2), (2.0, -0.62, 1.6), (2.5, -0.64, 2.8), (2.1, -0.66, 3.9), (2.0, -0.60, 5.2), (1.2, -0.60, 6.4), (0.4, -0.6, 6.9)], 220, L, S, 0.15, 0.26, 4)
            ivy([(1.3, -0.55, 6.2), (1.2, -0.6, 5.4), (1.25, -0.6, 4.7)], 40, L, S, 0.12, 0.12, 6); rock((-1.1, -0.2, 0.18), (0.52, 0.42, 0.36), M, 21); rock((-0.5, -0.4, 0.08), (0.26, 0.24, 0.18), M, 23)
            shoot('ruin_arch', -3.3, 3.3, -0.2, 7.4, 92)
