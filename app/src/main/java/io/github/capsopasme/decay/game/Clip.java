package io.github.capsopasme.decay.game;

/** 一段关键帧动画：{时刻, 姿势} 依次排开，中间用保单调的三次曲线过渡，极点自然缓停、不会甩过头 */
final class Clip {
    private final float[] at;
    private final float[][] key;

    Clip(Object... timeAndPose) {
        int n = timeAndPose.length / 2;
        at = new float[n];
        key = new float[n][];
        for (int i = 0; i < n; i++) {
            at[i] = ((Number) timeAndPose[i * 2]).floatValue();
            key[i] = (float[]) timeAndPose[i * 2 + 1];
        }
    }

    void sample(float t, float[] out) {
        int n = at.length;
        if (t <= at[0] || n == 1) {
            System.arraycopy(key[0], 0, out, 0, Pose.COUNT);
            return;
        }
        if (t >= at[n - 1]) {
            System.arraycopy(key[n - 1], 0, out, 0, Pose.COUNT);
            return;
        }
        int k = 0;
        while (t > at[k + 1]) k++;
        float h = at[k + 1] - at[k], f = (t - at[k]) / h, f2 = f * f, f3 = f2 * f;
        for (int i = 0; i < Pose.COUNT; i++) {
            out[i] = key[k][i] * (2 * f3 - 3 * f2 + 1) + key[k + 1][i] * (3 * f2 - 2 * f3)
                    + h * (tangent(k, i) * (f3 - 2 * f2 + f) + tangent(k + 1, i) * (f3 - f2));
        }
    }

    private float tangent(int k, int i) {
        if (k == 0 || k == at.length - 1) return 0;
        float a = (key[k][i] - key[k - 1][i]) / (at[k] - at[k - 1]);
        float b = (key[k + 1][i] - key[k][i]) / (at[k + 1] - at[k]);
        return a * b <= 0 ? 0 : 2 * a * b / (a + b);
    }
}
