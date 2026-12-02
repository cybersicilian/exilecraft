package com.cybersicilian.exile.rules.realm.calc;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.model.Site;

import java.util.SplittableRandom;

/**
 * Spells the names a site has borne (docs/lore-generation.md rule 4): each is a word of its people's {@code place}
 * part in the Peoples data (#1540: lists, syllables, phonemes, Markov chains), drawn from the world seed, the site and
 * which of its names it is, so a world always spells its places the same way. The ledger keeps only who named it and
 * when; empty when that people has no naming data.
 */
public final class SiteNames {
    private static final int SALT = 0x51735;

    private SiteNames() {
    }

    /** The site's {@code i}th name (0 its first). */
    public static String spell(Peoples peoples, long seed, Site s, int i) {
        Site.Name n = s.names().get(i);
        return peoples.word(n.people().v(), "place", new SplittableRandom(Dice.hash(seed, s.id().v(), i, SALT)));
    }

    /** The name it bears now; empty when it has none. */
    public static String current(Peoples peoples, long seed, Site s) {
        return s.names().isEmpty() ? "" : spell(peoples, seed, s, s.names().size() - 1);
    }
}
