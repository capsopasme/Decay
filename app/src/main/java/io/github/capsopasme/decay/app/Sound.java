package io.github.capsopasme.decay.app;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Process;
import android.util.Log;

import io.github.capsopasme.decay.game.Tune;

/** 把 {@link Tune} 合成的声音送出去。单独一条线程，切到后台就停 */
final class Sound {
    private static final int CHUNK = 192;
    private final Tune tune;
    private Thread thread;
    private volatile boolean run;

    Sound(Tune tune) {
        this.tune = tune;
    }

    synchronized void start() {
        if (run) return;
        run = true;
        thread = new Thread(this::loop, "LifeSound");
        thread.start();
    }

    synchronized void stop() {
        run = false;
        thread = null;
    }

    private void loop() {
        Thread self = Thread.currentThread();
        tune.build();
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
        AudioTrack track = null;
        try {
            int least = AudioTrack.getMinBufferSize(Tune.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(Tune.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).build())
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    .setBufferSizeInBytes(Math.max(least, CHUNK * 8 * 4))
                    .build();
            float[] buf = new float[CHUNK * 2];
            track.play();
            while (run && thread == self) {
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
