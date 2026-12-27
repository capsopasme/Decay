package android.graphics;
import java.awt.*;
import java.awt.font.*;
import java.awt.image.BufferedImage;
public final class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public static final class FontMetrics { public float ascent, descent, top, bottom, leading; }
    Typeface face = Typeface.SANS_SERIF; float size = 12, spacing; int color = -1;
    static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    public Paint(int f) {}
    public void setTypeface(Typeface t) { face = t; }
    public void setColor(int c) { color = c; }
    public void setTextSize(float s) { size = s; }
    public void setLetterSpacing(float s) { spacing = s; }
    Font font() { return face.font.deriveFont(size); }
    public float measureText(String s) { return (float) font().getStringBounds(s, FRC).getWidth(); }
    public void getFontMetrics(FontMetrics m) { m.ascent = -size * 0.93f; m.descent = size * 0.25f; }
}
