package com.cybersicilian.exile.rules.names;

import java.util.Map;
import java.util.random.RandomGenerator;

/** Whole names for people of one population ({@link Peoples#namer}); tests hand the rules a lambda instead. */
@FunctionalInterface
public interface PersonNamer {
    String name(Sex sex, RandomGenerator rng);

    /**
     * A whole name with the family name the people's custom put in it ({@link Peoples#named}), fixed words standing
     * in for parts ({@code family} for a parent's). A namer that knows no custom names no family.
     */
    default Peoples.Named named(Sex sex, RandomGenerator rng, Map<String, String> fixed) {
        return new Peoples.Named(name(sex, rng), "");
    }
}
