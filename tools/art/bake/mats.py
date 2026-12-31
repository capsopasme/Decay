from lib import *
def stone(c0=(0.20, 0.18, 0.21), c1=(0.42, 0.37, 0.34), c2=(0.62, 0.55, 0.45), moss=1.0, low=(0, 1.0), wear=(0.78, 0.70, 0.58), scale=1.0, g0=(0.05, 0.10, 0.03), g1=(0.21, 0.27, 0.07), bs=0.55, snow=0.0):
    m = N('stone'); big = m.noise(0.9 * scale, 8, 0.62, dist=0.6); fine = m.noise(7 * scale, 8, 0.65)
    c = m.ramp(big, [(0.28, c0), (0.5, c1), (0.74, c2)]); c = m.mix(0.40, c, m.ramp(fine, [(0.35, (0.30, 0.28, 0.30)), (0.65, (0.78, 0.74, 0.70))]), 'OVERLAY')
    st = m.n('Mapping'); m.l(m.pos(), st.inputs[0]); st.inputs['Scale'].default_value = (3.5, 3.5, 0.35); streak = m.noise(1.6, 5, 0.6, st.outputs[0])
    c = m.mix(m.ramp(streak, [(0.50, (0, 0, 0)), (0.72, (0.6, 0.6, 0.6))]), c, tuple(x * 0.6 for x in c0))
    c = m.mix(m.ramp(m.ao(0.35), [(0.35, (0.9, 0.9, 0.9)), (0.85, (0, 0, 0))]), c, (0.06, 0.05, 0.08)); c = m.mix(m.math('MULTIPLY', m.edge(0.505, 0.57), 0.8), c, wear)
    if moss > 0:
        a = m.math('MULTIPLY', m.up(0.35, 0.8), m.ramp(m.noise(2.6, 6), [(0.42, (0, 0, 0)), (0.56, (1, 1, 1))])); b = m.math('MULTIPLY', m.math('SUBTRACT', 1, m.height(*low)), m.ramp(m.noise(1.9, 6), [(0.42, (0, 0, 0)), (0.6, (0.9, 0.9, 0.9))]))
        c = m.mix(m.math('MULTIPLY', m.math('MAXIMUM', a, b), moss), c, m.ramp(m.noise(9, 4), [(0.3, g0), (0.7, g1)]))
    h = m.math('ADD', m.math('MULTIPLY', fine, 0.6), m.math('MULTIPLY', m.noise(22 * scale, 5), 0.3)); return m.done(c, 0.86, h, bs)
def wood(c0=(0.10, 0.055, 0.03), c1=(0.26, 0.15, 0.075), c2=(0.44, 0.28, 0.14), axis=0, wear=(0.60, 0.44, 0.27), moss=0.0, scale=1.0):
    m = N('wood'); st = m.n('Mapping'); m.l(m.pos(), st.inputs[0]); s = [6.0 * scale] * 3; s[axis] = 0.45 * scale; st.inputs['Scale'].default_value = s; g = m.noise(2.2, 8, 0.65, st.outputs[0], 0.8); fine = m.noise(6.0, 6, 0.7, st.outputs[0], 0.3)
    c = m.ramp(g, [(0.30, c0), (0.5, c1), (0.72, c2)]); c = m.mix(0.5, c, m.ramp(fine, [(0.35, (0.2, 0.2, 0.2)), (0.65, (0.8, 0.8, 0.8))]), 'OVERLAY'); i = m.n('ObjectInfo').outputs['Random']
    c = m.mix(m.math('MULTIPLY', i, 0.40), c, tuple(x * 0.45 for x in c1)); c = m.mix(m.ramp(m.ao(0.25), [(0.35, (0.85, 0.85, 0.85)), (0.85, (0, 0, 0))]), c, (0.03, 0.02, 0.03)); c = m.mix(m.math('MULTIPLY', m.edge(0.505, 0.58), 0.75), c, wear)
    if moss: c = m.mix(m.math('MULTIPLY', m.math('MULTIPLY', m.up(0.3, 0.8), m.ramp(m.noise(2.2, 6), [(0.45, (0, 0, 0)), (0.58, (1, 1, 1))])), moss), c, m.ramp(m.noise(9, 4), [(0.3, (0.05, 0.10, 0.03)), (0.7, (0.24, 0.30, 0.08))]))
    return m.done(c, 0.75, m.math('ADD', g, m.math('MULTIPLY', fine, 0.5)), 0.6)
