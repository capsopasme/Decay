package android.content.res;
import java.io.*;
/** 桌面替身：webp 事先转成同名 png */
public final class AssetManager {
    private final File root;
    public AssetManager(File root) { this.root = root; }
    public InputStream open(String name) throws IOException {
        return new BufferedInputStream(new FileInputStream(new File(root, name.replaceFirst("^art/", "").replace(".webp", ".png"))));
    }
}
