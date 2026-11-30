package com.cybersicilian.exile.rules.killcam;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Which kills earn a kill cam. A killing blow is scored by what made it remarkable (its feats); only a blow worth
 * {@link #THRESHOLD} or more is a kill shot, so one feat alone rarely makes it: a 60-block shot does, a 45-block
 * headshot does, a mace smash that one-shots a 100-health mob does, five kills in a breath do. A boss's last blow
 * always does. The client then shows one "every so often" ({@link #due}): bosses always, the rest only once its
 * player's own cooldown has run out, so the cam stays rare even in a long fight.
 */
public final class KillShot {
    /** Points a blow needs to be a kill shot. */
    public static final int THRESHOLD = 60;
    /** Range in blocks where a projectile kill starts to count as a long shot. */
    public static final double LONG_SHOT = 40.0;
    /** A headshot only counts from this far: point blank is not a feat. */
    public static final double HEADSHOT_RANGE = 12.0;
    /** A one-blow kill only counts on a victim with at least this much health. */
    public static final float ONE_BLOW_HEALTH = 30.0F;
    /** Kills of hostiles within this many ticks of each other are one streak. */
    public static final int STREAK_TICKS = 40;

    /** What can make a kill remarkable, in the order a headline is preferred when two score the same. */
    public enum Feat { BOSS, LONG_SHOT, MULTI_KILL, ONE_BLOW, HEADSHOT, AERIAL }

    /**
     * The facts of one killing blow, read by the server at the moment it lands.
     *
     * @param boss         the victim is a boss
     * @param projectile   the blow came from a projectile (arrow, bolt, trident, thrown or cast missile)
     * @param distance     blocks from the killer to the victim
     * @param headshot     a projectile struck the victim's head
     * @param oneBlow      the victim was at full health before this blow
     * @param victimHealth the victim's maximum health
     * @param streak       hostile kills in the killer's current streak, this one included
     * @param airborne     the killer was falling or gliding when the blow landed
     */
    public record Blow(boolean boss, boolean projectile, double distance, boolean headshot, boolean oneBlow,
            float victimHealth, int streak, boolean airborne) {}

    /** A blow's score, the feat that names it, and every feat it scored, best first. */
    public record Verdict(int score, Feat headline, List<Feat> feats) {
        public boolean isKillShot() { return score >= THRESHOLD; }
    }

    private KillShot() {}

    /** Scores a blow. A blow with no feats scores 0 and has no headline. */
    public static Verdict judge(Blow b) {
        Map<Feat, Integer> points = new EnumMap<>(Feat.class);
        if (b.boss()) points.put(Feat.BOSS, 100);
        if (b.projectile() && b.distance() >= LONG_SHOT)
            points.put(Feat.LONG_SHOT, (int) Math.min(80, 40 + (b.distance() - LONG_SHOT)));
        if (b.streak() >= 3) points.put(Feat.MULTI_KILL, Math.min(80, 35 + 15 * (b.streak() - 3)));
        if (b.oneBlow() && b.victimHealth() >= ONE_BLOW_HEALTH)
            points.put(Feat.ONE_BLOW, 25 + (int) Math.min(30, b.victimHealth() / 5));
        if (b.projectile() && b.headshot() && b.distance() >= HEADSHOT_RANGE) points.put(Feat.HEADSHOT, 25);
        if (b.airborne()) points.put(Feat.AERIAL, 20);
        List<Feat> feats = new ArrayList<>(points.keySet());
        feats.sort(Comparator.comparing((Feat f) -> -points.get(f)).thenComparing(Enum::ordinal));
        int score = points.values().stream().mapToInt(Integer::intValue).sum();
        return new Verdict(score, feats.isEmpty() ? null : feats.get(0), List.copyOf(feats));
    }

    /**
     * Whether the client shows this kill shot now: a boss always; anything else once {@code cooldownTicks} have
     * passed since the last cam shown ({@code lastShown < 0} means none yet).
     */
    public static boolean due(Verdict v, long now, long lastShown, long cooldownTicks) {
        if (!v.isKillShot()) return false;
        if (v.feats().contains(Feat.BOSS) || lastShown < 0) return true;
        return now - lastShown >= cooldownTicks;
    }

    /** Hostile kills within {@link #STREAK_TICKS} of the one before: one per killer. */
    public static final class Streak {
        private long last = Long.MIN_VALUE;
        private int count;

        /** Counts a hostile kill at {@code tick}, returning the streak it makes. */
        public int kill(long tick) {
            count = last != Long.MIN_VALUE && tick - last <= STREAK_TICKS ? count + 1 : 1;
            last = tick;
            return count;
        }

        /** The streak a non-hostile kill at {@code tick} would stand on, without adding to it. */
        public int current(long tick) {
            return last != Long.MIN_VALUE && tick - last <= STREAK_TICKS ? count : 0;
        }
    }
}
