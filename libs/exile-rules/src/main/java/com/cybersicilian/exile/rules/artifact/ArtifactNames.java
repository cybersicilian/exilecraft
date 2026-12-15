package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.Naming;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.LifeEvent;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Artifact names (docs/realms.md R9): an own name coined from syllables, and an epithet from its main material, its
 * form and its most telling deed ({@code Belarth, the Silver Crown of Ashford}). The shown title keeps to the anvil's
 * limit ({@link Naming#MAX_LENGTH}): the deed goes first, then the epithet, never a word cut in half.
 */
final class ArtifactNames {
    private static final String[] HEADS = {"Ael", "Bel", "Cor", "Dun", "Esk", "Fen", "Gal", "Hal", "Ir", "Kel", "Lor",
            "Mar", "Nev", "Or", "Quen", "Rav", "Sel", "Tor", "Ul", "Vey", "Wyn", "Yr", "Ost", "Thal", "Ash", "Brin",
            "Cael", "Dren", "Hesk", "Lys", "Mor", "Sten"};
    private static final String[] MIDS = {"a", "e", "i", "o", "an", "ar", "el", "en", "ir", "or", "un", "ith", "es",
            "al", "om", "ev"};
    private static final String[] TAILS = {"d", "n", "th", "l", "r", "s", "wyn", "mere", "dra", "holt", "ven", "ric",
            "sk", "and", "is", "ow", "ard", "esh", "ion", "ys", "orn", "ell", "ast", "um"};
    /** Deeds that tell more than the others, most telling first. */
    private static final List<Deed> TELLING = List.of(Deed.LOST, Deed.STOLEN, Deed.PLUNDERED, Deed.WAR, Deed.WED,
            Deed.RECOVERED, Deed.TREASURED);

    private ArtifactNames() {}

    /** The longest a name runs once a second middle and tail are added: Halesric and Galirion, never Halesricithast (#1562). */
    static final int MAX_COINED = 9;

    /**
     * A coined own name: one to three syllables, never one in {@code taken}. A second middle and tail are added only
     * where the name stays within {@link #MAX_COINED} letters, so a tail that is a syllable of its own (ion, mere, holt)
     * ends the name.
     */
    static String coin(SplittableRandom rng, Set<String> taken) {
        String name;
        do {
            name = pick(rng, HEADS) + pick(rng, MIDS) + pick(rng, TAILS);
            if (rng.nextBoolean()) {
                String more = pick(rng, MIDS) + pick(rng, TAILS);
                if (name.length() + more.length() <= MAX_COINED) name += more;
            }
        } while (taken.contains(name));
        return name;
    }

    /** The epithet: {@code the Silver Crown} and what its most telling deed (or its house) adds. */
    static String epithet(ArtifactMaterial main, ArtifactForm form, String house, List<LifeEvent> life) {
        String base = base(main, form);
        LifeEvent deed = mostTelling(life);
        if (deed == null) return base + " of " + house;
        return base + switch (deed.deed()) {
            case LOST -> " Lost at " + deed.where();
            case STOLEN -> " Stolen by " + deed.who();
            case PLUNDERED -> " Taken at " + deed.where();
            case WAR -> " of " + deed.where();
            case WED -> " of the " + deed.who() + " Wedding";
            case RECOVERED -> " Come Home";
            case TREASURED -> " of " + deed.who();
        };
    }

    /** The shown title: name and epithet, else name and the epithet's base ({@code the Silver Crown}), else the name. */
    static String title(String name, ArtifactMaterial main, ArtifactForm form, String epithet) {
        String full = name + ", " + epithet;
        String base = name + ", " + base(main, form);
        String fits = full.length() <= Naming.MAX_LENGTH ? full : base.length() <= Naming.MAX_LENGTH ? base : name;
        return Naming.clean(fits).orElse(name);
    }

    /** The most telling deed of a life, the latest of its kind; null for a life with none. */
    static LifeEvent mostTelling(List<LifeEvent> life) {
        for (Deed d : TELLING)
            for (int i = life.size() - 1; i >= 0; i--) if (life.get(i).deed() == d) return life.get(i);
        return null;
    }

    private static String base(ArtifactMaterial main, ArtifactForm form) {
        return "the " + main.word() + " " + form.noun;
    }

    private static String pick(SplittableRandom rng, String[] from) { return from[rng.nextInt(from.length)]; }
}
