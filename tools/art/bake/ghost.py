"""鬼域的整套素材：远景里那张躺着的脸、托着路的手、纸人、花轿、无人的伞。用法（pip 装 bpy、scikit-image）：
BAKE_OUT=图放哪儿 python3 tools/art/bake/ghost.py [哪几件，不写就全烘]。烘完跑 make_ghost.py 收成素材。
每件出三张：颜色、法线（_n，勾边用）、远近（_d，蒙雾用）。"""
import sys
from mats import *
from sdf import *
DO = {}
def job(f): DO[f.__name__] = f; return f
MOONLIT = dict(sky=(0.34, 0.54, 0.60), sk=0.42, sun=(0.90, 1.0, 0.94), sp=3.4, frm=(0.72, -0.35, 0.9), rim=(0.46, 0.72, 0.80), rp=1.5, soft=0.14)

def shoot3(name, x0, x1, z0, z1, ppu, tilt=4.0, samples=40, near=30.0, far=50.0):
    import json; json.dump([x0, x1, z0, z1, ppu, tilt], open(f'{OUT}/{name}.json', 'w'))
    shoot(name, x0, x1, z0, z1, ppu, tilt, samples)
    s = bpy.context.scene; ov = N('dep'); cd = ov.n('CameraData'); m = ov.n('MapRange'); ov.l(cd.outputs['View Z Depth'], m.inputs[0]); m.inputs[1].default_value = near; m.inputs[2].default_value = far
    e = ov.n('Emission'); ov.l(m.outputs[0], e.inputs[0]); ov.l(e.outputs[0], ov.out.inputs[0]); vl = s.view_layers[0]; vl.material_override = ov.m
    s.cycles.samples = 4; s.cycles.use_denoising = False; s.view_settings.view_transform = 'Raw'; s.render.filepath = f'{OUT}/{name}_d.png'; bpy.ops.render.render(write_still=True); vl.material_override = None; s.cycles.use_denoising = True; s.view_settings.view_transform = 'Standard'; s.cycles.samples = SAMPLES

def pale(dark=(0.15, 0.20, 0.20), mid=(0.40, 0.47, 0.45), lite=(0.72, 0.78, 0.71), scale=1.6, bs=0.35): return stone(dark, mid, lite, moss=0, scale=scale, bs=bs, wear=(0.80, 0.86, 0.78))
def slate(dark=(0.018, 0.028, 0.034), mid=(0.055, 0.075, 0.082), lite=(0.13, 0.165, 0.165), scale=1.0, moss=0.0): return stone(dark, mid, lite, moss=moss, scale=scale, bs=0.5, wear=(0.24, 0.31, 0.31), g0=(0.05, 0.10, 0.09), g1=(0.16, 0.25, 0.21), low=(-9, -8))

# ------------------------------------------------ 脸
def face(p, lid=0.0):
    """脸朝 +z 仰着，头顶朝 -x，下巴朝 +x。lid：眼睛睁开几成"""
    q = p.copy(); q[:, 1] = np.sqrt(q[:, 1] ** 2 + 1e-5); x, y, z = q.T
    d = ell(q, (-0.30, 0, -0.50), (0.98, 0.76, 0.92)); d = add(d, ell(q, (0.25, 0, -0.22), (0.92, 0.56, 0.60)), 0.25)
    d = add(d, ell(q, (0.80, 0, -0.08), (0.34, 0.27, 0.36)), 0.22); d = add(d, ell(q, (1.03, 0, 0.15), (0.13, 0.14, 0.14)), 0.20)  # 下颌、下巴尖
    d = add(d, ell(q, (0.38, 0.33, 0.10), (0.34, 0.20, 0.23)), 0.20); d = add(d, cone(q, (-0.155, 0.10, 0.345), (-0.10, 0.46, 0.20), 0.085, 0.06), 0.16)  # 颧、眉骨
    d = cut(d, ell(q, (0.050, 0.26, 0.53), (0.13, 0.20, 0.15)), 0.14)
    d = add(d, cone(q, (-0.16, 0, 0.35), (0.370, 0, 0.590), 0.042, 0.056), 0.085); d = add(d, ell(q, (0.380, 0, 0.578), (0.064, 0.058, 0.060)), 0.08); d = add(d, ell(q, (0.395, 0.070, 0.500), (0.060, 0.040, 0.054)), 0.065)  # 鼻
    d = cut(d, ell(q, (0.455, 0.046, 0.500), (0.026, 0.026, 0.04)), 0.02); d = add(d, ell(q, (0.63, 0, 0.34), (0.20, 0.25, 0.145)), 0.10)
    d = add(d, ell(q, (0.595, 0.065, 0.470), (0.044, 0.120, 0.060)), 0.03); d = add(d, ell(q, (0.690, 0, 0.462), (0.055, 0.135, 0.072)), 0.03)  # 上唇两峰、下唇
    d = cut(d, np.maximum(np.abs(x - (0.641 - 0.10 * y * y)) - 0.007, np.maximum(y - 0.20, 0.40 - z)), 0.020); d = cut(d, ell(q, (0.805, 0, 0.44), (0.05, 0.13, 0.05)), 0.06); d = cut(d, ell(q, (0.52, 0, 0.545), (0.05, 0.022, 0.05)), 0.03)
    d = add(d, ell(q, (0.060, 0.265, 0.318), (0.125, 0.200, 0.128)), 0.045)  # 鼓着的眼皮
    w = np.clip((y - 0.085) / 0.37, 0, 1); bow = np.maximum(0, np.sin(w * np.pi)); line = 0.085 + 0.050 * bow - 0.02 * w; top = line - 0.010 - 0.150 * lid * bow ** 0.8; side = np.abs(y - 0.270) - 0.178
    d = cut(d, np.maximum(np.maximum(top - x, x - line), np.maximum(side, np.maximum(-d - 0.022 - 0.07 * lid, 0.2 - z))), 0.008); d = cut(d, np.maximum(np.abs(x - (line - 0.140 - 0.02 * bow)) - 0.002, np.maximum(side + 0.02, np.maximum(-d - 0.012, 0.2 - z))), 0.016)
    d = add(d, cone(p, (0.80, 0, -0.45), (2.3, 0, -1.55), 0.40, 0.60), 0.30); return add(d, ell(q, (0.10, 0.72, -0.35), (0.20, 0.07, 0.13)), 0.04)

def lashes(lid, R, at, k, mat):
    """睫毛：合着眼的时候就是那一弯黑线"""
    w = np.linspace(0.02, 1, 26); y = 0.085 + 0.37 * w; bow = np.maximum(0, np.sin(w * np.pi)); x = 0.085 + 0.050 * bow - 0.02 * w - (0.010 + 0.150 * bow ** 0.8) * lid
    for s in (-1, 1):
        lo, hi = np.full(26, 0.05), np.full(26, 0.75)
        for _ in range(22): m = (lo + hi) / 2; f = face(np.stack([x - 0.012, y, m], 1).astype(np.float32), lid); hi = np.where(f > 0, m, hi); lo = np.where(f > 0, lo, m)
        P = np.stack([x, s * y, hi + 0.004], 1); W = lambda q: q @ R.T * k + at; tube(W(P), (0.004 + 0.011 * bow ** 0.7) * k, mat, 6, sub=2)
        for i in range(2, 26): u = w[i]; d = np.array([0.055, s * 0.05 * (u - 0.3), 0.030]) * (0.7 + 0.8 * u) * (1 if s < 0 else 0.42); tube(W(np.stack([P[i], P[i] + d * 0.5 + [0, 0, 0.004], P[i] + d + [0.0, 0, 0.022]])), np.array([0.0055, 0.004, 0.0015]) * k, mat, 5, sub=2)

def strands(R, at, k, mat, n=170, seed=3):
    """一头长发：从发际往头顶后面披，顺着山势淌进雾里"""
    g = np.random.default_rng(seed)
    for _ in range(n):
        th = g.uniform(-1.5, 1.5); part = -0.47 + 0.30 * abs(np.sin(th)) ** 2.2; P = []; lift = 0.02 + 0.05 * g.random(); w = g.random() * 6; rx, ry, rz = 0.98 + lift, 0.76 + lift, 0.92 + lift; e = np.arcsin(np.clip((part + 0.30) / rx, -1, 1))
        for u in np.linspace(0, 1, 9):
            e2 = e - u * 2.3 * (0.9 + 0.15 * np.sin(w)); rr = np.cos(e2)
            if e2 < -1.25: break
            P.append([-0.30 + rx * np.sin(e2), ry * rr * np.sin(th) + 0.03 * np.sin(w + u * 7), -0.50 + rz * rr * np.cos(th)])
        P = np.array(P) @ R.T; end = P[-1]; d = np.array([-0.8, -0.10 * np.sign(th) + g.normal() * 0.10, -0.36 + 0.12 * g.normal()])
        for t in (0.35, 0.8, 1.5, 2.4): P = np.vstack([P, end + d * t + np.array([0, 0.05 * np.sin(w + t * 3), 0.10 * np.sin(w * 2 + t * 2.4) * t])])
        tube(P * k + at, np.array([0.026] * 3 + [0.034] * (len(P) - 5) + [0.03, 0.016]) * k, mat, 6, sub=4)

def ridge(y, z, amp, mat, seed, x0=-3.6, x1=3.6, rough=1.0, deep=1.4, sharp=1.0):
    """一道山：前后有厚度的起伏"""
    def fn(u, w):
        x = x0 + (x1 - x0) * u; yy = y + deep * (w - 0.5); base = fbm(np.stack([x * 0.55, 0 * x + seed, 0 * x], -1), 3, seed); h = z + amp * base * 1.6; body = h - np.abs(w - 0.5) ** 1.3 * 2.4 * amp; rg = 1 - np.abs(fbm(np.stack([x * 1.7, yy * 1.9, 0 * x + seed], -1), 5, seed + 3)) * 2.2
        return np.stack([x, yy, body + 0.30 * amp * rough * (rg - 0.5)], -1)
    return grid(420, 90, fn, mat=mat)

