package android.graphics;
import java.awt.*;
public final class Canvas {
    private final Graphics2D g;
    public Canvas(Bitmap b) {
        g = b.im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    public void drawText(String s, float x, float y, Paint p) {
        g.setFont(p.font());
        g.setColor(new java.awt.Color(p.color, true));
        g.drawString(s, x, y);
    }
}
