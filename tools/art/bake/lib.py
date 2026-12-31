"""烘焙场景摆件的公用件：几何用 numpy 现算，材质用节点搭，Cycles 出图。每件出两张：颜色、法线（描边用）。"""
import bpy, math, sys, os, numpy as np, time
OUT = os.environ.get('BAKE_OUT', os.path.join(os.path.dirname(os.path.abspath(__file__)), 'out'))
os.makedirs(OUT, exist_ok=True)
SS = float(os.environ.get('BAKE_SCALE', '1'))
SAMPLES = int(os.environ.get('BAKE_SAMPLES', '48'))
rng = np.random.default_rng(7)

# ------------------------------------------------ 噪声
def _h(i, j, k, s):
    n = (i * 374761393 + j * 668265263 + k * 2147483647 + s * 1274126177) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFFFF) / 0xFFFFFF
def noise(p, s=0):
    p = np.asarray(p, float); i = np.floor(p).astype(np.int64); f = p - i; u = f * f * f * (f * (f * 6 - 15) + 10)
    r = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                w = (u[..., 0] if a else 1 - u[..., 0]) * (u[..., 1] if b else 1 - u[..., 1]) * (u[..., 2] if c else 1 - u[..., 2])
                r = r + w * _h(i[..., 0] + a, i[..., 1] + b, i[..., 2] + c, s)
    return r * 2 - 1
def fbm(p, o=5, s=0):
    p = np.asarray(p, float); r = 0; a = 0.5
    for i in range(o): r = r + a * noise(p, s + i); p = p * 2.03 + 11.7; a *= 0.5
    return r
def cells(p, s=0):
    p = np.asarray(p, float); i = np.floor(p).astype(np.int64); f = p - i
    d1 = np.full(p.shape[:-1], 9.0); d2 = d1.copy(); idd = np.zeros_like(d1)
    for a in (-1, 0, 1):
        for b in (-1, 0, 1):
            for c in (-1, 0, 1):
                q = np.stack([i[..., 0] + a, i[..., 1] + b, i[..., 2] + c], -1)
                h = np.stack([_h(q[..., 0], q[..., 1], q[..., 2], s + k) for k in (1, 2, 3)], -1)
                r = np.array([a, b, c]) + h - f; d = np.sqrt((r * r).sum(-1)); m = d < d1
                d2 = np.where(m, d1, np.minimum(d2, d)); idd = np.where(m, _h(q[..., 0], q[..., 1], q[..., 2], s + 9), idd); d1 = np.minimum(d1, d)
    return d1, d2, idd
def ss(a, b, x): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)

# ------------------------------------------------ 场景
def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s = bpy.context.scene; s.render.engine = 'CYCLES'; s.cycles.device = 'CPU'; s.cycles.samples = SAMPLES; s.cycles.use_denoising = True
    s.cycles.max_bounces = 6; s.cycles.transmission_bounces = 6; s.cycles.transparent_max_bounces = 12; s.render.film_transparent = True
    s.view_settings.view_transform = 'Standard'; s.render.image_settings.file_format = 'PNG'; s.render.image_settings.color_mode = 'RGBA'; s.render.image_settings.color_depth = '16'
    w = bpy.data.worlds.new('w'); s.world = w; w.use_nodes = True
    return s
def light(sky=(0.55, 0.66, 0.95), sk=0.75, sun=(1.0, 0.90, 0.74), sp=4.2, frm=(0.62, -0.75, 0.80), rim=(0.72, 0.80, 1.0), rp=2.0, soft=0.10):
    s = bpy.context.scene; bg = s.world.node_tree.nodes['Background']; bg.inputs[0].default_value = (*sky, 1); bg.inputs[1].default_value = sk
    def add(d, c, p, a):
        l = bpy.data.lights.new('l', 'SUN'); l.energy = p; l.color = c; l.angle = a; o = bpy.data.objects.new('l', l); s.collection.objects.link(o)
        from mathutils import Vector
        o.rotation_euler = Vector(d).to_track_quat('Z', 'Y').to_euler()
    add(frm, sun, sp, soft)
    if rp > 0: add((-0.8, 0.75, 0.55), rim, rp, 0.2)
