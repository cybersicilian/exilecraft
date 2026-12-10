package com.cybersicilian.exile.rules.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * The bosses' trophy parts as a ladder (docs/progression/combat-classes.md § Trophy parts by boss, #2984): each ladder
 * boss drops one Tinkers part made for one {@link FightArchetype}, on its rung of the boss ladder. A fighter whose
 * most-trained archetype is the part's takes it; the others take the boss's material and core as usual. The
 * Tinker-Smith trades a part for another boss's part of the same rung for coin, so nobody farms a boss for the wrong
 * part. {@code P} is whatever names a part (an id in tests, a stack's description in the game).
 */
public final class TrophyLadder {
    private TrophyLadder() {}

    /** One boss's trophy: the part, who it is for, and its rung (the act of the boss's fight). */
    public record Trophy<P>(String boss, P part, FightArchetype archetype, int rung) {
    }

    /** Every other trophy on {@code held}'s rung, in ladder order: what the Tinker-Smith can swap it for. */
    public static <P> List<Trophy<P>> swapsFor(Trophy<P> held, List<Trophy<P>> ladder) {
        List<Trophy<P>> out = new ArrayList<>();
        for (Trophy<P> t : ladder) if (t.rung() == held.rung() && !t.equals(held)) out.add(t);
        return out;
    }

    /**
     * The trophy a swap of {@code held} gives: the next one on its rung after it in ladder order, wrapping round, so
     * pressing again walks the whole rung. Empty when the rung has no other.
     */
    public static <P> Optional<Trophy<P>> nextSwap(Trophy<P> held, List<Trophy<P>> ladder) {
        List<Trophy<P>> rung = new ArrayList<>();
        for (Trophy<P> t : ladder) if (t.rung() == held.rung()) rung.add(t);
        int at = rung.indexOf(held);
        if (rung.size() < 2 || at < 0) return Optional.empty();
        return Optional.of(rung.get((at + 1) % rung.size()));
    }

    /** The trophy on the ladder whose part {@code is} accepts, if any. */
    public static <P> Optional<Trophy<P>> find(List<Trophy<P>> ladder, Predicate<P> is) {
        for (Trophy<P> t : ladder) if (is.test(t.part())) return Optional.of(t);
        return Optional.empty();
    }

    /** The coin a swap costs: {@code perRung} for each rung, so a late part costs more to trade. */
    public static long swapFee(Trophy<?> held, long perRung) {
        return Math.max(1, perRung) * Math.max(1, held.rung());
    }
}
