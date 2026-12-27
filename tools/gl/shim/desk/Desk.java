package desk;

import org.lwjgl.egl.EGL;
import org.lwjgl.opengles.GLES;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.egl.EGL14.*;
import static org.lwjgl.opengles.GLES30.*;

/** 没有屏幕、没有显卡也能跑的 GLES 3.0 环境（Mesa 软件渲染）：画进自己开的一张多重采样缓冲，再读出来 */
public final class Desk {
    public final int w, h;
    private final ByteBuffer px;
    private final int msaa, flat;

    private static IntBuffer ints(int... v) {
        IntBuffer b = MemoryUtil.memAllocInt(v.length);
        b.put(v).flip();
        return b;
    }

    public Desk(int w, int h, int samples) {
        this.w = w;
        this.h = h;
        px = MemoryUtil.memAlloc(w * h * 4);
        long dpy = eglGetDisplay(0L);
        IntBuffer ma = ints(0), mi = ints(0);
        if (!eglInitialize(dpy, ma, mi)) throw new RuntimeException("eglInitialize " + Integer.toHexString(eglGetError()));
        EGL.createDisplayCapabilities(dpy, ma.get(0), mi.get(0));
        eglBindAPI(EGL_OPENGL_ES_API);
        org.lwjgl.PointerBuffer cfg = MemoryUtil.memAllocPointer(1);
        IntBuffer n = ints(0);
        eglChooseConfig(dpy, ints(EGL_SURFACE_TYPE, EGL_PBUFFER_BIT, EGL_RENDERABLE_TYPE, 0x40, EGL_RED_SIZE, 8, EGL_NONE), cfg, n);
        long s = eglCreatePbufferSurface(dpy, cfg.get(0), ints(EGL_WIDTH, 16, EGL_HEIGHT, 16, EGL_NONE));
        long c = eglCreateContext(dpy, cfg.get(0), 0, ints(EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE));
        if (!eglMakeCurrent(dpy, s, s, c)) throw new RuntimeException("eglMakeCurrent " + Integer.toHexString(eglGetError()));
        GLES.createCapabilities();
        msaa = buffer(samples);
        flat = buffer(0);
        android.opengl.GLES30.main = msaa;
    }

    private int buffer(int samples) {
        int f = glGenFramebuffers(), r = glGenRenderbuffers(), d = glGenRenderbuffers();
        glBindFramebuffer(GL_FRAMEBUFFER, f);
        glBindRenderbuffer(GL_RENDERBUFFER, r);
        glRenderbufferStorageMultisample(GL_RENDERBUFFER, samples, GL_RGBA8, w, h);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, r);
        if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) throw new RuntimeException("fbo");
        return f;
    }

    /** 读出画面（rgb24，从上到下） */
    public byte[] read() {
        glBindFramebuffer(GL_READ_FRAMEBUFFER, msaa);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, flat);
        glDisable(GL_SCISSOR_TEST);
        glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL_COLOR_BUFFER_BIT, GL_NEAREST);
        glBindFramebuffer(GL_FRAMEBUFFER, flat);
        px.clear();
        glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, px);
        int e = glGetError();
        if (e != 0) System.err.println("GL error 0x" + Integer.toHexString(e));
        byte[] o = new byte[w * h * 3], row = new byte[w * 4];
        for (int y = 0, k = 0; y < h; y++) {
            px.position((h - 1 - y) * w * 4);
            px.get(row);
            for (int x = 0; x < w; x++) {
                o[k++] = row[x * 4];
                o[k++] = row[x * 4 + 1];
                o[k++] = row[x * 4 + 2];
            }
        }
        return o;
    }
}