def snag(c, h, mat, seed=0, lean=0.0, r=0.05, hang=0, hmat=None, droop=1.0):
    """一棵枯树。hang：垂下来多少根头发似的枝"""
    g = np.random.default_rng(seed); tips = []
    def limb(p, d, l, r, k):
        P = [p]; q = np.array(p, float); dd = np.array(d, float)
        for i in range(4): dd = dd + g.normal(size=3) * np.array([0.26, 0.14, 0.14]); dd /= np.linalg.norm(dd); q = q + dd * l / 4; P.append(q.copy())
        tube(P, [r, r * 0.86, r * 0.70, r * 0.55, r * 0.40], mat, 7, 0.12, 5, seed + k, 4); tips.append((q.copy(), r, k))
        if k < 3:
            for _ in range(2 + (g.random() < 0.55)): j = g.integers(2, 5); s = dd + np.array([g.normal() * 0.9, g.normal() * 0.3, 0.25 + 0.3 * g.random()]); limb(P[j], s / np.linalg.norm(s), l * g.uniform(0.52, 0.74), r * 0.50, k + 1)
    limb(np.array(c, float), np.array([lean, 0, 1.0]), h * 0.55, r, 0)
    if hang:
        for p, _, k in tips:
            if k < 1: continue
            for _ in range(hang): l = h * g.uniform(0.30, 0.72) * droop; a = g.normal() * 0.05; o = p + np.array([g.normal() * 0.07, g.normal() * 0.05, 0]) * h; tube([o, o + [a * 0.4, 0, -l * 0.35], o + [a, 0, -l * 0.7], o + [a * 1.2 + 0.03, 0, -l]], [0.006 * h, 0.006 * h, 0.005 * h, 0.002 * h], hmat or mat, 4, sub=3)

def set_hand(pose, R, at, scale, mat, nm=None, step=0.022, seed=0, crack=0.0, wrist=1.6, **k):
    from mathutils import Matrix
    lo, hi = np.array((-1.35, -0.7, -wrist - 0.05)), np.array((1.0, 1.9, 2.75)); f = (lambda p: hand(p, pose, wrist=wrist, **k)[0] + (crack * fbm(p * 3.1 + seed, 4, seed) if crack else 0)); M = np.eye(4); M[:3, :3] = np.array(R) * scale; M[:3, 3] = at
    for o in [carve(f, lo, hi, step, mat)] + ([carve(lambda p: hand(p, pose, wrist=wrist, **k)[1], lo, hi, step * 0.7, nm)] if nm else []): o.matrix_world = Matrix(M.tolist())

GRIP = [(0.3, 0.5, 0.5), (1.2, 0.9, 0.5), (1.25, 0.9, 0.5), (1.2, 0.95, 0.5), (1.1, 0.95, 0.5)]
OPEN = [(0.1, 0.2, 0.3), (0.15, 0.35, 0.3), (0.1, 0.3, 0.3), (0.15, 0.35, 0.3), (0.25, 0.4, 0.3)]
CUP = [(0.45, 0.45, 0.4), (0.30, 0.55, 0.5), (0.26, 0.52, 0.5), (0.32, 0.55, 0.5), (0.42, 0.6, 0.5)]
CLAW = [(0.3, 0.6, 0.6), (0.5, 0.9, 0.7), (0.4, 1.0, 0.7), (0.5, 0.95, 0.7), (0.6, 0.9, 0.7)]

def pagoda(c, h, wall, roof, lit):
    """豆大的一座楼，好显出山有多大"""
    x, y, z = c
    for i in range(3):
        w = h * (0.34 - 0.07 * i); zz = z + h * 0.30 * i; box((x, y, zz + h * 0.10), (w, w, h * 0.20), wall, 0.0); box((x, y - w * 0.51, zz + h * 0.10), (w * 0.5, 0.004, h * 0.11), lit, 0.0)
        grid(4, 8, lambda u, q, w=w, zz=zz: np.stack([x + np.cos(u * 6.283 + 0.785) * w * (1.12 - 0.72 * q), y + np.sin(u * 6.283 + 0.785) * w * (1.12 - 0.72 * q), zz + h * (0.19 + 0.10 * q ** 1.6)], -1), True, roof, False)
    tube([(x, y, z + h * 0.86), (x, y, z + h * 1.10)], h * 0.012, roof, 5)

AT, SIZE, TURN = np.array([-0.50, 3.0, 1.54]), 1.14, 0.85
def far(lid, name, step=0.015, samples=56):
    light(sky=(0.30, 0.48, 0.54), sk=0.30, sun=(0.92, 1.0, 0.92), sp=3.0, frm=(0.62, 0.30, 0.95), rim=(0.46, 0.66, 0.74), rp=0.45)
    R = rot(0, TURN); F = pale(scale=2.2, bs=0.30); S = slate(scale=1.6); from mathutils import Matrix
    M = np.eye(4); M[:3, :3] = R * SIZE; M[:3, 3] = AT; o = carve(lambda p: face(p, lid) + 0.010 * fbm(p * 5, 4, 2), (-1.45, -1.1, -1.6), (2.5, 1.1, 0.85), step, F); o.matrix_world = Matrix(M.tolist())
    H = flat((0.035, 0.055, 0.060), 0.5, spec=0.5); strands(R, AT, SIZE, H)
    c = carve(lambda p: ell(p, (-0.36, 0, -0.52), (0.97, 0.77, 0.93)), (-1.45, -1.1, -1.6), (-0.1, 1.1, 0.6), 0.03, flat((0.02, 0.032, 0.036), 0.8)); c.matrix_world = Matrix(M.tolist())
    lashes(lid, R, AT, SIZE, flat((0.012, 0.018, 0.02), 0.6))
    if lid > 0:
        for s in (-1, 1): e = np.array([0.055, s * 0.265, 0.290]) @ R.T * SIZE + AT; rock(tuple(e), (0.118, 0.182, 0.118), flat((0.9, 1, 0.9), emit=(0.70, 1.0, 0.86), ek=0.9), 1, 40, 0, 1, 0)
    ridge(7.5, 1.15, 0.55, S, 5, rough=1.1); ridge(5.6, 0.92, 0.42, S, 11); ridge(1.9, 0.62, 0.34, S, 23, rough=1.2); ridge(0.4, 0.30, 0.30, S, 31, rough=1.2)
    B = slate((0.01, 0.014, 0.017), (0.03, 0.04, 0.045), (0.07, 0.09, 0.09)); g = np.random.default_rng(8)
    for x, y, z, h in ((-1.14, 2.32, 2.18, 0.20), (0.76, 2.40, 1.82, 0.13), (-2.3, 1.7, 1.0, 0.24), (1.9, 1.7, 1.02, 0.22), (2.2, 1.7, 1.0, 0.16), (-1.9, 1.7, 1.0, 0.18)): snag((x, y, z), h, B, int(x * 50) % 97, 0.1 * g.normal(), 0.012)
    z_ = np.array([-0.93, -0.16, 0.20]); z_ /= np.linalg.norm(z_); y_ = np.array([0.20, -0.42, 0.90]); y_ -= z_ * (y_ @ z_); y_ /= np.linalg.norm(y_)  # 右边伸过来的那只手，掌心朝天
    set_hand(CUP, np.stack([np.cross(y_, z_), y_, z_], 1), (2.74, 2.5, 0.98), 0.56, F, None, 0.02, 4, 0.01, wrist=2.2); W = flat((0.03, 0.03, 0.035), 0.8)
    pagoda((2.32, 2.36, 1.22), 0.40, W, flat((0.02, 0.03, 0.035), 0.6), flat((0.9, 0.2, 0.1), emit=(1.0, 0.16, 0.08), ek=3.0))
    shoot3(name, -2.985, 2.985, 0.0, 3.36, 300, 5, samples, 38, 50)
@job
def far_shut(): far(0.0, "far_shut", float(os.environ.get("STEP", 0.015)), int(os.environ.get("SPP", 56)))
@job
def far_half(): far(0.5, "far_half", float(os.environ.get("STEP", 0.015)), int(os.environ.get("SPP", 56)))
@job
def far_open(): far(1.0, "far_open", float(os.environ.get("STEP", 0.015)), int(os.environ.get("SPP", 56)))

# ------------------------------------------------ 纸：画好花纹贴上去
def drawn(name, size, fn):
    """PIL 画一张图存下来，返回 Blender 里的贴图节点用得上的图"""
    from PIL import Image, ImageDraw
    im = Image.new('RGB', (size, size)); fn(ImageDraw.Draw(im), size, im); p = f'{OUT}/_{name}.png'; im.save(p); return bpy.data.images.load(p, check_existing=False)
def printed(img, c, s, rough=0.75, emit=0.0, bump=0.25, yaw=0.0):
    """从正面（-y）把图投上去：c 是中心，s 是图有多宽"""
    m = N('print'); tc = m.n('NewGeometry'); mp = m.n('Mapping'); m.l(tc.outputs['Position'], mp.inputs[0]); mp.vector_type = 'TEXTURE'; mp.inputs['Location'].default_value = (c[0], c[1], c[2]); mp.inputs['Rotation'].default_value = (math.pi / 2, 0, yaw); mp.inputs['Scale'].default_value = (s, s, s)
    ad = m.n('VectorMath', operation='ADD'); m.l(mp.outputs[0], ad.inputs[0]); ad.inputs[1].default_value = (0.5, 0.5, 0); t = m.n('TexImage'); t.image = img; t.extension = 'EXTEND'; m.l(ad.outputs[0], t.inputs[0]); n = m.noise(5, 6)
    col = m.mix(0.35, t.outputs[0], m.ramp(n, [(0.3, (0.35, 0.35, 0.35)), (0.7, (0.72, 0.72, 0.72))]), 'OVERLAY'); return m.done(col, rough, n, bump, 0.0, col if emit else None, emit)
def FONT(px):
    from PIL import ImageFont
    for p in ('/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc', '/usr/share/fonts/noto-cjk/NotoSerifCJK-Bold.ttc'):
        if os.path.exists(p): return ImageFont.truetype(p, px)
    raise FileNotFoundError('要一套宋体')
