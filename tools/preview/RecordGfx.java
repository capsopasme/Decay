import io.github.capsopasme.decay.game.Gfx;
import io.github.capsopasme.decay.game.Shaders;
import io.github.capsopasme.decay.game.Tex;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.IdentityHashMap;

/** 把绘制指令录成二进制流，交给 render.py 用 Skia（同一份着色器源码）画出来。 */
final class RecordGfx implements Gfx {
    private final DataOutputStream out;
    private final IdentityHashMap<Tex, int[]> ids = new IdentityHashMap<>();

    RecordGfx(DataOutputStream out) throws IOException {
        this.out = out;
        for (int i = 0; i < Shaders.COUNT; i++) {
            op(19);
            i(i);
            str(Shaders.SRC[i]);
            i(Shaders.FLOATS[i].length);
            for (String f : Shaders.FLOATS[i]) str(f);
            i(Shaders.CHILDREN[i].length);
            for (String c : Shaders.CHILDREN[i]) str(c);
        }
    }

    private void op(int o) {
        try {
            out.writeByte(o);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void i(int v) {
        try {
            out.writeInt(v);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void f(float... v) {
        try {
            for (float x : v) out.writeFloat(x);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void floats(float[] v, int n) {
        ByteBuffer b = ByteBuffer.allocate(n * 4);
        b.asFloatBuffer().put(v, 0, n);
        raw(b.array());
    }

    private void ints(int[] v, int n) {
        ByteBuffer b = ByteBuffer.allocate(n * 4);
        b.asIntBuffer().put(v, 0, n);
        raw(b.array());
    }

    private void raw(byte[] b) {
        try {
            out.write(b);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void str(String s) {
        try {
            byte[] b = s.getBytes("UTF-8");
            out.writeInt(b.length);
            out.write(b);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 返回贴图编号；运行时贴图内容变了就重发像素 */
    private int tex(Tex t) {
        if (t == null) return -1;
        int[] known = ids.get(t);
        if (known != null && known[1] == t.version) return known[0];
        int id = known != null ? known[0] : ids.size();
        ids.put(t, new int[]{id, t.version});
        op(18);
        i(id);
        i(t.w);
        i(t.h);
        i(t.repeat ? 1 : 0);
        str(t.name);
        if (t.px != null) {
            i(1);
            ints(t.px, t.w * t.h);
        } else {
            i(0);
        }
        return id;
    }

    void frame() {
        op(17);
    }

    public void save() {
        op(1);
    }

    public void restore() {
        op(2);
    }

    public void translate(float x, float y) {
        op(3);
        f(x, y);
    }

    public void affine(float a, float b, float c, float d, float e, float g) {
        op(4);
        f(a, b, c, d, e, g);
    }

    public void rect(float l, float t, float r, float b, int color) {
        op(5);
        f(l, t, r, b);
        i(color);
    }

    public void circle(float x, float y, float r, int color) {
        op(6);
        f(x, y, r);
        i(color);
    }

    public void glow(float x, float y, float r, int color, boolean add) {
        op(7);
        f(x, y, r);
        i(color);
        i(add ? 1 : 0);
    }

    public void line(float x1, float y1, float x2, float y2, float width, int color) {
        op(8);
        f(x1, y1, x2, y2, width);
        i(color);
    }

    public void poly(float[] xy, int n, int color) {
        op(9);
        i(n);
        floats(xy, n * 2);
        i(color);
    }

    public void polyGrad(float[] xy, int n, float y0, int c0, float y1, int c1) {
        op(10);
        i(n);
        floats(xy, n * 2);
        f(y0);
        i(c0);
        f(y1);
        i(c1);
    }

    public void tris(Tex t, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count, int lift, boolean add) {
        int id = tex(t);
        op(12);
        i(id);
        i(verts);
        floats(xy, verts * 2);
        if (id >= 0) floats(uv, verts * 2);
        ints(colors, verts);
        i(count);
        ByteBuffer b = ByteBuffer.allocate(count * 2);
        b.asShortBuffer().put(idx, 0, count);
        raw(b.array());
        i(lift);
        i(add ? 1 : 0);
    }

    public void shaded(int shader, float[] u, Tex noise, Tex tex, Tex map, float[] xy, float[] uv, int[] colors, int verts,
                       short[] idx, int count, boolean add) {
        int a = tex(noise), c = tex(tex), m = tex(map);
        op(16);
        i(shader);
        i(u.length);
        floats(u, u.length);
        i(a);
        i(c);
        i(m);
        i(verts);
        floats(xy, verts * 2);
        floats(uv, verts * 2);
        ints(colors, verts);
        i(count);
        ByteBuffer b = ByteBuffer.allocate(count * 2);
        b.asShortBuffer().put(idx, 0, count);
        raw(b.array());
        i(add ? 1 : 0);
    }

    public void effect(int shader, float l, float t, float r, float b, float[] u, Tex t0, Tex t1) {
        int a = tex(t0), c = tex(t1);
        op(14);
        i(shader);
        f(l, t, r, b);
        i(u.length);
        floats(u, u.length);
        i(a);
        i(c);
    }

    public void openLayer() {
        op(20);
    }

    public void closeLayer(float blur, int lens, float[] u, Tex noise) {
        int nid = noise == null ? 0 : tex(noise);
        op(21);
        f(blur);
        i(lens);
        i(nid);
        i(u == null ? 0 : u.length);
        if (u != null) floats(u, u.length);
    }

    public void text(String s, float x, float y, float size, int color, int align) {
        op(15);
        str(s);
        f(x, y, size);
        i(color);
        i(align);
    }
}
