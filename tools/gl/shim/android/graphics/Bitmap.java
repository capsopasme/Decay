package android.graphics;
import java.awt.image.BufferedImage;
public final class Bitmap {
    public enum Config { ARGB_8888 }
    public BufferedImage im;
    public Bitmap(BufferedImage im) { this.im = im; }
    public static Bitmap createBitmap(int w, int h, Config c) { return new Bitmap(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)); }
    public int getWidth() { return im.getWidth(); }
    public int getHeight() { return im.getHeight(); }
    public void recycle() { im = null; }
}
