package io.github.capsopasme.decay.game;

import java.io.*;
import java.nio.*;

/** 把某处天地的配乐录成 wav，顺带报响度：Listen 输出.wav 第几处 秒数 热度 [在第几秒放哪个音效 参数]… */
public final class Listen {
    public static void main(String[] a) throws IOException {
        int place = Integer.parseInt(a[1]), frames = (int) (Float.parseFloat(a[2]) * Tune.RATE);
        float heat = Float.parseFloat(a[3]);
        Tune t = new Tune();
        long t0 = System.nanoTime();
        t.build();
        System.out.printf("合成音色 %.0f 毫秒%n", (System.nanoTime() - t0) / 1e6);
        float[] out = new float[frames * 2], buf = new float[512];
        t.pump(1, place, heat, 0, false, false);
        int at = 3;
        long spent = 0;
        for (int f = 0; f + 256 <= frames; f += 256) {
            while (at + 2 < a.length + 0 && at + 3 <= a.length - 1 && f >= Float.parseFloat(a[at + 1]) * Tune.RATE) {
                t.play(Integer.parseInt(a[at + 2]), Integer.parseInt(a[at + 3]));
                at += 3;
            }
            long q = System.nanoTime();
            t.render(buf, 256);
            spent += System.nanoTime() - q;
            System.arraycopy(buf, 0, out, f * 2, 512);
        }
        ByteBuffer b = ByteBuffer.allocate(44 + frames * 4).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + frames * 4).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 2).putInt(Tune.RATE).putInt(Tune.RATE * 4).putShort((short) 4).putShort((short) 16).put("data".getBytes()).putInt(frames * 4);
        double sum = 0;
        float peak = 0;
        for (float v : out) {
            sum += v * v;
            peak = Math.max(peak, Math.abs(v));
            b.putShort((short) (Math.max(-1, Math.min(1, v)) * 32767));
        }
        try (FileOutputStream o = new FileOutputStream(a[0])) {
            o.write(b.array());
        }
        System.out.printf("%s：响度 %.1f dB，峰值 %.2f，每秒声音花 %.1f 毫秒%n", Biome.NAMES[place], 10 * Math.log10(sum / out.length), peak, spent / 1e6 / (frames / (double) Tune.RATE));
    }
}
