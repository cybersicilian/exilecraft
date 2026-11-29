package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Small lookups the townsfolk, dead and reeve glue share: the server, a town's level, a person's town. */
public final class Towns {
    private Towns() {}

    public record Found(SettlementData.Town town, Townsperson person) {}

    public static Optional<MinecraftServer> server() {
        return Optional.ofNullable(ServerLifecycleHooks.getCurrentServer());
    }

    public static ServerLevel level(MinecraftServer server, SettlementData.Town town) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(town.dimension));
        ServerLevel level = server.getLevel(key);
        return level != null ? level : server.overworld();
    }

    public static Optional<SettlementData.Town> town(MinecraftServer server, UUID id) {
        return SettlementData.get(server).town(id);
    }

    public static Optional<SettlementData.Town> town(MinecraftServer server, Settlement s) {
        return town(server, s.id);
    }

    /** The town a person lives in, and their ledger record. */
    public static Optional<Found> find(MinecraftServer server, UUID person) {
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            Optional<Townsperson> p = t.settlement.person(person);
            if (p.isPresent()) return Optional.of(new Found(t, p.get()));
        }
        return Optional.empty();
    }

    public static long day(MinecraftServer server) {
        return ChronicleData.day(server);
    }

    /** Records a Chronicle entry at a town's hall. */
    public static void chronicle(MinecraftServer server, SettlementData.Town town, String kind, Map<String, String> args,
                                 List<UUID> people, boolean major) {
        ChronicleData.record(level(server, town), kind, town.center, args, people, major);
    }
}