def mesh(v, f, mat=None, smooth=True, name='m'):
    m = bpy.data.meshes.new(name); m.from_pydata([tuple(map(float, x)) for x in v], [], [tuple(map(int, x)) for x in f]); m.update()
    if smooth: m.polygons.foreach_set('use_smooth', [True] * len(m.polygons))
    o = bpy.data.objects.new(name, m); bpy.context.scene.collection.objects.link(o)
    if mat: m.materials.append(mat)
    return o
def grid(nu, nv, fn, closeu=False, mat=None, smooth=True, cap=False):
    u, w = np.meshgrid(np.linspace(0, 1, nu + (0 if closeu else 0), endpoint=not closeu), np.linspace(0, 1, nv), indexing='ij')
    p = fn(u, w); v = p.reshape(-1, 3); f = []
    for i in range(nu if closeu else nu - 1):
        a = i * nv; b = (i + 1) % nu * nv
        for j in range(nv - 1): f.append((a + j, b + j, b + j + 1, a + j + 1))
    if cap: f.append([i * nv + nv - 1 for i in range(nu)]); f.append([i * nv for i in range(nu)][::-1])
    return mesh(v, f, mat, smooth)
def box(c, s, mat, bevel=0.03, seg=2, rot=(0, 0, 0)):
    x, y, z = np.array(s) / 2; v = [(a * x, b * y, d * z) for a in (-1, 1) for b in (-1, 1) for d in (-1, 1)]
    f = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
    o = mesh(v, f, mat, False); o.location = c; o.rotation_euler = rot
    if bevel: b = o.modifiers.new('b', 'BEVEL'); b.width = bevel; b.segments = seg
    return o
def tube(pts, rad, mat, n=14, rough=0.0, scale=2.0, seed=0, sub=6):
    """顺着折线走的管子，带噪声起伏"""
    pts = np.asarray(pts, float); rad = np.asarray(rad, float) * np.ones(len(pts)); m = (len(pts) - 1) * sub + 1; t = np.linspace(0, len(pts) - 1, m)
    def cr(a, t):
        i = np.clip(t.astype(int), 0, len(a) - 2); f = (t - i)[:, None] if a.ndim > 1 else t - i; g = lambda k: a[np.clip(i + k, 0, len(a) - 1)]
        return 0.5 * (2 * g(0) + (g(1) - g(-1)) * f + (2 * g(-1) - 5 * g(0) + 4 * g(1) - g(2)) * f ** 2 + (3 * g(0) - g(-1) - 3 * g(1) + g(2)) * f ** 3)
    p = cr(pts, t); r = np.maximum(cr(rad, t), 0.004); d = np.gradient(p, axis=0); d /= np.linalg.norm(d, axis=1)[:, None] + 1e-9
    up = np.array([0, 1.0, 0.01]); V = []; prev = None
    for i in range(m):
        a = np.cross(d[i], up if prev is None else prev); a = a if np.linalg.norm(a) > 1e-4 else np.cross(d[i], [1, 0, 0]); a /= np.linalg.norm(a); b = np.cross(a, d[i]); prev = b
        an = np.linspace(0, 2 * math.pi, n, endpoint=False); q = p[i] + r[i] * (np.cos(an)[:, None] * a + np.sin(an)[:, None] * b); V.append(q)
    V = np.array(V)
    if rough: c = p[:, None, :]; dirr = (V - c); V = c + dirr * (1 + rough * fbm(V * scale, 4, seed)[..., None] * 2 + rough * 0.7 * np.sin(np.linspace(0, 2 * math.pi, n, endpoint=False) * 5 + 6 * noise(p * 0.7, seed + 5)[:, None])[..., None])
    v = V.reshape(-1, 3); f = [(i * n + j, i * n + (j + 1) % n, (i + 1) * n + (j + 1) % n, (i + 1) * n + j) for i in range(m - 1) for j in range(n)]
    f.append(list(range(n))[::-1]); f.append([(m - 1) * n + j for j in range(n)])
    return mesh(v, f, mat)
