import io.github.capsopasme.decay.game.Assets;
import io.github.capsopasme.decay.game.Game;
import io.github.capsopasme.decay.game.Tex;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 无界面地跑游戏并录帧。
 * 用法: java -cp out Preview 资源目录 输出.bin 时长秒 帧率 [脚本]
 * 脚本形如 "1.0:jump,1.3:jump,2.2:down"（默认走自动演示）。只录 RECORD_FROM 秒之后的帧。
 */
public final class Preview {
    static Tex load(File dir, String name) {
        try {
            byte[] b = Files.readAllBytes(new File(dir, name + ".webp").toPath());
            // VP8L 头：签名 0x2f 之后 14 位宽-1、14 位高-1
            if (b[12] != 'V' || b[15] != 'L') throw new IOException("需要无损 webp: " + name);
            int v = (b[21] & 255) | (b[22] & 255) << 8 | (b[23] & 255) << 16 | (b[24] & 255) << 24;
            return new Tex(name, (v & 0x3FFF) + 1, ((v >> 14) & 0x3FFF) + 1);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void main(String[] args) throws IOException {
        File dir = new File(args[0]);
        float seconds = Float.parseFloat(args[2]);
        float fps = Float.parseFloat(args[3]);
        List<float[]> script = new ArrayList<>();
        if (args.length > 4 && !args[4].isEmpty()) {
            String names = "jump,down,dash,hold,release,atk,hat,ghost,lotus,ult,";
            for (String step : args[4].split(",")) {
                String[] p = step.split(":");
                script.add(new float[]{Float.parseFloat(p[0]), List.of(names.split(",")).indexOf(p[1])});
            }
        }
        float from = Float.parseFloat(System.getProperty("from", "0"));
        Game game = new Game(strength -> {
        }, Long.getLong("seed", 4), new Assets(n -> load(dir, n)));
        game.resize(1600, 0, 0);
        if (!script.isEmpty()) {
            game.setAuto(false);
        }
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[1]), 1 << 20))) {
            RecordGfx g = new RecordGfx(out);
            int frames = Math.round(seconds * fps), next = 0;
            for (int f = 0; f < frames; f++) {
                float t = f / fps;
                while (next < script.size() && t >= script.get(next)[0]) game.press((int) script.get(next++)[1]);
                game.update(1 / fps);
                if (t >= from) {
                    game.render(g);
                    g.frame();
                }
            }
        }
    }
}
