package android.opengl;
import java.nio.*;
import org.lwjgl.system.MemoryUtil;
/** 桌面替身：转给 LWJGL */
public final class GLES30 {
    /** 0 号缓冲换成自己开的一张（多重采样） */
    public static int main;
    public static final int GL_ALWAYS = org.lwjgl.opengles.GLES30.GL_ALWAYS;
    public static final int GL_ARRAY_BUFFER = org.lwjgl.opengles.GLES30.GL_ARRAY_BUFFER;
    public static final int GL_BLEND = org.lwjgl.opengles.GLES30.GL_BLEND;
    public static final int GL_CLAMP_TO_EDGE = org.lwjgl.opengles.GLES30.GL_CLAMP_TO_EDGE;
    public static final int GL_COLOR = org.lwjgl.opengles.GLES30.GL_COLOR;
    public static final int GL_STATIC_DRAW = org.lwjgl.opengles.GLES30.GL_STATIC_DRAW;
    public static final int GL_RGB565 = org.lwjgl.opengles.GLES30.GL_RGB565;
    public static final int GL_RGB = org.lwjgl.opengles.GLES30.GL_RGB;
    public static final int GL_UNSIGNED_SHORT_5_6_5 = org.lwjgl.opengles.GLES30.GL_UNSIGNED_SHORT_5_6_5;
    public static final int GL_TRIANGLE_STRIP = org.lwjgl.opengles.GLES30.GL_TRIANGLE_STRIP;
    public static final int GL_COLOR_ATTACHMENT0 = org.lwjgl.opengles.GLES30.GL_COLOR_ATTACHMENT0;
    public static final int GL_COLOR_BUFFER_BIT = org.lwjgl.opengles.GLES30.GL_COLOR_BUFFER_BIT;
    public static final int GL_COMPILE_STATUS = org.lwjgl.opengles.GLES30.GL_COMPILE_STATUS;
    public static final int GL_CULL_FACE = org.lwjgl.opengles.GLES30.GL_CULL_FACE;
    public static final int GL_DEPTH = org.lwjgl.opengles.GLES30.GL_DEPTH;
    public static final int GL_DEPTH_ATTACHMENT = org.lwjgl.opengles.GLES30.GL_DEPTH_ATTACHMENT;
    public static final int GL_DEPTH_BUFFER_BIT = org.lwjgl.opengles.GLES30.GL_DEPTH_BUFFER_BIT;
    public static final int GL_DEPTH_COMPONENT16 = org.lwjgl.opengles.GLES30.GL_DEPTH_COMPONENT16;
    public static final int GL_DEPTH_TEST = org.lwjgl.opengles.GLES30.GL_DEPTH_TEST;
    public static final int GL_DRAW_FRAMEBUFFER = org.lwjgl.opengles.GLES30.GL_DRAW_FRAMEBUFFER;
    public static final int GL_DST_COLOR = org.lwjgl.opengles.GLES30.GL_DST_COLOR;
    public static final int GL_ELEMENT_ARRAY_BUFFER = org.lwjgl.opengles.GLES30.GL_ELEMENT_ARRAY_BUFFER;
    public static final int GL_FLOAT = org.lwjgl.opengles.GLES30.GL_FLOAT;
    public static final int GL_FRAGMENT_SHADER = org.lwjgl.opengles.GLES30.GL_FRAGMENT_SHADER;
    public static final int GL_FRAMEBUFFER = org.lwjgl.opengles.GLES30.GL_FRAMEBUFFER;
    public static final int GL_FRAMEBUFFER_COMPLETE = org.lwjgl.opengles.GLES30.GL_FRAMEBUFFER_COMPLETE;
    public static final int GL_FUNC_ADD = org.lwjgl.opengles.GLES30.GL_FUNC_ADD;
    public static final int GL_HALF_FLOAT = org.lwjgl.opengles.GLES30.GL_HALF_FLOAT;
    public static final int GL_LEQUAL = org.lwjgl.opengles.GLES30.GL_LEQUAL;
    public static final int GL_LINEAR = org.lwjgl.opengles.GLES30.GL_LINEAR;
    public static final int GL_LINEAR_MIPMAP_LINEAR = org.lwjgl.opengles.GLES30.GL_LINEAR_MIPMAP_LINEAR;
    public static final int GL_LINK_STATUS = org.lwjgl.opengles.GLES30.GL_LINK_STATUS;
    public static final int GL_MAP_UNSYNCHRONIZED_BIT = org.lwjgl.opengles.GLES30.GL_MAP_UNSYNCHRONIZED_BIT;
    public static final int GL_MAP_WRITE_BIT = org.lwjgl.opengles.GLES30.GL_MAP_WRITE_BIT;
    public static final int GL_MAX = org.lwjgl.opengles.GLES30.GL_MAX;
    public static final int GL_NEAREST = org.lwjgl.opengles.GLES30.GL_NEAREST;
    public static final int GL_NO_ERROR = org.lwjgl.opengles.GLES30.GL_NO_ERROR;
    public static final int GL_ONE = org.lwjgl.opengles.GLES30.GL_ONE;
    public static final int GL_ONE_MINUS_DST_COLOR = org.lwjgl.opengles.GLES30.GL_ONE_MINUS_DST_COLOR;
    public static final int GL_ONE_MINUS_SRC_ALPHA = org.lwjgl.opengles.GLES30.GL_ONE_MINUS_SRC_ALPHA;
    public static final int GL_ONE_MINUS_SRC_COLOR = org.lwjgl.opengles.GLES30.GL_ONE_MINUS_SRC_COLOR;
    public static final int GL_R8 = org.lwjgl.opengles.GLES30.GL_R8;
    public static final int GL_READ_FRAMEBUFFER = org.lwjgl.opengles.GLES30.GL_READ_FRAMEBUFFER;
    public static final int GL_RED = org.lwjgl.opengles.GLES30.GL_RED;
    public static final int GL_RENDERBUFFER = org.lwjgl.opengles.GLES30.GL_RENDERBUFFER;
    public static final int GL_REPEAT = org.lwjgl.opengles.GLES30.GL_REPEAT;
    public static final int GL_RG = org.lwjgl.opengles.GLES30.GL_RG;
    public static final int GL_RG8 = org.lwjgl.opengles.GLES30.GL_RG8;
    public static final int GL_RGBA = org.lwjgl.opengles.GLES30.GL_RGBA;
    public static final int GL_RGBA16F = org.lwjgl.opengles.GLES30.GL_RGBA16F;
    public static final int GL_RGBA8 = org.lwjgl.opengles.GLES30.GL_RGBA8;
    public static final int GL_SCISSOR_TEST = org.lwjgl.opengles.GLES30.GL_SCISSOR_TEST;
    public static final int GL_SRC_ALPHA = org.lwjgl.opengles.GLES30.GL_SRC_ALPHA;
    public static final int GL_SRC_COLOR = org.lwjgl.opengles.GLES30.GL_SRC_COLOR;
    public static final int GL_STREAM_DRAW = org.lwjgl.opengles.GLES30.GL_STREAM_DRAW;
    public static final int GL_SYNC_FLUSH_COMMANDS_BIT = org.lwjgl.opengles.GLES30.GL_SYNC_FLUSH_COMMANDS_BIT;
    public static final int GL_SYNC_GPU_COMMANDS_COMPLETE = org.lwjgl.opengles.GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE;
    public static final int GL_TEXTURE0 = org.lwjgl.opengles.GLES30.GL_TEXTURE0;
    public static final int GL_TEXTURE1 = org.lwjgl.opengles.GLES30.GL_TEXTURE1;
    public static final int GL_TEXTURE2 = org.lwjgl.opengles.GLES30.GL_TEXTURE2;
    public static final int GL_TEXTURE3 = org.lwjgl.opengles.GLES30.GL_TEXTURE3;
    public static final int GL_TEXTURE_2D = org.lwjgl.opengles.GLES30.GL_TEXTURE_2D;
    public static final int GL_TEXTURE_BINDING_2D = org.lwjgl.opengles.GLES30.GL_TEXTURE_BINDING_2D;
    public static final int GL_TEXTURE_MAG_FILTER = org.lwjgl.opengles.GLES30.GL_TEXTURE_MAG_FILTER;
    public static final int GL_TEXTURE_MIN_FILTER = org.lwjgl.opengles.GLES30.GL_TEXTURE_MIN_FILTER;
    public static final int GL_TEXTURE_WRAP_S = org.lwjgl.opengles.GLES30.GL_TEXTURE_WRAP_S;
    public static final int GL_TEXTURE_WRAP_T = org.lwjgl.opengles.GLES30.GL_TEXTURE_WRAP_T;
    public static final int GL_TRIANGLES = org.lwjgl.opengles.GLES30.GL_TRIANGLES;
    public static final int GL_UNSIGNED_BYTE = org.lwjgl.opengles.GLES30.GL_UNSIGNED_BYTE;
    public static final int GL_UNSIGNED_SHORT = org.lwjgl.opengles.GLES30.GL_UNSIGNED_SHORT;
    public static final int GL_VERTEX_SHADER = org.lwjgl.opengles.GLES30.GL_VERTEX_SHADER;
    public static final int GL_ZERO = org.lwjgl.opengles.GLES30.GL_ZERO;
    public static void glActiveTexture(int a) { org.lwjgl.opengles.GLES30.glActiveTexture(a); }
    public static void glAttachShader(int a, int b) { org.lwjgl.opengles.GLES30.glAttachShader(a, b); }
    public static void glBindBuffer(int a, int b) { org.lwjgl.opengles.GLES30.glBindBuffer(a, b); }
    public static void glBindFramebuffer(int a, int b) { org.lwjgl.opengles.GLES30.glBindFramebuffer(a, b == 0 ? main : b); }
    public static void glBindRenderbuffer(int a, int b) { org.lwjgl.opengles.GLES30.glBindRenderbuffer(a, b); }
    public static void glBindTexture(int a, int b) { org.lwjgl.opengles.GLES30.glBindTexture(a, b); }
    public static void glBindVertexArray(int a) { org.lwjgl.opengles.GLES30.glBindVertexArray(a); }
    public static void glBlendFunc(int a, int b) { org.lwjgl.opengles.GLES30.glBlendFunc(a, b); }
    public static void glBlendFuncSeparate(int a, int b, int c, int d) { org.lwjgl.opengles.GLES30.glBlendFuncSeparate(a, b, c, d); }
    public static void glBlendEquation(int a) { org.lwjgl.opengles.GLES30.glBlendEquation(a); }
    public static int glCheckFramebufferStatus(int a) { return org.lwjgl.opengles.GLES30.glCheckFramebufferStatus(a); }
    public static void glClear(int a) { org.lwjgl.opengles.GLES30.glClear(a); }
    public static void glClearColor(float a, float b, float c, float d) { org.lwjgl.opengles.GLES30.glClearColor(a, b, c, d); }
    public static void glClearDepthf(float a) { org.lwjgl.opengles.GLES30.glClearDepthf(a); }
    public static int glClientWaitSync(long a, int b, long c) { return org.lwjgl.opengles.GLES30.glClientWaitSync(a, b, c); }
    public static void glColorMask(boolean a, boolean b, boolean c, boolean d) { org.lwjgl.opengles.GLES30.glColorMask(a, b, c, d); }
    public static void glCompileShader(int a) { org.lwjgl.opengles.GLES30.glCompileShader(a); }
    public static int glCreateProgram() { return org.lwjgl.opengles.GLES30.glCreateProgram(); }
    public static int glCreateShader(int a) { return org.lwjgl.opengles.GLES30.glCreateShader(a); }
    public static void glDeleteProgram(int a) { org.lwjgl.opengles.GLES30.glDeleteProgram(a); }
    public static void glDeleteShader(int a) { org.lwjgl.opengles.GLES30.glDeleteShader(a); }
    public static void glDeleteSync(long a) { org.lwjgl.opengles.GLES30.glDeleteSync(a); }
    public static void glDepthFunc(int a) { org.lwjgl.opengles.GLES30.glDepthFunc(a); }
    public static void glDepthMask(boolean a) { org.lwjgl.opengles.GLES30.glDepthMask(a); }
    public static void glDisable(int a) { org.lwjgl.opengles.GLES30.glDisable(a); }
    public static void glEnable(int a) { org.lwjgl.opengles.GLES30.glEnable(a); }
    public static void glEnableVertexAttribArray(int a) { org.lwjgl.opengles.GLES30.glEnableVertexAttribArray(a); }
    public static long glFenceSync(int a, int b) { return org.lwjgl.opengles.GLES30.glFenceSync(a, b); }
    public static void glFramebufferRenderbuffer(int a, int b, int c, int d) { org.lwjgl.opengles.GLES30.glFramebufferRenderbuffer(a, b, c, d); }
    public static void glFramebufferTexture2D(int a, int b, int c, int d, int e) { org.lwjgl.opengles.GLES30.glFramebufferTexture2D(a, b, c, d, e); }
    public static void glGenerateMipmap(int a) { org.lwjgl.opengles.GLES30.glGenerateMipmap(a); }
    public static String glGetProgramInfoLog(int a) { return org.lwjgl.opengles.GLES30.glGetProgramInfoLog(a); }
    public static String glGetShaderInfoLog(int a) { return org.lwjgl.opengles.GLES30.glGetShaderInfoLog(a); }
    public static int glGetUniformLocation(int a, String b) { return org.lwjgl.opengles.GLES30.glGetUniformLocation(a, b); }
    public static void glLinkProgram(int a) { org.lwjgl.opengles.GLES30.glLinkProgram(a); }
    public static void glRenderbufferStorage(int a, int b, int c, int d) { org.lwjgl.opengles.GLES30.glRenderbufferStorage(a, b, c, d); }
    public static void glRenderbufferStorageMultisample(int a, int b, int c, int d, int e) { org.lwjgl.opengles.GLES30.glRenderbufferStorageMultisample(a, b, c, d, e); }
    public static void glBlitFramebuffer(int a, int b, int c, int d, int e, int f, int h, int i, int j, int k) { org.lwjgl.opengles.GLES30.glBlitFramebuffer(a, b, c, d, e, f, h, i, j, k); }
    public static void glScissor(int a, int b, int c, int d) { org.lwjgl.opengles.GLES30.glScissor(a, b, c, d); }
    public static void glShaderSource(int a, String b) { org.lwjgl.opengles.GLES30.glShaderSource(a, b); }
    public static void glTexParameteri(int a, int b, int c) { org.lwjgl.opengles.GLES30.glTexParameteri(a, b, c); }
    public static void glUniform1f(int a, float b) { org.lwjgl.opengles.GLES30.glUniform1f(a, b); }
    public static void glUniform1i(int a, int b) { org.lwjgl.opengles.GLES30.glUniform1i(a, b); }
    public static void glUniform2f(int a, float b, float c) { org.lwjgl.opengles.GLES30.glUniform2f(a, b, c); }
    public static void glUniform3f(int a, float b, float c, float d) { org.lwjgl.opengles.GLES30.glUniform3f(a, b, c, d); }
    public static void glUniform4f(int a, float b, float c, float d, float e) { org.lwjgl.opengles.GLES30.glUniform4f(a, b, c, d, e); }
    public static boolean glUnmapBuffer(int a) { return org.lwjgl.opengles.GLES30.glUnmapBuffer(a); }
    public static void glUseProgram(int a) { org.lwjgl.opengles.GLES30.glUseProgram(a); }
    public static void glVertexAttribPointer(int a, int b, int c, boolean d, int e, int f) { org.lwjgl.opengles.GLES30.glVertexAttribPointer(a, b, c, d, e, f); }
    public static void glViewport(int a, int b, int c, int d) { org.lwjgl.opengles.GLES30.glViewport(a, b, c, d); }
    public static int glGetError() { return org.lwjgl.opengles.GLES30.glGetError(); }
    public static void glFinish() { org.lwjgl.opengles.GLES30.glFinish(); }
    public static void glBufferData(int t, int size, Buffer b, int u) { if (b == null) org.lwjgl.opengles.GLES30.glBufferData(t, (long) size, u); else org.lwjgl.opengles.GLES30.glBufferData(t, sub(b, size), u); }
    public static void glBufferSubData(int t, int off, int size, Buffer b) { org.lwjgl.opengles.GLES30.glBufferSubData(t, (long) off, sub(b, size)); }
    private static ByteBuffer sub(Buffer b, int size) { return MemoryUtil.memByteBuffer(MemoryUtil.memAddress((ByteBuffer) b), size); }
    public static Buffer glMapBufferRange(int t, int off, int len, int f) { return org.lwjgl.opengles.GLES30.glMapBufferRange(t, (long) off, (long) len, f); }
    public static void glDrawArrays(int m, int a, int n) { org.lwjgl.opengles.GLES30.glDrawArrays(m, a, n); }
    public static void glDrawElements(int m, int n, int t, int off) { org.lwjgl.opengles.GLES30.glDrawElements(m, n, t, (long) off); }
    public static void glTexImage2D(int a, int b, int c, int d, int e, int f, int h, int i, Buffer p) { org.lwjgl.opengles.GLES30.glTexImage2D(a, b, c, d, e, f, h, i, (ByteBuffer) p); }
    public static void glTexSubImage2D(int a, int b, int c, int d, int e, int f, int h, int i, Buffer p) { org.lwjgl.opengles.GLES30.glTexSubImage2D(a, b, c, d, e, f, h, i, (ByteBuffer) p); }
    public static void glInvalidateFramebuffer(int t, int n, int[] a, int o) { }
    public static void glGetProgramiv(int p, int n, int[] o, int k) { o[k] = org.lwjgl.opengles.GLES30.glGetProgrami(p, n); }
    public static void glGetShaderiv(int p, int n, int[] o, int k) { o[k] = org.lwjgl.opengles.GLES30.glGetShaderi(p, n); }
    public static void glGenBuffers(int n, int[] o, int k) { for (int i = 0; i < n; i++) o[k + i] = org.lwjgl.opengles.GLES30.glGenBuffers(); }
    public static void glDeleteBuffers(int n, int[] o, int k) { for (int i = 0; i < n; i++) org.lwjgl.opengles.GLES30.glDeleteBuffers(o[k + i]); }
    public static void glGenTextures(int n, int[] o, int k) { for (int i = 0; i < n; i++) o[k + i] = org.lwjgl.opengles.GLES30.glGenTextures(); }
    public static void glDeleteTextures(int n, int[] o, int k) { for (int i = 0; i < n; i++) org.lwjgl.opengles.GLES30.glDeleteTextures(o[k + i]); }
    public static void glGenVertexArrays(int n, int[] o, int k) { for (int i = 0; i < n; i++) o[k + i] = org.lwjgl.opengles.GLES30.glGenVertexArrays(); }
    public static void glDeleteVertexArrays(int n, int[] o, int k) { for (int i = 0; i < n; i++) org.lwjgl.opengles.GLES30.glDeleteVertexArrays(o[k + i]); }
    public static void glGenFramebuffers(int n, int[] o, int k) { for (int i = 0; i < n; i++) o[k + i] = org.lwjgl.opengles.GLES30.glGenFramebuffers(); }
    public static void glDeleteFramebuffers(int n, int[] o, int k) { for (int i = 0; i < n; i++) org.lwjgl.opengles.GLES30.glDeleteFramebuffers(o[k + i]); }
    public static void glGenRenderbuffers(int n, int[] o, int k) { for (int i = 0; i < n; i++) o[k + i] = org.lwjgl.opengles.GLES30.glGenRenderbuffers(); }
    public static void glDeleteRenderbuffers(int n, int[] o, int k) { for (int i = 0; i < n; i++) org.lwjgl.opengles.GLES30.glDeleteRenderbuffers(o[k + i]); }
}