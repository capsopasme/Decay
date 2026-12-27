package io.github.capsopasme.decay.app;

import android.app.Activity;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Display;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.window.OnBackInvokedDispatcher;

/** 《掠影》的入口 */
public final class SkimActivity extends Activity {
    private SkimView view;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // 画面铺到挖孔和系统栏底下；安卓 15 起是默认行为，13、14 要自己说
        getWindow().setDecorFitsSystemWindows(false);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        view = new SkimView(this);
        Intent in = getIntent();
        view.begin(in.getIntExtra("at", -1), in.getIntExtra("place", -1), in.getIntExtra("only", -1), in.getStringExtra("event"), in.getBooleanExtra("perf", false));
        setContentView(view);
        view.post(this::immersive);
        highRefresh();
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> view.back(this::finish));
    }

    /** 尽量要 120Hz */
    private void highRefresh() {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.preferredRefreshRate = 120;
        Display display = getDisplay();
        if (display != null) {
            Display.Mode now = display.getMode(), best = null;
            for (Display.Mode m : display.getSupportedModes()) {
                if (m.getPhysicalWidth() != now.getPhysicalWidth() || m.getPhysicalHeight() != now.getPhysicalHeight()) continue;
                if (best == null || Math.abs(m.getRefreshRate() - 120) < Math.abs(best.getRefreshRate() - 120)) best = m;
            }
            if (best != null) lp.preferredDisplayModeId = best.getModeId();
        }
        getWindow().setAttributes(lp);
        if (Build.VERSION.SDK_INT >= 35) {
            view.setRequestedFrameRate(120);
            getWindow().setFrameRatePowerSavingsBalanced(false);
        }
    }

    private void immersive() {
        WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        c.hide(WindowInsets.Type.systemBars());
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) immersive();
    }

    @Override
    protected void onResume() {
        super.onResume();
        view.start();
    }

    @Override
    protected void onPause() {
        view.stop();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        view.release();
        super.onDestroy();
    }
}
