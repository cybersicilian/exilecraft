package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.SettlementData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Real work replaces abstract output (#2453, docs/plans/districts.md § 9): a trade whose work has a yielding district
 * (woodcutter, farmer, miner, shepherd, fisher, gardener, hunter, and a mason who quarries) makes no daily figure while its town's district of that kind is worked by
 * real hands, whose goods reach the stores as items and the market from there. A station trade (smith, cook, tailor
 * and the rest, #2467) makes none while one of its people did real work at a station of their town today
 * ({@link TradeStations}). Only installed with Commons.
 */
public final class RealWork {
    private RealWork() {}

    public static void install() {
        Settlement.REAL_WORK = RealWork::worked;
    }

    static boolean worked(Settlement s, String trade) {
        java.util.Set<DistrictKind> kinds = WorkGoals.kinds(trade);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return false;
        return SettlementData.get(server).town(s.id).map(t -> {
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.dimension)));
            if (level == null) return false;
            if (TradeStations.workedToday(level, t.center, trade)) return true;
            for (Districts.District d : t.districts.all()) {     // a mason's pit as well as a miner's (docs/townsfolk-jobs.md)
                if (kinds.contains(d.kind) && DistrictYields.RENEWS.containsKey(d.kind) && DistrictYields.worked(level, t.center, d)) return true;
            }
            return false;
        }).orElse(false);
    }
}
