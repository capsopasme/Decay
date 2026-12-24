package io.github.capsopasme.decay.app;

import android.content.res.AssetManager;
import android.graphics.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;

import io.github.capsopasme.decay.game.Gfx;
import io.github.capsopasme.decay.game.Shaders;
import io.github.capsopasme.decay.game.Tex;

/** {@link Gfx} 在手机上的实现：硬件加速 Canvas + AGSL */
final class CanvasGfx implements Gfx {
    private Canvas canvas;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grad = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mesh = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint effect = new Paint();
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Matrix matrix = new Matrix();
    private final float[] values = new float[9];

    private final HashMap<Integer, RadialGradient> glows = new HashMap<>();
    private final HashMap<Integer, ColorFilter> lifts = new HashMap<>();
    private final RuntimeShader[] shaders = new RuntimeShader[Shaders.COUNT];

    /** 一张贴图在显卡这边的东西 */
    private static final class Holder {
        Bitmap bitmap;
        BitmapShader shader;
        int version;
    }

    CanvasGfx() {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        text.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        for (int i = 0; i < Shaders.COUNT; i++) shaders[i] = new RuntimeShader(Shaders.SRC[i]);
    }

    static Tex load(AssetManager assets, String name) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream in = assets.open("art/" + name + ".webp")) {
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            if (b == null) throw new IOException("解不开贴图 " + name);
            b.setHasMipMap(true);
            Tex t = new Tex(name, b.getWidth(), b.getHeight());
            Holder h = new Holder();
            h.bitmap = b;
            h.version = t.version;
            t.cache = h;
            return t;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Holder holder(Tex t) {
        Holder h = (Holder) t.cache;
        if (h == null) {
            h = new Holder();
            h.bitmap = Bitmap.createBitmap(t.w, t.h, Bitmap.Config.ARGB_8888);
            t.cache = h;
        }
        if (t.px != null && h.version != t.version) { // 烟场每帧都变
            h.bitmap.setPixels(t.px, 0, t.w, 0, 0, t.w, t.h);
            h.version = t.version;
        }
        if (h.shader == null) {
            Shader.TileMode mode = t.repeat ? Shader.TileMode.REPEAT : Shader.TileMode.CLAMP;
            h.shader = new BitmapShader(h.bitmap, mode, mode);
            h.shader.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        }
        return h;
    }

    /** @param s 每个逻辑像素对应多少物理像素；w、h 为画布的物理尺寸 */
    void begin(Canvas c, float s, int w, int h) {
        canvas = c;
        scale = s;
        screenW = w;
        screenH = h;
        used = 0;
        depth = 0;
    }

    private float scale = 1;
    private int screenW, screenH, used, depth;
    private final java.util.ArrayList<RenderNode> nodes = new java.util.ArrayList<>();
    private final RenderNode[] open = new RenderNode[4];
    private final Canvas[] parents = new Canvas[4];

    private int pad() {
        return Math.round(LAYER_PAD * scale);
    }

    @Override
    public void openLayer() {
        if (used == nodes.size()) nodes.add(new RenderNode("decay" + used));
        RenderNode n = nodes.get(used++);
        int pad = pad();
        n.setPosition(-pad, -pad, screenW + pad, screenH + pad);
        parents[depth] = canvas;
        open[depth++] = n;
        canvas = n.beginRecording();
        canvas.translate(pad, pad);
        canvas.scale(scale, scale);
    }

    @Override
    public void closeLayer(float blur, int lens, float[] u, Tex noise) {
        RenderNode n = open[--depth];
        n.endRecording();
        RenderEffect effect = null;
        if (u != null) {
            u[0] = scale;
            u[1] = u[2] = pad();
            effect = RenderEffect.createRuntimeShaderEffect(prepare(lens, u, noise, null, null), "content");
        } else if (blur > 0) {
            effect = RenderEffect.createBlurEffect(blur * scale, blur * scale, Shader.TileMode.CLAMP);
        }
        n.setRenderEffect(effect);
        canvas = parents[depth];
        canvas.save();
        canvas.scale(1 / scale, 1 / scale); // 层里已经按物理像素录好
        canvas.drawRenderNode(n);
        canvas.restore();
    }

    @Override
    public void save() {
        canvas.save();
    }

    @Override
    public void restore() {
        canvas.restore();
    }

    @Override
    public void translate(float x, float y) {
        canvas.translate(x, y);
    }

    @Override
    public void affine(float a, float b, float c, float d, float e, float f) {
        values[0] = a;
        values[1] = c;
        values[2] = e;
        values[3] = b;
        values[4] = d;
        values[5] = f;
        values[6] = 0;
        values[7] = 0;
        values[8] = 1;
        matrix.setValues(values);
        canvas.concat(matrix);
    }

    @Override
    public void rect(float l, float t, float r, float b, int color) {
        fill.setColor(color);
        canvas.drawRect(l, t, r, b, fill);
    }

    @Override
    public void circle(float x, float y, float r, int color) {
        fill.setColor(color);
        canvas.drawCircle(x, y, r, fill);
    }

    @Override
    public void glow(float x, float y, float r, int color, boolean add) {
        if (r <= 0) return;
        int rgb = color | 0xFF000000;
        RadialGradient g = glows.get(rgb);
        if (g == null) {
            g = new RadialGradient(0, 0, 100, rgb, rgb & 0x00FFFFFF, Shader.TileMode.CLAMP);
            glows.put(rgb, g);
        }
        glow.setShader(g);
        glow.setColor(color); // 只用到它的透明度
        glow.setBlendMode(add ? BlendMode.PLUS : null);
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(r / 100, r / 100);
        canvas.drawCircle(0, 0, 100, glow);
        canvas.restore();
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float width, int color) {
        stroke.setStrokeWidth(width);
        stroke.setColor(color);
        canvas.drawLine(x1, y1, x2, y2, stroke);
    }

    private Path trace(float[] xy, int n) {
        path.rewind();
        path.moveTo(xy[0], xy[1]);
        for (int i = 1; i < n; i++) path.lineTo(xy[i * 2], xy[i * 2 + 1]);
        path.close();
        return path;
    }

    @Override
    public void poly(float[] xy, int n, int color) {
        fill.setColor(color);
        canvas.drawPath(trace(xy, n), fill);
    }

    @Override
    public void polyGrad(float[] xy, int n, float y0, int c0, float y1, int c1) {
        grad.setShader(new LinearGradient(0, y0, 0, Math.max(y1, y0 + 0.1f), c0, c1, Shader.TileMode.CLAMP));
        canvas.drawPath(trace(xy, n), grad);
    }

    @Override
    public void tris(Tex t, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count, int lift, boolean add) {
        ColorFilter f = null;
        if (lift != 0) {
            f = lifts.get(lift);
            if (f == null) {
                f = new LightingColorFilter(0xFFFFFF, lift);
                lifts.put(lift, f);
            }
        }
        mesh.setShader(t == null ? null : holder(t).shader);
        mesh.setColorFilter(f);
        draw(xy, t == null ? null : uv, colors, verts, idx, count, add);
    }

    @Override
    public void shaded(int id, float[] u, Tex noise, Tex tex, Tex map, float[] xy, float[] uv, int[] colors, int verts,
                       short[] idx, int count, boolean add) {
        mesh.setShader(prepare(id, u, noise, tex, map));
        mesh.setColorFilter(null);
        draw(xy, uv, colors, verts, idx, count, add);
    }

    private void draw(float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count, boolean add) {
        mesh.setColor(0xFFFFFFFF);
        mesh.setBlendMode(add ? BlendMode.PLUS : null);
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, verts * 2, xy, 0, uv, 0, colors, 0, idx, 0, count, mesh);
    }

    /** 给着色器填好参数。绘制指令在记录时会快照参数，所以同一帧可以反复用同一个对象 */
    private RuntimeShader prepare(int id, float[] u, Tex t0, Tex t1, Tex t2) {
        RuntimeShader s = shaders[id];
        int k = 0;
        for (String spec : Shaders.FLOATS[id]) {
            int colon = spec.indexOf(':');
            String name = spec.substring(0, colon);
            switch (spec.charAt(colon + 1)) {
                case '1':
                    s.setFloatUniform(name, u[k++]);
                    break;
                case '2':
                    s.setFloatUniform(name, u[k++], u[k++]);
                    break;
                case '3':
                    s.setFloatUniform(name, u[k++], u[k++], u[k++]);
                    break;
                default:
                    s.setFloatUniform(name, u[k++], u[k++], u[k++], u[k++]);
                    break;
            }
        }
        String[] children = Shaders.CHILDREN[id];
        for (int i = 0; i < children.length; i++) {
            if (children[i].equals("content")) continue; // 那一层画面由 RenderEffect 自己接上
            s.setInputShader(children[i], holder(i == 0 ? t0 : i == 1 ? t1 : t2).shader);
        }
        return s;
    }

    @Override
    public void effect(int id, float l, float t, float r, float b, float[] u, Tex t0, Tex t1) {
        effect.setShader(prepare(id, u, t0, t1, null));
        canvas.drawRect(l, t, r, b, effect);
    }

    @Override
    public void text(String str, float x, float y, float size, int color, int align) {
        text.setTextSize(size);
        text.setColor(color);
        text.setTextAlign(align == CENTER ? Paint.Align.CENTER : align == RIGHT ? Paint.Align.RIGHT : Paint.Align.LEFT);
        canvas.drawText(str, x, y, text);
    }
}
