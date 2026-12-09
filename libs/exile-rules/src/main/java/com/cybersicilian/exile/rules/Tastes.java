package com.cybersicilian.exile.rules;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;

/**
 * Tastes by species (#1791, Ian's card 2026-12-05; DCSS-style): each playable species has foods it relishes and foods
 * it can't stomach. A relished food enters the stomach at a little more quality, a disliked one at less. Fixed by
 * species: no rolls, no cravings. A species with no palate has no tastes.
 *
 * <p>A palate names foods by <i>marks</i>, the same strings a food is described by when eaten: an item id
 * ({@code minecraft:apple}), an item tag ({@code #c:foods/raw_meat}) or a food tier ({@code tier:complex}). The most
 * specific mark decides (an item over a tag over a tier), so a palate can relish a tag and still refuse one item in
 * it; at the same specificity, dislike wins.
 */
public final class Tastes {
    private Tastes() {}

    /** Draft: a relished food counts for this much more in the stomach. */
    public static final double RELISH = 1.15;
    /** Draft: a food the species can't stomach counts for this much. */
    public static final double DISLIKE = 0.7;

    /** What a diner makes of a food. */
    public enum Taste {
        RELISH(Tastes.RELISH), PLAIN(1.0), DISLIKE(Tastes.DISLIKE);

        private final double factor;

        Taste(double factor) { this.factor = factor; }

        /** The share of a meal's quality this taste leaves: 1.15, 1.0, 0.7. */
        public double factor() { return factor; }

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** The mark for an item tag. */
    public static String tag(String tagId) { return "#" + tagId; }

    /** The mark for a food tier. */
    public static String tier(FoodTier tier) { return "tier:" + tier.id(); }

    /** How specific a mark is: a tier 0, a tag 1, an item 2. */
    static int specificity(String mark) {
        if (mark.startsWith("tier:")) return 0;
        return mark.startsWith("#") ? 1 : 2;
    }

    /** One species' palate: the marks it relishes and the marks it can't stomach. */
    public record Palate(Set<String> relish, Set<String> dislike) {
        public static final Palate NONE = new Palate(Set.of(), Set.of());

        public Palate {
            relish = relish == null ? Set.of() : Set.copyOf(relish);
            dislike = dislike == null ? Set.of() : Set.copyOf(dislike);
        }

        public boolean isEmpty() { return relish.isEmpty() && dislike.isEmpty(); }

        /** What this palate makes of a food described by {@code marks} (its item id, tags and tier). */
        public Taste taste(Collection<String> marks) {
            if (isEmpty() || marks == null) return Taste.PLAIN;
            int rel = -1, dis = -1;
            for (String m : marks) {
                if (relish.contains(m)) rel = Math.max(rel, specificity(m));
                if (dislike.contains(m)) dis = Math.max(dis, specificity(m));
            }
            if (rel < 0 && dis < 0) return Taste.PLAIN;
            return dis >= rel ? Taste.DISLIKE : Taste.RELISH;
        }
    }
}
