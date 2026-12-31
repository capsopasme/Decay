package io.github.capsopasme.decay.game;

/**
 * 两位石头做的精英。
 * 镇阙石狮：起先只是路边一尊蹲在石座上的狮子，跑近了眼里才亮起火，从座上扑下来。扑：越过你头顶落到身后，回手把绣球拨过来，再翻回前头；
 * 滚绣球：一颗接一颗地拨；吼：先一声平着头，再一脚跺地；砸落：蹿上天去化回石头，直直地砸下来。
 * 守冢碑傀：树桩作脚、石碑作身、石灯作头，两口断剑凭空浮着。两刀犁地、吐灯焰、从地里立起一排墓碑、两口剑一高一低穿梭过来。
 */
final class Idol {
    private static final float LK = 100, SK = 84;
    private static final int GHOST = 0xFF46E8C8, EMBER = 0xFFFF9A3C;
    /** 扑过去、翻回来各飞多久；落地多久后拨球 */
    private static final float OVER = 0.62f, BAT = 0.72f, BACK = 0.80f;
    private static final float BEAT = 1.24f;

    private final Mob m;
    /** 石狮醒了没有；石座留在哪儿 */
    private boolean awake;
    private float baseX, baseY, lit, crouch, crouchV, tilt, gape, paw, stone, rear, face = 1, built;
    private float ballSpin;
    private int cut;

    /** 碑傀的两只手、两口剑朝哪边 */
    private final float[] hand = new float[6], want = new float[6];
    private float lean, fire;

    Idol(Mob m) {
        this.m = m;
    }

    void begin() {
        awake = m.kind == Mob.STELE;
        lit = crouch = crouchV = tilt = gape = paw = rear = ballSpin = lean = fire = built = 0;
        stone = 1;
        face = 1;
        cut = -1;
        m.act = -1;
        m.hold = m.kind == Mob.LION ? 470 : 480;
        m.lift = m.kind == Mob.LION ? 1.02f * LK : 0;
        m.hp = m.most = 120 + Math.round(60 * m.heat);
        if (m.kind == Mob.STELE) m.off = m.hold + 160;
        for (int i = 0; i < 6; i++) hand[i] = REST[i];
    }

    void shift(float dx) {
        baseX += dx;
    }

    void step(float dt, Runner h) {
        if (m.kind == Mob.LION) lion(dt, h);
        else stele(dt, h);
    }

    private void pick(Runner h, int first) {
        int was = m.act;
        m.act = first + m.rng.below(4);
        if (m.act == was) m.act = first + m.rng.below(4);
        if (Mob.want >= 0) m.act = first + Mob.want % 4;
        m.beat = 0;
        m.beats = 1;
        m.windFor = m.tell();
        m.goFor = 0.62f;
        int next = m.move == Mob.LOW ? m.rng.next() < 0.65f ? Mob.HIGH : Mob.LOW : m.rng.next() < 0.65f ? Mob.LOW : Mob.HIGH;
        switch (m.act) {
            case Mob.POUNCE:
                m.move = Mob.HIGH;
                m.lane(m.windFor + OVER * 0.60f - 0.06f, Mob.HIGH, h);
                m.goFor = OVER + BAT + 0.30f + BACK + 0.1f;
                break;
            case Mob.PLAY:
            case Mob.WISPS:
                m.move = next;
                m.windFor *= 0.82f;
                m.beats = 2 + (m.heat > 0.4f || m.act == Mob.WISPS ? 1 : 0);
                m.goFor = (m.beats - 1) * BEAT + 0.5f;
                break;
            case Mob.ROAR:
                m.move = Mob.HIGH;
                m.lane(m.windFor, Mob.HIGH, h);
                rubble(m.windFor + Mob.ROW, false, h);
                m.goFor = Mob.ROW + 0.8f;
                break;
            case Mob.DROP:
                m.move = Mob.TALL;
                m.windFor += 0.30f;
                rubble(m.windFor, true, h);
                m.goFor = 0.95f;
                break;
            case Mob.PLOW:
                m.move = Mob.LOW;
                rubble(m.windFor, false, h);
                rubble(m.windFor + Mob.GAP + 0.06f, false, h);
                m.goFor = Mob.GAP + 0.85f;
                break;
            case Mob.GRAVES: {
                m.move = Mob.LOW;
                m.windFor += 0.15f;
                int n = 2 + (m.heat > 0.4f ? 1 : 0);
                float step = Mob.ROW;
                for (int q = 0; q < n * 2; q++) { // 一排两块，挨着
                    int i = q / 2;
                    Peril p = m.host.peril(Peril.PILLAR, h.x + h.pace * (m.windFor + 0.50f + i * step) + q % 2 * 74, m.y);
                    if (p == null) break;
                    p.foe = true;
                    p.wind = m.windFor + i * step + q % 2 * 0.06f;
                    p.last = 1.5f;
                    p.note = Peril.GRAVES;
                }
                m.beats = n;
                m.goFor = (n - 1) * step + 0.8f;
                break;
            }
            default: // 两口剑穿梭过来
                m.move = next;
                m.windFor += 0.10f;
                m.lane(m.windFor - 0.06f, m.move, h);
                m.lane(m.windFor + Mob.GAP - 0.06f, 1 - m.move, h);
                m.goFor = Mob.GAP + 0.7f;
                break;
        }
        m.to(Mob.WIND);
        m.host.windup(m, m.move);
    }

