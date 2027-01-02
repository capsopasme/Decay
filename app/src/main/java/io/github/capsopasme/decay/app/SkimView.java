package io.github.capsopasme.decay.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES30;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;
import android.view.Choreographer;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.WindowInsets;

import java.util.function.IntConsumer;

import io.github.capsopasme.decay.game.Assets;
import io.github.capsopasme.decay.game.Paints;
import io.github.capsopasme.decay.game.Shaders;
import io.github.capsopasme.decay.game.Skim;
import io.github.capsopasme.decay.game.Tex;

/**
 * 专用 OpenGL ES 3.0 渲染线程 SurfaceView：
 * 彻底绕过 HWUI / Skia OpenGL / RenderThread / hwuiTask 管道开销。
 * 逻辑画面高固定 720，宽随屏幕比例。
 */
final class SkimView extends SurfaceView implements SurfaceHolder.Callback, Choreographer.FrameCallback {
    private static final String TAG = "Decay";

    private final GlGfx gfx;
    private final Skim game;
    private final Sound sound;
    private final Vibrator vibrator;
    private boolean perfLog;

    // 独立 GL + 逻辑线程（DISPLAY 优先级，确保 120Hz 调度稳定）
    private HandlerThread glThread;
    private Handler glHandler;
    private Choreographer glChoreographer;

    private EGLDisplay eglDisplay = EGL14.EGL_NO_DISPLAY;
    private EGLContext eglContext = EGL14.EGL_NO_CONTEXT;
    private EGLSurface eglSurface = EGL14.EGL_NO_SURFACE;
    private Surface curSurface;

    private volatile boolean resumed, drawn;
    private boolean surfaceReady, frameScheduled, pauseDrawn;
    private int viewW, viewH;
    private int playFps = 90, curFps = -1;
    private volatile float scale = 1;
    private float safeLeft, safeRight;
    private long lastNanos, lastRenderNanos, prevCallbackNanos, vsyncIntervalNs = 11_111_111L;
    private long fpsWindowStart;
    private int fpsWindowFrames;
    private Runnable onExit;
    private IntConsumer onFpsChanged;

    // 性能统计 (--ez perf true)
    private long statStartNanos, statUpdateNs, statRenderNs, statSwapNs;
    private int statFrames, statDrawsSum, statHitsSum, statMissSum;

    // 无分配触摸事件环形队列
    private static final int Q_SIZE = 128;
    private static final int EV_DOWN = 1, EV_MOVE = 2, EV_UP = 3, EV_CANCEL = 4;
    private final Object qLock = new Object();
    private final int[] qType = new int[Q_SIZE];
    private final int[] qId = new int[Q_SIZE];
    private final float[] qX = new float[Q_SIZE];
    private final float[] qY = new float[Q_SIZE];
    private int qHead, qTail;

