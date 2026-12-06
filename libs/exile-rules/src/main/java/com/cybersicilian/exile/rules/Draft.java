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
 * {@link #PICKS} of them: one stat raise, then another stat raise or a single perk or feat (Ian, 2026-12-04), so
 * every level raises a stat and none takes two perks. The two raises may be the same stat (Ian, 2026-12-04). A raise counts for less the more of one stat there are
 * ({@link Attribute#worth}); there is no cap. The perk and feat cards are drawn by weight, so the draft leans toward discovery: a card no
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

    /** Perk and feat cards one offer lets the player keep; the rest of {@link #PICKS} are stat raises. */
    public static final int PERK_PICKS = 1;

    private Draft() {}

    /** Whether a card key ("attribute:vitality") is a stat raise rather than a perk or feat. */
    public static boolean isStat(String key) {
        return Card.parse(key).map(c -> c.kind() == Kind.ATTRIBUTE).orElse(false);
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

    /** {@code DUPLICATE}: the same perk or feat kept twice. {@code ONE_PERK}: more than {@link #PERK_PICKS} perks and feats were kept while a stat raise was offered. */
    public enum ChooseResult { OK, NOTHING_PENDING, WRONG_COUNT, NOT_OFFERED, DUPLICATE, ONE_PERK }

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

    /**
     * Whether {@code keys} is a valid choice from {@code offer}: {@link #PICKS} offered cards (fewer only when fewer
     * were dealt), a stat raise may come twice but a perk or feat only once, and no more than {@link #PERK_PICKS} of
     * them perks or feats while the offer holds a stat raise.
     */
    public static ChooseResult check(List<String> offer, List<String> keys) {
        if (offer.isEmpty()) return ChooseResult.NOTHING_PENDING;
        if (keys.size() != Math.min(PICKS, offer.size())) return ChooseResult.WRONG_COUNT;
        List<String> perkKeys = keys.stream().filter(k -> !isStat(k)).toList();
        if (perkKeys.stream().distinct().count() != perkKeys.size()) return ChooseResult.DUPLICATE;
        for (String k : keys) if (!offer.contains(k)) return ChooseResult.NOT_OFFERED;
        if (perkKeys.size() > PERK_PICKS && offer.stream().anyMatch(Draft::isStat)) return ChooseResult.ONE_PERK;
        return ChooseResult.OK;
    }
}
