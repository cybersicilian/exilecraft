package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.ask.Places;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.RaidLeader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The places Legends knows, offered to radiant errands (#2726, Exile Core's {@link Places}): an escaped raid chief's
 * camp ({@code lair:<leader>}, cleared when the chief dies, see {@code RaidManager.onDeath}) and the delves the history
 * left ({@code delve:<site>}, cleared when a player stands in its heart, the deepest room). A delve is also what a
 * high-star errand points to: the giver tells what the history left there, in the delve's own lines, so the everyday
 * errand leads into the generated place and its story. When undertakings run in play (#1660) the lead can raise the
 * Director's hook instead.
 */
public final class RadiantPlaces {
    private static final String LAIR = "lair:", DELVE = "delve:";
    private static final int EVERY = 40;

    private RadiantPlaces() {
    }

    public static void init() {
        Places.register((Places.Provider) RadiantPlaces::near);
        Places.register(new Places.Leads() {
            @Override
            public Optional<String> lead(MinecraftServer server, UUID town, String dimension, BlockPos centre) {
                return delves(server, dimension, centre, 3000).stream().findFirst().map(Errand.Place::id);
            }

            @Override
            public Optional<Component> say(MinecraftServer server, String lead) {
                return RadiantPlaces.say(server, lead);
            }
        });
        NeoForge.EVENT_BUS.addListener(RadiantPlaces::tick);
    }

    /** A raid chief's camp cleared: the chief is dead at {@code player}'s hand. */
    public static void chiefKilled(ServerPlayer player, UUID leader) {
        Places.cleared(player, LAIR + leader);
    }

    static List<Errand.Place> near(MinecraftServer server, String dimension, BlockPos centre, double reach) {
        List<Errand.Place> out = new ArrayList<>(lairs(server, dimension, centre, reach));
        out.addAll(delves(server, dimension, centre, reach));
        return out;
    }

    private static List<Errand.Place> lairs(MinecraftServer server, String dimension, BlockPos centre, double reach) {
        List<Errand.Place> out = new ArrayList<>();
        for (RaidLeader l : RaidData.get(server).leaders.values()) {
            if (l.status != RaidLeader.Status.ESCAPED || !l.hasLair) continue;
            String dim = SettlementData.get(server).town(l.town).map(t -> t.dimension).orElse("minecraft:overworld");
            Errand.Place p = new Errand.Place(LAIR + l.id, "lair", l.name + "'s camp", dim, l.lairX, l.lairZ);
            if (dim.equals(dimension) && Places.distance(p, centre) <= reach) out.add(p);
        }
        return out;
    }

    private static List<Errand.Place> delves(MinecraftServer server, String dimension, BlockPos centre, double reach) {
        List<Errand.Place> out = new ArrayList<>();
        if (!"minecraft:overworld".equals(dimension)) return out;
        for (DelvePlanned d : DelveData.get(server).delves()) {
            String kind = d.delve().kind().name().toLowerCase(Locale.ROOT);
            Errand.Place p = new Errand.Place(DELVE + d.site(), kind, "the old " + kind.replace('_', ' '), dimension, d.x(), d.z());
            if (Places.distance(p, centre) <= reach) out.add(p);
        }
        out.sort((a, b) -> Double.compare(Places.distance(a, centre), Places.distance(b, centre)));
        return out;
    }

    /** What the giver says of a delve: where it is and the first thing its history tells of it. */
    static Optional<Component> say(MinecraftServer server, String lead) {
        if (!lead.startsWith(DELVE)) return Optional.empty();
        int site;
        try {
            site = Integer.parseInt(lead.substring(DELVE.length()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        return DelveData.get(server).delve(site).map(d -> {
            String kind = d.delve().kind().name().toLowerCase(Locale.ROOT).replace('_', ' ');
            String told = d.lines().values().stream().findFirst().orElse("");
            return Component.translatable("exile_legends.errand.lead_delve", kind, d.x(), d.z(), told);
        });
    }

    /** Every two seconds, a player standing in a delve's heart clears it. */
    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || (p.tickCount + p.getId()) % EVERY != 0) return;
        if (!DelvePlots.inside(p.level())) return;
        DelvePlots.at((ServerLevel) p.level(), p.blockPosition()).ifPresent(in ->
                DelveData.get(p.server).delve(in.site()).filter(d -> d.delve().heart().id() == in.room())
                        .ifPresent(d -> Places.cleared(p, DELVE + in.site())));
    }
}