    SkimView(Context c) {
        super(c);
        gfx = new GlGfx(c.getAssets());
        vibrator = c.getSystemService(VibratorManager.class).getDefaultVibrator();
        SharedPreferences saved = c.getSharedPreferences("skim", Context.MODE_PRIVATE);
        int mix = saved.getInt("seed_mix", 0) + 1;
        saved.edit().putInt("seed_mix", mix).apply();
        long seed = System.nanoTime() ^ (System.currentTimeMillis() << 20) ^ (mix * 0x9E3779B97F4A7C15L);
        game = new Skim(new Skim.Platform() {
            @Override
            public void haptic(int strength) {
                SkimView.this.haptic(strength);
            }

            @Override
            public int load(String key) {
                return saved.getInt(key, 0);
            }

            @Override
            public void save(String key, int value) {
                saved.edit().putInt(key, value).apply();
            }

            @Override
            public void exit() {
                if (onExit != null) post(onExit);
            }

            @Override
            public void onFpsChanged(int fps) {
                playFps = fps;
                if (onFpsChanged != null) post(() -> onFpsChanged.accept(fps));
                applyFrameRate(fps);
            }
        }, seed, new Assets(n -> GlGfx.loadCpu(c.getAssets(), n), true), new Assets.Loader() {
            @Override
            public Tex load(String name) {
                return GlGfx.loadCpu(c.getAssets(), name);
            }

            @Override
            public void free(Tex t) {
                GlGfx.free(t);
            }
        });
        sound = new Sound(game.tune);
        playFps = game.savedFps();
        getHolder().addCallback(this);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    void setCallbacks(Runnable exit, IntConsumer fpsChanged) {
        onExit = exit;
        onFpsChanged = fpsChanged;
    }

    /** 测试用：从第几秒的难度开始、待在哪处、只排哪种路、叫什么出来；机器人跑；可选目标帧率 (60/90/120) */
    void begin(int at, int place, int only, String event, boolean perf, int fps) {
        perfLog = perf;
        if (fps == 60 || fps == 90 || fps == 120) {
            playFps = fps;
            game.overrideFps(fps); // 仅本次启动覆盖，不污染用户已存设置
        } else {
            playFps = game.savedFps();
        }
        if (at < 0) return;
        game.begin(at, place, only, true);
        game.summon(event);
    }

    int playFps() {
        return playFps;
    }

    private void applyFrameRate(int fps) {
        if (fps <= 0 || fps == curFps || curSurface == null) return;
        curFps = fps;
        if (Build.VERSION.SDK_INT >= 31) {
            curSurface.setFrameRate((float) fps, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE, Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS);
        }
        post(() -> {
            if (Build.VERSION.SDK_INT >= 35) setRequestedFrameRate((float) fps);
        });
    }

    /** 返回键：玩着就先停下；在标题上才真的退出 */
    void back(Runnable quit) {
        if (glHandler == null) {
            quit.run();
            return;
        }
        glHandler.post(() -> {
            pauseDrawn = false;
            if (!game.back()) post(quit);
            else scheduleFrame();
        });
    }

    private void haptic(int strength) {
        if (!vibrator.hasVibrator()) return;
        int effect = strength >= 3 ? VibrationEffect.EFFECT_HEAVY_CLICK
                : strength == 2 ? VibrationEffect.EFFECT_CLICK : VibrationEffect.EFFECT_TICK;
        vibrator.vibrate(VibrationEffect.createPredefined(effect));
    }

    private void ensureThread() {
        if (glThread != null) return;
        glThread = new HandlerThread("SkimGL", Process.THREAD_PRIORITY_MORE_FAVORABLE);
        glThread.start();
        glHandler = new Handler(glThread.getLooper());
        glHandler.post(() -> glChoreographer = Choreographer.getInstance());
    }

    void start() {
        ensureThread();
        resumed = true;
        sound.start();
        glHandler.post(() -> {
            if (surfaceReady && resumed) scheduleFrame();
        });
    }

    void stop() {
        resumed = false;
        sound.stop();
        if (glHandler != null) {
            glHandler.post(() -> {
                if (frameScheduled && glChoreographer != null) {
                    glChoreographer.removeFrameCallback(this);
                    frameScheduled = false;
                }
                lastNanos = 0;
                prevCallbackNanos = 0;
                synchronized (qLock) {
                    qHead = qTail = 0;
                }
                game.sleep();
            });
        }
    }

    void release() {
        stop();
        if (glThread != null) {
            glHandler.post(this::destroyEgl);
            glThread.quitSafely();
            try {
                glThread.join(1000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            glThread = null;
            glHandler = null;
        }
    }

    private void scheduleFrame() {
        if (frameScheduled || glChoreographer == null || !surfaceReady || !resumed) return;
        frameScheduled = true;
        glChoreographer.postFrameCallback(this);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        ensureThread();
        Surface s = holder.getSurface();
        glHandler.post(() -> initEgl(s));
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        ensureThread();
        updateCutoutAndResize(width, height);
        glHandler.post(() -> {
            viewW = width;
            viewH = height;
            scale = height / 720f;
            game.resize(width / scale, safeLeft / scale, safeRight / scale);
            surfaceReady = eglSurface != EGL14.EGL_NO_SURFACE;
            if (surfaceReady && resumed) scheduleFrame();
        });
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        if (glHandler == null) return;
        final Object done = new Object();
        final boolean[] finished = {false};
        glHandler.post(() -> {
            if (frameScheduled && glChoreographer != null) {
                glChoreographer.removeFrameCallback(this);
                frameScheduled = false;
            }
            surfaceReady = false;
            lastNanos = 0;
            destroyEgl();
            synchronized (done) {
                finished[0] = true;
                done.notifyAll();
            }
        });
        synchronized (done) {
            while (!finished[0]) {
                try {
                    done.wait(1000);
                    break;
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        if (getWidth() > 0 && getHeight() > 0) updateCutoutAndResize(getWidth(), getHeight());
        return super.onApplyWindowInsets(insets);
    }

    private void updateCutoutAndResize(int w, int h) {
        if (w <= 0 || h <= 0) return;
        WindowInsets insets = getRootWindowInsets();
        DisplayCutout cut = insets == null ? null : insets.getDisplayCutout();
        float sl = cut == null ? 0 : cut.getSafeInsetLeft();
        float sr = cut == null ? 0 : cut.getSafeInsetRight();
        safeLeft = sl;
        safeRight = sr;
        if (glHandler != null) {
            glHandler.post(() -> {
                float s = h / 720f;
                game.resize(w / s, sl / s, sr / s);
            });
        }
    }

    private void initEgl(Surface surface) {
        destroyEgl();
        curSurface = surface;
        curFps = -1;
        applyFrameRate(game.wantFps(playFps) > 0 ? game.wantFps(playFps) : playFps);
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] ver = new int[2];
        EGL14.eglInitialize(eglDisplay, ver, 0, ver, 1);

        // 0x MSAA 窗口缓冲：414 PPI 下贴图 Mipmap 与解析 SDF 边缘已极细腻，省去 41.5MB 显存与逐帧 Resolve 功耗
        EGLConfig[] cfgs = new EGLConfig[1];
        int[] nCfg = new int[1];
        int[] cfgAttr = {
                EGL14.EGL_RENDERABLE_TYPE, 0x0040, // EGL_OPENGL_ES3_BIT
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 0,
                EGL14.EGL_DEPTH_SIZE, 0,
                EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_SAMPLE_BUFFERS, 0,
                EGL14.EGL_SAMPLES, 0,
                EGL14.EGL_NONE
        };
        if (!EGL14.eglChooseConfig(eglDisplay, cfgAttr, 0, cfgs, 0, 1, nCfg, 0) || nCfg[0] <= 0) {
            throw new RuntimeException("No suitable EGL ES3 config");
        }
        int[] ctxAttr = {EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE};
        eglContext = EGL14.eglCreateContext(eglDisplay, cfgs[0], EGL14.EGL_NO_CONTEXT, ctxAttr, 0);
        int[] surfAttr = {EGL14.EGL_NONE};
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, cfgs[0], surface, surfAttr, 0);
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            throw new RuntimeException("eglMakeCurrent failed: 0x" + Integer.toHexString(EGL14.eglGetError()));
        }
        EGL14.eglSwapInterval(eglDisplay, 1);
        gfx.initGl();
        gfx.warm(Shaders.SMOKE, Shaders.CLOTH, Shaders.SOUL, Shaders.ARC, Shaders.TRAIL, Paints.RELIEF, Paints.HEAVEN, Paints.MIRROR, Paints.VEIL, Paints.SILK, Paints.FORM, Paints.LIMB, Paints.SLASH,
                Paints.GRADE, Paints.BEAM, Paints.GLASS);
        surfaceReady = true;
        if (resumed) scheduleFrame();
    }

    private void destroyEgl() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                gfx.onContextLost();
            }
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface);
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext);
            EGL14.eglTerminate(eglDisplay);
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY;
        eglContext = EGL14.EGL_NO_CONTEXT;
        eglSurface = EGL14.EGL_NO_SURFACE;
        curSurface = null;
        surfaceReady = false;
    }

    @Override
    public void doFrame(long nanos) {
        frameScheduled = false;
        if (!resumed || !surfaceReady || eglSurface == EGL14.EGL_NO_SURFACE || viewW <= 0 || viewH <= 0) return;

        drainTouch();

        if (prevCallbackNanos != 0) {
            long iv = nanos - prevCallbackNanos;
            if (iv > 4_000_000L && iv < 35_000_000L) {
                vsyncIntervalNs = (vsyncIntervalNs * 3 + iv) >> 2;
            }
        }
        prevCallbackNanos = nanos;

        int wantFps = game.wantFps(playFps);
        boolean isPaused = wantFps == 0;
        if (isPaused && pauseDrawn) {
            lastNanos = 0;
            return;
        }
        if (!isPaused) {
            pauseDrawn = false;
            applyFrameRate(wantFps);
            // 仅在真实 VSync > 100Hz 时对 60fps 目标做 2:1 跳帧，修复 90Hz 面板被误跳成 45fps 的问题
            if (wantFps <= 60 && vsyncIntervalNs < 10_000_000L && lastRenderNanos != 0 && (nanos - lastRenderNanos) < 13_500_000L) {
                scheduleFrame();
                return;
            }
            lastRenderNanos = nanos;
        } else {
            // 暂停时不切换屏幕刷新率模式（避免 OLED Gamma 闪屏），绘制 1 帧后停止调度，CPU/GPU 功耗直降归零
            lastRenderNanos = 0;
        }

        long t0 = System.nanoTime();
        if (lastNanos != 0 && !isPaused) game.update((nanos - lastNanos) * 1e-9f);
        lastNanos = isPaused ? 0 : nanos;
        long t1 = System.nanoTime();

        gfx.beginFrame(viewW, viewH, scale);
        game.render(gfx);
        gfx.endFrame();
        long t2 = System.nanoTime();

        EGL14.eglSwapBuffers(eglDisplay, eglSurface);
        long t3 = System.nanoTime();

        if (isPaused) {
            pauseDrawn = true;
            return; // 暂停画面绘制完 1 帧后彻底停止重绘，CPU/GPU 功耗直降归零，触摸时立即唤醒
        }

        if (fpsWindowStart == 0) fpsWindowStart = t3;
        fpsWindowFrames++;
        long fpsElapsed = t3 - fpsWindowStart;
        if (fpsElapsed >= 500_000_000L) {
            game.reportFps(fpsWindowFrames * 1e9f / fpsElapsed);
            fpsWindowStart = t3;
            fpsWindowFrames = 0;
        }

        if (!drawn) {
            drawn = true;
            int err = GLES30.glGetError();
            Log.i(TAG, "首帧已绘制 " + viewW + "x" + viewH + " hw=true" + (err != 0 ? " glErr=0x" + Integer.toHexString(err) : ""));
        }

        if (perfLog) {
            if (statStartNanos == 0) statStartNanos = t3;
            statFrames++;
            statUpdateNs += (t1 - t0);
            statRenderNs += (t2 - t1);
            statSwapNs += (t3 - t2);
            statDrawsSum += gfx.statDraws;
            statHitsSum += gfx.statRockHits;
            statMissSum += gfx.statRockMisses;
            long elapsed = t3 - statStartNanos;
            if (elapsed >= 2_000_000_000L) {
                float fps = statFrames * 1e9f / elapsed;
                float uMs = statUpdateNs / (statFrames * 1e6f);
                float rMs = statRenderNs / (statFrames * 1e6f);
                float sMs = statSwapNs / (statFrames * 1e6f);
                int avgDraws = statDrawsSum / statFrames;
                Log.i(TAG, String.format("PERF fps=%.1f upd=%.2fms rnd=%.2fms swap=%.2fms draws=%d rockHit=%d rockMiss=%d",
                        fps, uMs, rMs, sMs, avgDraws, statHitsSum, statMissSum));
                statStartNanos = t3;
                statFrames = statDrawsSum = statHitsSum = statMissSum = 0;
                statUpdateNs = statRenderNs = statSwapNs = 0;
            }
        }

        scheduleFrame();
    }

    private void enqueue(int type, int id, float x, float y) {
        synchronized (qLock) {
            int next = (qTail + 1) & (Q_SIZE - 1);
            if (next == qHead) return;
            qType[qTail] = type;
            qId[qTail] = id;
            qX[qTail] = x;
            qY[qTail] = y;
            qTail = next;
        }
        if (pauseDrawn && glHandler != null) {
            glHandler.post(() -> {
                pauseDrawn = false;
                scheduleFrame();
            });
        }
    }

    private void drainTouch() {
        synchronized (qLock) {
            while (qHead != qTail) {
                int type = qType[qHead];
                int id = qId[qHead];
                float x = qX[qHead];
                float y = qY[qHead];
                qHead = (qHead + 1) & (Q_SIZE - 1);
                switch (type) {
                    case EV_DOWN:
                        game.down(id, x, y);
                        break;
                    case EV_MOVE:
                        game.move(id, x, y);
                        break;
                    case EV_UP:
                        game.up(id);
                        break;
                    case EV_CANCEL:
                        game.cancel();
                        break;
                    default:
                        break;
                }
            }
        }
    }

    /** 每根手指独立上报：按住御风的同时可以点技能键 */
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float s = scale > 0 ? scale : 1;
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                requestUnbufferedDispatch(e);
                enqueue(EV_DOWN, e.getPointerId(i), e.getX(i) / s, e.getY(i) / s);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                enqueue(EV_DOWN, e.getPointerId(i), e.getX(i) / s, e.getY(i) / s);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int p = 0; p < e.getPointerCount(); p++) {
                    enqueue(EV_MOVE, e.getPointerId(p), e.getX(p) / s, e.getY(p) / s);
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                enqueue(EV_UP, e.getPointerId(i), 0, 0);
                break;
            case MotionEvent.ACTION_CANCEL:
                enqueue(EV_CANCEL, 0, 0, 0);
                break;
            default:
                return false;
        }
        return true;
    }
}