    private void rubble(float at, boolean tall, Runner h) {
        Peril p = m.quake(at, tall, h);
        if (p != null) p.low = Peril.RUBBLE;
    }

    // ---------------------------------------------------------------- 石狮

    private void lion(float dt, Runner h) {
        float wantCrouch = 0, wantTilt = 0, wantGape = 0.10f, wantPaw = 0, wantRear = 0, wantStone = 0;
        face = 1;
        switch (m.state) {
            case Mob.COME:
                if (!awake) { // 还是一尊石像：钉在路上，等人跑近
                    m.off -= h.vx * dt;
                    wantStone = 1;
                    baseX = h.x + m.off;
                    baseY = m.floor(h);
                    lit = M.smooth(980, 660, m.off);
                    if (m.off < 620) {
                        awake = true;
                        m.to(Mob.COME);
                        m.act = Mob.SLAM;
                    }
                    break;
                }
                float u = M.clamp(m.t / 0.62f, 0, 1); // 从石座上扑下来
                m.off = M.lerp(m.fromOff, m.hold, u);
                m.lift = M.lerp(1.02f * LK, 0, u) + 150 * 4 * u * (1 - u);
                wantTilt = M.lerp(0.25f, -0.22f, u);
                wantGape = 1;
                if (u >= 1) {
                    crouchV = 6;
                    m.host.struck(m);
                    m.to(Mob.REST);
                }
                break;
            case Mob.REST:
                m.lift = 0;
                m.off = M.approach(m.off, m.hold, 3.5f, dt);
                if (m.t > M.lerp(1.0f, 0.78f, m.heat)) {
                    if (m.left-- <= 0) m.to(Mob.LEAVE);
                    else pick(h, Mob.POUNCE);
                }
                break;
            case Mob.WIND: {
                float c = m.charge();
                if (m.act == Mob.POUNCE) {
                    m.off = M.lerp(m.fromOff, 440, M.smooth(0, 0.8f, c));
                    wantCrouch = 0.24f * M.smooth(0.15f, 0.7f, c);
                    wantTilt = -0.10f * c;
                    wantGape = 0.5f * c;
                } else if (m.act == Mob.PLAY) {
                    wantPaw = M.smooth(0.3f, 0.75f, c);
                    ballSpin -= dt * 14 * c;
                } else if (m.act == Mob.ROAR) {
                    wantRear = M.smooth(0.1f, 0.7f, c);
                    wantGape = 0.25f * M.smooth(0.3f, 0.9f, c);
                    wantTilt = 0.10f * c;
                } else { // 蹿上天，化回石头，直直地落
                    float s = m.t, left = m.windFor - s, up = M.smooth(0.22f, 0.62f, s);
                    m.off = M.lerp(m.fromOff, 292, M.smooth(0.1f, 0.6f, s));
                    m.lift = left > 0.34f ? 900 * up * up : 900 * (left / 0.34f) * (1.6f - 0.6f * left / 0.34f);
                    wantCrouch = 0.24f * M.smooth(0, 0.14f, s) * M.smooth(0.30f, 0.22f, s);
                    wantStone = M.smooth(0.45f, 0.8f, s);
                    wantTilt = left > 0.34f ? 0.16f * up : 0;
                }
                if (m.t >= m.windFor) {
                    if (m.act == Mob.DROP) {
                        m.lift = 0;
                        crouchV = 7;
                    }
                    if (m.act != Mob.PLAY) m.host.struck(m);
                    m.to(Mob.GO);
                    if (m.act == Mob.PLAY) bat(h, 1);
                }
                break;
            }
            case Mob.GO:
                switch (m.act) {
                    case Mob.POUNCE: {
                        float s = m.t, a = OVER, b = OVER + BAT + 0.30f;
                        if (s < a) { // 从头顶上过去
                            float q = s / a;
                            m.off = M.lerp(440, -290, q);
                            m.lift = 92 + 150 * 4 * q * (1 - q) * 0.55f - 92 * M.smooth(0.72f, 1, q) - 92 * M.smooth(0.12f, 0, q);
                            wantTilt = M.lerp(0.30f, -0.26f, q);
                            wantGape = 1;
                        } else if (s < b) { // 落在身后，一转身，把球拨过来
                            face = -1;
                            m.off = -290 - 14 * M.sin(M.PI * M.clamp((s - a) / 0.3f, 0, 1));
                            m.lift = 0;
                            if (m.beat == 0) {
                                m.beat = 1;
                                crouchV = 6;
                                m.move = Mob.LOW;
                                m.host.windup(m, Mob.LOW);
                            }
                            wantPaw = M.smooth(a + 0.2f, a + BAT - 0.12f, s) * (s < a + BAT ? 1 : 0);
                            ballSpin += dt * 12;
                            if (m.beat == 1 && s >= a + BAT) {
                                m.beat = 2;
                                bat(h, -1);
                            }
                        } else { // 高高地翻回前头
                            float q = M.clamp((s - b) / BACK, 0, 1);
                            face = -1;
                            m.off = M.lerp(-290, m.hold, q);
                            m.lift = 430 * 4 * q * (1 - q);
                            wantTilt = M.lerp(0.35f, -0.25f, q);
                            if (q >= 1) crouchV = Math.max(crouchV, 4);
                        }
                        break;
                    }
                    case Mob.PLAY: {
                        float s = m.t - m.beat * BEAT;
                        wantPaw = s < 0.10f ? -0.4f : 0;
                        if (m.beat + 1 < m.beats) {
                            if (s > 0.24f && cut >= 0) {
                                cut = -1;
                                m.move = m.rng.next() < 0.7f ? 1 - m.move : m.move;
                                m.host.windup(m, m.move);
                            }
                            if (s > 0.30f) {
                                wantPaw = M.smooth(0.5f, 1.0f, s);
                                m.glow = Math.max(m.glow, M.smooth(0.3f, 1.1f, s));
                                ballSpin -= dt * 14;
                            }
                            if (s > BEAT) {
                                m.beat++;
                                bat(h, 1);
                            }
                        }
                        break;
                    }
                    case Mob.ROAR: {
                        float s = m.t, two = Mob.ROW;
                        wantGape = s < 0.42f ? 1.25f : 0.1f;
                        wantRear = s < 0.42f ? 0.6f : M.smooth(0.5f, two - 0.12f, s) * (s < two ? 1.1f : 0);
                        if (m.beat == 0 && s > 0.16f) {
                            m.beat = 1;
                            m.move = Mob.LOW;
                            m.host.windup(m, Mob.LOW);
                        }
                        if (m.beat == 1 && s >= two) {
                            m.beat = 2;
                            crouchV = 7;
                            m.act = Mob.SLAM; // 跺下去这一下当劈地算，声音、尘土都有了
                            m.host.struck(m);
                            m.act = Mob.ROAR;
                        }
                        break;
                    }
                    default:
                        m.lift = 0;
                        wantStone = m.t < 0.45f ? 1 : 0;
                        m.off = M.approach(m.off, 300, 5, dt);
                }
                if (m.t > m.goFor) m.to(Mob.REST);
                break;
            default: // 走了：蹿上天去，再不下来
                m.lift += (300 + 1500 * m.t) * dt;
                m.off += 420 * dt;
                wantTilt = 0.4f;
                if (m.lift > 1200) m.leave();
        }
        crouchV += (-240 * (crouch - wantCrouch) - 15 * crouchV) * dt;
        crouch = M.clamp(crouch + crouchV * dt, -0.16f, 0.34f);
        tilt = M.approach(tilt, wantTilt, 14, dt);
        gape = M.approach(gape, wantGape, 16, dt);
        paw = M.approach(paw, wantPaw, wantPaw < 0.05f ? 34 : 12, dt);
        rear = M.approach(rear, wantRear, wantRear < 0.05f ? 26 : 10, dt);
        stone = M.approach(stone, wantStone, 9, dt);
        if (awake) lit = M.approach(lit, 1, 4, dt);
    }

