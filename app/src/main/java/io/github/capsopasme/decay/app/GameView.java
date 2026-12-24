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
    private int pointer = -1;

    GameView(Context c) {
        super(c);
        vibrator = c.getSystemService(VibratorManager.class).getDefaultVibrator();
        game = new Game(this::haptic, System.nanoTime(), new Assets(n -> CanvasGfx.load(c.getAssets(), n)));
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
        game.up();
        pointer = -1;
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
        gfx.begin(canvas);
        game.render(gfx);
        canvas.restore();
        if (!drawn) {
            drawn = true;
            Log.i(TAG, "首帧已绘制 " + getWidth() + "x" + getHeight() + " hw=" + canvas.isHardwareAccelerated());
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked(), i = e.getActionIndex();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                requestUnbufferedDispatch(e);
                pointer = e.getPointerId(i);
                game.down(e.getX(i) / scale, e.getY(i) / scale);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                // 第二根手指接手（按住御风时另一指下滑出招）
                game.up();
                pointer = e.getPointerId(i);
                game.down(e.getX(i) / scale, e.getY(i) / scale);
                break;
            case MotionEvent.ACTION_MOVE: {
                int p = e.findPointerIndex(pointer);
                if (p >= 0) game.move(e.getX(p) / scale, e.getY(p) / scale);
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL:
                if (e.getPointerId(i) == pointer) {
                    game.up();
                    pointer = -1;
                }
                break;
            default:
                return false;
        }
        return true;
    }
}
