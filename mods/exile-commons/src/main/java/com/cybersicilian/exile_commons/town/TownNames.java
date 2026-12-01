package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.names.Peoples;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

/**
 * Settler names for towns the world founds on its own (a village whose people turned townsfolk), when the world's
 * geography offers none ({@link PlaceNamer}): the Settler culture's place names from Exile Core's name engine
 * (docs/naming.md), so a town reads like the villages the Founding Record names: Ashford, Brackholm, Wethermere.
 * Seeded, so the same place always gets the same name, and never one already in use. No Minecraft types.
 */
public final class TownNames {
    /** Whose place names a founded town takes, and which part of their naming. */
    public static final String CULTURE = "settler";
    public static final String PART = "place";
    /** Draws before a taken name is made new ("New Ashford"). */
    static final int TRIES = 64;
    /** A town's name when the naming data holds no Settler place names. */
    static final String PLAIN = "Newstead";

    private TownNames() {
    }

    /** A place name of the peoples' Settlers, drawn from the seed and not in taken (case aside). */
    public static String pick(Peoples peoples, long seed, Collection<String> taken) {
        Set<String> used = taken.stream().map(TownNames::key).collect(Collectors.toSet());
        SplittableRandom r = new SplittableRandom(seed);
        String name = Peoples.unique(() -> peoples.word(CULTURE, PART, r), n -> n.isEmpty() || used.contains(key(n)), TRIES);
        if (name.isEmpty()) name = PLAIN;
        if (!used.contains(key(name))) return name;
        String fresh = "New " + name;
        for (int i = 2; used.contains(key(fresh)); i++) fresh = "New " + name + " " + i;
        return fresh;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