    /** 一爪把石绣球拨出去：dir 为正往左滚，为负从身后往前追 */
    private void bat(Runner h, int dir) {
        Peril p = m.host.peril(Peril.FIRE, m.x - 96 * dir, m.y + 30);
        if (p == null) return;
        p.foe = true;
        p.note = 1;
        p.last = Peril.STONE;
        p.k = 1.85f;
        p.low = m.move == Mob.LOW ? 32 : 116;
        p.high = Math.max(p.low, 34);
        p.vx = dir > 0 ? h.pace * M.lerp(0.26f, 0.16f, m.heat) : h.pace + 720;
        cut = m.move;
        m.host.struck(m);
    }

    // ---------------------------------------------------------------- 碑傀

    /** 远手 x、y、剑朝哪边，近手 x、y、剑朝哪边（单位、弧度；朝左是 π） */
    private static final float[] REST = {-1.95f, 1.75f, 3.95f, 1.75f, 1.55f, 4.35f}, HIGH_CARRY = {-1.2f, 4.3f, 1.9f, 1.7f, 3.7f, 1.2f}, CUT_FAR = {-2.3f, 0.75f, 3.35f, 1.7f, 3.6f, 1.2f}, CUT_NEAR = {-1.6f, 1.6f, 3.9f, -1.7f, 0.75f, 3.35f},
        PRAY = {-0.9f, 2.6f, 4.71f, 0.9f, 2.6f, 4.71f}, STAB = {-0.95f, 1.75f, 4.71f, 0.95f, 1.75f, 4.71f}, OPEN = {-1.9f, 2.9f, 2.6f, 1.95f, 2.7f, 0.6f}, AIM = {-1.35f, 3.1f, 3.1415f, 1.2f, 2.1f, 3.1415f};

    /** 使穿梭剑的时候哪一口飞着：出手到掠过人用多久 */
    private static final float SHUT = 0.26f;

