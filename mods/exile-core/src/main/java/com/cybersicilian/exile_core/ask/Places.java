package com.cybersicilian.exile_core.ask;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The radiant errands' places and leads (#2726), filled by the mods that know them: a {@link Provider} names the places
 * near a town an errand can send a player to clear (Legends: raid chiefs' camps, the delves the history left), and a
 * {@link Leads} source names what a high-star errand points to (a generated questline, a delve and its story). The mod
 * that sees a place cleared calls {@link #cleared}; every promised CLEAR errand on it counts, for the player and their
 * party near them. Nothing here knows a camp or a delve.
 */
public final class Places {
    /** The places of one kind near a town. */
    public interface Provider {
        /** The places within {@code reach} blocks of {@code centre} in {@code dimension}, still standing to be cleared. */
        List<Errand.Place> near(MinecraftServer server, String dimension, BlockPos centre, double reach);
    }

    /** What a high-star errand can point to, and what happens when the player is pointed there. */
    public interface Leads {
        /** The id of what the giver in {@code town} at {@code centre} could point to now, or empty. */
        Optional<String> lead(MinecraftServer server, UUID town, String dimension, BlockPos centre);

        /** What the giver says when pointing to {@code lead}, or empty when this source doesn't know it. */
        Optional<Component> say(MinecraftServer server, String lead);

        /** The player was pointed to {@code lead}: its source may raise a hook, pin it or open it for them. */
        default void pointed(ServerPlayer player, String lead) {
        }
    }

    private static final List<Provider> PROVIDERS = new CopyOnWriteArrayList<>();
    private static final List<Leads> LEADS = new CopyOnWriteArrayList<>();

    private Places() {
    }

    public static void register(Provider p) {
        PROVIDERS.add(p);
    }

    public static void register(Leads l) {
        LEADS.add(l);
    }

    /** Every place within {@code reach} of {@code centre}, nearest first. */
    public static List<Errand.Place> near(MinecraftServer server, String dimension, BlockPos centre, double reach) {
        List<Errand.Place> out = new ArrayList<>();
        for (Provider p : PROVIDERS) out.addAll(p.near(server, dimension, centre, reach));
        out.sort(Comparator.comparingDouble(pl -> distance(pl, centre)));
        return out;
    }

    public static double distance(Errand.Place p, BlockPos centre) {
        double dx = p.x() - centre.getX(), dz = p.z() - centre.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The first lead any source has for a giver's town. */
    public static Optional<String> lead(MinecraftServer server, UUID town, String dimension, BlockPos centre) {
        for (Leads l : LEADS) {
            Optional<String> out = l.lead(server, town, dimension, centre);
            if (out.isPresent()) return out;
        }
        return Optional.empty();
    }

    /** What a giver says to point to {@code lead}, from the source that knows it; empty when none does. */
    public static Optional<Component> say(MinecraftServer server, String lead) {
        for (Leads l : LEADS) {
            Optional<Component> out = l.say(server, lead);
            if (out.isPresent()) return out;
        }
        return Optional.empty();
    }

    /** Passes the pointing on to every source (the one that knows the lead acts on it). */
    public static void pointed(ServerPlayer player, String lead) {
        for (Leads l : LEADS) l.pointed(player, lead);
    }

    /**
     * {@code player} cleared the place {@code placeId}: every promised CLEAR errand on it counts, theirs and their party's
     * near them (a clear is shared, {@link Ask.Share#PARTY}).
     */
    public static void cleared(ServerPlayer player, String placeId) {
        long today = WorldCalendar.today(player.server);
        Errands book = Errands.get(player.server);
        for (ServerPlayer p : Fellows.partyNear(player, player.position(), 64)) count(book, Characters.id(p), placeId, today);
    }

    private static void count(Errands book, UUID who, String placeId, long today) {
        for (Map.Entry<String, Errands.Promise> e : book.promises(who).entrySet()) {
            Ask a = e.getValue().ask();
            if (a.kind() == Ask.Kind.CLEAR && a.want().equals(placeId) && a.stands(today)) book.count(who, e.getKey(), 1);
        }
    }
}
