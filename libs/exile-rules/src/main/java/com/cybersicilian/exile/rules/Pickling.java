package com.cybersicilian.exile.rules;

import java.util.Map;

/**
 * Pickling in a crock (docs/food-systems.md § Keeping it, #980). Vinegar poured into a crock is brine: each bottle
 * covers {@link #COVER} pieces of produce. Produce of one kind goes in as far as the brine covers it, up to
 * {@link #CAPACITY}; the lid goes on by itself when the brine is used up or the crock is full, or by hand. A sealed
 * batch is pickled after {@link #DAYS} whole days in any room: the vinegar keeps it, not the cold. Pickled food keeps
 * {@link Spoilage.Preservation#PICKLED} times as long and is safe to eat raw (pickled herring). Some produce becomes
 * another item when pickled ({@link #BECOMES}): a cucumber comes out a pickle.
 *
 * <p>Salt, the larder's cure and pickling each have one job: salt keeps a raw cut a little longer and readies it for
 * the larder; the larder cures meat and fish in the cold; pickling keeps produce, eggs and fish in vinegar in any room.
 * Numbers marked draft are first drafts (README rule 10), recorded in docs/progression/design-calls-food.md.
 */
public final class Pickling {
    private Pickling() {}

    /** Draft: whole days a sealed batch takes to pickle ("a few days"). */
    public static final long DAYS = 3;
    /** Draft: pieces of produce one bottle of vinegar covers. */
    public static final int COVER = 4;
    /** Draft: the most pieces one crock pickles at once, all of one kind. */
    public static final int CAPACITY = 16;
    /** What pickling stamps: the shelf multiplier is the spoilage rules' (x6). */
    public static final Spoilage.Preservation PRESERVATION = Spoilage.Preservation.PICKLED;

    /** Produce that comes out as another item, by id; an absent target leaves the produce as it is. */
    public static final Map<String, String> BECOMES = Map.of(
            "culturaldelights:cucumber", "culturaldelights:pickle",
            "minecraft:egg", "culturaldelights:pickled_egg");

    /** What {@code id} comes out of the brine as. */
    public static String becomes(String id) { return BECOMES.getOrDefault(id, id); }

    /** A pickled food's shelf: {@link #PRESERVATION} times its own; a food that never rots is unchanged. */
    public static Spoilage.Shelf pickledShelf(Spoilage.Shelf raw) { return PRESERVATION.apply(raw); }

    /** Pickled food as food: safe raw (no poison chance) and at least a campfire-tier dish, as a cured cut. */
    public static Food pickled(Food raw) {
        FoodTier tier = raw.tier().ordinal() < FoodTier.CAMPFIRE.ordinal() ? FoodTier.CAMPFIRE : raw.tier();
        return new Food(raw.id(), raw.calories(), raw.nutrients(), raw.shelf(), tier, 0);
    }

    /**
     * One crock: the pieces in it, the brine left (the pieces it still covers) and the day its lid went on, or
     * {@link #OPEN}. Every change returns a new crock; one that cannot change returns itself.
     */
    public record Crock(int pieces, int brine, long sealedDay) {
        public static final long OPEN = Long.MIN_VALUE;
        public static final Crock EMPTY = new Crock(0, 0, OPEN);

        public boolean sealed() { return sealedDay != OPEN; }

        /** Whether a bottle can go in: the lid is off and the brine does not yet cover a full crock. */
        public boolean takesVinegar() { return !sealed() && pieces + brine < CAPACITY; }

        /** A bottle poured in; brine past a full crock is lost over the rim. */
        public Crock pour() {
            return takesVinegar() ? new Crock(pieces, Math.min(CAPACITY - pieces, brine + COVER), sealedDay) : this;
        }

        /** How many of {@code offered} pieces go in now: none under a lid, else as far as brine and room allow. */
        public int room(int offered) {
            return sealed() ? 0 : Math.max(0, Math.min(offered, Math.min(brine, CAPACITY - pieces)));
        }

        /** {@code n} pieces in (at most {@link #room}); the lid goes on today when the brine is used up or it is full. */
        public Crock add(int n, long today) {
            int in = room(n);
            if (in <= 0) return this;
            Crock c = new Crock(pieces + in, brine - in, OPEN);
            return c.brine <= 0 || c.pieces >= CAPACITY ? c.seal(today) : c;
        }

        /** The lid put on by hand today; nothing to seal in an empty crock. */
        public Crock seal(long today) { return sealed() || pieces <= 0 ? this : new Crock(pieces, brine, today); }

        /** Whether the sealed batch is pickled by {@code today}. */
        public boolean ready(long today) { return sealed() && today - sealedDay >= DAYS; }

        /** How far the batch is, 0..1; an open crock has not begun. */
        public double progress(long today) {
            if (!sealed()) return 0;
            return Math.min(1.0, Math.max(0, today - sealedDay) / (double) DAYS);
        }

        /** The batch taken out: the brine it used is spent, the rest waits for the next batch with the lid off. */
        public Crock emptied() { return new Crock(0, brine, OPEN); }
    }
}
