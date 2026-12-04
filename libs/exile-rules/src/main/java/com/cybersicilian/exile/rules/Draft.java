package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * The level-up draft (Ian, 2026-11-29). Nobody sees the skill list or the perk trees: each character level past the
 * first deals one offer of up to {@link #STATS} stat boosts (attributes) and up to {@link #PERKS} perks and feats
 * the character is eligible for (always that many when that many are eligible), and the player keeps
 * {@link #PICKS} of them. The perk and feat cards are drawn by weight, so the draft leans toward discovery: a card no
 * player in the world has ever picked weighs {@link #WORLD_NEW_WEIGHT}x, one this player has never been dealt
 * {@link #UNSEEN_WEIGHT}x, both together multiply. Knacks fill the perk and feat slots too few perks and feats leave
 * empty ({@link Feats}). Pure rules: the caller supplies the eligible cards, the world's
 * picked set, the player's seen set and the random source.
 */
public final class Draft {
    /** Stat boosts dealt per offer (all of them while there are only three attributes). */
    public static final int STATS = 3;
    /** Perk and feat cards dealt per offer, when that many are eligible. */
    public static final int PERKS = 3;
    /** Cards kept from each offer. */
    public static final int PICKS = 2;
    /** Weight of a card no player in the world has picked yet. */
    public static final double WORLD_NEW_WEIGHT = 4.0;
    /** Weight of a card this player has never been dealt. */
    public static final double UNSEEN_WEIGHT = 2.0;
    /** Buying off a background's flaw spends this many whole offers (both picks of each). */
    public static final int FLAW_BUYOFF_DRAFTS = 1;

    /** The most stat boosts a character may take by level 999 (Ian, 2 Dec 2026). */
    public static final int STAT_CAP = 240;

    private Draft() {}

    /**
     * How many stat boosts a character may take: {@link #STAT_CAP}, or fewer when more would leave no picks for every
     * perk and feat ({@link #PICKS} for each level past the first, #1824).
     */
    public static int statBudget(int perks, int feats) {
        return Math.max(0, Math.min(STAT_CAP, PICKS * (CharacterLevel.MAX_LEVEL - 1) - perks - feats));
    }

    public enum Kind {
        ATTRIBUTE, PERK, FEAT;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** One card of an offer: an attribute id, a perk node id ("mining.tap_test") or a feat id ("night_eyes"). */
    public record Card(Kind kind, String id) {
        /** The stable key a card is saved and sent as, e.g. "perk:mining.tap_test". */
        public String key() { return kind.id() + ":" + id; }

        public static Optional<Card> parse(String key) {
            int colon = key == null ? -1 : key.indexOf(':');
            if (colon <= 0 || colon == key.length() - 1) return Optional.empty();
            for (Kind k : Kind.values()) {
                if (k.id().equals(key.substring(0, colon))) return Optional.of(new Card(k, key.substring(colon + 1)));
            }
            return Optional.empty();
        }

        public static Card of(Attribute a) { return new Card(Kind.ATTRIBUTE, a.id()); }
    }

    public enum ChooseResult { OK, NOTHING_PENDING, WRONG_COUNT, NOT_OFFERED, DUPLICATE }

    /** The weight a perk or feat card is drawn with. Stat cards are dealt plainly. */
    public static double weight(Card card, Set<String> worldPicked, Set<String> seen) {
        double w = 1.0;
        if (!worldPicked.contains(card.key())) w *= WORLD_NEW_WEIGHT;
        if (!seen.contains(card.key())) w *= UNSEEN_WEIGHT;
        return w;
    }

    /**
     * Deals one offer: {@link #STATS} attributes picked at random (all of them while there are three), then up to
     * {@link #PERKS} of {@code eligible} drawn by {@link #weight} without replacement.
     */
    public static List<Card> deal(Collection<Attribute> stats, Collection<Card> eligible, Set<String> worldPicked,
                                  Set<String> seen, RandomGenerator rng) {
        return deal(stats, STATS, eligible, worldPicked, seen, rng);
    }

    /** {@link #deal} with at most {@code statCards} stat boosts. */
    public static List<Card> deal(Collection<Attribute> stats, int statCards, Collection<Card> eligible,
                                  Set<String> worldPicked, Set<String> seen, RandomGenerator rng) {
        return deal(stats, statCards, eligible, List.of(), worldPicked, seen, rng);
    }

    /**
     * {@link #deal} where {@code filler} (knacks, {@link Feats}) fills the perk and feat slots {@code eligible} leaves
     * empty, drawn by the same weights: a perk or feat is never pushed out by a filler card.
     */
    public static List<Card> deal(Collection<Attribute> stats, int statCards, Collection<Card> eligible,
                                  Collection<Card> filler, Set<String> worldPicked, Set<String> seen, RandomGenerator rng) {
        List<Card> out = new ArrayList<>();
        List<Attribute> statPool = new ArrayList<>(stats);
        for (int i = 0; i < statCards && !statPool.isEmpty(); i++) {
            out.add(Card.of(statPool.remove(statPool.size() == 1 ? 0 : rng.nextInt(statPool.size()))));
        }
        out.sort((a, b) -> Integer.compare(Attribute.byId(a.id()).map(Enum::ordinal).orElse(0),
                Attribute.byId(b.id()).map(Enum::ordinal).orElse(0)));
        int drawn = draw(new ArrayList<>(eligible), PERKS, out, worldPicked, seen, rng);
        draw(new ArrayList<>(filler), PERKS - drawn, out, worldPicked, seen, rng);
        return out;
    }

    /** Draws up to {@code n} cards of {@code pool} by {@link #weight} without replacement into {@code out}; returns how many. */
    private static int draw(List<Card> pool, int n, List<Card> out, Set<String> worldPicked, Set<String> seen,
                            RandomGenerator rng) {
        int drawn = 0;
        for (; drawn < n && !pool.isEmpty(); drawn++) {
            double total = 0;
            for (Card c : pool) total += weight(c, worldPicked, seen);
            double roll = rng.nextDouble() * total;
            int pick = pool.size() - 1;
            for (int j = 0; j < pool.size(); j++) {
                roll -= weight(pool.get(j), worldPicked, seen);
                if (roll < 0) {
                    pick = j;
                    break;
                }
            }
            out.add(pool.remove(pick));
        }
        return drawn;
    }

    /** Whether {@code keys} is a valid choice from {@code offer}: {@link #PICKS} distinct offered cards (fewer only when fewer were dealt). */
    public static ChooseResult check(List<String> offer, List<String> keys) {
        if (offer.isEmpty()) return ChooseResult.NOTHING_PENDING;
        if (keys.size() != Math.min(PICKS, offer.size())) return ChooseResult.WRONG_COUNT;
        if (keys.stream().distinct().count() != keys.size()) return ChooseResult.DUPLICATE;
        for (String k : keys) if (!offer.contains(k)) return ChooseResult.NOT_OFFERED;
        return ChooseResult.OK;
    }
}
