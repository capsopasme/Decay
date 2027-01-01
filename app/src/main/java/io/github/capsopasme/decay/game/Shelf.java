package io.github.capsopasme.decay.game;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * 一场终极一战用的图：进场时几张一起解（一张张来要卡半秒），换另一场时整架退掉，两场的图不同时占着显存。
 */
final class Shelf implements Assets.Loader {
    static final String[] KID = {"k_body", "k_pose", "k_giant", "k_marbles", "y_toys", "y_yard", "y_far", "y_far2", "y_mid"},
            GORE = {"g_elder", "g_prime", "g_gale", "g_casket", "g_altar", "gore_far", "gore_surge", "gore_mid", "gore_floor_t", "g_shot1", "g_shot2"};

    private final Assets.Loader from;
    private final Map<String, Tex> ready = new HashMap<>();
    private final List<Tex> all = new ArrayList<>();

    Shelf(Assets.Loader from, String... names) {
        this.from = from;
        Tex[] got = new Tex[names.length];
        IntStream.range(0, names.length).parallel().forEach(i -> got[i] = from.load(names[i]));
        for (int i = 0; i < names.length; i++) {
            ready.put(names[i], got[i]);
            all.add(got[i]);
        }
    }

    @Override
    public Tex load(String name) {
        Tex t = ready.get(name);
        if (t == null) {
            ready.put(name, t = from.load(name));
            all.add(t);
        }
        return t;
    }

    /** 都用完了 */
    void clear() {
        for (Tex t : all) from.free(t);
        all.clear();
        ready.clear();
    }
}
