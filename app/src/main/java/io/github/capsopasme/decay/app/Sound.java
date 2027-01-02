package io.github.capsopasme.decay.app;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Process;
import android.util.Log;

import io.github.capsopasme.decay.game.Tune;

/** 把 {@link Tune} 合成的声音送出去。单独一条线程，切到后台就停；低功耗常规缓冲 + 小核友好优先级 */
final class Sound {
    private static final int CHUNK = 1024;
    private final Tune tune;
    private Thread thread;
    private volatile boolean run;

    Sound(Tune tune) {
        this.tune = tune;
    }

    synchronized void start() {
        if (run) return;
        run = true;
        thread = new Thread(this::loop, "SkimSound");
        thread.start();
    }

    synchronized void stop() {
        run = false;
        thread = null;
    }

    private void loop() {
        Thread self = Thread.currentThread();
        tune.build();
        // 使用默认优先级避免被调度器强行绑在 2.59GHz 大/中核上，让高能效小核轻松胜任
        Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT);
        AudioTrack track = null;
        try {
            int least = AudioTrack.getMinBufferSize(Tune.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(Tune.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).build())
                    .setBufferSizeInBytes(Math.max(least, CHUNK * 4 * 4))
                    .build();
            float[] buf = new float[CHUNK * 2];
            track.play();
            while (run && thread == self) {
                if (tune.silent()) {
                    try {
                        Thread.sleep(48);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                    tune.advanceSilent(CHUNK);
                    continue;
                }
                tune.render(buf, CHUNK);
                if (track.write(buf, 0, buf.length, AudioTrack.WRITE_BLOCKING) < 0) break;
            }
        } catch (RuntimeException e) {
            Log.w("Decay", "没有声音", e); // 声音出不来不耽误玩
        } finally {
            if (track != null) {
                try {
                    track.pause();
                    track.flush();
                } catch (IllegalStateException ignored) {
                    // 本来就没起来
                }
                track.release();
            }
        }
    }
}
