package com.cybersicilian.exile.rules.work;

/**
 * A paid lesson from a townsperson better at their trade than you (Ian, 2026-12-03: "sufficiently skilled NPCs should
 * also be able to teach you skills (for a price) too"). The same limits as learning by watching ({@link Watching}):
 * only someone {@link Watching#GAP} levels above you teaches, and a wider gap teaches more up to
 * {@link Watching#GAP_CAP}. A lesson is worth a long watch; one a teacher a day. Pure rule, no Minecraft.
 */
public final class Lessons {
    /** XP a lesson gives at a ten-level gap. */
    public static final double LESSON_XP = 25;
    /** Copper a lesson costs per level of the teacher, before the price level. */
    public static final double COPPER_PER_LEVEL = 2;

    /** What a lesson gives and costs; {@code NONE} when the teacher has nothing to teach you. */
    public record Lesson(double xp, long price) {
        public static final Lesson NONE = new Lesson(0, 0);

        public boolean offered() {
            return xp > 0;
        }
    }

    private Lessons() {}

    /** A lesson from a teacher at {@code teacherLevel} to a learner at {@code learnerLevel}, at {@code priceLevel}. */
    public static Lesson offer(int teacherLevel, int learnerLevel, double priceLevel) {
        int t = clamp(teacherLevel), gap = t - clamp(learnerLevel);
        if (gap < Watching.GAP) return Lesson.NONE;
        double xp = LESSON_XP * Math.min(gap, Watching.GAP_CAP) / 10.0;
        long price = Math.max(1, (long) Math.ceil(COPPER_PER_LEVEL * t * Math.max(0, priceLevel) - 1e-9));
        return new Lesson(xp, price);
    }

    private static int clamp(int level) {
        return Math.max(1, Math.min(StationPace.MAX_LEVEL, level));
    }
}
