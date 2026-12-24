#!/usr/bin/env python3
"""重放 RecordGfx 录下的指令。
用法: render.py 指令.bin 资源目录 输出 [缩放]     输出以 .mp4 结尾则编码视频(需要 ffmpeg)，否则当目录存 PNG
可选环境变量: EVERY=每几帧取一帧  CROP=x,y,w,h(逻辑坐标)  FPS=视频帧率  JOBS=并行进程数(默认等于核数)
需要 pip install skia-python numpy
"""
import os
import shutil
import struct
import subprocess
import sys
import tempfile

import numpy as np
import skia

FONT = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"


class Reader:
    def __init__(self, path):
        self.d = open(path, "rb").read()
        self.p = 0

    def take(self, n):
        b = self.d[self.p:self.p + n]
        self.p += n
        return b

    def u8(self):
        return self.take(1)[0]

    def i(self):
        return struct.unpack(">i", self.take(4))[0]

    def c(self):
        return struct.unpack(">I", self.take(4))[0]

    def f(self, n=1):
        v = struct.unpack(">%df" % n, self.take(4 * n))
        return v[0] if n == 1 else v

    def floats(self, n):
        return np.frombuffer(self.take(4 * n), ">f4").astype(np.float32)

    def s(self):
        return self.take(self.i()).decode("utf-8")


def face():
    for index in range(8):
        f = skia.Typeface.MakeFromFile(FONT, index)
        if f and f.getFamilyName().endswith("SC"):
            return f
    return skia.Typeface("serif")


FLAT = skia.SamplingOptions(skia.FilterMode.kLinear)


class Blank:
    """别的进程负责的帧：什么都不画"""

    def __getattr__(self, _):
        return lambda *a: None


def main():
    """总控：开几个进程分头画（每个进程都完整重放指令，只画属于自己的帧），最后合成视频。"""
    path, art, out = sys.argv[1], sys.argv[2], sys.argv[3]
    scale = sys.argv[4] if len(sys.argv) > 4 else "1"
    jobs = int(os.environ.get("JOBS", str(os.cpu_count() or 1)))
    video = out.endswith(".mp4")
    where = tempfile.mkdtemp(prefix="decay-frames-") if video else out
    os.makedirs(where, exist_ok=True)
    workers = [subprocess.Popen([sys.executable, os.path.abspath(__file__), path, art, where, scale],
                                env=dict(os.environ, PART="%d/%d" % (k, jobs), EXT="jpg" if video else "png"))
               for k in range(jobs)]
    if any([p.wait() for p in workers]):
        raise SystemExit("render failed")
    if video:
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-framerate", os.environ.get("FPS", "60"),
                        "-i", os.path.join(where, "f%04d.jpg"), "-c:v", "libx264", "-preset", "medium", "-crf", "20",
                        "-pix_fmt", "yuv420p", "-movflags", "+faststart", out], check=True)
        shutil.rmtree(where)


