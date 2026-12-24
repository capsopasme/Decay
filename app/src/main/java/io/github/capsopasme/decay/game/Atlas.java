package io.github.capsopasme.decay.game;

/** 舆图：把整张地图摊成一幅长卷。竖向略作夸张，不然太扁 */
final class Atlas {
    float age;
    private final float[] poly = new float[240];
    private float ox, oy, kx, ky;

    private float px(float x) {
        return ox + x * kx;
    }

    private float py(float y) {
        return oy - y * ky;
    }

    void draw(Gfx g, World world, float w, float h, float hx, float hy, int side, boolean beaten) {
        float open = M.smooth(0, 0.35f, age), l = w / 2 - (w / 2 - 70) * open, r = w - l, t = 118, b = h - 118;
        g.rect(0, 0, w, h, M.alpha(0xC80A0710, open));
        g.rect(l, t, r, b, 0xFFE9E3D8);
        g.rect(l, t, r, t + 7, 0xFF2A2036);
        g.rect(l, b - 7, r, b, 0xFF2A2036);
        for (int i = 0; i < 2; i++) g.rect((i == 0 ? l : r) - 11, t - 16, (i == 0 ? l : r) + 11, b + 16, 0xFF1C1526);
        if (open < 0.98f) return;
        float a = M.smooth(0.32f, 0.6f, age);
        kx = (w - 220) / (world.right - world.left);
        ky = kx * 1.75f;
        ox = 110 - world.left * kx;
        oy = b - 130;
        for (World.Mass m : world.order) if (m.solid() && m.x0 < world.right + 900) mass(g, m, b - 9, M.alpha(0xFF3B3348, a));
        for (World.Mass m : world.order) {
            if (m.solid() || m.x0 > world.right) continue;
            int c = m.kind == World.WATER ? 0xFF7C86A8 : m.kind == World.ROT ? 0xFFA86A62 : 0xFF51465F;
            float mid = m.top[m.top.length / 2];
            g.line(px(m.x0), py(m.top[0]), px((m.x0 + m.x1) / 2), py(mid), m.kind == World.WATER ? 3 : 2, M.alpha(c, a));
            g.line(px((m.x0 + m.x1) / 2), py(mid), px(m.x1), py(m.topAt(m.x1)), m.kind == World.WATER ? 3 : 2, M.alpha(c, a));
        }
        World.Region here = world.regionAt(hx * side, hy);
        for (World.Region q : world.regions) {
            if (q.x0 > world.right) continue;
            float x = px((Math.max(q.x0, world.left) + Math.min(q.x1, world.right)) / 2), y = q.gloom > 0.5f ? py(-1530) : q.gloom > 0 ? -99 : 196 + 26 * (world.regions.indexOf(q) % 2);
            if (y > 0) g.text(q.name, x, y, q == here ? 25 : 21, M.alpha(q == here ? 0xFFB03A30 : q.gloom > 0.5f ? 0xFFCFC6DA : 0xFF3A3048, a), Gfx.CENTER);
        }
        float beat = 0.5f + 0.5f * M.sin(age * 5), sx = px(Boss.HOME), sy = py(2000) - 30; // 「晦」守着的地方；它倒下之后是一轮红日
        if (!beaten) {
            g.glow(sx, sy, 24 + 5 * beat, M.alpha(0xB0C01C34, a), false);
            g.circle(sx, sy, 8, M.alpha(0xFF12060C, a));
            g.line(sx - 15, sy, sx + 15, sy, 1.2f, M.alpha(0xFFD8203C, a));
            g.line(sx, sy - 17, sx, sy + 17, 1.2f, M.alpha(0xFFD8203C, a));
        } else {
            g.circle(sx, sy, 8, M.alpha(0xFFC43A2C, a));
        }
        float x = px(hx), y = py(hy);
        g.glow(x, y - 5, 26 + 8 * beat, M.alpha(0xB07A3CF0, a), false);
        g.circle(x, y - 5, 5.5f, M.alpha(0xFFB02E26, a));
        poly[0] = x + side * 17;
        poly[1] = y - 5;
        poly[2] = x + side * 8;
        poly[3] = y - 10;
        poly[4] = x + side * 8;
        poly[5] = y;
        g.poly(poly, 3, M.alpha(0xFFB02E26, a));
        g.text("舆图", l + 62, t + 46, 30, M.alpha(0xFF2A2036, a), Gfx.LEFT);
        g.text("点一下收起", r - 40, b - 22, 19, M.alpha(0xFFB8AEC6, a), Gfx.RIGHT);
    }

    private void mass(Gfx g, World.Mass m, float floor, int color) {
        int n = 0, cols = Math.min(56, Math.max(2, (int) ((m.x1 - m.x0) * kx / 5)));
        for (int i = 0; i <= cols; i++) {
            float x = M.lerp(m.x0, m.x1, i / (float) cols);
            poly[n++] = px(x) + (i == cols ? 0.8f : 0); // 相邻两块搭上一点，不留白缝
            poly[n++] = Math.min(floor, py(m.topAt(x)));
        }
        for (int i = m.under == null ? 0 : cols; i >= 0; i--) {
            float x = m.under == null ? i == 0 ? m.x1 : m.x0 : M.lerp(m.x0, m.x1, i / (float) cols);
            poly[n++] = px(x) + (i > 0 || m.under == null ? 0.8f : 0);
            poly[n++] = m.under == null ? floor : Math.min(floor, py(m.underAt(x)));
            if (m.under == null) {
                poly[n++] = px(m.x0);
                poly[n++] = floor;
                break;
            }
        }
        g.poly(poly, n / 2, color);
    }
}
