package android.graphics;
import java.awt.Font;
public final class Typeface {
    public static final int NORMAL = 0, BOLD = 1;
    public static final Typeface SERIF = new Typeface("Noto Serif CJK SC", 0), SANS_SERIF = new Typeface("Noto Sans CJK SC", 0);
    final Font font;
    Typeface(String n, int s) { font = new Font(n, s == 1 ? Font.BOLD : Font.PLAIN, 12); }
    Typeface(Font f) { font = f; }
    public static Typeface create(Typeface t, int s) { return new Typeface(t.font.deriveFont(s == 1 ? Font.BOLD : Font.PLAIN)); }
    public static Typeface create(Typeface t, int weight, boolean italic) { return new Typeface(t.font.deriveFont(weight >= 600 ? Font.BOLD : Font.PLAIN)); }
}
