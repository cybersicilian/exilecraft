package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile.rules.defence.Muster;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_legends.raids.DeathCause;
import com.cybersicilian.exile_legends.raids.RaidDirector;
import com.cybersicilian.exile_legends.raids.Trick;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * One invasion's record at one town (docs/invasions-and-defense.md, Scaling and fairness, "Repeats"; #1909), kept like
 * a band leader's. A repeat after a win comes one {@link Muster#PER_STEP} step bigger, at most {@link Muster#MAX_STEPS},
 * and brings the {@link Trick} that answers how most of its force died ({@link DeathCause#lesson}). A repeat after a
 * loss comes at the same size with the same trick. No Minecraft types.
 */
public final class InvasionRecord {
    /** Repeat steps it has grown by at this town: 0 the first time, at most {@link Muster#MAX_STEPS}. */
    public int steps;
    /** The answer it brings next time; NONE until it has lost a fight here. */
    public Trick trick = Trick.NONE;
    public int won;
    public int lost;

    /** The key a record is saved under: the invasion's id and the town's. */
    public static String key(String invasion, UUID town) {
        return invasion + "|" + town;
    }

    /** The town beat it: next time it comes a step bigger with the answer to how most of it died. */
    public void beaten(Map<DeathCause, Integer> losses) {
        won++;
        steps = Math.min(Muster.MAX_STEPS, steps + 1);
        trick = DeathCause.worst(losses).lesson();
    }

    /** It took the town: next time it comes as it was. */
    public void sacked() {
        lost++;
    }

    /** A wave's count of a file's group, scaled for the players and grown by the repeat {@code steps}. */
    public static int grown(int count, int steps) {
        return Muster.budget(count, 1, steps);
    }

    /** The role a trick turns part of each wave's fighters into, if it turns any (fire ward wards them all). */
    public static Optional<RaidRole> role(Trick trick) {
        return switch (trick) {
            case SHIELDS -> Optional.of(RaidRole.SHIELD);
            case RANGED -> Optional.of(RaidRole.RANGED);
            case CLIMBERS -> Optional.of(RaidRole.CLIMBER);
            case SAPPERS -> Optional.of(RaidRole.SAPPER);
            case NONE, FIRE_WARD -> Optional.empty();
        };
    }

    /**
     * The roles a wave's group of {@code count} comes as: a group of fighters is changed by the trick as a band's is
     * ({@link RaidDirector#band}); any other group keeps its role.
     */
    public static List<RaidRole> roles(RaidRole role, int count, Trick trick) {
        if (role != RaidRole.FIGHTER) return Collections.nCopies(count, role);
        return RaidDirector.band(count, trick);
    }

    /**
     * Whether wave {@code w} (from 0) carries the standard-bearer: the last of {@code last} waves (rule: the last wave
     * carries one). A night that stops at dawn names its bearer when it stops instead.
     */
    public static boolean bearerWave(int w, int last) {
        return w == last - 1;
    }
}