IVORY, INKY = (226, 224, 206), (18, 18, 20)
def mask(d, s, im, girl=True, eyes=True):
    """纸人的脸：惨白，两团胭脂，眼睛只描了眶——没点睛"""
    from PIL import ImageFilter, Image, ImageDraw
    d.rectangle((0, 0, s, s), fill=IVORY); b = Image.new('RGB', (s, s), IVORY); q = ImageDraw.Draw(b)
    for k in (-1, 1): q.ellipse((s * (0.5 + 0.215 * k - 0.085), s * 0.56, s * (0.5 + 0.215 * k + 0.085), s * 0.73), fill=(176, 52, 44))
    im.paste(b.filter(ImageFilter.GaussianBlur(s * 0.016))); u = s / 512
    for k in (-1, 1):
        cx = 256 + 92 * k; P = [(cx - 46 * k + 92 * k * t, 262 - 26 * math.sin(math.pi * t) ** 0.8 - 12 * t) for t in np.linspace(0, 1, 24)]; Q = [(cx - 46 * k + 92 * k * t, 262 + 12 * math.sin(math.pi * t) - 12 * t) for t in np.linspace(0, 1, 24)]
        d.line([(x * u, y * u) for x, y in P], fill=INKY, width=int(8 * u)); d.line([(x * u, y * u) for x, y in Q], fill=INKY, width=int(3 * u)); d.line([((cx - 50 * k + 104 * k * t) * u, (206 - 22 * math.sin(math.pi * min(1, t * 1.1)) - 4 * t) * u) for t in np.linspace(0, 1, 20)], fill=INKY, width=int((7 if girl else 10) * u))
    d.line([(252 * u, 290 * u), (246 * u, 338 * u), (258 * u, 342 * u)], fill=(120, 108, 96), width=int(3 * u)); M = [(256 + 30 * t, 388 + 9 * math.cos(t * 3.1) - 3 * (1 - abs(t))) for t in np.linspace(-1, 1, 20)]; d.polygon([(x * u, y * u) for x, y in M] + [(256 * u, 408 * u)], fill=(150, 24, 22)); d.line([((256 + 46 * t) * u, (388 - 9 * t * t) * u) for t in np.linspace(-1, 1, 20)], fill=(90, 14, 14), width=int(3 * u))
