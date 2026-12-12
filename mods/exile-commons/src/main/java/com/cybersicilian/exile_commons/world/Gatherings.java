package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.DayPlan;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Town gatherings (#1902): a wedding at the square, mourners at a grave, a cell met by night (#3346). Whoever calls
 * one (Legends' family and dead glue, the Vigil) names the town, the spot, the hours and who comes; {@link FolkDay}
 * walks them there and holds them close while it lasts, in place of their day. Kept in memory only: a gathering lasts
 * a few hours of one day, and a restart ends it.
 */
public final class Gatherings {
    /** How far from the spot a crowd stands: inside eight blocks of it, with a block to spare. */
    public static final int CROWD_ROAM = 6;
    /** How close the ones it is for stand (the couple): at the spot, side by side. */
    public static final int CLOSE_ROAM = 1;

    private static final List<Gathering> HELD = new CopyOnWriteArrayList<>();

    private Gatherings() {
    }

    /**
     * One gathering.
     *
     * @param id    its own id, so whoever watches it can count who came once
     * @param kind  what it is ("wedding", "funeral"), the key its memories and lines are picked by
     * @param town  the town whose people come
     * @param at    where they stand, on the ground
     * @param phase the part of the day it is held in (a wedding at the market hour), or null for any waking hour
     * @param from  game time it opens
     * @param until game time it ends
     * @param roam  how far from {@code at} the crowd stands
     * @param who   who comes; empty for the whole town but the watch and those who keep a post away
     * @param close who stands at the spot itself ({@link #CLOSE_ROAM}); they come whoever else does
     */
    public record Gathering(UUID id, String kind, UUID town, BlockPos at, @Nullable DayPlan.Phase phase, long from,
                            long until, int roam, Set<UUID> who, Set<UUID> close) {
        public Gathering {
            who = Set.copyOf(who);
            close = Set.copyOf(close);
        }

        /** Whether this person comes: named, at the spot, or one of a whole town that is not on duty. */
        public boolean comes(UUID person, boolean onDuty) {
            return close.contains(person) || who.contains(person) || (who.isEmpty() && !onDuty);
        }

        /** Open at this game time, whatever the hour. */
        public boolean open(long gameTime) {
            return gameTime >= from && gameTime < until;
        }

        /**
         * Held now for someone at this part of their day: open, and it is its hour. One with no hour is held while they
         * are awake; one held at {@link DayPlan.Phase#SLEEP} (the Vigil's night meeting, #3346) keeps those it is for
         * up and out of bed.
         */
        public boolean held(long gameTime, DayPlan.Phase now) {
            return open(gameTime) && (phase == null ? now != DayPlan.Phase.SLEEP : phase == now);
        }

        /** How far from the spot this person stands. */
        public int roam(UUID person) {
            return close.contains(person) ? CLOSE_ROAM : roam;
        }
    }

    /** Calls a gathering; it holds until its {@code until}. */
    public static void call(Gathering g) {
        HELD.add(g);
    }

    /** The gatherings not yet over at this game time; those over are dropped. */
    public static List<Gathering> held(long gameTime) {
        HELD.removeIf(g -> gameTime >= g.until());
        return List.copyOf(HELD);
    }

    /** Ends every gathering of a town at once (a test's tidy-up, or a town gone). */
    public static void end(UUID town) {
        HELD.removeIf(g -> g.town().equals(town));
    }

    /**
     * The gathering a person stands at now, the first called: one of their town's, held at this part of their day,
     * that they come to. Empty for most of the day.
     */
    public static Optional<Gathering> at(@Nullable UUID town, UUID person, boolean onDuty, DayPlan.Phase now, long gameTime) {
        if (town == null || HELD.isEmpty()) return Optional.empty();
        return held(gameTime).stream()
                .filter(g -> g.town().equals(town) && g.held(gameTime, now) && g.comes(person, onDuty)).findFirst();
    }

    /**
     * The window of a town's next market hour, as game times {@code [from, until)}: from its start, early by the most
     * anyone keeps their day off the bell ({@link DayPlan#MAX_OFFSET}), to its end, late by the same. A town already at
     * its market hour gets tomorrow's: "the next market hour".
     */
    public static long[] nextMarketHour(ServerLevel level, SettlementData.Town town) {
        long dayTime = Math.floorMod(TownClock.dayTime(level, town), 24000L);
        long toStart = Math.floorMod(MARKET_START - dayTime, 24000L);
        if (toStart == 0) toStart = 24000L;
        long start = level.getGameTime() + toStart;
        return new long[] {start - DayPlan.MAX_OFFSET, start + (MARKET_END - MARKET_START) + DayPlan.MAX_OFFSET};
    }

    /** The market hour's bounds in the day's ticks, as {@link DayPlan#at} keeps them. */
    static final long MARKET_START = 9000, MARKET_END = 11000;
}
