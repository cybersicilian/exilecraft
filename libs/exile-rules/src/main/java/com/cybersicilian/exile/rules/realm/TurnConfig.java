package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.people.Culture;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.SortedMap;
import java.util.TreeMap;

/** The rules' inputs that are not state: the seed, the peoples and the tuning. Its hash guards the server's CAS. */
public record TurnConfig(int version, long seed, SortedMap<CultureId, Culture> cultures, Tuning tuning) {
    public TurnConfig {
        cultures = Collections.unmodifiableSortedMap(new TreeMap<>(cultures));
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
