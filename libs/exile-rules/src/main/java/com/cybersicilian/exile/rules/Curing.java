package com.cybersicilian.exile.rules;

/**
 * Curing at the larder (docs/food-systems.md § The slice, #706). A salted raw cut hung on a larder hook cures by the
 * whole days it hangs in a cool room (cellar rate or colder); days in a warm or hot room cure nothing and age it at the
 * room's rate, as any container does. A cured cut keeps {@link #KEEPS} times as long as the raw cut, is safe to eat
 * raw and counts as a campfire-tier dish. With the Cooking skill's Curing Chamber perk a cured cut left hanging ages:
 * each further {@link #AGE_DAYS} cool days add a grade, up to {@link #MAX_AGED_GRADES}. Numbers marked draft are first
 * drafts (README rule 10), recorded in DESIGN-CALLS.
 */
public final class Curing {
    private Curing() {}

    /** Hooks on one larder. */
    public static final int HOOKS = 4;
    /** Draft: cool days a salted cut hangs before it is cured. */
    public static final double CURE_DAYS = 3;
    /** Draft: a cured cut keeps this many times as long as the raw cut (salt alone keeps 3 times). */
    public static final double KEEPS = 8;
    /** Draft (Curing Chamber): further cool days for each grade ageing adds. */
    public static final double AGE_DAYS = 7;
    /** Draft (Curing Chamber): the most grades ageing adds. */
    public static final int MAX_AGED_GRADES = 2;

    /** Whether a room cures: cellar rate or colder. */
    public static boolean cool(Spoilage.Storage room) { return room.rate() <= Spoilage.Storage.CELLAR.rate(); }

    /**
     * One hook's cut: the day it was last brought up to date, the cool days it has hung, the days of ageing the rooms
     * gave it (each day times the room's rate) and the days it has hung in all.
     */
    public record Hook(long lastDay, double coolDays, double keptDays, long hungDays) {
        /** A cut hung today. */
        public static Hook hung(long today) { return new Hook(today, 0, 0, 0); }

        /** The hook brought up to {@code today} in {@code room}: cool days cure, every day ages at the room's rate. */
        public Hook advance(long today, Spoilage.Storage room) {
            long days = today - lastDay;
            if (days <= 0) return this;
            return new Hook(today, coolDays + (cool(room) ? days : 0), keptDays + days * room.rate(), hungDays + days);
        }

        public boolean cured() { return coolDays >= CURE_DAYS; }

        /** How far the cure is, 0..1. */
        public double progress() { return Math.min(1.0, coolDays / CURE_DAYS); }

        /**
         * The batch day of a cut taken down uncured: it aged only {@code keptDays} of the {@code hungDays} it hung, so
         * a cool room moves its day later and a hot one earlier, in whole days (as {@link Spoilage#leaveStorage}).
         */
        public long settledBatchDay(long batchDay) {
            double gained = hungDays - keptDays;
            return batchDay + (long) (gained >= 0 ? Math.floor(gained) : -Math.floor(-gained));
        }
    }

    /** The grades ageing adds to a cured cut: none without the Curing Chamber perk or before the cure. */
    public static int agedGrades(double coolDays, boolean curingChamber) {
        if (!curingChamber || coolDays < CURE_DAYS) return 0;
        return (int) Math.min(MAX_AGED_GRADES, Math.floor((coolDays - CURE_DAYS) / AGE_DAYS));
    }

    /** A cured cut's shelf: {@link #KEEPS} times the raw cut's; a food that never rots is unchanged. */
    public static Spoilage.Shelf curedShelf(Spoilage.Shelf raw) { return raw.rots() ? raw.times(KEEPS) : raw; }

    /** A cured cut as food: safe raw (no poison chance) and at least a campfire-tier dish. */
    public static Food cured(Food raw) {
        FoodTier tier = raw.tier().ordinal() < FoodTier.CAMPFIRE.ordinal() ? FoodTier.CAMPFIRE : raw.tier();
        return new Food(raw.id(), raw.calories(), raw.nutrients(), raw.shelf(), tier, 0);
    }

    /** The hook to take down first: the most cured filled one; -1 when every hook is empty. */
    public static int pick(Hook[] hooks) {
        int best = -1;
        for (int i = 0; i < hooks.length; i++) {
            if (hooks[i] != null && (best < 0 || hooks[i].coolDays() > hooks[best].coolDays())) best = i;
        }
        return best;
    }

    /** The first empty hook; -1 when the larder is full. */
    public static int free(Hook[] hooks) {
        for (int i = 0; i < hooks.length; i++) if (hooks[i] == null) return i;
        return -1;
    }
}