def leaf(c0=(0.035, 0.10, 0.03), c1=(0.22, 0.32, 0.07), c2=None):
    m = N('leaf'); c = m.ramp(m.noise(1.7, 3), [(0.32, c0), (0.66, c1)] + ([(0.8, c2)] if c2 else [])); return m.done(c, 0.55, sss=0.15)
def crystal(c0, c1, glow=0.5, h=(0, 2.0)):
    """晶：深色打底，棱面随角度深浅不一，根上从里往外透光，棱线上一道亮"""
    m = N('cry'); lw = m.n('LayerWeight'); lw.inputs[0].default_value = 0.42; f = lw.outputs['Facing']; n = m.noise(1.6, 6, 0.65, dist=2.2); v = m.math('ADD', m.math('MULTIPLY', f, 0.50), m.math('MULTIPLY', n, 0.50))
    mid = tuple(0.45 * a + 0.55 * b for a, b in zip(c0, c1)); hi = tuple(min(1, 0.72 * x + 0.16) for x in c1); c = m.ramp(v, [(0.26, c0), (0.42, mid), (0.60, tuple(0.62 * x for x in c1)), (0.80, hi)])
    c = m.mix(m.math('MULTIPLY', m.edge(0.51, 0.57), 0.75), c, tuple(min(1, 0.5 * x + 0.5) for x in c1)); low = m.math('POWER', m.math('SUBTRACT', 1, m.height(*h), True), 2.0)
    return m.done(c, 0.30, n, 0.12, 0.0, m.mix(low, (0, 0, 0), c1), glow * 0.55, spec=0.45, coat=0.15)
def dbox(c, s, mat, seed=0, rot=(0, 0, 0), amp=0.035, chip=0.5, n=14, rnd=0.10):
    """崩了角的石块、木料：盒子细分以后按噪声推"""
    s = np.array(s, float) / 2; V = []; F = []
    for ax in range(3):
        for sg in (-1, 1):
            a, b = [i for i in range(3) if i != ax]; na = max(3, int(n * s[a] / s.max()) + 2); nb = max(3, int(n * s[b] / s.max()) + 2); base = len(V); u, w = np.meshgrid(np.linspace(-1, 1, na), np.linspace(-1, 1, nb), indexing='ij'); p = np.zeros((na, nb, 3)); p[..., a] = u * s[a]; p[..., b] = w * s[b]; p[..., ax] = sg * s[ax]
            V += [tuple(x) for x in p.reshape(-1, 3)]
            for i in range(na - 1):
                for j in range(nb - 1): q = [base + i * nb + j, base + (i + 1) * nb + j, base + (i + 1) * nb + j + 1, base + i * nb + j + 1]; F.append(q if (sg > 0) == (ax != 1) else q[::-1])
    V = np.array(V); r = rnd * s.min() * 2; core = np.clip(V, -(s - r), s - r); d = V - core; l = np.linalg.norm(d, axis=1)[:, None]; P = core + d / np.maximum(l, 1e-6) * np.minimum(l, r); o = np.random.default_rng(seed).random(3) * 50
    nd = P / s; edge = (np.abs(nd) > 0.72).sum(1); f = fbm(P * 1.7 + o, 5, seed); P = P * (1 + amp * f[:, None] / np.maximum(s, 0.25) * 0.6); P -= (P / (np.linalg.norm(P, axis=1)[:, None] + 1e-6)) * (chip * 0.16 * ss(0.05, 0.4, noise(P * 1.9 + o, seed + 5)) * (edge >= 2))[:, None] * min(1, s.min() * 2.2)
    ob = mesh(P, F, mat, True); ob.location = c; ob.rotation_euler = rot; md = ob.modifiers.new('w', 'WELD'); md.merge_threshold = 0.0015; return ob