def work():
    path, art, out = sys.argv[1], sys.argv[2], sys.argv[3]
    scale = float(sys.argv[4])
    part, parts = (int(v) for v in os.environ["PART"].split("/"))
    ext = os.environ.get("EXT", "png")
    every = int(os.environ.get("EVERY", "1"))
    crop = [float(v) for v in os.environ.get("CROP", "0,0,1600,720").split(",")]
    w, h = int(crop[2] * scale) // 2 * 2, int(crop[3] * scale) // 2 * 2
    surface = skia.Surface(w, h)
    pad = 90
    lw, lh = int((crop[2] + pad * 2) * scale), int((crop[3] + pad * 2) * scale)
    layers = []  # (上一层的画布, 本层的 surface)，和安卓端的 RenderNode 对应
    r = Reader(path)
    images, shaders, effects = {}, {}, {}
    typeface = face()
    frame = 0

    def paint(color=0xFFFFFFFF):
        return skia.Paint(AntiAlias=True, Color=color)

    def begin():
        c = surface.getCanvas()
        c.restoreToCount(1)
        c.save()
        c.scale(scale, scale)
        c.translate(-crop[0], -crop[1])
        return c

    blank = Blank()

    def mine(n):
        return n % every == 0 and n // every % parts == part

    drawing = mine(0)
    canvas = begin() if drawing else blank

    def path_of(xy):
        p = skia.Path()
        p.moveTo(float(xy[0]), float(xy[1]))
        for k in range(2, len(xy), 2):
            p.lineTo(float(xy[k]), float(xy[k + 1]))
        p.close()
        return p

    def build(sid, u):
        effect, floats, children = effects[sid]
        builder = skia.RuntimeShaderBuilder(effect)
        k = 0
        for spec in floats:
            name, n = spec.split(":")
            n = int(n)
            builder.setUniform(name, float(u[k]) if n == 1 else {2: skia.V2, 3: skia.V3, 4: skia.V4}[n](*u[k:k + n]))
            k += n
        return builder, children

    def mesh(textured):
        verts = r.i()
        xy = r.floats(verts * 2).reshape(-1, 2).tolist()
        uv = r.floats(verts * 2).reshape(-1, 2).tolist() if textured else None
        colors = np.frombuffer(r.take(verts * 4), ">u4").astype(np.uint32).tolist()
        count = r.i()
        idx = np.frombuffer(r.take(count * 2), ">i2").tolist()
        if not drawing:
            return None
        vertices = skia.Vertices.MakeCopy(
            skia.Vertices.kTriangles_VertexMode, [skia.Point(*q) for q in xy],
            [skia.Point(*q) for q in uv] if uv else None, colors, idx)
        return vertices

    while r.p < len(r.d):
        op = r.u8()
        if op == 1:
            canvas.save()
        elif op == 2:
            canvas.restore()
        elif op == 3:
            canvas.translate(*r.f(2))
        elif op == 4:
            a, b, c, d, e, f = r.f(6)
            canvas.concat(skia.Matrix.MakeAll(a, c, e, b, d, f, 0, 0, 1))
        elif op == 5:
            l, t, rr, b = r.f(4)
            canvas.drawRect(skia.Rect(l, t, rr, b), paint(r.c()))
        elif op == 6:
            x, y, rad = r.f(3)
            canvas.drawCircle(x, y, rad, paint(r.c()))
        elif op == 7:
            x, y, rad = r.f(3)
            color, add = r.c(), r.i()
            p = paint()
            p.setShader(skia.GradientShader.MakeRadial((x, y), max(rad, 0.1), [color, color & 0xFFFFFF]))
            if add:
                p.setBlendMode(skia.BlendMode.kPlus)
            canvas.drawCircle(x, y, rad, p)
        elif op == 8:
            x1, y1, x2, y2, width = r.f(5)
            p = paint(r.c())
            p.setStyle(skia.Paint.kStroke_Style)
            p.setStrokeWidth(width)
            p.setStrokeCap(skia.Paint.kRound_Cap)
            canvas.drawLine(x1, y1, x2, y2, p)
        elif op == 9:
            n = r.i()
            xy = r.floats(n * 2)
            canvas.drawPath(path_of(xy), paint(r.c()))
        elif op == 10:
            n = r.i()
            xy = r.floats(n * 2)
            y0 = r.f()
            c0 = r.c()
            y1 = r.f()
            c1 = r.c()
            p = paint()
            p.setShader(skia.GradientShader.MakeLinear([(0, y0), (0, max(y1, y0 + 0.1))], [c0, c1]))
            canvas.drawPath(path_of(xy), p)
        elif op == 12:
            tid = r.i()
            vertices = mesh(tid >= 0)
            lift, add = r.c(), r.i()
            p = skia.Paint(AntiAlias=True, Color=0xFFFFFFFF)
            if tid >= 0:
                p.setShader(shaders[tid])
            if lift:
                p.setColorFilter(skia.ColorFilters.Matrix([
                    1, 0, 0, 0, (lift >> 16 & 255) / 255,
                    0, 1, 0, 0, (lift >> 8 & 255) / 255,
                    0, 0, 1, 0, (lift & 255) / 255,
                    0, 0, 0, 1, 0]))
            if add:
                p.setBlendMode(skia.BlendMode.kPlus)
            if drawing:
                canvas.drawVertices(vertices, p, skia.BlendMode.kModulate if tid >= 0 else skia.BlendMode.kDst)
        elif op == 16:
            sid = r.i()
            u = r.floats(r.i()).tolist()
            tids = [r.i(), r.i(), r.i()]
            builder, children = build(sid, u)
            for name, tid in zip(children, tids):
                builder.setChild(name, shaders[tid])
            vertices = mesh(True)
            p = skia.Paint(AntiAlias=True, Color=0xFFFFFFFF)
            p.setShader(builder.makeShader())
            if r.i():
                p.setBlendMode(skia.BlendMode.kPlus)
            if drawing:
                canvas.drawVertices(vertices, p, skia.BlendMode.kModulate)
        elif op == 14:
            sid = r.i()
            l, t, rr, b = r.f(4)
            u = r.floats(r.i()).tolist()
            tids = [r.i(), r.i()]
            builder, children = build(sid, u)
            for name, tid in zip(children, tids):
                builder.setChild(name, shaders[tid])
            p = skia.Paint()
            p.setShader(builder.makeShader())
            canvas.drawRect(skia.Rect(l, t, rr, b), p)
        elif op == 15:
            text = r.s()
            x, y, size = r.f(3)
            color, align = r.c(), r.i()
            font = skia.Font(typeface, size)
            width = font.measureText(text)
            x -= width / 2 if align == 1 else width if align == 2 else 0
            canvas.drawString(text, x, y, font, paint(color))
        elif op == 17:
            if drawing:
                surface.flushAndSubmit()
                name = os.path.join(out, "f%04d.%s" % (frame // every, ext))
                if ext == "jpg":
                    surface.makeImageSnapshot().save(name, skia.kJPEG, 93)
                else:
                    surface.makeImageSnapshot().save(name)
            frame += 1
            drawing = mine(frame)
            canvas = begin() if drawing else blank
        elif op == 20:
            sheet = skia.Surface(lw, lh) if drawing else None
            layers.append((canvas, sheet))
            if drawing:
                canvas = sheet.getCanvas()
                canvas.translate(pad * scale, pad * scale)
                canvas.scale(scale, scale)
                canvas.translate(-crop[0], -crop[1])
        elif op == 21:
            blur = r.f()
            lens, nid = r.i(), r.i()
            u = r.floats(r.i()).tolist()
            canvas, sheet = layers.pop()
            if drawing:
                image = sheet.makeImageSnapshot()
                canvas.save()
                canvas.translate(crop[0], crop[1])
                canvas.scale(1 / scale, 1 / scale)
                canvas.translate(-pad * scale, -pad * scale)
                p = skia.Paint()
                if u:
                    u[0], u[1], u[2] = scale, (pad - crop[0]) * scale, (pad - crop[1]) * scale
                    builder, children = build(lens, u)
                    if "noise" in children:
                        builder.setChild("noise", shaders[nid])
                    builder.setChild("content", image.makeShader(skia.TileMode.kClamp, skia.TileMode.kClamp, FLAT))
                    p.setShader(builder.makeShader())
                    canvas.drawRect(skia.Rect(0, 0, lw, lh), p)
                else:
                    if blur > 0:
                        # 安卓的 createBlurEffect 收的是半径，换算成标准差约为 0.577 倍
                        sigma = blur * scale * 0.57735 + 0.5
                        p.setImageFilter(skia.ImageFilters.Blur(sigma, sigma, skia.TileMode.kClamp))
                    canvas.drawImage(image, 0, 0, skia.SamplingOptions(), p)
                canvas.restore()
        elif op == 18:
            tid, tw, th, repeat = r.i(), r.i(), r.i(), r.i()
            name = r.s()
            if r.i():
                px = np.frombuffer(r.take(tw * th * 4), ">u4").astype(np.uint32)
                rgba = np.dstack([(px >> 16) & 255, (px >> 8) & 255, px & 255, px >> 24]).reshape(th, tw, 4)
                image = skia.Image.fromarray(np.ascontiguousarray(rgba.astype(np.uint8)),
                                             colorType=skia.kRGBA_8888_ColorType, copy=True)
            else:
                image = skia.Image.open(os.path.join(art, name + ".webp"))
                assert (image.width(), image.height()) == (tw, th), name
            images[tid] = image
            mode = skia.TileMode.kRepeat if repeat else skia.TileMode.kClamp
            shaders[tid] = image.makeShader(mode, mode, FLAT)
        elif op == 19:
            sid = r.i()
            src = r.s()
            floats = [r.s() for _ in range(r.i())]
            children = [r.s() for _ in range(r.i())]
            effects[sid] = (skia.RuntimeEffect.MakeForShader(src), floats, children)
        else:
            raise SystemExit("unknown op %d at %d" % (op, r.p))


if "PART" in os.environ:
    work()
else:
    main()
