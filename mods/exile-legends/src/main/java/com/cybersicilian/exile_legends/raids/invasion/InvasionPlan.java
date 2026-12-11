package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile.rules.defence.Muster;
import com.cybersicilian.exile.rules.defence.RaidRole;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;

/**
 * The invasion's rules with no Minecraft types: when it begins, when the next wave comes, how big a wave is, which
 * side it comes from, how it ends, and which blocks a breacher may break.
 */
public final class InvasionPlan {
    /** A wave that hasn't been cut down this far comes anyway after this long (two minutes). */
    public static final long WAVE_TICKS = 2400;
    /** The next wave comes once the one on the field is down to this share of its points. */
    public static final double WAVE_BREAK = 0.3;
    /** Each extra player watching adds this share to every group, up to {@link #MAX_SCALE} (exile-rules' {@link Muster}). */
    public static final double PER_PLAYER = Muster.PER_PLAYER;
    public static final double MAX_SCALE = Muster.MAX_SCALE;
    /** Breachers break blocks no tougher than planks and doors (3.0); stone (6.0) holds. */
    public static final float BREACH_RESISTANCE = 3.0F;
    /** Sappers dig through blocks softer than stone bricks (6.0): a footing of these, or water or lava, stops them. */
    public static final float SAP_RESISTANCE = com.cybersicilian.exile.rules.defence.Assault.SAP_RESISTANCE;
    /** Each wave comes from this far round the town from the last (135 degrees), so one wall isn't enough. */
    public static final double SIDE_STEP = Math.PI * 3 / 4;
    /** Town safety won on victory and lost on defeat (0 to 100). */
    public static final double SAFETY_WON = 10, SAFETY_LOST = 15;
    /** A heralded invasion that couldn't begin (nobody near the town) is dropped after this many days. */
    public static final int HERALD_LAPSE_DAYS = 3;

    public enum Step { NONE, NEXT_WAVE, WON, LOST, FADED }

    /** A leader dragged further than this from the town's centre walks home and heals (BossArena's leash, #1166). */
    public static final double LEADER_LEASH = 80;
    /** The share of a hit a stack-fed leader takes while its stack smokes over the line (#1166). */
    public static final float FED_SHARE = 0.5F;
    /** A blinking leader (the Gleaning's elder) shows its tell from this share of the way out with the stack (#1166). */
    public static final double BLINK_TELL = 0.6;

    private InvasionPlan() {
    }

    /** Bearings tried round a town for a lander's landing point (#1172): one every 22.5 degrees. */
    public static final int LANDING_BEARINGS = 16;
    /** A landing is looked for no nearer the town's centre than this, so landers come ashore at its edge. */
    public static final int SHORE_INNER = 16;
    /** An invader within this many blocks of a target block strikes it once a check (#1172). */
    public static final double STRIKE_REACH = 2.5;

    /**
     * Where one bearing meets the shore (#1172), walking in from {@code outer} blocks out to {@code inner}: the first
     * dry distance after water, or -1 when the bearing starts on land (no sea that way) or never comes ashore.
     */
    public static int shore(IntPredicate wet, int outer, int inner) {
        return shore(wet, r -> false, outer, inner);
    }

    /**
     * As {@link #shore(IntPredicate, int, int)}, but a harbour boom on the water on the way in ({@code boomed}, #1295)
     * closes the bearing: no lander comes ashore behind a boom. A boom on dry ground past the shore doesn't count.
     */
    public static int shore(IntPredicate wet, IntPredicate boomed, int outer, int inner) {
        if (boomed.test(outer) || !wet.test(outer)) return -1;
        for (int r = outer - 1; r >= inner; r--) {
            if (boomed.test(r)) return -1;
            if (!wet.test(r)) return r;
        }
        return -1;
    }

    /** The crack shown on a target block after {@code hits} of its {@code health} blows: 0 to 9. */
    public static int crack(int hits, int health) {
        return Math.max(0, Math.min(9, hits * 10 / Math.max(1, health)));
    }

