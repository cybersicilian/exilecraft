package com.cybersicilian.exile.rules;

/**
 * Curing at the larder (docs/food-systems.md § The slice, #706). A salted raw cut hung on a larder hook cures by the
 * whole days it hangs in a cool room (cellar rate or colder); days in a warm or hot room cure nothing and age it at the
 * room's rate, as any container does. A cured cut keeps {@link #KEEPS} times as long as the raw cut, is safe to eat
 * raw and counts as a campfire-tier dish. With the Cooking skill's Curing Chamber perk a cured cut left hanging ages:
 * each further {@link #AGE_DAYS} cool days add a grade, up to {@link #MAX_AGED_GRADES}. A cheese wheel hangs too (#2362):
 * it is not salted and needs no cure, so it only ages, from its first cool day. The formed curing chamber (#2374) hangs
 * {@link #CHAMBER_HOOKS_PER_CHAIN} on each of its chains by the same rule. Numbers marked draft are first drafts (README
 * rule 10), recorded in docs/progression/design-calls-food.md.
 */
public final class Curing {
    private Curing() {}

    /** Hooks on one larder. */
    public static final int HOOKS = 4;
    /** Draft: cool days a salted cut hangs before it is cured. */
    public static final double CURE_DAYS = 3;
    /** Draft: a cured cut keeps this many times as long as the raw cut (salt alone keeps 3 times). */
    public static final double KEEPS = 8;
    /**
     * Draft (#2455, design-calls-food.md call 22): a cut salted with saltpeter as well (the pink cure, meat only) keeps
     * this many times as long once cured.
     */
    public static final double NITRE_KEEPS = 16;
    /** Draft (Curing Chamber): further cool days for each grade ageing adds. */
    public static final double AGE_DAYS = 7;
    /** Draft (Curing Chamber): the most grades ageing adds. */
    public static final int MAX_AGED_GRADES = 2;
    /** Draft (curing chamber, #2374): hooks on each chain of a formed curing chamber. */
    public static final int CHAMBER_HOOKS_PER_CHAIN = 4;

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
        return aged(coolDays - CURE_DAYS);
    }

    /** The grades ageing adds to a cheese wheel (#2362): it needs no cure, so it ages from its first cool day; perk only. */
    public static int agedCheeseGrades(double coolDays, boolean curingChamber) {
        return curingChamber ? aged(coolDays) : 0;
    }

    private static int aged(double ageingDays) {
        return (int) Math.min(MAX_AGED_GRADES, Math.floor(Math.max(0, ageingDays) / AGE_DAYS));
    }

    /**
     * The cool days at which a hook's next step comes, for its look-at mark (#2363): the cure for an uncured cut, then,
     * with the perk, each aged grade; 0 when nothing more comes (no perk, or fully aged). A wheel has no cure step.
     */
    public static int nextStep(double coolDays, boolean cheese, boolean curingChamber) {
        if (!cheese && coolDays < CURE_DAYS) return (int) CURE_DAYS;
        if (!curingChamber) return 0;
        double start = cheese ? 0 : CURE_DAYS;
        int grades = aged(coolDays - start);
        return grades >= MAX_AGED_GRADES ? 0 : (int) Math.ceil(start + (grades + 1) * AGE_DAYS);
    }

    /** A cured cut's shelf: {@link #KEEPS} times the raw cut's; a food that never rots is unchanged. */
    public static Spoilage.Shelf curedShelf(Spoilage.Shelf raw) { return curedShelf(raw, false); }

    /** A cured cut's shelf: {@link #NITRE_KEEPS} times the raw cut's with the pink cure ({@code nitre}), else {@link #KEEPS}. */
    public static Spoilage.Shelf curedShelf(Spoilage.Shelf raw, boolean nitre) {
        return raw.rots() ? raw.times(nitre ? NITRE_KEEPS : KEEPS) : raw;
    }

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