    private void stele(float dt, Runner h) {
        float[] to = REST;
        float wantLean = 0, rate = 9;
        switch (m.state) {
            case Mob.COME: // 一件一件从地里冒出来，摞成一个人样
                m.off = M.approach(m.off, m.hold, 3, dt);
                m.lift = 0;
                built = m.t;
                if (m.t - dt < 0.34f && m.t >= 0.34f || m.t - dt < 0.72f && m.t >= 0.72f || m.t - dt < 1.0f && m.t >= 1.0f) {
                    m.act = Mob.PLOW;
                    m.host.struck(m);
                    m.act = -1;
                }
                fire = M.smooth(1.05f, 1.35f, m.t);
                if (m.t > 1.55f) m.to(Mob.REST);
                break;
            case Mob.REST:
                built = 9;
                m.off = M.approach(m.off, m.hold, 3, dt);
                if (m.t > M.lerp(1.0f, 0.78f, m.heat)) {
                    if (m.left-- <= 0) m.to(Mob.LEAVE);
                    else pick(h, Mob.PLOW);
                }
                break;
            case Mob.WIND: {
                float c = m.charge();
                switch (m.act) {
                    case Mob.PLOW:
                        m.off = M.lerp(m.fromOff, 360, M.smooth(0.1f, 0.9f, c));
                        to = c > 0.93f ? CUT_FAR : HIGH_CARRY;
                        rate = c > 0.93f ? 40 : 8;
                        wantLean = c > 0.93f ? 0.20f : -0.12f;
                        break;
                    case Mob.GRAVES:
                        to = PRAY;
                        wantLean = -0.05f;
                        m.lift = 42 * M.smooth(0.2f, 0.7f, c) * M.smooth(1, 0.93f, c);
                        break;
                    case Mob.WISPS:
                        to = OPEN;
                        wantLean = -0.10f * c;
                        break;
                    default:
                        to = AIM;
                        wantLean = -0.08f * c;
                }
                if (m.t >= m.windFor) {
                    m.lift = 0;
                    if (m.act != Mob.WISPS) m.host.struck(m);
                    m.to(Mob.GO);
                    if (m.act == Mob.WISPS) spit(h);
                }
                break;
            }
            case Mob.GO:
                switch (m.act) {
                    case Mob.PLOW: {
                        float two = Mob.GAP + 0.06f;
                        to = m.t < 0.30f ? CUT_FAR : m.t < two - 0.08f ? HIGH_CARRY : CUT_NEAR;
                        rate = m.t >= two - 0.08f || m.t < 0.3f ? 40 : 7;
                        wantLean = m.t < 0.3f || m.t > two - 0.08f ? 0.20f : -0.12f;
                        if (m.beat == 0 && m.t > 0.18f) {
                            m.beat = 1;
                            m.host.windup(m, Mob.LOW);
                        }
                        if (m.beat == 1 && m.t >= two) {
                            m.beat = 2;
                            m.host.struck(m);
                        }
                        break;
                    }
                    case Mob.GRAVES: { // 剑往地里一戳，起一排；拔出来，再一戳
                        float s = m.t - m.beat * Mob.ROW;
                        boolean again = m.beat + 1 < m.beats;
                        to = again && s > 0.45f && s < Mob.ROW - 0.10f ? PRAY : STAB;
                        rate = to == STAB ? 34 : 9;
                        wantLean = to == STAB ? 0.08f : -0.05f;
                        if (again && s > 0.30f && s - dt <= 0.30f) m.host.windup(m, Mob.LOW);
                        if (again && s >= Mob.ROW) {
                            m.beat++;
                            m.host.struck(m);
                        }
                        break;
                    }
                    case Mob.WISPS: {
                        to = OPEN;
                        float s = m.t - m.beat * BEAT;
                        wantLean = s < 0.25f ? 0.14f : -0.10f;
                        if (m.beat + 1 < m.beats) {
                            if (s > 0.24f && cut >= 0) {
                                cut = -1;
                                m.move = m.rng.next() < 0.7f ? 1 - m.move : m.move;
                                m.host.windup(m, m.move);
                            }
                            m.glow = Math.max(m.glow, M.smooth(0.3f, 1.1f, s));
                            if (s > BEAT) {
                                m.beat++;
                                spit(h);
                            }
                        }
                        break;
                    }
                    default:
                        to = m.t < Mob.GAP + 0.1f ? AIM : REST;
                        wantLean = m.t < 0.15f || Math.abs(m.t - Mob.GAP) < 0.15f ? 0.12f : 0;
                        if (m.beat == 0 && m.t > 0.10f) {
                            m.beat = 1;
                            m.move = 1 - m.move;
                            m.host.windup(m, m.move);
                        }
                        if (m.beat == 1 && m.t >= Mob.GAP - 0.06f) {
                            m.beat = 2;
                            m.host.struck(m);
                        }
                }
                if (m.t > m.goFor) m.to(Mob.REST);
                break;
            default: // 火一灭，散了架，沉回地里
                fire = M.smooth(0.4f, 0, m.t);
                built = 1.5f - 1.5f * M.smooth(0.2f, 1.1f, m.t);
                if (m.t > 1.15f) m.leave();
        }
        for (int i = 0; i < 6; i++) hand[i] = M.approach(hand[i], to[i], rate, dt);
        lean = M.approach(lean, wantLean, 10, dt);
    }