    /** Vanilla's moon phase with no light: {@code day % 8 == 4}. */
    public static final int NEW_MOON = 4;

    /**
     * Whether an invasion that comes {@code when} may be heralded on {@code day}: it comes the next night (#1240), or
     * the next daylight for a day one (#2978). A summoned one never is: only its toll calls it (#1171). A first-on one
     * is heralded like a night one once its first has come.
     */
    public static boolean heralds(InvasionDefinition.When when, long day) {
        if (when == InvasionDefinition.When.SUMMONED || when == InvasionDefinition.When.SIEGE) return false;
        return when != InvasionDefinition.When.NEW_MOON || Math.floorMod(day + 1, 8) == NEW_MOON;
    }

    /** Tolls heard within this many ticks of each other (five seconds) ring together (#1171). */
    public static final long TOLL_WINDOW = 100;
    /** A toll is heard by the town it rings in, or the nearest town centre within this many blocks. */
    public static final double TOLL_REACH = 48;

    /** One toll heard at a town: the sound's id, where it rang ({@code BlockPos.asLong}), how loud, and when. */
    public record Toll(String sound, long pos, double volume, long tick) {
    }

    /**
     * How loud the toll at a town is now (#1171): over the tolls of {@code sounds} heard in the last
     * {@link #TOLL_WINDOW} ticks, the loudest from each place, added up. Ringing one bell again is still one bell.
     */
    public static double loudness(List<Toll> heard, List<String> sounds, long now) {
        Map<Long, Double> byPlace = new HashMap<>();
        for (Toll t : heard) {
            if (now - t.tick() > TOLL_WINDOW || !sounds.contains(t.sound())) continue;
            byPlace.merge(t.pos(), t.volume(), Math::max);
        }
        double sum = 0;
        for (double v : byPlace.values()) sum += v;
        return sum;
    }

    /**
     * The waves an invasion under way will send in all: its own count, or, once its last toll has rung or dawn has
     * come on a summoned night ({@code stopAt}, else -1), no more than it has sent by then (#1171).
     */
    public static int lastWave(int waveCount, int stopAt) {
        return stopAt < 0 ? waveCount : Math.min(waveCount, stopAt);
    }

    /** A heralded invasion begins on the first night after the day it was heralded. */
    public static boolean begins(long heraldDay, long day, boolean night) {
        return night && day > heraldDay;
    }

    /** As {@link #begins(long, long, boolean)}, but a {@code day} invasion begins in the first daylight after it (#2978). */
    public static boolean begins(InvasionDefinition.When when, long heraldDay, long day, boolean night) {
        return when == InvasionDefinition.When.DAY ? !night && day > heraldDay : begins(heraldDay, day, night);
    }

    /**
     * One check of an invasion under way.
     *
     * @param wavesSent      waves spawned so far
     * @param waveCount      waves in the definition
     * @param fieldPoints    points still alive in the last wave sent
     * @param fieldTotal     points that wave was sent with
     * @param ticksSinceWave since the last wave was sent
     * @param alive          invaders still alive (any wave)
     * @param killedPoints   points killed so far
     * @param sentPoints     points sent so far
     * @param day            today
     * @param startDay       the day it began
     */
    public static Step step(int wavesSent, int waveCount, int fieldPoints, int fieldTotal, long ticksSinceWave,
                            int alive, int killedPoints, int sentPoints, long day, long startDay) {
        return step(wavesSent, waveCount, fieldPoints, fieldTotal, ticksSinceWave, alive, killedPoints, sentPoints,
                day, startDay, false);
    }