def orbm(c, r, mat, n=64, cap=None):
    u, w = np.meshgrid(np.linspace(0, 1, n, endpoint=False), np.linspace(0.001, 0.999, n // 2), indexing='ij'); th = w * math.pi; ph = u * 2 * math.pi; r = np.array(r) * np.ones(3); p = np.stack([np.sin(th) * np.cos(ph) * r[0], np.sin(th) * np.sin(ph) * r[1], np.cos(th) * r[2]], -1) + np.array(c)
    if cap is not None: p = cap(p)
    v = p.reshape(-1, 3); m = n // 2; return mesh(v, [(i * m + j, i * m + j + 1, (i + 1) % n * m + j + 1, (i + 1) % n * m + j) for i in range(n) for j in range(m - 1)], mat)
CRIM, TEALY, WHITE_ = (0.20, 0.022, 0.026), (0.045, 0.13, 0.13), (0.62, 0.64, 0.58)
def paper(c, vary=0.16): return flat(c, 0.8, bumpk=0.25, vary=vary, scale=4)
LAMPLIT = dict(sky=(0.34, 0.50, 0.56), sk=0.50, sun=(0.88, 1.0, 0.94), sp=3.2, frm=(0.66, -0.55, 0.9), rim=(0.46, 0.78, 0.82), rp=2.2, soft=0.12)

def head(c, r, kind, yaw=0.0):
    """纸人的头。yaw 往哪边转（0 正对着）"""
    from mathutils import Matrix
    before = set(bpy.data.objects); tex = drawn('mask' + kind, 512, lambda d, s, im: mask(d, s, im, kind == 'girl')); F = printed(tex, (0, 0, 0), r * 2.25); H = flat((0.012, 0.014, 0.018), 0.45, spec=0.6); x = r
    orbm((0, 0, 0), (x * 0.86, x * 0.80, x), F)
    if kind == 'girl':
        orbm((0, x * 0.20, x * 0.20), (x * 0.98, x * 0.86, x * 0.98), H)
        for k in (-1, 1): orbm((k * x * 0.80, x * 0.10, x * 0.86), (x * 0.40, x * 0.34, x * 0.40), H); orbm((k * x * 0.80, -x * 0.16, x * 0.66), (x * 0.13,) * 3, paper((0.55, 0.05, 0.05))); tube([(k * x * 0.84, -x * 0.1, x * 0.5), (k * x * 0.96, -x * 0.12, -x * 0.2), (k * x * 0.90, -x * 0.12, -x * 0.9)], x * 0.035, paper((0.50, 0.05, 0.05)), 5)
    else:
        orbm((0, x * 0.22, x * 0.16), (x * 0.95, x * 0.80, x * 0.95), H); K = paper((0.02, 0.03, 0.035)); grid(40, 10, lambda u, w: np.stack([x * (0.92 - 0.26 * w ** 2) * np.cos(u * 6.283), x * 0.06 + x * (0.90 - 0.26 * w ** 2) * np.sin(u * 6.283), x * (0.46 + 0.72 * w)], -1), True, K, cap=True); orbm((0, x * 0.06, x * 1.24), (x * 0.12,) * 3, paper((0.50, 0.05, 0.05)))
    M = Matrix.Translation(c) @ Matrix.Rotation(yaw, 4, 'Z')
    for o in set(bpy.data.objects) - before:
        if o.type == 'MESH': o.matrix_world = M @ o.matrix_world
    bpy.context.view_layer.update()
def robe(z1, r0, r1, mat, folds=9, x=0, y=0, flare=1.6, deep=0.07, flat_=0.72, z0=0.0, seed=0):
    """一件立着的纸袍：上细下宽，竖着的褶"""
    def fn(u, w):
        a = u * 6.283; r = (r1 + (r0 - r1) * (1 - w) ** flare) * (1 + deep * (1 - 0.6 * w) * np.cos(a * folds + 3 * np.sin(w * 2 + seed))); return np.stack([x + r * np.cos(a), y + r * flat_ * np.sin(a), z0 + (z1 - z0) * w], -1)
    return grid(160, 40, fn, True, mat)
def sleeve(a, b, r0, r1, mat, drop=0.5):
    """一只袖子：从肩到手，底下垂着一片"""
    a, b = np.array(a, float), np.array(b, float)
    def fn(u, w): p = a + (b - a) * w[..., None]; an = u * 6.283; r = r0 + (r1 - r0) * w; dz = np.sin(an); return p + np.stack([0 * an, r * 0.45 * np.cos(an), r * dz - drop * w * np.maximum(0, -dz) ** 0.7], -1)
    return grid(40, 24, fn, True, mat)
def doll(kind, neck=1.80):
    """纸人的身子（头另画，好转过来看人）"""
    if kind == 'girl':
        robe(1.02, 0.62, 0.26, paper(WHITE_), 14); robe(neck, 0.40, 0.16, paper(CRIM), 7, z0=0.86, flare=1.2, deep=0.03); tube([(0, -0.20, neck - 0.02), (-0.02, -0.27, 1.5), (0.10, -0.31, 1.2), (0.16, -0.32, 0.90)], 0.022, paper(TEALY), 6)
        for k in (-1, 1): sleeve((k * 0.15, -0.02, neck - 0.14), (k * 0.20, -0.42, 1.30), 0.13, 0.17, paper(CRIM), 0.34)
        orbm((0, -0.50, 1.30), (0.12, 0.08, 0.09), paper((0.66, 0.66, 0.58)))
    else:
        robe(neck, 0.56, 0.17, paper(TEALY), 10); tube([(0.18, -0.14, neck - 0.05), (0.02, -0.30, 1.35), (-0.20, -0.33, 1.0)], 0.02, paper(CRIM), 6); orbm((-0.03, -0.31, 1.33), (0.16, 0.06, 0.15), paper(CRIM))
        for k in (-1, 1): sleeve((k * 0.16, 0, neck - 0.14), (k * 0.42, -0.16, 1.02), 0.13, 0.15, paper(TEALY), 0.20); orbm((k * 0.44, -0.18, 0.98), (0.07, 0.06, 0.09), paper((0.66, 0.66, 0.58)))
    tube([(0, 0, neck - 0.1), (0, 0, neck + 0.1)], 0.07, paper((0.66, 0.66, 0.58)), 10)
@job
def doll_girl(): light(**LAMPLIT); doll('girl'); shoot3('doll_girl', -0.8, 0.8, -0.02, 1.96, 110, 6)
@job
def doll_boy(): light(**LAMPLIT); doll('boy'); shoot3('doll_boy', -0.8, 0.8, -0.02, 1.96, 110, 6)
def heads(kind):
    for n, yaw in (('a', -1.0), ('b', -0.42), ('c', 0.0)): reset(); light(**LAMPLIT); head((0, 0, 0), 0.36, kind, yaw); shoot3(f'head_{kind}_{n}', -0.5, 0.5, -0.55, 0.62, 110, 2)
@job
def heads_girl(): heads('girl')
@job
def heads_boy(): heads('boy')

# ------------------------------------------------ 路边立着的
def lampw(c, s, word='囍', k=1.0):
    """白纸灯笼，上头一个墨写的双喜"""
    def art(d, n, im): d.rectangle((0, 0, n, n), fill=(232, 236, 214)); f = FONT(int(n * 0.52)); b = d.textbbox((0, 0), word, font=f); d.text((n / 2 - (b[0] + b[2]) / 2, n / 2 - (b[1] + b[3]) / 2), word, font=f, fill=(16, 18, 20))
    P = printed(drawn('xi', 512, art), c, s * 1.05, emit=0.55 * k); I = flat((0.03, 0.035, 0.04), 0.5); x, y, z = c
    grid(64, 30, lambda u, w: np.stack([x + s * 0.47 * np.sin(np.clip(w, .03, .97) * math.pi) ** 0.5 * (1 + 0.016 * np.cos(w * 60)) * np.cos(u * 6.283), y + s * 0.47 * np.sin(np.clip(w, .03, .97) * math.pi) ** 0.5 * np.sin(u * 6.283), z + s * 0.60 * (w * 2 - 1)], -1), True, P)
    for q in (-1, 1): box((x, y, z + q * s * 0.61), (s * 0.40, s * 0.40, s * 0.08), I, 0.01)
    tube([(x, y, z + s * 0.62), (x, y, z + s * 0.95)], s * 0.02, I, 5)
    for q in range(3): tube([(x + s * 0.06 * (q - 1), y, z - s * 0.64), (x + s * 0.09 * (q - 1), y - 0.02, z - s * 1.0)], s * 0.016, flat((0.6, 0.62, 0.55)), 4)
def bamboo(): return flat((0.10, 0.13, 0.11), 0.6, bumpk=0.3, vary=0.3, scale=6)
@job
def lamp_pole():
    light(**LAMPLIT); B = bamboo(); tube([(-0.5, 0, -0.1), (-0.42, 0, 1.4), (-0.20, 0, 2.7), (0.22, 0, 3.5), (0.62, 0, 3.66)], [0.055, 0.050, 0.042, 0.030, 0.018], B, 10)
    for z, x in ((0.5, -0.47), (1.05, -0.445), (1.6, -0.40), (2.15, -0.31), (2.65, -0.21)): orbm((x, 0, z), (0.062, 0.062, 0.024), B)
    lampw((0.62, 0, 2.88), 0.74); g = np.random.default_rng(3)
    for i in range(3): rock((-0.5 + 0.25 * i, -0.15, 0.03), (0.16, 0.14, 0.11), slate(), i + 4)
    shoot3('lamp_pole', -0.85, 1.1, 0, 3.78, 100, 6)
@job
def banner():
    """引魂幡：杆在左边，纸条往右飘"""
    light(**LAMPLIT); B = bamboo(); tube([(-1.1, 0, -0.1), (-1.06, 0, 1.6), (-1.0, 0, 3.2), (-0.92, 0, 4.25)], [0.055, 0.05, 0.04, 0.03], B, 10); W_ = paper((0.58, 0.61, 0.55)); g = np.random.default_rng(5); orbm((-0.92, 0, 4.30), (0.09, 0.09, 0.11), paper(CRIM))
    for k in range(13):
        z0 = 4.10 - 0.07 * (k % 4) - 0.05 * g.random(); l = 1.5 + 1.1 * g.random(); dr = 0.25 + 0.75 * g.random(); w0 = 0.075 + 0.05 * g.random(); ph = g.random() * 6; y = 0.14 * g.normal()
        def fn(u, w, z0=z0, l=l, dr=dr, w0=w0, ph=ph, y=y): x = -0.90 + l * u * (0.55 + 0.45 * u) * 0.92; z = z0 - dr * u ** 1.4 + 0.13 * np.sin(u * 6 + ph) * u; return np.stack([x, y + 0.10 * np.sin(u * 7 + ph) + 0.05 * w, z + w0 * (w * 2 - 1) * (1 - 0.3 * u) * (1 + 0.5 * np.sin(u * 5 + ph))], -1)
        grid(40, 5, fn, mat=W_ if k % 5 else paper((0.20, 0.03, 0.03)))
    for z in (4.12, 3.86): tube([(-0.98 + 0.30 * math.cos(a), 0.30 * math.sin(a), z) for a in np.linspace(0, 6.283, 25)], 0.022, B, 5, sub=2)
    rock((-1.0, -0.15, 0.04), (0.20, 0.16, 0.13), slate(), 9); rock((-1.28, -0.1, 0.02), (0.13, 0.12, 0.09), slate(), 12); shoot3('banner', -1.45, 1.75, 0, 4.48, 92, 6)
def weeper(c, h, T, H, seed=0, flip=1, hair=9, roots=True):
    """一棵老柳：身子扭着往上，枝子先扬起来再耷拉下去，底下垂的不是叶子，是头发"""
    g = np.random.default_rng(seed); c = np.array(c, float); f = flip; P = np.array([(0, 0, -0.03), (-0.05 * f, 0, 0.14), (0.05 * f, 0.01, 0.30), (0.02 * f, 0, 0.44), (-0.07 * f, 0, 0.58), (-0.03 * f, 0, 0.72), (0.05 * f, 0, 0.84)]); P = P + g.normal(size=P.shape) * np.array([0.014, 0.006, 0]); tube(c + P * h, np.array([0.062, 0.048, 0.042, 0.038, 0.030, 0.020, 0.010]) * h, T, 18, 0.30, 7 / h, seed, 9); tips = []
    for i, (j, sx, up, l) in enumerate(((2, 1, 0.10, 0.36), (3, -1, 0.13, 0.44), (4, 1, 0.14, 0.50), (4, -1, 0.10, 0.30), (5, -1, 0.15, 0.42), (5, 1, 0.12, 0.34), (6, 1, 0.09, 0.30), (6, -1, 0.08, 0.26))):
        sx *= f; o = P[j]; l *= g.uniform(0.85, 1.12); y = g.normal() * 0.05; L = np.array([o, o + [sx * l * 0.28, y * 0.4, up * 0.75], o + [sx * l * 0.60, y * 0.8, up * 0.95], o + [sx * l * 0.86, y, up * 0.62], o + [sx * l, y, up * 0.10]]); tube(c + L * h, np.array([0.020, 0.014, 0.009, 0.006, 0.003]) * h * (1.2 if i < 3 else 0.9), T, 8, 0.2, 9 / h, seed + i, 6)
        for u in np.linspace(0.22, 1.0, hair + 5): k = u * 4; a_ = min(3, int(k)); tips.append((L[a_] + (L[a_ + 1] - L[a_]) * (k - a_), u))
    for q, u in tips:
        for _ in range(2): d = (0.16 + 0.40 * g.random()) * (0.55 + 0.45 * u); w = g.normal() * 0.012; o = q + [g.normal() * 0.008, g.normal() * 0.012, 0]; d = min(d, q[2] - 0.05); tube(c + np.array([o, o + [w * 0.4, 0, -d * 0.35], o + [w, 0, -d * 0.7], o + [w * 1.3 + 0.008, 0, -d]]) * h, np.array([0.0026, 0.0028, 0.0022, 0.0008]) * h, H, 4, sub=3)
    if roots:
        for q in range(7): a = -1.1 + 0.37 * q; tube(c + np.array([(0, -0.01, 0.10), (a * 0.07, -0.05, 0.045), (a * 0.15, -0.07, 0.012), (a * 0.21, -0.07, -0.02)]) * h, np.array([0.034, 0.022, 0.013, 0.004]) * h, T, 9, 0.25, 9 / h, q, 6)
@job
def willow(): light(**LAMPLIT); weeper((0, 0, 0), 5.6, slate((0.022, 0.03, 0.033), (0.075, 0.095, 0.098), (0.19, 0.23, 0.225), 1.4), flat((0.030, 0.042, 0.048), 0.5, spec=0.5), 5); shoot3('willow', -3.1, 3.1, 0, 5.5, 80, 6, 48)
def lily(c, h, P, S, G, seed):
    """彼岸花：一根光杆，顶上一圈往回卷的细瓣，蕊丝翘得老长"""
    g = np.random.default_rng(seed); x, y, z = c; l = 0.10 * g.normal(); top = np.array([x + l, y - 0.03, z + h]); tube([(x, y, z), (x + l * 0.3, y, z + h * 0.5), tuple(top)], [0.022, 0.018, 0.016], S, 6)
    for f in range(6):
        a = 2 * math.pi * f / 6 + 0.3 * g.normal(); d = np.array([math.cos(a), math.sin(a) * 0.8, 0.0]); o = top + d * 0.05
        for p in range(5):
            b = a + (p - 2) * 0.42; e = np.array([math.cos(b), math.sin(b) * 0.8, 0]); s = 0.24 * (0.85 + 0.3 * g.random()); u = np.linspace(0, 1, 9); R_ = o + np.outer(s * np.sin(u * 2.5) * 0.95, e) + np.outer(s * (0.55 * np.sin(u * 2.7) - 0.62 * u ** 3), [0, 0, 1]); sd = np.cross(e, [0, 0, 1]); w = 0.030 * np.sin(np.clip(u * 0.92 + 0.06, 0, 1) * math.pi) ** 0.7 * (1 + 0.25 * np.sin(u * 22)); V = np.stack([R_ - sd * w[:, None], R_ + sd * w[:, None] + [0, 0, 0.008]], 1).reshape(-1, 3); mesh(V, [(2 * i, 2 * i + 1, 2 * i + 3, 2 * i + 2) for i in range(8)], P)
        for p in range(3): b = a + (p - 1) * 0.5; e = np.array([math.cos(b), math.sin(b) * 0.8, 0]); s = 0.36 * (0.9 + 0.3 * g.random()); tube([o, o + e * s * 0.55 + [0, 0, 0.03], o + e * s * 0.95 + [0, 0, 0.13], o + e * s * 1.05 + [0, 0, 0.24]], [0.006, 0.005, 0.004, 0.004], P, 4, sub=3); orbm(o + e * s * 1.06 + [0, 0, 0.25], (0.016, 0.012, 0.010), G, 10)
PETAL = lambda: flat((0.86, 0.88, 0.80), 0.55, vary=0.08, sss=0.2); STALK = lambda: flat((0.05, 0.10, 0.085), 0.6)
@job
def lily_a():
    light(**LAMPLIT); P, S, G = PETAL(), STALK(), flat((0.55, 0.50, 0.30))
    for i, (x, y, h) in enumerate(((-0.62, 0.1, 0.92), (-0.22, -0.1, 1.28), (0.22, 0.12, 1.02), (0.62, -0.05, 1.16), (0.02, -0.3, 0.72), (-0.44, -0.3, 0.60), (0.44, -0.32, 0.66))): lily((x, y, 0), h, P, S, G, i + 3)
    shoot3('lily_a', -1.1, 1.1, 0, 1.75, 105, 8)
@job
def lily_b():
    light(**LAMPLIT); P, S, G = PETAL(), STALK(), flat((0.55, 0.50, 0.30))
    for i, (x, y, h) in enumerate(((-0.26, 0.1, 0.78), (0.24, 0, 0.98), (0.0, -0.25, 0.56))): lily((x, y, 0), h, P, S, G, i + 31)
    shoot3('lily_b', -0.72, 0.72, 0, 1.42, 105, 8)
def lacquer(c=(0.15, 0.018, 0.018), w=(0.34, 0.10, 0.06)): return wood(tuple(0.35 * x for x in c), c, tuple(1.7 * x for x in c), 2, w, scale=1.0)
@job
def door():
    """荒地里立着一扇门，开了一道缝：里头透着光，门沿上扒着四根手指"""
    light(**LAMPLIT); L = lacquer(); D = slate((0.02, 0.024, 0.028), (0.06, 0.07, 0.075), (0.13, 0.15, 0.15)); G = flat((0.20, 0.17, 0.09), 0.35, 0.8)
    for k in (-1, 1): dbox((k * 1.02, 0, 1.55), (0.26, 0.30, 3.1), L, 3 + k, (0, 0, 0), 0.03, 0.5, 20); dbox((k * 1.02, -0.06, 0.16), (0.42, 0.44, 0.34), D, 7 + k)
    dbox((0, 0, 3.10), (2.9, 0.34, 0.26), L, 5, (0, 0.012, 0), 0.03, 0.6); dbox((0, 0, 2.74), (2.1, 0.20, 0.34), L, 6, (0, 0, 0), 0.02, 0.4); dbox((0, -0.02, 0.05), (2.3, 0.5, 0.16), D, 8)
    grid(60, 14, lambda u, w: np.stack([(u - 0.5) * 3.5 * (1 - 0.10 * w), -0.55 + 1.1 * w, 3.28 + 0.42 * np.sin(w * math.pi) + 0.16 * np.abs(u * 2 - 1) ** 3 + 0.02 * np.cos(u * 120)], -1), mat=D)
    def leafd(x, hinge, ang, sd):
        from mathutils import Matrix
        b = set(bpy.data.objects); s = -1 if hinge > 0 else 1; dbox((s * 0.44, 0, 0), (0.88, 0.09, 2.42), L, sd, (0, 0, 0), 0.02, 0.25, 22)
        for z in (-0.62, 0.55): box((s * 0.44, -0.055, z), (0.62, 0.03, 0.88), L, 0.02); box((s * 0.44, -0.075, z), (0.48, 0.02, 0.72), flat((0.09, 0.012, 0.012), 0.5), 0.015)
        for i in range(3):
            for j in range(3): orbm((s * (0.20 + 0.24 * i), -0.10, -0.86 + 0.24 * j), (0.032, 0.03, 0.032), G, 14)
        tube([(s * 0.74 + 0.07 * math.cos(a), -0.12, 0.02 + 0.07 * math.sin(a)) for a in np.linspace(0, 6.283, 17)], 0.013, G, 5, sub=2); M = Matrix.Translation((x, 0.03, 1.36)) @ Matrix.Rotation(ang, 4, 'Z'); bpy.context.view_layer.update()
        for o in set(bpy.data.objects) - b: o.matrix_world = M @ o.matrix_world
    leafd(-0.90, -1, 0.0, 11); leafd(0.90, 1, 0.42, 12); box((0.02, 0.5, 1.36), (1.9, 0.02, 2.5), flat((0.5, 0.9, 0.8), emit=(0.45, 0.95, 0.82), ek=0.9), 0)
    F = pale(); q = math.cos(0.42); hx, hy = 0.90 - 0.86 * q, 0.03 - 0.86 * math.sin(0.42)
    for i in range(4): z = 1.78 - 0.085 * i; tube([(hx - 0.05, hy + 0.26, z + 0.02), (hx - 0.045, hy + 0.02, z + 0.015), (hx + 0.00, hy - 0.10, z), (hx + 0.10, hy - 0.115, z - 0.012), (hx + 0.19 + 0.02 * (i in (1, 2)), hy - 0.085, z - 0.03)], [0.036, 0.036, 0.034, 0.031, 0.024], F, 9, sub=5)
    for i in range(3): rock((-1.25 + 1.2 * i, -0.3, 0.02), (0.18, 0.15, 0.10), slate(), i + 20)
    shoot3('door', -1.85, 1.85, 0, 3.95, 92, 5, 56)
@job
def dresser():
    """梳妆台。镜子里映着的不是这边的天"""
    light(**LAMPLIT); L = lacquer(); G = flat((0.20, 0.17, 0.09), 0.35, 0.8); dbox((0, 0, 1.02), (2.0, 0.72, 0.12), L, 1, (0, 0, 0), 0.02, 0.4); dbox((0, 0.02, 0.78), (1.84, 0.62, 0.38), L, 2, (0, 0, 0), 0.02, 0.3)
    for i in range(3): box((-0.58 + 0.58 * i, -0.31, 0.78), (0.50, 0.04, 0.26), L, 0.02); orbm((-0.58 + 0.58 * i, -0.35, 0.78), (0.035, 0.03, 0.035), G, 14)
    for x in (-0.84, 0.84):
        for y in (-0.24, 0.24): tube([(x, y, 0.62), (x * 1.02, y, 0.3), (x * 1.06, y * 1.1, 0.0)], [0.06, 0.045, 0.06], L, 8)
    tube([(0.66 * math.cos(a), 0.10, 1.86 + 0.72 * math.sin(a)) for a in np.linspace(0, 6.283, 41)], 0.055, L, 10, sub=2); M = N('mir'); c = M.ramp(M.noise(1.1, 4, dist=1.5), [(0.3, (0.05, 0.13, 0.13)), (0.55, (0.20, 0.42, 0.38)), (0.75, (0.50, 0.78, 0.68))]); mir = M.done(c, 0.2, emit=c, ek=0.55)
    grid(60, 12, lambda u, w: np.stack([0.64 * w * np.cos(u * 6.283), 0 * u + 0.11, 1.86 + 0.70 * w * np.sin(u * 6.283)], -1), True, mir)
    H = flat((0.010, 0.013, 0.016), 0.5); orbm((0.02, 0.085, 1.72), (0.26, 0.02, 0.33), H); grid(30, 20, lambda u, w: np.stack([0.02 + (0.24 + 0.16 * w) * (u * 2 - 1), 0 * u + 0.08, 1.74 - 0.60 * w], -1), mat=H); orbm((0.02, 0.066, 1.70), (0.15, 0.012, 0.21), flat((0.55, 0.62, 0.55), 0.8))  # 镜子里低着头的人
    for k in (-1, 1): tube([(k * 0.62, 0.05, 1.05), (k * 0.72, 0.05, 1.5), (k * 0.64, 0.05, 1.95)], 0.04, L, 8)
    for x, h in ((-0.78, 0.30), (0.80, 0.22)): tube([(x, -0.1, 1.08), (x, -0.1, 1.08 + h)], 0.045, paper((0.55, 0.57, 0.50)), 10); orbm((x, -0.1, 1.15 + h), (0.022, 0.022, 0.05), flat((0.6, 1, 0.85), emit=(0.5, 1.0, 0.82), ek=6), 12)
    grid(40, 30, lambda u, w: np.stack([0.18 + 0.55 * u + 0.03 * np.sin(w * 9 + u * 5), -0.06 - 0.10 * np.sin(u * 3.1) - 0.30 * ss(0.5, 0.75, w), np.where(w < 0.6, 2.66 - 0.30 * u - 1.55 * w, 1.10 - 0.9 * (w - 0.6) * 2.0) + 0.04 * np.sin(u * 17 + w * 4)], -1), mat=paper(CRIM)); shoot3('dresser', -1.25, 1.25, 0, 2.78, 96, 6, 48)
@job
def chair():
    """一把太师椅，椅子上悬着一块红盖头，底下没有人，只有一双鞋"""
    light(**LAMPLIT); L = lacquer((0.055, 0.030, 0.024), (0.22, 0.14, 0.09)); dbox((0, 0, 1.0), (1.10, 0.92, 0.12), L, 1, (0, 0, 0), 0.02, 0.3)
    for x in (-0.48, 0.48):
        for y in (-0.38, 0.38): dbox((x, y, 0.5), (0.09, 0.09, 1.0), L, int(x * 10 + y * 5) + 9, (0, 0, 0), 0.02, 0.3, 16)
        dbox((x, 0.40, 1.62), (0.09, 0.08, 1.25), L, int(x * 10) + 30, (0.03, 0, 0), 0.02, 0.3, 16); tube([(x, 0.38, 1.52), (x * 1.06, 0.0, 1.50), (x * 1.06, -0.36, 1.42), (x, -0.40, 1.05)], 0.042, L, 8)
    dbox((0, 0.42, 2.26), (1.34, 0.10, 0.14), L, 40, (0, 0, 0), 0.02, 0.4); dbox((0, 0.42, 1.64), (0.34, 0.05, 1.1), L, 41, (0, 0, 0), 0.02, 0.2)
    for z in (0.22,): dbox((0, -0.38, z), (0.94, 0.07, 0.10), L, 50); dbox((0, 0.38, z), (0.94, 0.07, 0.10), L, 51)
    def veil(u, w):
        a = u * 6.283; top = np.array([0, -0.02, 2.30]); r = np.where(w < 0.5, 0.235 * np.sin(np.clip(w * 2, 0, 1) * math.pi / 2), 0.235 + 0.30 * (w - 0.5) * 1.3); z = np.where(w < 0.5, 0.235 * np.cos(np.clip(w * 2, 0, 1) * math.pi / 2), -(w - 0.5) * 1.15); r = r * (1 + 0.16 * np.clip(w * 2 - 1, 0, 1) * np.cos(a * 7 + 1)); return np.stack([top[0] + r * np.cos(a), top[1] + r * 0.9 * np.sin(a), top[2] - 0.2 + z + 0.05 * np.clip(w * 2 - 1, 0, 1) * np.cos(a * 4)], -1)
    grid(120, 50, veil, True, paper((0.30, 0.028, 0.030))); tube([(0.0 + 0.40 * math.cos(a), -0.02 + 0.36 * math.sin(a), 1.53 + 0.05 * math.cos(a * 4)) for a in np.linspace(0, 6.283, 50)], 0.012, flat((0.34, 0.28, 0.12), 0.4, 0.5), 5, sub=1)
    shoe((0.10, -0.72, 0.0), 0.62, 0.9); shoe((-0.18, -0.70, 0.0), 0.62, 1.1); shoot3('chair', -0.95, 0.95, 0, 2.6, 100, 7, 48)
def shoe(c, k, yaw, tip=0.0):
    """一只绣花鞋：尖头往上翘。脚尖朝 -x，yaw 转向"""
    R_ = paper((0.26, 0.022, 0.025)); W_ = paper((0.60, 0.62, 0.55)); G = flat((0.40, 0.33, 0.14), 0.4, 0.5); K = flat((0.012, 0.014, 0.016), 0.9); cy, sy = math.cos(yaw), math.sin(yaw); ct, st = math.cos(tip), math.sin(tip)
    def put(x, y, z): X = x * ct - z * st; Z = x * st + z * ct; return np.stack([c[0] + k * (X * cy - y * sy), c[1] + k * (X * sy + y * cy), c[2] + k * Z], -1)
    wd = lambda t: 0.115 * np.sin(np.clip(0.13 + 0.87 * (1 - t), 0, 1) * math.pi * 0.5) ** 0.8 * np.clip(t * 9, 0, 1) ** 0.4 * (1 - 0.10 * np.sin(t * math.pi)); base = lambda t: 0.16 * ss(0.68, 1.0, t) ** 1.7; hi = lambda t: np.where(t < 0.62, 0.20 - 0.05 * np.sin(t / 0.62 * math.pi), 0.20 - 0.15 * ss(0.62, 1.0, t))
    def body(u, w): t = w; a = u * math.pi; return put(0.42 - 0.95 * t, wd(t) * np.cos(a) * 1.0, base(t) + 0.035 + hi(t) * np.sin(a) ** 0.75)
    grid(28, 40, body, mat=R_)
    def sole(u, w): t = w; a = u * 6.283; return put(0.43 - 0.965 * t, (wd(t) + 0.012) * np.cos(a), base(t) + 0.018 + 0.026 * np.sin(a))
    grid(24, 40, sole, True, W_)
    grid(30, 4, lambda u, w: put(0.16 + 0.215 * np.cos(u * 6.283) * (0.2 + 0.8 * w), 0.075 * np.sin(u * 6.283) * (0.2 + 0.8 * w), 0.212 + 0.014 * np.cos(u * 6.283) + 0 * w), True, K); P = put(*[np.array(q) for q in zip(*[(0.16 + 0.22 * math.cos(a), 0.082 * math.sin(a), 0.214 + 0.014 * math.cos(a)) for a in np.linspace(0, 6.283, 33)])]); tube(P, 0.010 * k, G, 5, sub=1)
    for q in range(5): p = put(np.array([-0.22 - 0.05 * q]), np.array([-0.055 + 0.008 * q]), np.array([0.155 + 0.012 * q - 0.006 * q * q]))[0]; orbm(p, 0.018 * k, G if q % 2 else paper((0.55, 0.58, 0.50)), 10)
def shoes(c, k, lift=0.0): shoe((c[0] - 0.02, c[1] - 0.10, c[2]), k, 0.15); shoe((c[0] + 0.14, c[1] + 0.16, c[2]), k, 0.05)
@job
def parasol():
    """一把撑开的红油纸伞，伞下没有人"""
    light(sky=(0.34, 0.50, 0.56), sk=0.55, sun=(0.88, 1.0, 0.94), sp=3.0, frm=(0.5, 0.35, 1.0), rim=(0.46, 0.78, 0.82), rp=2.4); P = N('oil'); c = P.ramp(P.noise(3, 5), [(0.3, (0.13, 0.012, 0.014)), (0.7, (0.27, 0.026, 0.026))]); P = P.done(c, 0.5, trans=0.0, sss=0.3); B = bamboo()
    def fn(u, w): a = u * 6.283; rib = np.abs(np.cos(a * 12)); r = 1.5 * w; return np.stack([r * np.cos(a), r * np.sin(a), 0.62 * (1 - w ** 1.35) - 0.05 * w * (1 - rib) ** 2 * 1.2], -1)
    grid(288, 24, fn, True, P)
    for i in range(24): a = 2 * math.pi * (i + 0.0) / 24; tube([(0, 0, 0.58), (0.75 * math.cos(a), 0.75 * math.sin(a), 0.34), (1.5 * math.cos(a), 1.5 * math.sin(a), -0.02)], [0.02, 0.014, 0.010], B, 4, sub=2); tube([(0.05 * math.cos(a), 0.05 * math.sin(a), -0.12), (0.75 * math.cos(a), 0.75 * math.sin(a), 0.32)], 0.010, B, 4, sub=1)
    tube([(0, 0, 0.72), (0, 0, -1.45)], 0.030, B, 8); orbm((0, 0, 0.70), (0.06, 0.06, 0.09), flat((0.02, 0.025, 0.03))); orbm((0, 0, -0.12), (0.07, 0.07, 0.05), B); shoot3('parasol', -1.6, 1.6, -1.5, 0.92, 90, -9, 48)
@job
def slipper(): light(**LAMPLIT); shoe((0, 0, 0), 1.0, 0.12); shoot3('slipper', -0.62, 0.50, -0.04, 0.40, 110, 12)
@job
def rocks():
    light(**LAMPLIT); S = slate(moss=0.7); g = np.random.default_rng(4)
    for i in range(8): x = -0.95 + 0.27 * i; rock((x, -0.1 * g.random(), 0.06), (0.24 * (0.7 + 0.6 * g.random()), 0.2, 0.20 * (0.6 + 0.9 * g.random())), S, 40 + i)
    for i in range(7): x = -1.0 + 2.0 * g.random(); coin3((x, -0.45 - 0.2 * g.random(), 0.05 + 0.03 * g.random()), 0.11, g)
    shoot3('rocks', -1.35, 1.35, 0, 0.62, 100, 12)
def coin3(c, r, g, tilt=0.35):
    """一枚纸钱：圆的，当中一个方孔"""
    a = np.linspace(0, 2 * math.pi, 29)[:-1]; sq = np.stack([np.cos(a), np.sin(a)], 1); sq = sq / np.abs(sq).max(1)[:, None] * 0.30; V = np.concatenate([np.stack([np.cos(a), np.sin(a)], 1), sq]) * r; z = 0.18 * r * np.sin(a * 2 + g.random() * 6); V = np.concatenate([V, np.concatenate([z, z * 0.3])[:, None]], 1); ax = g.normal(size=3) * tilt; from mathutils import Euler
    V = V @ np.array(Euler((ax[0], ax[1], g.random() * 6)).to_matrix()).T + np.array(c); n = 28; return mesh(V, [(i, (i + 1) % n, n + (i + 1) % n, n + i) for i in range(n)], paper((0.64, 0.66, 0.58)), False)
@job
def bits():
    light(**LAMPLIT); g = np.random.default_rng(2); coin3((-0.5, 0, 0), 0.34, g, 0.0).rotation_euler = (math.pi / 2, 0, 0); n = 22; a = np.linspace(0, 6.283, n + 1)[:-1]; r = 0.26 * (0.7 + 0.5 * np.array([noise(np.array([math.cos(q) * 1.7, math.sin(q) * 1.7, 3.0])) for q in a])); V = np.stack([0.45 + r * np.cos(a), 0.06 * np.sin(a * 3), r * 0.8 * np.sin(a)], 1)
    V[:, 2] += 0.0; mesh(np.vstack([V, [[0.45, 0, 0]]]), [(i, (i + 1) % n, n) for i in range(n)], flat((0.05, 0.055, 0.06), 0.9)); shoot3('bits', -0.95, 0.85, -0.42, 0.42, 60, 0)

# ------------------------------------------------ 送亲的队伍（远远地走在水边，头另画）
def walker(name, build, frame, ppu=70): reset(); light(**LAMPLIT); build(); shoot3(name, *frame, ppu, 4)
@job
def parade():
    Y_ = lambda: flat((0.34, 0.26, 0.10), 0.45, 0.4)
    def bearer(): R_ = paper(CRIM); robe(2.55, 0.42, 0.15, paper((0.028, 0.045, 0.05)), 8, flare=1.3); tube([(-0.16, -0.2, 2.0), (0, -0.27, 1.75), (0.17, -0.2, 1.5)], 0.05, R_, 6); sleeve((0.10, -0.1, 2.38), (0.26, -0.22, 2.28), 0.11, 0.10, paper((0.03, 0.05, 0.055)), 0.16)
    def lampman():
        R_ = paper(CRIM)
        robe(2.35, 0.40, 0.15, R_, 8, flare=1.3); sleeve((-0.10, -0.1, 2.16), (-0.52, -0.2, 1.80), 0.12, 0.13, R_, 0.28); tube([(-0.46, -0.24, 1.0), (-0.56, -0.24, 2.2), (-0.78, -0.24, 3.35), (-1.02, -0.24, 3.52)], 0.024, bamboo(), 6); lampw((-1.02, -0.24, 2.94), 0.52)
    def horn():
        T_, K, Y = paper(TEALY), paper((0.02, 0.025, 0.03)), Y_()
        robe(2.35, 0.40, 0.15, T_, 8, flare=1.3); sleeve((-0.10, -0.12, 2.14), (-0.46, -0.28, 2.16), 0.11, 0.10, T_, 0.24); tube([(-0.16, -0.30, 2.50), (-0.62, -0.32, 2.20)], [0.03, 0.05], K, 8); grid(30, 10, lambda u, w: np.stack([-0.62 - 0.34 * w - (0.05 + 0.20 * w ** 2) * np.sin(0.58) * np.cos(u * 6.283), -0.32 + (0.05 + 0.20 * w ** 2) * np.sin(u * 6.283), 2.20 - 0.22 * w + (0.05 + 0.20 * w ** 2) * np.cos(0.58) * np.cos(u * 6.283)], -1), True, Y)
    def sedan():
        R_, Y = paper(CRIM), Y_()
        D = lacquer((0.17, 0.018, 0.018)); dbox((0, 0, 1.62), (1.55, 1.2, 1.65), D, 1, (0, 0, 0), 0.01, 0.1)
        for x in (-0.80, 0.80): dbox((x, -0.60, 1.62), (0.11, 0.11, 1.9), L_ := lacquer(), int(x * 9) + 20, (0, 0, 0), 0.02, 0.3)
        grid(41, 30, lambda u, w: np.stack([(u - 0.5) * 1.34, -0.64 - 0.045 * np.sin(u * 37) * (0.3 + w), 2.34 - 1.34 * w], -1), mat=R_); grid(60, 20, lambda u, w: np.stack([(u - 0.5) * 2.05 * (1 - 0.72 * w ** 0.8), -0.85 * (1 - 0.72 * w ** 0.8) + 0 * u, 2.48 + 0.62 * w ** 1.5 + 0.22 * np.abs(u * 2 - 1) ** 3 * (1 - w)], -1), mat=D); dbox((0, 0, 2.5), (1.9, 1.5, 0.08), D, 5); orbm((0, -0.2, 3.20), (0.15, 0.15, 0.18), Y)
        for i in range(15): x = -0.98 + 0.14 * i; tube([(x, -0.84, 2.50), (x, -0.84, 2.26 - 0.05 * (i % 2))], 0.018, Y, 4, sub=1)
        orbm((0, -0.72, 2.02), (0.20, 0.08, 0.18), R_)
        for k in (-1, 1): tube([(0, -0.72, 2.0), (k * 0.35, -0.72, 2.12), (k * 0.66, -0.70, 2.34)], 0.045, R_, 6); orbm((k * 0.95, -0.72, 2.06), (0.09, 0.09, 0.12), flat((0.5, 0.06, 0.05), emit=(1.0, 0.16, 0.08), ek=1.3))
        tube([(-2.9, -0.72, 1.48), (2.9, -0.72, 1.48)], 0.045, bamboo(), 7)
    walker('w_bearer', bearer, (-0.6, 0.6, 0, 2.66)); walker('w_lamp', lampman, (-1.35, 0.6, 0, 3.66)); walker('w_horn', horn, (-1.25, 0.6, 0, 2.66)); walker('w_sedan', sedan, (-3.0, 3.0, 0.7, 3.46))

# ------------------------------------------------ 浮台：都是手托着的
def deck(x0, x1, y0, y1, mat, seed=0, rows=3, thick=0.34):
    """一块石板铺的台面"""
    g = np.random.default_rng(seed); ys = np.linspace(y0, y1, rows + 1)
    for r in range(rows):
        x = x0
        while x < x1 - 0.05:
            w = min(x1 - x, g.uniform(0.62, 1.15));
            if x1 - x - w < 0.35: w = x1 - x
            dbox((x + w / 2, (ys[r] + ys[r + 1]) / 2, -thick / 2 + 0.018 * g.normal()), (w * 0.975, (ys[r + 1] - ys[r]) * 0.97, thick), mat, int(g.integers(1, 9999)), (0.01 * g.normal(), 0.008 * g.normal(), 0), 0.03, 0.7, 14); x += w
ISLED = dict(sky=(0.34, 0.52, 0.58), sk=0.46, sun=(0.90, 1.0, 0.95), sp=3.3, frm=(0.66, -0.62, 0.86), rim=(0.46, 0.78, 0.82), rp=1.2, soft=0.12)
def flagstone(): return slate((0.035, 0.05, 0.056), (0.105, 0.135, 0.14), (0.24, 0.29, 0.28), 1.1, 0.75)
def isle(name, half, hands, frame, seed):
    light(**ISLED); S = flagstone(); deck(-half, half, -1.05, 0.95, S, seed); g = np.random.default_rng(seed); F = pale()
    for i in range(int(half * 5)): rock((g.uniform(-half * 0.9, half * 0.9), -0.5 + 0.9 * g.random() - 0.3, -0.42 - 0.12 * g.random()), (0.32, 0.4, 0.22), slate(), i + 60)
    for a in hands: set_hand(a[0], a[1], a[2], a[3], F, flat((0.50, 0.58, 0.52), 0.35), 0.024, int(a[2][0] * 7) + 5, 0.016, wrist=1.5)
    for i in range(int(half * 2.4)): coin3((g.uniform(-half * 0.9, half * 0.9), g.uniform(-0.9, 0.3), 0.03), 0.10, g, 0.12)
    P, K, G = PETAL(), STALK(), flat((0.55, 0.50, 0.30))
    for i in range(1 + int(half)): lily((g.choice([-1, 1]) * g.uniform(half * 0.55, half * 0.92), 0.75, 0), g.uniform(0.32, 0.5), P, K, G, i + seed)
    shoot3(name, *frame, 100, 24, 48)
PALM = lambda yaw=0.0, back=1.25: rot(2, math.pi + yaw) @ rot(0, -back)           # 掌心朝天，手指朝着镜头这边收上来
@job
def isle_big():
    isle('isle_big', 3.62, [(CUP, rot(2, math.pi + 0.25) @ rot(0, 0.16), (-1.95, -0.55, -2.62), 0.98), (CUP, rot(2, math.pi - 0.3) @ rot(0, 0.16), (1.75, -0.45, -2.70), 1.0)], (-3.8, 3.8, -3.2, 1.0), 3)
@job
def isle_mid():
    isle('isle_mid', 2.22, [(CUP, rot(2, math.pi + 0.1) @ rot(0, 0.14), (0.06, -0.50, -2.55), 1.0)], (-2.38, 2.38, -3.2, 1.0), 8)
@job
def isle_small():
    isle('isle_small', 1.10, [([(0.6, 0.5, 0.4), (0.40, 0.55, 0.5), (0.36, 0.52, 0.5), (0.42, 0.55, 0.5), (0.52, 0.6, 0.5)], rot(2, math.pi) @ rot(0, 0.12), (0.02, -0.45, -2.05), 0.80)], (-1.25, 1.25, -2.6, 1.0), 15)

@job
def reach():
    """从断口底下伸上来的那只手"""
    light(**ISLED); set_hand([(0.25, 0.5, 0.5), (0.20, 0.65, 0.55), (0.08, 0.62, 0.55), (0.16, 0.66, 0.55), (0.34, 0.72, 0.55)], rot(2, math.pi + 0.22) @ rot(0, 0.10), (0, 0, 0), 1.0, pale(), flat((0.50, 0.58, 0.52), 0.35), 0.022, 23, 0.016, wrist=2.9); shoot3('reach', -1.3, 1.5, -2.9, 2.3, 90, 6, 48)

# ------------------------------------------------ 路
RW = 28.0
@job
def road():
    light(**ISLED); S = flagstone(); K_ = slate((0.012, 0.018, 0.022), (0.04, 0.055, 0.06), (0.10, 0.13, 0.13), 0.9); F = pale((0.12, 0.165, 0.165), (0.33, 0.395, 0.38), (0.62, 0.69, 0.63)); NL = flat((0.48, 0.56, 0.50), 0.35); g = np.random.default_rng(6)
    def paving(o):
        r = np.random.default_rng(17); ys = [-2.95, -2.10, -1.22, -0.30, 0.66, 1.90]
        for q in range(5):
            n = int(r.integers(24, 30)) + (4 if q == 0 else 0); ws = r.uniform(0.75, 1.35, n); ws *= RW / ws.sum(); x = r.random()
            for i, w in enumerate(ws):
                gone = q and r.random() < 0.06; z = -0.20 + 0.020 * r.normal() - (0.16 if gone else 0); sd = q * 100 + i; t = (0.012 * r.normal(), 0.010 * r.normal(), 0); dbox((o + x + w / 2, (ys[q] + ys[q + 1]) / 2, z), (w * 0.975, (ys[q + 1] - ys[q]) * 0.97, 0.40), S, sd, t, 0.03, 0.75, 12); x += w
    for o in (-RW, 0, RW): paving(o)
    u = np.linspace(-2, RW + 2, 900); per = lambda p, sc, o_, sd: (lambda a: fbm(np.stack([np.cos(a) * RW / 6.283 * sc, np.sin(a) * RW / 6.283 * sc, p[..., 2] * sc], -1), o_, sd))(p[..., 0] / RW * 6.283)
    def cliff(u, w): p = np.stack([-2 + (RW + 4) * u, 0 * u - 2.62 + 0.5 * w, -0.30 - 5.6 * w], -1); d = per(p, 0.62, 3, 3) * 1.1 + (1 - np.abs(per(p, 0.9, 4, 9)) * 2.2) * 0.30; p[..., 1] -= d * (0.25 + 0.75 * ss(0, 0.15, w)); return p
    grid(1100, 190, cliff, mat=K_)
    for o in (-RW, 0, RW):
        r = np.random.default_rng(4)
        for x, yaw, k, z in ((3.4, 0.10, 1.35, -2.62), (9.1, -0.12, 1.15, -2.22), (15.6, 0.06, 1.48, -2.88), (21.3, -0.05, 1.08, -2.08), (25.2, 0.16, 1.28, -2.48)):
            if -4 < o + x < RW + 4: set_hand([(0.5, 0.7, 0.6), (0.30, 1.25, 0.60), (0.25, 1.30, 0.60), (0.30, 1.25, 0.60), (0.38, 1.20, 0.6)], rot(2, yaw) @ rot(0, 0.10), (o + x, -3.32, z), k, F, NL, 0.026, int(x), 0.018, wrist=2.4)
        for i in range(70): x = o + RW * r.random(); l = r.uniform(0.9, 3.4); y = -3.0 - 0.25 * r.random(); w = r.random() * 6; tube([(x, y + 0.3, -0.35), (x + 0.04, y, -0.6), (x + 0.10 * math.sin(w), y, -0.6 - l * 0.5), (x + 0.16 * math.sin(w + 1), y + 0.05, -0.6 - l)], [0.020, 0.022, 0.016, 0.005], flat((0.016, 0.024, 0.028), 0.5, spec=0.6), 4, sub=4)
        P, K, G = PETAL(), STALK(), flat((0.55, 0.50, 0.30))
        for cx, n in ((1.6, 5), (6.6, 3), (12.2, 6), (18.4, 4), (23.6, 5)):
            for i in range(n): lily((o + cx + r.normal() * 0.55, 1.75 + 0.3 * r.random(), 0), r.uniform(0.55, 1.05), P, K, G, int(cx * 10) + i)
        for cx, n in ((4.8, 3), (11.0, 2), (17.2, 3), (26.6, 2)):
            for i in range(n): lily((o + cx + r.normal() * 0.35, -2.72, 0), r.uniform(0.34, 0.6), P, K, G, int(cx * 7) + i)
        for i in range(64): coin3((o + RW * r.random(), r.uniform(-2.7, 1.6), 0.035), 0.10 + 0.03 * r.random(), r, 0.10)
        for i in range(22): x = o + RW * (i + 0.6 * r.random()) / 22; rock((x, 1.95 + 0.2 * r.random(), 0.02), (0.20 + 0.28 * r.random(), 0.24, 0.13 + 0.20 * r.random()), flagstone() if i == 0 else S, i + 300)
        for x in np.arange(8) * 3.5 + 1.0: dbox((o + x, 2.0, 0.42), (0.13, 0.13, 1.0), bamboo(), int(x * 3), (0, 0.08 * r.normal(), 0), 0.02, 0.3, 12)
        for i in range(8):  # 桩子之间拉一道绳，绳上挂着白纸条
            a = o + i * 3.5 + 1.0; t = np.linspace(0, 1, 20); tube([(a + 3.5 * q, 2.0, 0.86 - 0.30 * 4 * q * (1 - q)) for q in t], 0.016, flat((0.20, 0.22, 0.19)), 5, sub=1)
            for q in np.linspace(0.08, 0.92, 9): z = 0.86 - 0.30 * 4 * q * (1 - q); l = r.uniform(0.16, 0.34); x = a + 3.5 * q; b = 0.05 * r.normal(); mesh([(x - 0.04, 1.99, z), (x + 0.04, 1.99, z), (x + 0.045 + b, 1.97, z - l * 0.5), (x - 0.045 + b, 1.97, z - l * 0.5), (x + 0.03 + b * 2.2, 1.99, z - l), (x - 0.05 + b * 2.2, 1.99, z - l)], [(0, 1, 2, 3), (3, 2, 4, 5)], paper((0.62, 0.65, 0.58)))
    shoot3('road', 0, RW, -5.35, 1.96, 100, 25, 40, 30, 50)

# ------------------------------------------------ 中景：黑水边。倒影里站着岸上没有的人
MW = 44.0
def drowned(x, y, h):
    """只在水里看得见的人：白衣，长发盖着脸"""
    b = set(bpy.data.objects); robe(h * 0.86, h * 0.17, h * 0.07, flat((0.62, 0.68, 0.62), 0.8), 8, x, y); orbm((x, y, h * 0.92), (h * 0.062, h * 0.06, h * 0.08), flat((0.55, 0.60, 0.54))); orbm((x, y - h * 0.012, h * 0.93), (h * 0.074, h * 0.066, h * 0.090), flat((0.01, 0.014, 0.016), 0.5)); grid(24, 10, lambda u, w: np.stack([x + h * 0.075 * np.cos(u * 6.283), y + h * 0.06 * np.sin(u * 6.283), h * (0.93 - 0.42 * w)], -1), True, flat((0.01, 0.014, 0.016), 0.5))
    for o in set(bpy.data.objects) - b: o.visible_camera = False; o.visible_diffuse = False; o.visible_shadow = False
@job
def mid():
    light(sky=(0.30, 0.50, 0.54), sk=0.55, sun=(0.9, 1.0, 0.94), sp=2.6, frm=(0.45, 0.55, 0.85), rim=(0.46, 0.66, 0.74), rp=0.5); S = slate(scale=0.8); T = slate((0.012, 0.017, 0.02), (0.045, 0.058, 0.062), (0.12, 0.15, 0.15), 1.2); H = flat((0.022, 0.032, 0.036), 0.5); ST = slate((0.045, 0.06, 0.065), (0.13, 0.165, 0.165), (0.30, 0.36, 0.34), 0.9)
    wm = N('water'); nz = wm.noise(0.8, 4); wm = wm.done((0.004, 0.010, 0.012), 0.045, nz, 0.035, spec=1.0, ior=2.2); mesh([(-8, -20, 0), (MW + 8, -20, 0), (MW + 8, 9, 0), (-8, 9, 0)], [(0, 1, 2, 3)], wm)
    def bank(o):
        def fn(u, w):
            a = u * 6.283; x = MW * u; y = 0.2 + 8.2 * w; e = np.stack([np.cos(a) * 3.2, np.sin(a) * 3.2, w * 2.5], -1); z = -0.30 + 0.62 * ss(0.0, 0.16, w + 0.14 * fbm(e, 3, 3)) + 0.55 * w + 0.35 * fbm(e * 2.2, 4, 8); return np.stack([o + x, y, z], -1)
        grid(300, 60, fn, mat=S); r = np.random.default_rng(3)
        for i in range(58): x = o + MW * r.random(); rock((x, 0.35 + 0.5 * r.random(), 0.0), (0.22 + 0.4 * r.random(), 0.3, 0.16 + 0.25 * r.random()), S, i + 10)
        for x, y, h, sd, fl in ((3.2, 1.5, 5.8, 21, 1), (13.6, 2.6, 3.9, 34, -1), (19.8, 1.3, 5.0, 47, -1), (28.2, 3.4, 3.5, 58, 1), (6.9, 5.5, 3.0, 63, -1), (24.4, 6.2, 3.3, 71, 1), (33.0, 1.7, 5.3, 83, 1), (39.4, 4.6, 3.6, 95, -1), (41.6, 1.8, 4.2, 17, 1)): weeper((o + x, y, 0.1), h, T, H, sd, fl, 6, False)
        for x, y, h in ((2.2, 0.9, 2.6), (4.4, 1.0, 2.3), (12.5, 1.3, 2.4), (18.6, 0.9, 2.5), (21.2, 1.0, 2.2), (27.4, 1.3, 2.3), (9.4, 1.1, 2.4), (15.6, 1.0, 2.1), (31.6, 1.0, 2.6), (34.4, 0.9, 2.3), (38.6, 1.2, 2.5), (42.6, 1.0, 2.2), (25.0, 1.0, 2.0)): drowned(o + x, y, h)
        ax = o + 9.0                                                            # 歪着的牌坊
        for k, hh in ((-2.5, 3.5), (-0.95, 4.5), (0.95, 4.5), (2.5, 3.5)): dbox((ax + k, 2.0, hh / 2), (0.36, 0.36, hh), ST, int(k * 9) + 30, (0, 0.028, 0), 0.04, 0.8, 18)
        for cx, z, w in ((0, 4.1, 2.7), (0, 3.5, 2.5), (-1.75, 3.05, 2.0), (1.75, 3.05, 2.0)): dbox((ax + cx + 0.10, 2.0, z), (w, 0.30, 0.30), ST, int(cx * 5 + z * 3), (0, 0.028, 0), 0.04, 0.7)
        for cx, z, w in ((0.12, 4.75, 3.4), (-1.75, 3.55, 2.3), (1.95, 3.5, 2.3)): grid(50, 14, lambda u, q, cx=cx, z=z, w=w: np.stack([ax + cx + (u - 0.5) * w * (1 - 0.15 * q), 2.0 - 0.45 + 0.9 * q, z + 0.28 * np.sin(q * math.pi) + 0.20 * np.abs(u * 2 - 1) ** 2.6], -1), mat=T)
        for cx, l in ((-0.5, 1.5), (0.5, 1.9)): grid(16, 30, lambda u, q, cx=cx, l=l: np.stack([ax + cx + (u - 0.5) * 0.42 + 0.10 * np.sin(q * 5 + cx * 4) * q, 1.80 + 0.05 * np.sin(u * 9 + q * 6), 3.9 - l * q], -1), mat=paper((0.50, 0.54, 0.49)))
        for i, (x, y, h) in enumerate(((15.2, 1.7, 2.3), (16.1, 2.3, 2.9), (17.3, 1.5, 2.1), (22.6, 1.5, 2.5), (5.9, 1.6, 2.2), (11.9, 1.2, 1.9))): q = (-1) ** i * 0.35; tube([(o + x, y, 0), (o + x + q * 0.3, y, h * 0.6), (o + x + q, y, h)], [0.05, 0.04, 0.025], T, 7); lampw((o + x + q, y, h - 0.55), 0.48, k=0.9)
        bx = o + 36.6; HL = wood((0.02, 0.018, 0.018), (0.07, 0.06, 0.055), (0.15, 0.135, 0.12)); grid(40, 12, lambda u, w: np.stack([bx + 2.3 * (u * 2 - 1), -2.6 + 0.42 * np.cos(w * math.pi) * np.sin(np.clip(u * 0.96 + 0.02, 0, 1) * math.pi) ** 0.6, 0.30 + 0.34 * np.abs(u * 2 - 1) ** 2.6 - 0.36 * np.sin(w * math.pi) * np.sin(np.clip(u, 0.02, 0.98) * math.pi) ** 0.5], -1), mat=HL)  # 一条空船，船头挂着灯
        tube([(bx - 1.9, -2.6, 0.5), (bx - 2.05, -2.6, 1.5), (bx - 2.5, -2.6, 1.75)], [0.035, 0.03, 0.02], HL, 6); lampw((bx - 2.5, -2.6, 1.28), 0.42, k=0.9); drowned(bx + 0.5, -2.6, 2.2)
        for i, hh in enumerate((0, 1.05, 2.0)): w_ = 1.5 - 0.28 * i; dbox((o + 30.0, 4.2, 0.9 + hh + 0.42), (w_, w_, 0.9), T, i + 400, (0, 0.03, 0), 0.01, 0.2); box((o + 30.0, 4.2 - w_ * 0.51, 0.95 + hh + 0.40), (w_ * 0.42, 0.03, 0.42), flat((0.5, 0.05, 0.04), emit=(1.0, 0.14, 0.07), ek=0.35), 0); grid(4, 8, lambda u, q, w_=w_, hh=hh: np.stack([o + 30.0 + np.cos(u * 6.283 + 0.785) * w_ * (1.10 - 0.62 * q), 4.2 + np.sin(u * 6.283 + 0.785) * w_ * (1.10 - 0.62 * q), 0.9 + hh + 0.84 + 0.34 * q ** 1.5 + 0.0 * u], -1), True, ST, False)  # 歪塔，窗里一点暗红
        br = lambda u: np.sin(u * math.pi) * 1.15                                 # 后头一座细细的拱桥
        for dz, th in ((0, 0.16), (0.42, 0.05)): tube([(o + 20.4 + 6.6 * u, 5.0, 0.62 + br(u) + dz) for u in np.linspace(0, 1, 15)], th, ST if dz == 0 else T, 8, sub=3)
        for u in np.linspace(0.03, 0.97, 14): tube([(o + 20.4 + 6.6 * u, 5.0, 0.6 + br(u)), (o + 20.4 + 6.6 * u, 5.0, 1.08 + br(u))], 0.035, T, 5, sub=1)
    for o in (-MW, 0, MW): bank(o)
    shoot3('mid', 0, MW, -4.2, 6.2, 50, 12, 64, 32, 50)

if __name__ == '__main__':
    for w in (sys.argv[1:] or list(DO)):
        reset(); np.random.seed(1)
        try: DO[w]()
        except Exception:
            import traceback; traceback.print_exc(); print('FAILED', w, flush=True)
