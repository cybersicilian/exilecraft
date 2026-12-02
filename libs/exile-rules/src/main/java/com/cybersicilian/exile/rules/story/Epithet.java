package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.people.TraitTag;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The one name a player's deeds earn them (Ian's card, 2026-12-01: "Earned epithets"; docs/exile-ai.md §
 * Relationships, #1696): "the Kinslayer", "the Merciful", "Oathbreaker". It carries the realm's traits, so figures
 * read it as they read each other's ({@link #regard}); {@code weight} is how heavily it sits, and only a weightier one
 * replaces it ({@link Renown}). {@code key} is a lang key the play side tells.
 */
public record Epithet(String key, Set<TraitTag> traits, int weight) {
    public Epithet {
        traits = Set.copyOf(traits);
    }

    /** How a figure of these traits regards the bearer, -2..2: a just reeve cools to a cruel name, a crafty one warms. */
    public int regard(Set<TraitTag> figure) {
        return TraitTag.affinity(figure, traits);
    }

    /** Earned once the player has done {@code count} deeds of these kinds, all told. */
    public record Rule(Epithet epithet, Set<Deed.Kind> deeds, int count) {
        public Rule {
            deeds = Set.copyOf(deeds);
        }

        boolean met(Map<Deed.Kind, Integer> tally) {
            return deeds.stream().mapToInt(k -> tally.getOrDefault(k, 0)).sum() >= count;
        }
    }

    /** The pack's table, lightest first; the play side may load its own in the same shape. */
    public static List<Rule> defaults() {
        return List.of(
                rule("faithful", 30, 3, EnumSet.of(TraitTag.PIOUS), Deed.Kind.ARTIFACT_RETURNED,
                        Deed.Kind.ARTIFACT_LAID),
                rule("beastslayer", 30, 2, EnumSet.of(TraitTag.PROUD), Deed.Kind.BEAST_SLAIN),
                rule("generous", 30, 3, EnumSet.of(TraitTag.GENEROUS), Deed.Kind.TOWN_RELIEVED,
                        Deed.Kind.TITHE_REMITTED),
                rule("grasping", 35, 2, EnumSet.of(TraitTag.GREEDY), Deed.Kind.ARTIFACT_KEPT,
                        Deed.Kind.ARTIFACT_RANSOMED),
                rule("peacemaker", 35, 2, EnumSet.of(TraitTag.HUMBLE), Deed.Kind.PEACE_CARRIED,
                        Deed.Kind.PACT_OFFERED),
                rule("merciful", 40, 2, EnumSet.of(TraitTag.JUST, TraitTag.GENEROUS), Deed.Kind.FIGURE_ATONED,
                        Deed.Kind.WEREGILD_PAID),
                rule("just", 45, 2, EnumSet.of(TraitTag.JUST), Deed.Kind.BETRAYER_EXPOSED, Deed.Kind.CLAIM_PROVEN),
                rule("sly", 45, 2, EnumSet.of(TraitTag.CRAFTY, TraitTag.GREEDY), Deed.Kind.PROOF_BURIED,
                        Deed.Kind.BARGAIN_KEPT),
                rule("kingmaker", 50, 3, EnumSet.of(TraitTag.AMBITIOUS), Deed.Kind.CLAIM_BACKED,
                        Deed.Kind.CLAIM_PRESSED),
                rule("kinslayer", 60, 3, EnumSet.of(TraitTag.CRUEL), Deed.Kind.FIGURE_SLAIN),
                rule("oathbreaker", 80, 1, EnumSet.of(TraitTag.CRAFTY, TraitTag.CRUEL), Deed.Kind.OATH_BROKEN));
    }

    private static Rule rule(String name, int weight, int count, Set<TraitTag> traits, Deed.Kind... deeds) {
        return new Rule(new Epithet("epithet.player." + name, traits, weight), Set.of(deeds), count);
    }
}
