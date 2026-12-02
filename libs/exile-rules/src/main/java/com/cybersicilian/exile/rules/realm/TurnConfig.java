package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.people.BeastKind;
import com.cybersicilian.exile.rules.realm.people.Culture;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The rules' inputs that are not state: the seed, the peoples, the tuning and the beasts' roster (sorted by id). Its
 * hash guards the server's CAS.
 */
public record TurnConfig(int version, long seed, SortedMap<CultureId, Culture> cultures, Tuning tuning,
                         List<BeastKind> beasts) {
    public TurnConfig {
        cultures = Collections.unmodifiableSortedMap(new TreeMap<>(cultures));
        beasts = beasts.stream().sorted(Comparator.comparing(BeastKind::id)).toList();
        for (int i = 1; i < beasts.size(); i++) {
            if (beasts.get(i - 1).id().equals(beasts.get(i).id())) throw new IllegalArgumentException("two beasts " + beasts.get(i).id());
        }
    }

    /** A world without beasts. */
    public TurnConfig(int version, long seed, SortedMap<CultureId, Culture> cultures, Tuning tuning) {
        this(version, seed, cultures, tuning, List.of());
    }

    public BeastKind beast(String id) {
        for (BeastKind k : beasts) if (k.id().equals(id)) return k;
        throw new IllegalArgumentException("unknown beast " + id);
    }

    public Culture culture(CultureId id) {
        Culture c = cultures.get(id);
        if (c == null) throw new IllegalArgumentException("unknown people " + id.v());
        return c;
    }

    /** A stable 64-bit FNV-1a hash of the whole config (records print deterministically, maps are sorted). */
    public long hash() {
        long h = 0xcbf29ce484222325L;
        for (byte b : toString().getBytes(StandardCharsets.UTF_8)) {
            h ^= b;
            h *= 0x100000001b3L;
        }
        return h;
    }
}