def leaves(pts, mat, size=0.13, seed=0, droop=0.8, shape=0, up=False, dirs=None):
    """在一堆点上长叶子。shape 0 常春藤掌形，1 柳叶形"""
    g = np.random.default_rng(seed); V = []; F = []
    for idx, p in enumerate(np.asarray(pts, float)):
        s = size * (0.6 + 0.8 * g.random()); a = (math.pi / 2 if up else -math.pi / 2) + g.normal() * droop; tl = g.normal() * 0.6
        if dirs is not None: a = math.atan2(dirs[idx][2], dirs[idx][0]) + g.normal() * droop
        ax = np.array([math.cos(a), -0.45 + 0.5 * g.random(), math.sin(a)]); ax /= np.linalg.norm(ax); sd = np.cross(ax, [math.sin(tl) * 0.6, -1, 0.35]); sd /= np.linalg.norm(sd); nr = np.cross(sd, ax)
        o = [(0, 0, 0), (0.30, 0.42, 0.06), (0.52, 0.62, -0.04), (0.62, 0.30, 0.05), (1.05, 0, -0.08), (0.62, -0.30, 0.05), (0.52, -0.62, -0.04), (0.30, -0.42, 0.06), (0.5, 0, 0.0)] if shape == 0 else [(0, 0, 0), (0.3, 0.17, 0.03), (0.6, 0.20, 0.03), (0.9, 0.12, -0.03), (1.3, 0, -0.12), (0.9, -0.12, -0.03), (0.6, -0.20, 0.03), (0.3, -0.17, 0.03), (0.6, 0, -0.03)]
        b = len(V); V += [tuple(p + s * (x * ax + y * sd + z * nr)) for x, y, z in o]; F += [(b + 8, b + j, b + (j + 1) % 8) for j in range(8)]
    return mesh(V, F, mat, True)
def vine(path, n, mat, stem, size=0.13, spread=0.22, seed=0, r=0.028, shape=0):
    g = np.random.default_rng(seed); path = np.asarray(path, float); tube(path, r, stem, 6); seg = np.linalg.norm(np.diff(path, axis=0), axis=1); cum = np.r_[0, np.cumsum(seg)]; P = []
    for k in range(n):
        t = g.random() * cum[-1]; i = max(0, min(np.searchsorted(cum, t) - 1, len(path) - 2)); f = (t - cum[i]) / (seg[i] + 1e-9); p = path[i] * (1 - f) + path[i + 1] * f + g.normal(size=3) * spread * np.array([0.6, 0.3, 0.6]); p[1] -= 0.05 + 0.1 * g.random(); P.append(p)
    return leaves(P, mat, size, seed + 1, shape=shape)
def blob_leaves(c, s, n, mat, size=0.2, seed=0, shape=0):
    """一团叶冠：叶子铺在椭球壳上"""
    g = np.random.default_rng(seed); d = g.normal(size=(n, 3)); d /= np.linalg.norm(d, axis=1)[:, None]; r = 0.72 + 0.34 * g.random(n); P = np.array(c) + d * np.array(s) * r[:, None] * (1 + 0.25 * noise(d * 2.2 + seed, seed))[:, None]; return leaves(P, mat, size, seed + 1, 0.7, shape, dirs=d)
def blades(x0, x1, y0, y1, n, mat, h=(0.3, 0.7), w=0.028, seed=0, bend=0.5, base=lambda x, y: 0 * x, tile=None):
    """草"""
    g = np.random.default_rng(seed); V = []; F = []
    for k in range(n):
        x = x0 + (x1 - x0) * g.random(); y = y0 + (y1 - y0) * g.random(); t = h[0] + (h[1] - h[0]) * g.random() ** 1.4; b = bend * t * g.normal(0.12, 0.6); by = -0.25 * t * g.random(); z = float(base(np.array(x), np.array(y)))
        for off in ([0] if tile is None else [-tile, 0, tile]):
            if tile is not None and not (x0 - 1.2 < x + off < x1 + 1.2): continue
            o = len(V)
            for j in range(5): u = j / 4; ww = w * (1 - u ** 1.6) + 0.002; V += [(x + off + b * u * u - ww, y + by * u * u, z + t * u * (1 - 0.18 * u * abs(b) / t)), (x + off + b * u * u + ww, y + by * u * u, z + t * u * (1 - 0.18 * u * abs(b) / t))]
            F += [(o + 2 * j, o + 2 * j + 1, o + 2 * j + 3, o + 2 * j + 2) for j in range(4)]
    return mesh(V, F, mat, True)