    /** 灯里吐出来的一朵鬼火 */
    private void spit(Runner h) {
        Peril p = m.host.peril(Peril.FIRE, m.x - 40, m.y + 230);
        if (p == null) return;
        p.foe = true;
        p.note = 1;
        p.last = Peril.WISP;
        p.k = 1.7f;
        p.low = m.move == Mob.LOW ? 34 : 116;
        p.high = 230;
        p.vx = h.pace * M.lerp(0.26f, 0.16f, m.heat);
        cut = m.move;
        m.host.struck(m);
    }

    // ---------------------------------------------------------------- 模样

    private static float bump(float x, float y, float cx, float cy, float rx, float ry) {
        float dx = (x - cx) / rx, dy = (y - cy) / ry, d = dx * dx + dy * dy;
        return d >= 1 ? 0 : (1 - d) * (1 - d) * (1 + 0.6f * d);
    }

    /** 石狮这张画怎么揉：扭头、张嘴、抬爪、蹲下去弹起来 */
    private final Puppet.Warp hide = this::mold;

    private void mold(float[] q) {
        float x = q[0], y = q[1], head = M.smooth(1.05f, 1.6f, y) * M.smooth(0.95f, 0.35f, x), jaw = bump(x, y, -0.50f, 1.50f, 0.62f, 0.42f), brow = bump(x, y, -0.55f, 2.05f, 0.75f, 0.60f);
        q[1] += -0.16f * gape * jaw + 0.10f * gape * brow;
        q[0] += -0.05f * gape * jaw;
        float a = -0.10f * gape + 0.05f * M.sin(m.age * 1.7f) * (1 - stone) + 0.12f * rear, dx = q[0] - 0.05f, dy = q[1] - 1.35f, c = M.cos(a * head), s = M.sin(a * head);
        q[0] = 0.05f + c * dx + s * dy;
        q[1] = 1.35f - s * dx + c * dy;
        float fore = bump(x, y, -0.86f, 0.62f, 0.62f, 0.78f); // 左前爪
        q[1] += 0.62f * paw * fore;
        q[0] -= 0.26f * Math.abs(paw) * fore;
        float breath = 0.022f * M.sin(m.age * 2.4f) * (1 - stone) * bump(x, y, -0.1f, 1.0f, 1.0f, 0.9f);
        q[0] += x * breath * 2;
        q[1] *= 1 - crouch;
        q[0] *= 1 + 0.7f * crouch;
        q[2] = 1 - 0.10f * M.smooth(1.0f, 0, y);
    }

    void draw(Gfx g, Puppet p, View v, Mesh mesh, Gear gear, float sx, float sy) {
        if (m.kind == Mob.LION) guard(g, p, v, mesh, gear, sx, sy);
        else golem(g, p, v, mesh, gear, sx, sy);
    }

