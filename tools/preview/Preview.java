import io.github.capsopasme.decay.game.Assets;
import io.github.capsopasme.decay.game.Game;
import io.github.capsopasme.decay.game.Poses;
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
            if (b[15] == 'X') { // 有损带透明：扩展头里 24 位的宽-1、高-1
                return new Tex(name, 1 + ((b[24] & 255) | (b[25] & 255) << 8 | (b[26] & 255) << 16),
                        1 + ((b[27] & 255) | (b[28] & 255) << 8 | (b[29] & 255) << 16));
            }
            // VP8L 头：签名 0x2f 之后 14 位宽-1、14 位高-1
            if (b[12] != 'V' || b[15] != 'L') throw new IOException("看不懂的 webp: " + name);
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
            String names = "jump,down,dash,hold,release,atk,hat,ghost,lotus,ult,left,right,stop,walkl,walkr,map,guard,unguard,back,";
            for (String step : args[4].split(",")) {
                String[] p = step.split(":");
                script.add(new float[]{Float.parseFloat(p[0]), List.of(names.split(",")).indexOf(p[1])});
            }
        }
        String poses = System.getProperty("poses"); // 例：-Dposes=run,flip 每组一帧姿势放大表
        if (poses != null) {
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[1]), 1 << 20))) {
                RecordGfx g = new RecordGfx(out);
                Assets as = new Assets(n -> load(dir, n));
                for (String set : poses.split(",")) {
                    Poses.sheet(g, as, set, Boolean.getBoolean("cape"));
                    g.frame();
                }
            }
            return;
        }
        String chart = System.getProperty("chart"); // 例：-Dchart=0,200,0.25;7000,0,0.3 每组一帧，只看地形
        if (chart != null) {
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[1]), 1 << 20))) {
                RecordGfx g = new RecordGfx(out);
                Assets as = new Assets(n -> load(dir, n));
                for (String set : chart.split(";")) {
                    String[] p = set.split(",");
                    Poses.chart(g, as, Float.parseFloat(p[0]), Float.parseFloat(p[1]), Float.parseFloat(p[2]));
                    g.frame();
                }
            }
            return;
        }
        float from = Float.parseFloat(System.getProperty("from", "0"));
        Game game = new Game(strength -> {
        }, Long.getLong("seed", 4), new Assets(n -> load(dir, n)));
        game.resize(1600, 0, 0);
        if (!script.isEmpty()) {
            game.setAuto(false);
        }
        String at = System.getProperty("at", ""); // 例：-Dat=7000,0 从地图上这一处开始
        if (!at.isEmpty()) game.start(Float.parseFloat(at.split(",")[0]), Float.parseFloat(at.split(",")[1]));
        String duel = System.getProperty("duel", ""); // 例：-Dduel=1,4 直接和「晦」打第二段、先看合抱；第二个数给 -1 由它自己挑，0 站着不动
        String abyss = System.getProperty("abyss", ""); // 例：-Dabyss=0,1 直接进领域和「朔」打
        if (!abyss.isEmpty()) game.fall(Integer.parseInt(abyss.split(",")[0]), Integer.parseInt(abyss.split(",")[1]));
        if (!duel.isEmpty()) game.duel(Integer.parseInt(duel.split(",")[0]), Integer.parseInt(duel.split(",")[1]));
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[1]), 1 << 20))) {
            RecordGfx g = new RecordGfx(out);
            int frames = Math.round(seconds * fps), next = 0;
            for (int f = 0; f < frames; f++) {
                float t = f / fps;
                while (next < script.size() && t >= script.get(next)[0]) game.press((int) script.get(next++)[1]);
                int sub = Math.max(1, Math.round(120 / fps)); // 帧率再低也按 120Hz 走逻辑，时间才对得上
                for (int k = 0; k < sub; k++) game.update(1 / fps / sub);
                if (t >= from) {
                    game.render(g);
                    g.frame();
                }
            }
        }
    }
}