def rock(c, s, mat, seed=0, n=48, amp=0.28, k=1.4, facet=0.5):
    """石块：球面推成带棱面的"""
    u, w = np.meshgrid(np.linspace(0, 1, n, endpoint=False), np.linspace(0, 1, n // 2), indexing='ij'); th = w * math.pi; ph = u * 2 * math.pi
    d = np.stack([np.sin(th) * np.cos(ph), np.sin(th) * np.sin(ph), np.cos(th)], -1); r = np.ones(d.shape[:-1])
    g = np.random.default_rng(seed); pl = g.normal(size=(22, 3)); pl /= np.linalg.norm(pl, axis=1)[:, None]; ds = 0.72 + 0.26 * g.random(22)
    if facet: r = np.minimum(1, (ds / np.maximum((d @ pl.T), 0.05)).min(-1)) * facet + (1 - facet)
    q = d * r[..., None]; q = q * (1 + amp * fbm(q * k + seed * 3.1, 5, seed))[..., None]; v = (q * np.array(s) + np.array(c)).reshape(-1, 3); m = n // 2
    f = [(i * m + j, i * m + j + 1, (i + 1) % n * m + j + 1, (i + 1) % n * m + j) for i in range(n) for j in range(m - 1)]
    return mesh(v, f, mat)

# ------------------------------------------------ 材质
class N:
    def __init__(s, name):
        s.m = bpy.data.materials.new(name); s.m.use_nodes = True; s.t = s.m.node_tree; s.t.nodes.clear(); s.out = s.t.nodes.new('ShaderNodeOutputMaterial')
    def n(s, kind, **k):
        o = s.t.nodes.new('ShaderNode' + kind)
        for a, b in k.items(): setattr(o, a, b)
        return o
    def l(s, a, b): s.t.links.new(a, b)
    def noise(s, scale, detail=6, rough=0.6, vec=None, dist=0.0):
        o = s.n('TexNoise'); o.inputs['Scale'].default_value = scale; o.inputs['Detail'].default_value = detail; o.inputs['Roughness'].default_value = rough; o.inputs['Distortion'].default_value = dist
        s.l(vec if vec else s.pos(), o.inputs['Vector']); return o.outputs[0]
    def pos(s): return s.n('NewGeometry').outputs['Position']
    def ramp(s, f, stops):
        r = s.n('ValToRGB'); e = r.color_ramp.elements
        while len(e) < len(stops): e.new(0.5)
        for q, (p, c) in zip(e, stops): q.position = p; q.color = (*c, 1) if len(c) == 3 else c
        s.l(f, r.inputs[0]); return r.outputs[0]
    def mix(s, f, a, b, mode='MIX'):
        o = s.n('MixRGB', blend_type=mode)
        for i, x in ((0, f), (1, a), (2, b)):
            if isinstance(x, (int, float)): o.inputs[i].default_value = x if i == 0 else (x, x, x, 1)
            elif isinstance(x, tuple): o.inputs[i].default_value = (*x, 1)
            else: s.l(x, o.inputs[i])
        return o.outputs[0]
    def math(s, op, a, b=0.0, clamp=False):
        o = s.n('Math', operation=op, use_clamp=clamp)
        for i, x in ((0, a), (1, b)):
            if isinstance(x, (int, float)): o.inputs[i].default_value = x
            else: s.l(x, o.inputs[i])
        return o.outputs[0]
    def up(s, lo, hi):
        g = s.n('NewGeometry'); x = s.n('SeparateXYZ'); s.l(g.outputs['Normal'], x.inputs[0]); m = s.n('MapRange'); s.l(x.outputs[2], m.inputs[0]); m.inputs[1].default_value = lo; m.inputs[2].default_value = hi; return m.outputs[0]
    def edge(s, lo=0.48, hi=0.58):
        g = s.n('NewGeometry'); m = s.n('MapRange'); s.l(g.outputs['Pointiness'], m.inputs[0]); m.inputs[1].default_value = lo; m.inputs[2].default_value = hi; return m.outputs[0]
    def ao(s, dist=0.4):
        o = s.n('AmbientOcclusion'); o.inputs['Distance'].default_value = dist; o.samples = 8; return o.outputs['AO']
    def height(s, z0, z1):
        x = s.n('SeparateXYZ'); s.l(s.pos(), x.inputs[0]); m = s.n('MapRange'); s.l(x.outputs[2], m.inputs[0]); m.inputs[1].default_value = z0; m.inputs[2].default_value = z1; return m.outputs[0]
    def done(s, col, rough=0.8, bump=None, bs=0.3, metal=0.0, emit=None, ek=1.0, sss=0.0, trans=0.0, alpha=None, spec=0.4, ior=1.45, coat=0.0):
        b = s.n('BsdfPrincipled')
        def put(k, v):
            if k not in b.inputs: return
            if isinstance(v, (int, float)): b.inputs[k].default_value = v
            elif isinstance(v, tuple): b.inputs[k].default_value = (*v, 1)
            else: s.l(v, b.inputs[k])
        put('Base Color', col); put('Roughness', rough); put('Metallic', metal); put('Specular IOR Level', spec); put('IOR', ior); put('Coat Weight', coat)
        if sss: put('Subsurface Weight', sss); b.inputs['Subsurface Radius'].default_value = (0.3, 0.2, 0.15)
        if trans: put('Transmission Weight', trans)
        if emit is not None: put('Emission Color', emit); put('Emission Strength', ek)
        if alpha is not None: put('Alpha', alpha)
        if bump is not None:
            q = s.n('Bump'); q.inputs['Strength'].default_value = bs; q.inputs['Distance'].default_value = 0.08; s.l(bump, q.inputs['Height']); s.l(q.outputs[0], b.inputs['Normal'])
        s.l(b.outputs[0], s.out.inputs[0]); return s.m
def flat(c, rough=0.6, metal=0.0, emit=None, ek=1.0, bumpk=0.0, vary=0.12, scale=3.0, **k):
    m = N('f'); n = m.noise(scale, 6); d = tuple(x * (1 - vary * 2.2) for x in c); l = tuple(min(1, x * (1 + vary * 1.6)) for x in c)
    return m.done(m.ramp(n, [(0.3, d), (0.7, l)]), rough, n if bumpk else None, bumpk, metal, emit, ek, **k)

# ------------------------------------------------ 出图
def shoot(name, x0, x1, z0, z1, ppu, tilt=4.0, samples=None, y=0.0):
    """正交镜头：x0..x1、z0..z1 是画面框（单位），ppu 每单位多少像素；tilt 从上往下看几度"""
    s = bpy.context.scene
    if samples: s.cycles.samples = samples
    w, h = x1 - x0, z1 - z0; s.render.resolution_x = round(w * ppu * SS); s.render.resolution_y = round(h * ppu * SS); s.render.resolution_percentage = 100
    c = bpy.data.cameras.new('c'); c.type = 'ORTHO'; c.ortho_scale = max(w, h); c.clip_end = 200; o = bpy.data.objects.new('c', c); s.collection.objects.link(o); s.camera = o
    a = math.radians(tilt); cz = (z0 + z1) / 2; o.location = ((x0 + x1) / 2, y - 40 * math.cos(a), cz + 40 * math.sin(a)); o.rotation_euler = (math.pi / 2 - a, 0, 0)
    t = time.time(); s.render.filepath = f'{OUT}/{name}.png'; bpy.ops.render.render(write_still=True)
    ov = N('nrm'); g = ov.n('NewGeometry'); vt = ov.n('VectorTransform', vector_type='NORMAL', convert_from='WORLD', convert_to='CAMERA'); ov.l(g.outputs['Normal'], vt.inputs[0])
    sc = ov.n('VectorMath', operation='MULTIPLY_ADD'); ov.l(vt.outputs[0], sc.inputs[0]); sc.inputs[1].default_value = (0.5, 0.5, -0.5); sc.inputs[2].default_value = (0.5, 0.5, 0.5)
    e = ov.n('Emission'); ov.l(sc.outputs[0], e.inputs[0]); ov.l(e.outputs[0], ov.out.inputs[0]); vl = s.view_layers[0]; vl.material_override = ov.m
    keep = s.cycles.samples, s.cycles.use_denoising; s.cycles.samples = 8; s.cycles.use_denoising = False; s.view_settings.view_transform = 'Raw' if 'Raw' in [i.identifier for i in s.view_settings.bl_rna.properties['view_transform'].enum_items] else 'Standard'
    s.render.filepath = f'{OUT}/{name}_n.png'; bpy.ops.render.render(write_still=True); vl.material_override = None; s.cycles.samples, s.cycles.use_denoising = keep; s.view_settings.view_transform = 'Standard'
    print('BAKED', name, s.render.resolution_x, s.render.resolution_y, '%.1fs' % (time.time() - t), flush=True)
