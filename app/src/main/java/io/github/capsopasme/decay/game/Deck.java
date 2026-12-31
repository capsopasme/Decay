package io.github.capsopasme.decay.game;

/**
 * 伪随机洗牌袋（零分配、纯位掩码）：
 * 保证玩家在单局与跨局中尽量体验到全部不同的场景、道具、BOSS、精英与地形，
 * 抽空一轮重置时也会避开上一轮末尾项，避免连续重复；支持单 int 持久化至 Platform。
 */
final class Deck {
    private final int count;
    private final int fullMask;
    private final String key;
    private int seen;
    private int last = -1;

    Deck(int count, String key) {
        this.count = count;
        this.fullMask = count >= 31 ? 0x7FFFFFFF : (1 << count) - 1;
        this.key = key;
    }

    void load(Skim.Platform p) {
        if (key == null || p == null || count > 24) return;
        int packed = p.load(key);
        if (packed == 0) return;
        seen = packed & fullMask;
        int prev = (packed >>> 24) & 0x7F;
        last = prev > 0 && prev <= count ? prev - 1 : -1;
    }

    void reset() {
        seen = 0;
        last = -1;
    }

    private void save(Skim.Platform p, boolean persist) {
        if (!persist || key == null || p == null || count > 24) return;
        int packed = (seen & 0x00FFFFFF) | (((last + 1) & 0x7F) << 24);
        p.save(key, packed);
    }

    int draw(Rng rng, Skim.Platform p, boolean persist) {
        return draw(rng, p, persist, -1, 0f, 0);
    }

    /** 仅预览一个未抽过的项（用于标题界面背景），不消耗也不改动洗牌袋状态 */
    int peek(Rng rng) {
        if (count <= 1) return 0;
        int avail = fullMask & ~seen;
        if (avail == 0) avail = fullMask & ~(last >= 0 ? (1 << last) : 0);
        if (avail == 0) avail = fullMask;
        int n = Integer.bitCount(avail);
        int target = rng.below(n);
        for (int i = 0; i < count; i++) {
            if ((avail & (1 << i)) == 0) continue;
            if (target-- == 0) return i;
        }
        return 0;
    }

    /**
     * 从洗牌袋中抽取一项：
     * @param preferred  主题偏好项（如场景主宰 Boss），仅当其在本轮尚未出现时才按 prefChance 优先
     * @param prefChance 主题偏好触发概率
     * @param forbidMask 尽量避开的位掩码（如当前场景、已装备技能）
     */
    int draw(Rng rng, Skim.Platform p, boolean persist, int preferred, float prefChance, int forbidMask) {
        if (count <= 1) return 0;
        int avail = fullMask & ~seen & ~forbidMask;
        if (avail == 0) {
            int rem = fullMask & ~seen;
            if (rem != 0) {
                avail = rem;
            } else {
                seen = 0;
                int noRepeat = last >= 0 ? (1 << last) : 0;
                avail = fullMask & ~forbidMask & ~noRepeat;
                if (avail == 0) avail = fullMask & ~noRepeat;
                if (avail == 0) avail = fullMask;
            }
        }
        int pick;
        if (preferred >= 0 && preferred < count && (avail & (1 << preferred)) != 0 && rng.next() < prefChance) {
            pick = preferred;
        } else {
            int n = Integer.bitCount(avail);
            int target = rng.below(n);
            pick = 0;
            for (int i = 0; i < count; i++) {
                if ((avail & (1 << i)) == 0) continue;
                if (target-- == 0) {
                    pick = i;
                    break;
                }
            }
        }
        seen |= (1 << pick);
        if ((seen & fullMask) == fullMask) seen = 0;
        last = pick;
        save(p, persist);
        return pick;
    }

    /**
     * 带权重的局内伪随机抽取（用于地形段 Course）：
     * 优先在“当前已解锁且本轮未见过”的候选中按权重抽取；全见过后清空已解锁子集的标记再开新一轮。
     */
    int drawWeighted(Rng rng, float[] weights, int openMask) {
        if (openMask == 0) return 0;
        int avail = openMask & ~seen;
        if (avail == 0) {
            seen &= ~openMask;
            int noRepeat = last >= 0 ? (1 << last) : 0;
            avail = openMask & ~noRepeat;
            if (avail == 0) avail = openMask;
        }
        float sum = 0;
        for (int i = 0; i < count; i++) if ((avail & (1 << i)) != 0) sum += weights[i];
        float r = rng.next() * sum;
        int pick = 0;
        for (int i = 0; i < count; i++) {
            if ((avail & (1 << i)) == 0) continue;
            pick = i;
            r -= weights[i];
            if (r <= 0) break;
        }
        seen |= (1 << pick);
        last = pick;
        return pick;
    }
}
