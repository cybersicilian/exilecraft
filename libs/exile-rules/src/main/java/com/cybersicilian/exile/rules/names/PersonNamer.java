package com.cybersicilian.exile.rules.names;

import java.util.random.RandomGenerator;

/** Whole names for people of one population ({@link Peoples#namer}); tests hand the rules a lambda instead. */
@FunctionalInterface
public interface PersonNamer {
    String name(Sex sex, RandomGenerator rng);
}
