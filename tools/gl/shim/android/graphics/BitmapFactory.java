package android.graphics;
import java.io.InputStream;
import java.awt.image.BufferedImage;
public final class BitmapFactory {
    public static final class Options { public boolean inScaled, inPremultiplied = true; public Bitmap.Config inPreferredConfig; }
    public static Bitmap decodeStream(InputStream in, Object r, Options o) {
        try {
            BufferedImage a = javax.imageio.ImageIO.read(in);
            if (a == null) return null;
            if (a.getType() != BufferedImage.TYPE_INT_ARGB) {
                BufferedImage b = new BufferedImage(a.getWidth(), a.getHeight(), BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) b.setRGB(x, y, a.getRGB(x, y));
                a = b;
            }
            return new Bitmap(a);
        } catch (java.io.IOException e) { throw new RuntimeException(e); }
    }
}