def flower(c, r, mat, heart, seed=0, petals=6, cup=0.35, wide=0.5, face=(0, -1, 0.35)):
    g = np.random.default_rng(seed); f = np.array(face, float) + g.normal(size=3) * 0.28; f /= np.linalg.norm(f); a = np.cross(f, [0, 0, 1]); a /= np.linalg.norm(a) + 1e-9; b = np.cross(f, a); V = []; F = []; c = np.array(c, float)
    for k in range(petals):
        an = 2 * math.pi * k / petals + 0.15 * g.normal(); d = math.cos(an) * a + math.sin(an) * b; sd = np.cross(f, d); o = len(V)
        for u in (0.12, 0.4, 0.7, 0.92, 1.05):
            ww = wide * math.sin(min(1, u / 0.98) * math.pi * 0.62 + 0.25) * (0.35 if u > 1 else 1) * 0.72; lift = cup * u * u
            for s in (-1, 0, 1): V.append(tuple(c + r * (d * u + sd * ww * s * 0.9 + f * (lift + 0.10 * abs(s)))))
        F += [(o + 3 * i + j, o + 3 * i + j + 1, o + 3 * i + j + 4, o + 3 * i + j + 3) for i in range(4) for j in range(2)]
    mesh(V, F, mat, True); rock(tuple(c + f * r * 0.10), (r * 0.26,) * 3, heart, seed, 14, 0.05, 1, 0)
def shardx(c, h, r, mat, lean=(0, 0), seed=0, tip=0.72):
    """六棱晶柱"""
    g = np.random.default_rng(seed); n = 6; an = np.linspace(0, 2 * math.pi, n, endpoint=False) + g.random() * 2; rr = r * (0.78 + 0.4 * g.random(n)); L = []
    for z, k in ((-0.15, 0.8), (0.0, 0.86), (tip, 1.0)): L.append(np.stack([np.cos(an) * rr * k, np.sin(an) * rr * k * 0.9, np.full(n, h * z) + (0 if z < tip else h * 0.10 * (g.random(n) - 0.5))], -1))
    top = np.array([0.25 * r * g.normal(), 0.2 * r * g.normal(), h]); V = np.concatenate(L + [top[None]]); V[:, 0] += V[:, 2] * lean[0]; V[:, 1] += V[:, 2] * lean[1]; V += np.array(c); F = [(i * n + j, i * n + (j + 1) % n, (i + 1) * n + (j + 1) % n, (i + 1) * n + j) for i in range(2) for j in range(n)] + [(2 * n + j, 2 * n + (j + 1) % n, 3 * n) for j in range(n)]
    o = mesh(V, F, mat, False); b = o.modifiers.new('b', 'BEVEL'); b.width = r * 0.05; b.segments = 1; return o
def lantern(c, s, paper, iron, red=None):
    x, y, z = c; grid(40, 22, lambda u, w: np.stack([x + s * 0.5 * np.sin(np.clip(w, .02, .98) * math.pi) ** 0.55 * (1 + 0.025 * np.cos(u * 6.283 * 10)) * np.cos(u * 6.283), y + s * 0.5 * np.sin(np.clip(w, .02, .98) * math.pi) ** 0.55 * (1 + 0.025 * np.cos(u * 6.283 * 10)) * np.sin(u * 6.283), z + s * 0.62 * (w * 2 - 1)], -1), True, paper)
    for k in (-1, 1): box((x, y, z + k * s * 0.64), (s * 0.52, s * 0.52, s * 0.12), iron, 0.02)
    for k in range(5): tube([(x + s * 0.05 * (k - 2), y, z - s * 0.68), (x + s * 0.08 * (k - 2), y - 0.02, z - s * 1.15)], s * 0.022, red or iron, 5)
    tube([(x, y, z + s * 0.68), (x, y, z + s * 0.95)], s * 0.03, iron, 6)
