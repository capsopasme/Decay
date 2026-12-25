package io.github.capsopasme.decay.app;

import android.content.Context;
import android.graphics.Canvas;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;
import android.view.Choreographer;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import io.github.capsopasme.decay.game.Assets;
import io.github.capsopasme.decay.game.Game;

/** 画面与触控。逻辑画面高固定 720，宽随屏幕比例。 */
final class GameView extends View implements Choreographer.FrameCallback {
    private static final String TAG = "Decay";

    private final CanvasGfx gfx = new CanvasGfx();
    private final Game game;
    private final Vibrator vibrator;
    private boolean running, drawn;
    private long last;
    private float scale = 1;

    GameView(Context c) {
        super(c);
        vibrator = c.getSystemService(VibratorManager.class).getDefaultVibrator();
        game = new Game(this::haptic, System.nanoTime(), new Assets(n -> CanvasGfx.load(c.getAssets(), n)));
    }

    /**
     * 从地图某处、或者直接从「晦」的某一段开始，模拟器上测试用。
     * 例：adb shell am start -n …/.app.MainActivity --es at 30500,2100 --es duel 2,6，或者 --es abyss 1,5 直接进领域
     */
    void begin(String at, String duel, String abyss) {
        try {
            if (at != null) {
                String[] p = at.split(",");
                game.start(Float.parseFloat(p[0]), Float.parseFloat(p[1]));
            }
            if (abyss != null) {
                String[] p = abyss.split(",");
                game.fall(Integer.parseInt(p[0]), Integer.parseInt(p[1]));
            }
            if (duel != null) {
                String[] p = duel.split(",");
                game.duel(Integer.parseInt(p[0]), Integer.parseInt(p[1]));
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "起始位置看不懂，照常开始 at=" + at + " duel=" + duel);
        }
    }

    private void haptic(int strength) {
        if (!vibrator.hasVibrator()) return;
        int effect = strength >= 3 ? VibrationEffect.EFFECT_HEAVY_CLICK
                : strength == 2 ? VibrationEffect.EFFECT_CLICK : VibrationEffect.EFFECT_TICK;
        vibrator.vibrate(VibrationEffect.createPredefined(effect));
    }

    void start() {
        if (running) return;
        running = true;
        last = 0;
        Choreographer.getInstance().postFrameCallback(this);
    }

    void stop() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
        game.cancel();
    }

    @Override
    public void doFrame(long nanos) {
        if (!running) return;
        if (last != 0) game.update((nanos - last) * 1e-9f);
        last = nanos;
        invalidate();
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        resize();
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        resize();
        return super.onApplyWindowInsets(insets);
    }

    private void resize() {
        if (getWidth() == 0 || getHeight() == 0) return;
        scale = getHeight() / 720f;
        WindowInsets insets = getRootWindowInsets();
        DisplayCutout cut = insets == null ? null : insets.getDisplayCutout();
        game.resize(getWidth() / scale, cut == null ? 0 : cut.getSafeInsetLeft() / scale,
                cut == null ? 0 : cut.getSafeInsetRight() / scale);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.save();
        canvas.scale(scale, scale);
        gfx.begin(canvas, scale, getWidth(), getHeight());
        game.render(gfx);
        canvas.restore();
        if (!drawn) {
            drawn = true;
            Log.i(TAG, "首帧已绘制 " + getWidth() + "x" + getHeight() + " hw=" + canvas.isHardwareAccelerated());
        }
    }

    /** 每根手指独立上报：按住御风的同时可以点技能键 */
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                requestUnbufferedDispatch(e);
                game.down(e.getPointerId(i), e.getX(i) / scale, e.getY(i) / scale);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                game.down(e.getPointerId(i), e.getX(i) / scale, e.getY(i) / scale);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int p = 0; p < e.getPointerCount(); p++) {
                    game.move(e.getPointerId(p), e.getX(p) / scale, e.getY(p) / scale);
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                game.up(e.getPointerId(i));
                break;
            case MotionEvent.ACTION_CANCEL:
                game.cancel();
                break;
            default:
                return false;
        }
        return true;
    }
}
