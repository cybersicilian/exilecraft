package com.cybersicilian.exile_core.ask;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.cue.Marks;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * Every quest giver's asks in one place (#2490 M4, {@link Ask}). Each system that asks things of players (Legends'
 * reeve, Commons' commissions, wanted notices, callings, undertakings, errands) registers one {@link Source}; the mark
 * over a giver's head ({@link Marks}) and a board's page read only this, so no system marks its givers on its own.
 */
public final class Asks {
    /** One system's asks. */
    public interface Source {
        /** What {@code giver} asks of {@code player} now (an empty list when they ask nothing). */
        Collection<Ask> of(ServerPlayer player, Entity giver);

        /** Whether {@code player} could hand {@code ask} in right now (holds the goods, the photo, the proof). */
        default boolean canHandIn(ServerPlayer player, Ask ask) {
            return false;
        }

        /** Hands {@code ask} in for {@code player} (goods taken, reward paid); false when it can't be now. */
        default boolean handIn(ServerPlayer player, Entity giver, Ask ask) {
            return false;
        }

        /** {@code player} takes {@code ask} on: a promise its source may hold them to. */
        default void take(ServerPlayer player, Entity giver, Ask ask) {
        }

        /**
         * The asks {@code player} has taken on and not yet met, still standing, wherever the givers are: what the quest
         * tracker shows (#2683). A source whose asks are never taken on returns none.
         */
        default Collection<Held> held(ServerPlayer player) {
            return List.of();
        }
    }

    /**
     * An ask a player has taken on, as the quest tracker shows it (#2683): who asked, where to go (a town's name, or
     * empty), the thing wanted as an icon with how many, and whether the player could hand it in now.
     */
    public record Held(Ask ask, Component giver, Component where, ItemStack icon, boolean ready) {
    }

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

    static {
        Marks.register(Asks::mark);
    }

    private Asks() {
    }

    public static void register(Source source) {
        SOURCES.add(source);
    }

    /** Everything {@code giver} asks of {@code player}, relief first, as a board lists it. */
    public static List<Ask> of(ServerPlayer player, Entity giver) {
        List<Ask> out = new ArrayList<>();
        for (Source s : SOURCES) out.addAll(s.of(player, giver));
        out.sort(Comparator.comparing(Ask::kind));
        return out;
    }

    /** Every ask {@code player} has taken on, from every source: those ready to hand in first, then soonest due. */
    public static List<Held> held(ServerPlayer player) {
        List<Held> out = new ArrayList<>();
        for (Source s : SOURCES) out.addAll(s.held(player));
        out.sort(Comparator.comparing((Held h) -> !h.ready()).thenComparingLong(h -> h.ask().due()));
        return out;
    }

    /**
     * Hands in everything {@code giver} asks that {@code player} can meet now, as talk or a board does in one action;
     * returns how many went in.
     */
    public static int handIn(ServerPlayer player, Entity giver) {
        long day = WorldCalendar.today(player.server);
        int n = 0;
        for (Source s : SOURCES) {
            for (Ask a : s.of(player, giver)) {
                if (a.stands(day) && s.canHandIn(player, a) && s.handIn(player, giver, a)) n++;
            }
        }
        return n;
    }

    /** {@code player} takes on every ask {@code giver} offers that they can't hand in yet (a promise to come back). */
    public static void take(ServerPlayer player, Entity giver) {
        long day = WorldCalendar.today(player.server);
        for (Source s : SOURCES) {
            for (Ask a : s.of(player, giver)) if (a.stands(day) && !s.canHandIn(player, a)) s.take(player, giver, a);
        }
    }

    private static Marks.Mark mark(ServerPlayer player, Entity giver) {
        long day = WorldCalendar.today(player.server);
        Marks.Mark best = Marks.Mark.NONE;
        for (Source s : SOURCES) {
            Ask.Phase p = Ask.phase(s.of(player, giver), day, a -> s.canHandIn(player, a));
            Marks.Mark m = p == Ask.Phase.READY ? Marks.Mark.READY : p == Ask.Phase.OFFER ? Marks.Mark.OFFER : Marks.Mark.NONE;
            if (m.compareTo(best) > 0) best = m;
        }
        return best;
    }
}
