package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.world.FeederTree;
import com.cybersicilian.exile.rules.world.SurfaceMetric;
import com.cybersicilian.exile_command.role.growth.Settlements;
import com.cybersicilian.exile_command.role.growth.TownBuilds;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownLinks;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The generated settlements' road tree (#2699, docs/worldgen.md § Paths), as Commons' {@link TownLinks#hubs}: in each
 * dimension every hub heads a group of the hamlets and steadings nearest it, and the hubs make one group under the hub
 * nearest the Foundry (the map's centre), so each hamlet and steading feeds toward its hub and each hub toward the next
 * hub in. Commons opens a link along every feed whatever the distance; it stays a worn footpath until both ends could
 * lay a road (a hamlet grows to a village), and between hubs it is paved and charted. Towns that were never generated
 * settlements (converted villages, player towns) are left out, as are worlds or dimensions with no hub yet; a faction
 * capital's town is the exception and counts as a hub ({@code SettlementData.Town#capital}, #1686). A cavern
 * town's roads end at its mouth ({@code RoadWorks.gate}, #2661). Only
 * called once {@code ModList} says Commons is loaded.
 */
public final class SettlementHubs {
    private SettlementHubs() {}

    public static void install() {
        TownLinks.hubs = data -> {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            return server == null ? List.of() : groups(server, data);
        };
        // A cavern town's paths end at its mouth, its gate on the ground (#2661); a sky town's at its dock (#3589).
        com.cybersicilian.exile_commons.world.RoadWorks.gate = t -> {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            TownBuilds book = server == null ? null : book(server, t.dimension);
            return book == null ? t.center : book.existing(t.settlement.id).map(b -> b.dock != null ? b.dock : b.mouth).orElse(t.center);
        };
    }

    /** One root group per dimension that has a hub. */
    static List<FeederTree.Group<UUID>> groups(MinecraftServer server, SettlementData data) {
        Map<String, List<Sized>> byDim = new LinkedHashMap<>();
        Map<String, TownBuilds> books = new LinkedHashMap<>();
        for (SettlementData.Town t : data.towns()) {
            TownBuilds book = books.computeIfAbsent(t.dimension, d -> book(server, d));
            Settlements.Size size = t.capital ? Settlements.Size.HUB    // a faction capital heads its region (#1686)
                    : book == null ? null : book.existing(t.settlement.id).map(b -> b.size).orElse(null);
            if (size != null) byDim.computeIfAbsent(t.dimension, d -> new ArrayList<>()).add(new Sized(t, size));
        }
        List<FeederTree.Group<UUID>> out = new ArrayList<>();
        byDim.forEach((dim, towns) -> {
            SurfaceMetric ground = ExileServices.surface(dim);
            List<Sized> hubs = towns.stream().filter(s -> s.size == Settlements.Size.HUB).toList();
            if (hubs.isEmpty()) return;
            Map<UUID, List<UUID>> under = new LinkedHashMap<>();
            for (Sized h : hubs) under.computeIfAbsent(h.id(), k -> new ArrayList<>()).add(h.id());
            for (Sized s : towns) {
                if (s.size == Settlements.Size.HUB) continue;
                Sized near = hubs.stream().min(Comparator.comparingDouble(h -> distance(ground, s, h))).orElseThrow();
                under.get(near.id()).add(s.id());
            }
            List<FeederTree.Group<UUID>> parts = new ArrayList<>();
            under.forEach((hub, places) -> parts.add(FeederTree.Group.of(hub, places)));
            Sized capital = hubs.stream().min(Comparator.comparingDouble(
                    h -> ground.distance(0, 0, h.town.center.getX(), h.town.center.getZ()))).orElseThrow();
            out.add(new FeederTree.Group<>(capital.id(), List.of(), parts));
        });
        return out;
    }

    /** A generated town and the largest settlement founded into it. */
    private record Sized(SettlementData.Town town, Settlements.Size size) {
        UUID id() { return town.settlement.id; }
    }

    private static double distance(SurfaceMetric ground, Sized a, Sized b) {
        return ground.distance(a.town.center.getX(), a.town.center.getZ(), b.town.center.getX(), b.town.center.getZ());
    }

    private static TownBuilds book(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        ServerLevel level = id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        return level == null ? null : TownBuilds.get(level);
    }
}
