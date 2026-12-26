import io.github.capsopasme.decay.game.Assets;
import io.github.capsopasme.decay.game.Life;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * 《百岁》出画面：机器人（或脚本）跑着，录成指令流交给 render.py。
 * 用法: java -cp out LifePreview 资源目录 输出.bin 时长秒 帧率 [脚本]
 * 属性: age 从几岁开始, only 只排哪一种路, region 待在哪处地界, from 从第几秒开始录, seed, bot(默认 true), title 停在标题
 * 脚本: "1.0:jump,1.4:strike,2:down,3:night,3:loong,4:gift5,5:foe213"
 */
public final class LifePreview {
    public static void main(String[] a) throws IOException {
        File dir = new File(a[0]);
        float seconds = Float.parseFloat(a[2]), fps = Float.parseFloat(a[3]), from = Float.parseFloat(System.getProperty("from", "0"));
        String[] script = a.length > 4 && !a[4].isEmpty() ? a[4].split(",") : new String[0];
        int best = Integer.getInteger("best", 0);
        Life life = new Life(new Life.Platform() {
            public void haptic(int strength) {
            }

            public int load(String key) {
                return key.equals("best") ? best : key.equals("last") ? best * 2 / 3 : 0;
            }

            public void save(String key, int value) {
            }
        }, Long.getLong("seed", 4), new Assets(n -> Preview.load(dir, n), true));
        life.resize(1600, 0, 0);
        life.dwell(Integer.getInteger("region", -1));
        boolean bot = !"false".equals(System.getProperty("bot"));
        if (System.getProperty("title") == null) {
            if (System.getProperty("fresh") != null) {
                life.start();
                life.autopilot(bot);
            } else life.begin(Integer.getInteger("age", 0), Integer.getInteger("only", -1), bot);
        }
        String wav = System.getProperty("wav"); // 顺带把声音也录下来
        if (wav != null) life.tune.build();
        float[] pcm = new float[(int) Math.ceil(48000 / fps) * 2];
        java.io.ByteArrayOutputStream sound = new java.io.ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(a[1]), 1 << 20))) {
            RecordGfx g = new RecordGfx(out);
            int frames = Math.round(seconds * fps), next = 0;
            for (int f = 0; f < frames; f++) {
                float t = f / fps;
                while (next < script.length && t >= Float.parseFloat(script[next].split(":")[0])) act(life, script[next++].split(":")[1]);
                int sub = Math.max(1, Math.round(120 / fps));
                for (int k = 0; k < sub; k++) life.update(1 / fps / sub);
                if (wav != null) {
                    int n = Math.round((f + 1) * 48000 / fps) - Math.round(f * 48000 / fps);
                    life.tune.render(pcm, n);
                    if (t >= from) for (int k = 0; k < n * 2; k++) {
                        int v = Math.round(Math.max(-1, Math.min(1, pcm[k])) * 32767);
                        sound.write(v);
                        sound.write(v >> 8);
                    }
                }
                if (t >= from) {
                    life.render(g);
                    g.frame();
                }
            }
        }
        if (wav != null) {
            javax.sound.sampled.AudioFormat form = new javax.sound.sampled.AudioFormat(48000, 16, 2, true, false);
            byte[] all = sound.toByteArray();
            javax.sound.sampled.AudioSystem.write(new javax.sound.sampled.AudioInputStream(new java.io.ByteArrayInputStream(all), form, all.length / 4),
                    javax.sound.sampled.AudioFileFormat.Type.WAVE, new File(wav));
        }
    }

    private static void act(Life l, String s) {
        if (s.equals("night")) l.darken();
        else if (s.equals("loong")) l.summon();
        else if (s.startsWith("gift")) l.grant(Integer.parseInt(s.substring(4)));
        else if (s.startsWith("foe")) l.challenge(Integer.parseInt(s.substring(3)));
        else if (s.equals("die")) l.doom();
        else {
            boolean left = s.equals("jump");
            l.down(7, left ? 200 : 1300, 400);
            if (s.equals("down")) l.move(7, 1300, 460);
            if (s.equals("hold")) return;
            l.up(7);
        }
    }
}