    private void guard(Gfx g, Puppet p, View v, Mesh mesh, Gear gear, float sx, float sy) {
        float c = m.glow, live = lit * (1 - 0.85f * stone);
        float bx = v.sx(baseX, 0);
        if (m.state == Mob.COME || bx > -300 && m.age < 6) { // 石座：人跑过去了，它还留在路上
            p.begin(g, Puppet.LION, bx + 6, v.sy(baseY, 0) + 16, 79);
            p.put(LordArt.L_BASE);
            p.end();
        }
        g.glow(sx, sy - 110, 170 + 60 * c, M.alpha(M.mix(0xFF1C3A4C, 0xFFFF5A1C, c), (0.30f + 0.35f * c) * lit), false);
        float ground = v.sy(m.y - m.lift, 0);
        if (awake && m.lift < 500) gear.pool(g, v, m.x, m.y - m.lift + 6, 130 - 0.10f * m.lift, M.alpha(0xFF0A1220, 0.55f * (1 - m.lift / 500)));
        if (m.act == Mob.DROP && m.state == Mob.WIND && m.t > 0.45f) { // 头顶上的影子越压越大
            float u = M.smooth(0.45f, m.windFor, m.t);
            mesh.begin(g);
            mesh.push();
            mesh.at(sx, ground + 4, 0, 1, 0.24f);
            mesh.disc(0, 0, 40 + 90 * u, M.alpha(0xFF0A0A14, 0.55f * u));
            mesh.pop();
            mesh.end();
        }
        float ang = tilt + rear * 0.42f, pivot = 0.62f * rear; // 人立起来的时候绕着后腿转
        Lords lords = gear.game.lords;
        int hue = M.mix(GHOST, 0xFFFFB050, c);
        if (live > 0.05f) { // 鬃毛后头窜着火，醒没醒一眼看得出来
            float cs = M.cos(ang), sn = M.sin(ang);
            for (int i = 0; i < 5; i++) {
                float ax = 0.02f + 0.17f * i, ay = 2.42f - 0.09f * i * i * (0.6f + 0.1f * i), rx = face * (cs * ax + sn * (ay - 1.1f)), ry = 1.1f - sn * ax + cs * (ay - 1.1f);
                lords.flame(g, sx + rx * LK, sy + 10 - ry * LK * (1 - crouch), 20 - 1.6f * i, m.age * 0.9f + i * 1.7f, hue, 0.80f * live, -face);
            }
        }
        p.begin(g, Puppet.LION, sx, sy + 10, LK);
        p.charge = c;
        p.flash = m.flash * 0.26f; // 石头本来就浅，闪重了一片白
        p.outline = 2.4f * lit;
        p.at(0, 0, 0, face, 1);
        p.at(pivot, 0, 0);
        p.at(0, m.lift > 40 ? 1.1f : 0, -ang);
        p.at(-pivot, m.lift > 40 ? -1.1f : 0, 0);
        p.grid(LordArt.L_BODY, 16, 18, hide);
        float[] e = spot;
        float[] ex = new float[2], ey = new float[2];
        for (int i = 0; i < 2; i++) {
            e[0] = i == 0 ? -0.72f : -0.37f;
            e[1] = i == 0 ? 1.98f : 2.03f;
            hide.bend(e);
            ex[i] = p.sx(e[0], e[1]);
            ey[i] = p.sy(e[0], e[1]);
        }
        e[0] = -0.60f;
        e[1] = 1.62f;
        hide.bend(e);
        float mx = p.sx(e[0], e[1]), my = p.sy(e[0], e[1]);
        e[0] = -1.02f;
        e[1] = 0.40f;
        hide.bend(e);
        float px = p.sx(e[0], e[1]), py = p.sy(e[0], e[1]);
        float[] cx = new float[4], cy = new float[4];
        for (int i = 0; i < 4; i++) {
            e[0] = CRACK[i * 2];
            e[1] = CRACK[i * 2 + 1];
            hide.bend(e);
            cx[i] = p.sx(e[0], e[1]);
            cy[i] = p.sy(e[0], e[1]);
        }
        p.end();
        for (int i = 0; i < 2; i++) {
            g.glow(ex[i], ey[i], (12 + 12 * c) * (0.7f + 0.3f * lit), M.alpha(hue, live), true);
            g.glow(ex[i], ey[i], 6, M.alpha(0xFFFFFFFF, live), true);
        }
        if (live > 0.3f) { // 眼角拖出两缕火
            mesh.begin(g);
            mesh.additive(true);
            for (int i = 0; i < 2; i++) for (int k = 0; k < 4; k++) mesh.line(ex[i] + face * k * 8, ey[i] - 3 * k + 3 * M.sin(m.age * 13 - k), ex[i] + face * (k + 1) * 8, ey[i] - 3 * (k + 1) + 3 * M.sin(m.age * 13 - k - 1), 5 - 1.2f * k, 3.8f - 1.2f * k, M.alpha(hue, live * (0.8f - 0.2f * k)), M.alpha(hue, live * (0.6f - 0.2f * k)));
            mesh.end();
        }
        for (int i = 0; i < 4 && live > 0.05f; i++) g.glow(cx[i], cy[i], 24 + 6 * M.sin(m.age * 4 + i * 2), M.alpha(hue, (0.34f + 0.14f * M.sin(m.age * 5 + i)) * live), true); // 石缝里透出来的光
        if (gape > 0.3f) g.glow(mx, my, 26 * gape, M.alpha(hue, 0.55f * live), true);
        boolean hold = m.act == Mob.PLAY && (m.state == Mob.WIND || m.state == Mob.GO && m.beat + 1 < m.beats && m.t - m.beat * BEAT > 0.42f) || m.act == Mob.POUNCE && m.state == Mob.GO && m.beat == 1;
        if (hold) { // 爪子底下那颗石绣球
            float s = m.state == Mob.WIND ? M.smooth(0.05f, 0.3f, m.charge()) : m.act == Mob.PLAY ? M.smooth(0.42f, 0.65f, m.t - m.beat * BEAT) : M.smooth(OVER, OVER + 0.2f, m.t), high = m.move == Mob.HIGH ? 84 * M.smooth(0.4f, 0.9f, m.charge()) : 0, by = Math.min(ground - 26, ground - 26 - high);
            g.glow(px - face * 14, by, 60 * s, M.alpha(0xFFFF7A30, 0.5f * s), false);
            p.begin(g, Puppet.LION, px - face * 14, by, 64 * s);
            p.charge = c;
            p.outline = 2;
            p.at(0, 0, ballSpin);
            p.put(LordArt.L_BALL);
            p.end();
        }
        if (m.act == Mob.ROAR && m.state == Mob.GO && m.t < 0.5f) bellow(g, mesh, mx, my, sx, sy);
        if (stone > 0.5f && m.act == Mob.DROP && m.state == Mob.WIND && m.windFor - m.t < 0.34f) { // 砸下来时两边的风
            mesh.begin(g);
            for (int i = -2; i <= 2; i++) mesh.line(sx + i * 46, sy - 220, sx + i * 40, sy - 420 - 60 * M.hash(i + 9), 4, 0.5f, 0xB0FFFFFF, 0x00FFFFFF);
            mesh.end();
        }
    }

    private final float[] spot = new float[3];
    private static final float[] CRACK = {-0.62f, 1.02f, 0.10f, 0.95f, 0.70f, 0.55f, -0.15f, 0.35f};

