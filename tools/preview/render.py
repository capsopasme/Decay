#!/usr/bin/env python3
"""重放 RecordGfx 录下的指令。
用法: render.py 指令.bin 资源目录 输出 [缩放]     输出以 .mp4 结尾则编码视频(需要 ffmpeg)，否则当目录存 PNG
可选环境变量: EVERY=每几帧取一帧  CROP=x,y,w,h(逻辑坐标)  FPS=视频帧率
需要 pip install skia-python numpy
"""
import os
import struct
import subprocess
import sys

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


SAMPLING = skia.SamplingOptions(skia.FilterMode.kLinear, skia.MipmapMode.kLinear)
FLAT = skia.SamplingOptions(skia.FilterMode.kLinear)


def main():
    path, art, out = sys.argv[1], sys.argv[2], sys.argv[3]
    scale = float(sys.argv[4]) if len(sys.argv) > 4 else 1.0
    every = int(os.environ.get("EVERY", "1"))
    crop = [float(v) for v in os.environ.get("CROP", "0,0,1600,720").split(",")]
    w, h = int(crop[2] * scale) // 2 * 2, int(crop[3] * scale) // 2 * 2
    video = out.endswith(".mp4")
    ff = None
    if video:
        ff = subprocess.Popen(
            ["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", f"{w}x{h}",
             "-r", os.environ.get("FPS", "60"), "-i", "-", "-c:v", "libx264", "-preset", "medium", "-crf", "21",
             "-pix_fmt", "yuv420p", "-movflags", "+faststart", out], stdin=subprocess.PIPE)
    else:
        os.makedirs(out, exist_ok=True)
    surface = skia.Surface(w, h)
    r = Reader(path)
    images, shaders, effects = {}, {}, {}
    typeface = face()
    silhouette = [0]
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

    canvas = begin()

    def path_of(xy):
        p = skia.Path()
        p.moveTo(float(xy[0]), float(xy[1]))
        for k in range(2, len(xy), 2):
            p.lineTo(float(xy[k]), float(xy[k + 1]))
        p.close()
        return p

    def filtered(p):
        if silhouette[0]:
            p.setColorFilter(skia.ColorFilters.Blend(silhouette[0], skia.BlendMode.kSrcIn))
        return p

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
        elif op == 11:
            tid = r.i()
            l, t, rr, b = r.f(4)
            color = r.c()
            p = paint()
            if color != 0xFFFFFFFF:
                p.setColorFilter(skia.ColorFilters.Blend(color, skia.BlendMode.kModulate))
            filtered(p)
            canvas.drawImageRect(images[tid], skia.Rect(l, t, rr, b), SAMPLING, p)
        elif op == 12:
            tid, verts = r.i(), r.i()
            xy = r.floats(verts * 2).reshape(-1, 2).tolist()
            uv = r.floats(verts * 2).reshape(-1, 2).tolist() if tid >= 0 else None
            colors = np.frombuffer(r.take(verts * 4), ">u4").astype(np.uint32).tolist()
            count = r.i()
            idx = np.frombuffer(r.take(count * 2), ">i2").tolist()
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
            filtered(p)
            if add:
                p.setBlendMode(skia.BlendMode.kPlus)
            vertices = skia.Vertices.MakeCopy(
                skia.Vertices.kTriangles_VertexMode, [skia.Point(*q) for q in xy],
                [skia.Point(*q) for q in uv] if uv else None, colors, idx)
            canvas.drawVertices(vertices, p, skia.BlendMode.kModulate if tid >= 0 else skia.BlendMode.kDst)
        elif op == 13:
            silhouette[0] = r.c()
        elif op == 14:
            sid = r.i()
            l, t, rr, b = r.f(4)
            u = r.floats(r.i()).tolist()
            tids = [r.i(), r.i()]
            effect, floats, children = effects[sid]
            builder = skia.RuntimeShaderBuilder(effect)
            k = 0
            for spec in floats:
                name, n = spec.split(":")
                n = int(n)
                builder.setUniform(name, float(u[k]) if n == 1 else skia.V2(u[k], u[k + 1]))
                k += n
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
            if frame % every == 0:
                surface.flushAndSubmit()
                if video:
                    # 画布原生通道顺序随平台而定（这里是 BGRA），明确转成 RGBA 再喂给 ffmpeg
                    ff.stdin.write(surface.makeImageSnapshot().toarray(colorType=skia.kRGBA_8888_ColorType).tobytes())
                else:
                    surface.makeImageSnapshot().save(os.path.join(out, "f%04d.png" % (frame // every)))
            frame += 1
            canvas = begin()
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
                image = image.withDefaultMipmaps()
            images[tid] = image
            mode = skia.TileMode.kRepeat if repeat else skia.TileMode.kClamp
            shaders[tid] = image.makeShader(mode, mode, FLAT if tw == 128 or repeat else SAMPLING)
        elif op == 19:
            sid = r.i()
            src = r.s()
            floats = [r.s() for _ in range(r.i())]
            children = [r.s() for _ in range(r.i())]
            effects[sid] = (skia.RuntimeEffect.MakeForShader(src), floats, children)
        else:
            raise SystemExit("unknown op %d at %d" % (op, r.p))
    if ff:
        ff.stdin.close()
        if ff.wait():
            raise SystemExit("ffmpeg failed")
    print(frame, "frames")


main()