    /**
     * As {@link #step(int, int, int, int, long, int, int, int, long, long)}, with the realm-siege win rule (#1910,
     * Ian 2026-12-02): holding until the second dawn ({@code day >= startDay + 2}) wins a siege rather than losing it.
     */
    public static Step step(int wavesSent, int waveCount, int fieldPoints, int fieldTotal, long ticksSinceWave,
                            int alive, int killedPoints, int sentPoints, long day, long startDay, boolean siege) {
        if (day >= startDay + 2 && alive > 0) return siege ? Step.WON : Step.LOST;
        if (wavesSent < waveCount) {
            boolean broken = fieldPoints <= fieldTotal * WAVE_BREAK;
            return wavesSent == 0 || broken || ticksSinceWave >= WAVE_TICKS ? Step.NEXT_WAVE : Step.NONE;
        }
        if (alive > 0) return Step.NONE;
        // Everyone sent is dead or gone: a victory if the defenders did the killing, else it melted away.
        return sentPoints > 0 && killedPoints * 2 >= sentPoints ? Step.WON : Step.FADED;
    }

    /**
     * Whether a leader is fed: only a stack-fed one, while the air of the chunk round its stack ({@code pressure}, 0
     * to 1) is at or over its line. Cleaning the stack (a scrubber, or shutting it down) starves it.
     */
    public static boolean fed(InvasionDefinition.Verb verb, double pressure, double line) {
        return verb == InvasionDefinition.Verb.STACK_FED && pressure >= line;
    }

    /**
     * Which of {@code tricks} tricks a crater leader takes in the crater keyed {@code crater} (its start chunk, packed):
     * the same crater always gives the same trick, and neighbouring craters are spread over the table (#1166).
     */
    public static int craterTrick(int tricks, long crater) {
        if (tricks <= 0) throw new IllegalArgumentException("no tricks to take");
        long h = crater * 0x9E3779B97F4A7C15L;
        return Math.floorMod((int) (h ^ (h >>> 32)), tricks);
    }

    /** How many of a group come, with {@code players} watching. */
    public static int count(int base, int players) {
        return (int) Math.ceil(base * Muster.scale(players));
    }

    /** The angle (radians, 0 = east) wave {@code wave} comes from, given where the first came from. */
    public static double side(int wave, double first) {
        double a = (first + wave * SIDE_STEP) % (Math.PI * 2);
        return a < 0 ? a + Math.PI * 2 : a;
    }

    /** Whether a breacher may break a block: not unbreakable, and no tougher than planks. */
    public static boolean breakable(float hardness, float blastResistance) {
        return hardness >= 0 && blastResistance <= BREACH_RESISTANCE;
    }

    /**
     * The herald's words for the roles a night brings, the line's fighters going without saying: "climbers, sappers and
     * archers"; empty for fighters alone.
     */
    public static String roleWords(Collection<RaidRole> roles) {
        List<String> w = new ArrayList<>();
        for (RaidRole r : RaidRole.values()) if (r != RaidRole.FIGHTER && roles.contains(r)) w.add(word(r));
        if (w.size() <= 1) return w.isEmpty() ? "" : w.get(0);
        return String.join(", ", w.subList(0, w.size() - 1)) + " and " + w.get(w.size() - 1);
    }

    private static String word(RaidRole r) {
        return switch (r) {
            case FIGHTER -> "fighters";
            case RANGED -> "archers";
            case SHIELD -> "shield bearers";
            case BREACHER -> "breachers";
            case CLIMBER -> "climbers";
            case SAPPER -> "sappers";
            case FLIER -> "fliers";
            case THIEF -> "thieves";
            case ARSONIST -> "fire-throwers";
            case LANDER -> "landing parties";
            case ERUPTER -> "burrowers";
            case BOMBARD -> "bombards";
        };
    }

    /** Eight-point compass word for an angle (0 = east, clockwise in Minecraft's x/z). */
    public static String compass(double angle) {
        String[] words = {"east", "southeast", "south", "southwest", "west", "northwest", "north", "northeast"};
        int i = (int) Math.round(angle / (Math.PI / 4)) & 7;
        return words[i];
    }
}
