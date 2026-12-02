package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.model.Beast;

import java.util.SplittableRandom;

/**
 * Spells a beast's name (docs/lore-generation.md rule 4): a {@code given} word of the people who named it (the first
 * to suffer it) in the Peoples data, drawn from the world seed and the beast, so a world always spells it the same
 * way. Empty while no one has named it, or when that people has no naming data.
 */
public final class BeastNames {
    private static final int SALT = 0xBEA57;

    private BeastNames() {
    }

    public static String spell(Peoples peoples, long seed, Beast b) {
        return b.namer().map(n -> peoples.word(n.v(), "given",
                new SplittableRandom(Dice.hash(seed, b.id().v(), 0, SALT)))).orElse("");
    }
}
