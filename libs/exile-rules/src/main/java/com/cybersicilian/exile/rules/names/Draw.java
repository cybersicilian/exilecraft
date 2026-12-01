package com.cybersicilian.exile.rules.names;

import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * One name being drawn: the random source, the culture whose parts it reads, the kin culture a mixed heritage takes
 * its family name from, whose name it is, words fixed by the caller (a sibling's family, the town as {@code place}),
 * and how deep part references have gone (a guard against a part that names itself).
 */
public record Draw(RandomGenerator rng, Culture culture, Culture kin, Sex sex, Map<String, String> fixed,
                   Spelling spelling, int depth) {
    static final int MAX_DEPTH = 8;

    public Draw {
        fixed = Map.copyOf(fixed);
    }

    /** A word of the named part: fixed by the caller, else drawn from the kin culture (family) or this one. */
    public String part(String name) {
        String f = fixed.get(name);
        if (f != null) return f;
        if (depth >= MAX_DEPTH) return "";
        if (kin != culture && Culture.KIN_PARTS.contains(name) && kin.has(name)) {
            return kin.word(name, new Draw(rng, kin, kin, sex, fixed, spelling, depth + 1));
        }
        return culture.word(name, new Draw(rng, culture, kin, sex, fixed, spelling, depth + 1));
    }
}