    /** 一声吼：几弯白气平着往左推 */
    private void bellow(Gfx g, Mesh mesh, float mx, float my, float sx, float sy) {
        g.lumen(true);
        mesh.begin(g);
        mesh.additive(true);
        for (int i = 0; i < 4; i++) {
            float u = M.clamp(m.t / 0.42f - i * 0.12f, 0, 1), a = M.sin(M.PI * u) * 0.8f;
            if (a <= 0.02f) continue;
            float x = mx - 40 - 640 * u, y = M.lerp(my, sy - 138, M.smooth(0, 0.4f, u)), r = 34 + 62 * M.smooth(0, 0.5f, u);
for (int k = -7; k < 7; k++) { // 前沿亮、后头化开的一弯气
                float a0 = k * 0.19f, a1 = (k + 1) * 0.19f, w0 = M.cos(a0 * 1.12f), w1 = M.cos(a1 * 1.12f), x0 = x - 0.42f * r * M.cos(a0), y0 = y + r * M.sin(a0), x1 = x - 0.42f * r * M.cos(a1), y1 = y + r * M.sin(a1);
                int hot = M.alpha(0xFFFFB070, a * w0), hot1 = M.alpha(0xFFFFB070, a * w1);
                mesh.quad(x0, y0, x1, y1, x1 + 74 * w1, y + r * 0.86f * M.sin(a1), x0 + 74 * w0, y + r * 0.86f * M.sin(a0), hot, hot1, 0x00FFB070, 0x00FFB070);
                mesh.quad(x0, y0, x1, y1, x1 + 16 * w1, y1, x0 + 16 * w0, y0, M.alpha(0xFFFFFFFF, a * w0), M.alpha(0xFFFFFFFF, a * w1), 0x00FFFFFF, 0x00FFFFFF);
                mesh.quad(x0, y0, x1, y1, x1 - 7 * w1, y1, x0 - 7 * w0, y0, M.alpha(0xFFFFFFFF, a * w0), M.alpha(0xFFFFFFFF, a * w1), 0x00FFFFFF, 0x00FFFFFF);
            }
        }
        mesh.end();
        g.lumen(false);
    }

    /** 头顶落下来的一件，落稳之前还有多高（单位）；s 是它几时落地 */
    private float drop(float s) {
        float left = s - built;
        return left <= 0 ? 0.10f * Math.max(0, 1 + left * 6) * Math.abs(M.sin(left * 26)) : 7 * left * left * 5;
    }

    private void golem(Gfx g, Puppet p, View v, Mesh mesh, Gear gear, float sx, float sy) {
        float c = m.glow, ph = m.age;
        Lords lords = gear.game.lords;
        int hue = M.mix(GHOST, EMBER, c * 0.9f);
        g.glow(sx, sy - 170, 210 + 50 * c, M.alpha(M.mix(0xFF0C2C30, 0xFFFF5A1C, c), 0.30f + 0.30f * c), false);
        gear.pool(g, v, m.x, m.y - m.lift + 6, 130, 0x8008100C);
        float rise = M.smooth(0, 0.34f, built), bob = 0.05f * M.sin(ph * 2.1f), k = SK;
        float feet = 1.42f * rise;
        // 关节里的火：先垫在石头后头，从缝里透出来
        if (fire > 0.02f) {
            float a = fire * (0.8f + 0.2f * M.sin(ph * 9));
            g.glow(sx, sy - (feet + 0.05f) * k, 62, M.alpha(hue, 0.75f * a), true);
            g.glow(sx + lean * 40, sy - (3.45f + bob) * k, 74, M.alpha(hue, 0.85f * a), true);
        }
        p.begin(g, Puppet.STELE, sx, sy + 8, k);
        p.charge = c;
        p.flash = m.flash * 0.26f; // 石头本来就浅，闪重了一片白
        p.outline = 2.2f;
        p.push(); // 树桩：根须一屈一伸，像在走
        p.at(0, feet, 0, 0.66f, 0.62f);
        p.grid(LordArt.S_STUMP, 14, 7, q -> {
            float low = M.clamp(-q[1] / 2.4f, 0, 1), side = Math.abs(q[0]);
            q[1] += 0.20f * low * low * Math.max(0, side - 0.5f) * M.sin(ph * 9 + q[0] * 2.2f);
            q[0] += 0.10f * low * M.sin(ph * 9 + q[0] * 1.4f + 1);
            q[1] = Math.max(q[1], -2.42f * rise - 0.05f);
        });
        p.pop();
        p.at(0, 1.0f, -lean);
        float torso = drop(0.72f), head = drop(1.0f);
        // 远手的剑压在身后
        sword(g, p, lords, 0, -0.92f, 1.95f, hue);
        p.push();
        p.at(0.98f, 1.95f + bob + torso, 0.25f, -0.98f, 0.98f);
        p.put(LordArt.S_ROCK, 0.82f);
        p.pop();
        p.push();
        p.at(0, 0.10f + bob + torso, 0.012f * M.sin(ph * 1.6f), 1.06f, 1.0f);
        p.put(LordArt.S_STONE);
        float gx = p.sx(0.02f, 1.38f), gy = p.sy(0.02f, 1.38f);
        p.pop();
        p.push();
        p.at(-0.94f, 1.92f + bob * 1.2f + torso, -0.20f, 1.05f, 1.05f);
        p.put(LordArt.S_ROCK);
        p.pop();
        p.push();
        p.at(0.02f, 2.52f + bob * 1.6f + head, 0.05f * M.sin(ph * 1.3f) + lean * 0.6f, 0.72f, 0.72f);
        float lx = p.sx(0, 0.66f), ly = p.sy(0, 0.66f);
        p.put(LordArt.S_LAMP);
        p.pop();
        sword(g, p, lords, 1, 0.92f, 1.95f, hue);
        p.end();
        if (fire > 0.02f) {
            lords.flame(g, lx, ly + 9, 18 + 9 * c, ph + 3, hue, fire, -1);
            g.glow(lx, ly, 70 + 50 * c, M.alpha(hue, (0.40f + 0.25f * c) * fire), true);
            g.glow(gx, gy, 46 + 26 * c, M.alpha(hue, (0.22f + 0.45f * c) * fire), true); // 碑上的字透着光
            for (int i = 0; i < 2; i++) { // 肩上、手上各托着一团火
                float hx = hold[i * 2], hy = hold[i * 2 + 1];
                if (hx == 0) continue;
                float ox = sx + (i == 0 ? -0.92f : 0.92f) * k, oy = sy - (2.95f + bob) * k;
                for (int j = 0; j < 4; j++) {
                    float u = (j + 0.5f) / 4, qx = M.lerp(ox, hx, u) + 5 * M.sin(ph * 6 + j * 2 + i), qy = M.lerp(oy, hy, u) - 20 * M.sin(M.PI * u) + 5 * M.cos(ph * 5 + j);
                    g.glow(qx, qy, 17 - 2 * j, M.alpha(hue, 0.65f * fire), true);
                    g.glow(qx, qy, 6, M.alpha(0xFFF0FFF8, 0.7f * fire), true);
                }
                lords.flame(g, hx, hy, 11 + 4 * c, ph * 1.1f + i * 5, hue, 0.9f * fire, -1);
            }
        }
    }

