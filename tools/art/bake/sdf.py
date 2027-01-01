"""用距离场捏活物：脸、手。一块块软软地并在一起，再抠出网格交给 Blender。点是 (n,3)，单位随场景。"""
import numpy as np
from lib import mesh, fbm, ss

def rot(ax, a):
    c, s = np.cos(a), np.sin(a); i, j = [k for k in range(3) if k != ax]; m = np.eye(3); m[i, i] = c; m[i, j] = -s; m[j, i] = s; m[j, j] = c; return m
def ell(p, c, r):
    q = (p - np.array(c, np.float32)) / np.array(r, np.float32); k0 = np.sqrt((q * q).sum(-1)); k1 = np.sqrt(((q / np.array(r, np.float32)) ** 2).sum(-1)); return k0 * (k0 - 1) / np.maximum(k1, 1e-6)
def cone(p, a, b, ra, rb):
    """两头粗细不一的圆棍"""
    a = np.array(a, np.float32); b = np.array(b, np.float32); d = b - a; h = np.clip(((p - a) @ d) / max(1e-9, d @ d), 0, 1); return np.linalg.norm(p - a - h[:, None] * d, axis=1) - (ra + (rb - ra) * h)
def slab(p, c, s, r, m=None):
    q = p - np.array(c, np.float32); q = q if m is None else q @ m; q = np.abs(q) - np.array(s, np.float32) + r; return np.linalg.norm(np.maximum(q, 0), axis=1) + np.minimum(q.max(1), 0) - r
def add(a, b, k):
    if k <= 0: return np.minimum(a, b)
    h = np.clip(0.5 + 0.5 * (b - a) / k, 0, 1); return b * (1 - h) + a * h - k * h * (1 - h)
def cut(a, b, k):
    """从 a 里挖掉 b"""
    if k <= 0: return np.maximum(a, -b)
    h = np.clip(0.5 - 0.5 * (b + a) / k, 0, 1); return a * (1 - h) - b * h + k * h * (1 - h)

def carve(fn, lo, hi, step, mat, name='s', smooth=True):
    """fn(点)→距离；在 lo..hi 的格子里抠出零面"""
    from skimage.measure import marching_cubes
    lo = np.array(lo, np.float32); hi = np.array(hi, np.float32); n = np.ceil((hi - lo) / step).astype(int) + 1; ax = [lo[i] + np.arange(n[i], dtype=np.float32) * step for i in range(3)]; vol = np.empty(n, np.float32)
    yz = np.stack(np.meshgrid(ax[1], ax[2], indexing='ij'), -1).reshape(-1, 2)
    for a in range(0, n[0], 8):
        xs = ax[0][a:a + 8]; p = np.concatenate([np.concatenate([np.full((len(yz), 1), x, np.float32), yz], 1) for x in xs]); vol[a:a + 8] = fn(p).reshape(len(xs), n[1], n[2])
    v, f, _, _ = marching_cubes(vol, 0.0, spacing=(step,) * 3); return fast(v + lo, f[:, ::-1], mat, name, smooth)
def fast(v, f, mat, name='s', smooth=True):
    import bpy
    m = bpy.data.meshes.new(name); v = np.asarray(v, np.float32); f = np.asarray(f, np.int32); k = f.shape[1]; m.vertices.add(len(v)); m.vertices.foreach_set('co', v.ravel()); m.loops.add(f.size); m.loops.foreach_set('vertex_index', f.ravel()); m.polygons.add(len(f)); m.polygons.foreach_set('loop_start', np.arange(0, f.size, k, dtype=np.int32))
    m.update(calc_edges=True); m.validate()
    if smooth: m.polygons.foreach_set('use_smooth', [True] * len(m.polygons))
    o = bpy.data.objects.new(name, m); bpy.context.scene.collection.objects.link(o)
    if mat: m.materials.append(mat)
    return o

# ------------------------------------------------ 手
# 一只手：掌心朝 +y（背朝镜头的话翻过来），手腕在原点，手指往 +z 长。五根手指 (根在掌上的横坐标, 高, 三节长, 根粗, 往外岔, 三节各弯多少)
LONG = [(-0.40, 0.30, (0.44, 0.36, 0.28), 0.155, 0.85, (0.25, 0.25, 0.30)), (-0.30, 1.02, (0.56, 0.40, 0.30), 0.125, 0.13, (0.2, 0.3, 0.25)), (-0.07, 1.10, (0.64, 0.46, 0.32), 0.130, 0.02, (0.2, 0.3, 0.25)), (0.16, 1.05, (0.58, 0.43, 0.31), 0.122, -0.10, (0.2, 0.3, 0.25)), (0.36, 0.92, (0.44, 0.33, 0.26), 0.105, -0.24, (0.2, 0.3, 0.25))]
def hand(p, curl=None, spread=1.0, wrist=1.6, fat=1.0, thumb=None):
    """p 已经转到手自己的坐标里。curl 每根手指三节弯多少（弧度，往 +y 弯）。返回 (距离, 指甲的距离)"""
    d = ell(p, (0.02, 0.0, 0.62), (0.47 * fat, 0.20, 0.60)); d = add(d, ell(p, (-0.24, 0.06, 0.40), (0.22, 0.18, 0.34)), 0.10); d = add(d, cone(p, (0, 0, 0.18), (0, 0, -wrist), 0.25 * fat, 0.30 * fat), 0.16); nail = np.full(len(p), 9.0, np.float32)
    for i, (x, z, ls, r, sp, cu) in enumerate(LONG):
        c = cu if curl is None else curl[i]; r = r * (0.80 + 0.20 * fat); b = np.array([x, 0.02 if i else 0.04, z]); a = 0.0; sp = sp * spread; side = np.array([-np.sin(sp), 0, np.cos(sp)])
        if i == 0 and thumb is not None: side = np.array(thumb, float); side /= np.linalg.norm(side)
        for j, l in enumerate(ls):
            a += c[j]; dr = side * np.cos(a) + np.array([0, 1.0, 0]) * np.sin(a); e = b + dr * l; ra = r * (1 - 0.13 * j); rb = r * (1 - 0.13 * (j + 1)) * (0.92 if j == 2 else 1)
            d = add(d, cone(p, b, e, ra, rb), 0.045 if j else 0.09); d = add(d, np.linalg.norm(p - e, axis=1) - rb * 1.06, 0.03)  # 骨节
            if j == 2:
                up = -side * np.sin(a) + np.array([0, 1.0, 0]) * np.cos(a); m = np.stack([np.cross(up, dr), up, dr], 1); nail = np.minimum(nail, ell((p - (e - dr * r * 0.25 - up * rb * 0.62)) @ m, (0, 0, 0), (rb * 0.62, rb * 0.42, rb * 1.05)))
            b = e
    return d, nail
