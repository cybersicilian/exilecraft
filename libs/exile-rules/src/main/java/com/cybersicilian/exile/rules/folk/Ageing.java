package com.cybersicilian.exile.rules.folk;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Townsfolk grow old (#1898, docs/plans/npc-deepening.md phase 1). Ian, 2026-12-02: a short life counted on
 * <b>seen days</b> (days a player is near the town, as {@code story.Tension} counts them, so an empty server ages
 * nobody): a grown townsperson turns elder after about a year ({@link #ELDER_AT} seen days) and dies of age within
 * the next year ({@link #LIFE_AFTER}); specialists are spared. An elder works at half output ({@link #WORK_ELDER})
 * and mentors at half the usual skill gap. A founder's trade passes to their eldest grown child in town
 * ({@link #heir}), or the trade opens. Pure: the world glue counts the days, rolls and buries.
 */
public final class Ageing {
    /** Seen days grown before they are an elder: a year of the calendar. */
    public static final int ELDER_AT = 168;
    /** Seen days as an elder by which everyone not spared has died of age. */
    public static final int LIFE_AFTER = 168;
    /** An elder's share of a day's output. */
    public static final double WORK_ELDER = 0.5;
    /**
     * Sets how the daily odds rise: day {@code d} of old age has odds {@code (d + 1) / RISE}, so about half have died
     * by day 100 and about one in seven reaches {@link #LIFE_AFTER}, when it is certain.
     */
    static final double RISE = LIFE_AFTER * LIFE_AFTER / 4.0;
    /** A newcomer arriving grown has already lived up to this many seen days (most arrive young). */
    static final int ARRIVE_UP_TO = ELDER_AT + LIFE_AFTER / 4;

    public enum Stage { CHILD, GROWN, ELDER }

    private Ageing() {}

    /** Their stage from whether Commons counts them a child and their seen days grown. */
    public static Stage stage(boolean child, int age) {
        if (child) return Stage.CHILD;
        return elder(age) ? Stage.ELDER : Stage.GROWN;
    }

    public static boolean elder(int age) {
        return age >= ELDER_AT;
    }

    /** The day they turn elder: the day they say they are slowing down. */
    public static boolean turnsElder(int age) {
        return age == ELDER_AT;
    }

    /** Today's odds of dying of age with {@code age} seen days grown; nil for the young and the spared. */
    public static double deathChance(int age, boolean spared) {
        if (spared || !elder(age)) return 0;
        int into = age - ELDER_AT;
        if (into >= LIFE_AFTER) return 1;
        return Math.min(1, (into + 1) / RISE);
    }

    /** Whether they die of age today, {@code roll} uniform in [0, 1). */
    public static boolean diesToday(int age, boolean spared, double roll) {
        return roll < deathChance(age, spared);
    }

    /** Their share of a day's output. */
    public static double workFactor(int age) {
        return elder(age) ? WORK_ELDER : 1;
    }

    /** The skill gap at which a mentor takes an apprentice: halved when the mentor is an elder. */
    public static int mentorGap(int gap, int mentorAge) {
        return elder(mentorAge) ? Math.max(1, gap / 2) : gap;
    }

    /**
     * Seen days a newcomer who arrives grown has already lived: most arrive young, a few close to old age, none past
     * the first quarter of it, so a new town does not lose its first settlers at once.
     */
    public static int arrivalAge(Random r) {
        double u = r.nextDouble();
        return (int) Math.floor(u * u * ARRIVE_UP_TO);
    }

    /** A child of the dead who could take up their trade: grown, living in their town, and in no role of their own. */
    public record Kin(UUID id, long born, boolean grown, boolean inTown, boolean keepsRole) {}

    /** Who takes up a founder's trade: the eldest grown child in town in no role of their own, or none (it opens). */
    public static Optional<UUID> heir(List<Kin> children) {
        return children.stream().filter(k -> k.grown() && k.inTown() && !k.keepsRole())
                .min(Comparator.comparingLong(Kin::born).thenComparing(Kin::id)).map(Kin::id);
    }
}