    private final float[] hold = new float[4];

    /** 飞剑后头拖的光 */
    private void streak(Gfx g, float x, float y) {
        for (int i = 0; i < 4; i++) g.glow(x + 30 + 62 * i, y, 60 - 9 * i, M.alpha(0xFFFF7A30, 0.42f - 0.09f * i), true);
        g.glow(x - 110, y, 90, 0x70FF4A24, false);
    }

    /** 浮着的一口断剑。穿梭的那一阵它自己飞出去，掠过人，再从火里重新冒出来 */
    private void sword(Gfx g, Puppet p, Lords lords, int i, float sx, float sy, int hue) {
        float x = hand[i * 3], y = hand[i * 3 + 1] - 1.0f + 0.07f * M.sin(m.age * 2.3f + i * 2), a = hand[i * 3 + 2], show = M.smooth(0.9f + 0.2f * i, 1.2f + 0.2f * i, built);
        hold[i * 2] = 0;
        if (show <= 0.01f) return;
        y -= 2.2f * (1 - show);
        hold[i * 2] = p.sx(x, y);
        hold[i * 2 + 1] = p.sy(x, y);
        int part = i == 0 ? LordArt.S_BLADE : LordArt.S_BLADE2;
        float natural = i == 0 ? 248.5f * M.PI / 180 : 256.7f * M.PI / 180, size = i == 0 ? 0.80f : 0.88f;
        if (m.act == Mob.SHUTTLE && (m.state == Mob.WIND || m.state == Mob.GO)) {
            float now = m.state == Mob.WIND ? m.t - m.windFor : m.t, s = now - i * Mob.GAP; // 掠过人的那一刻是零
            if (s > -SHUT && s < 0.30f) { // 正飞着：画在画面里它该在的高度上
                boolean second = m.state == Mob.GO && m.beat >= 1;
                int lane = (i == 0) == !second ? m.move : 1 - m.move;
                float fly = -m.off / SK * (s + SHUT) / SHUT, high = (lane == Mob.LOW ? 26 : 132) / SK - 1.0f;
                float ty = M.lerp(y, high, M.smooth(-SHUT, -SHUT * 0.45f, s)), tx = x + fly + (s > 0 ? -s * 6 : 0);
                streak(g, p.sx(tx, ty), p.sy(tx, ty));
                p.push();
                p.at(M.lerp(x, 0, 0) + fly + (s > 0 ? -s * 6 : 0), M.lerp(y, high, M.smooth(-SHUT, -SHUT * 0.45f, s)), M.PI - natural, size, size);
                p.put(part);
                p.pop();
                return;
            }
            if (s >= 0.30f) show = M.smooth(0.45f, 0.75f, s);
        }
        p.push();
        p.at(x, y, a - natural, size * (0.4f + 0.6f * show), size * (0.4f + 0.6f * show));
        p.put(part, i == 0 ? 0.90f : 1, show);
        p.pop();
        p.push(); // 攥着剑柄的石头拳头
        p.at(x, y - 0.02f, a - natural + 0.6f, 0.44f, 0.44f);
        p.put(LordArt.S_ROCK, i == 0 ? 0.86f : 1, show);
        p.pop();
    }
}
