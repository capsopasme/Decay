package android.opengl;
import android.graphics.Bitmap;
import java.nio.*;
public final class GLUtils {
    static ByteBuffer bytes(Bitmap b) { // 安卓的位图是预乘的
        int w = b.getWidth(), h = b.getHeight();
        int[] px = b.im.getRGB(0, 0, w, h, null, 0, w);
        ByteBuffer o = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());
        for (int c : px) {
            int a = c >>> 24;
            o.put((byte) ((c >> 16 & 255) * a / 255)).put((byte) ((c >> 8 & 255) * a / 255)).put((byte) ((c & 255) * a / 255)).put((byte) a);
        }
        o.flip();
        return o;
    }
    public static void texImage2D(int t, int l, Bitmap b, int border) {
        org.lwjgl.opengles.GLES30.glTexImage2D(t, l, 0x8058, b.getWidth(), b.getHeight(), 0, 0x1908, 0x1401, bytes(b));
    }
    public static void texSubImage2D(int t, int l, int x, int y, Bitmap b) {
        org.lwjgl.opengles.GLES30.glTexSubImage2D(t, l, x, y, b.getWidth(), b.getHeight(), 0x1908, 0x1401, bytes(b));
    }
}
