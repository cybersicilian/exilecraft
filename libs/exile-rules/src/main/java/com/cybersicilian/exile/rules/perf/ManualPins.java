package com.cybersicilian.exile.rules.perf;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Which settings the player has set by hand, so Auto leaves them alone. A setting is pinned once its value differs
 * from what Auto last applied; it stays pinned until the player picks a fixed profile. Settings are named by key
 * ({@code render_distance}, {@code shaders}) and their values compared as text. Pure: no Minecraft classes.
 */
public final class ManualPins {
    private ManualPins() {}

    /**
     * The pins after looking at the game: the old ones, plus every setting whose value now differs from the one Auto
     * last applied. A setting missing from either map (a mod that is gone, an older save) pins nothing.
     */
    public static Set<String> update(Set<String> pinned, Map<String, String> applied, Map<String, String> current) {
        Set<String> out = new TreeSet<>(pinned);
        applied.forEach((key, set) -> {
            String now = current.get(key);
            if (now != null && !now.equals(set)) out.add(key);
        });
        return Collections.unmodifiableSet(out);
    }
}
