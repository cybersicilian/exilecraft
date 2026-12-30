package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.food.larder.LarderBlockEntity;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;

/** Draw one full rack on the first shortage. The same siege keeps the ration through restart. */
public final class SiegeStores {
    private static BiFunction<ServerLevel,UUID,UUID> active = (level,town) -> null;

    private SiegeStores() {}

    public static void source(BiFunction<ServerLevel,UUID,UUID> siege) { active = siege; }

    static boolean feed(ServerLevel level,SettlementData.Town town) {
        UUID run = active.apply(level,town.settlement.id);
        return cover(town.lastDay,run,() -> issue(level,town));
    }

    static boolean cover(Map<String,Long> record,UUID run,BooleanSupplier draw) {
        if (run == null) return false;
        if (Long.valueOf(run.getMostSignificantBits()).equals(record.get("rationHigh"))
                && Long.valueOf(run.getLeastSignificantBits()).equals(record.get("rationLow"))) return true;
        if (!draw.getAsBoolean()) return false;
        record.put("rationHigh",run.getMostSignificantBits());
        record.put("rationLow",run.getLeastSignificantBits());
        return true;
    }

    private static boolean issue(ServerLevel level,SettlementData.Town town) {
        int x = town.center.getX(), z = town.center.getZ(), r = town.radius();
        for (int i=(x-r)>>4;i<=((x+r)>>4);i++) {
            for (int j=(z-r)>>4;j<=((z+r)>>4);j++) {
                var chunk = level.getChunkSource().getChunkNow(i,j);
                if (chunk == null) continue;
                for (var block : chunk.getBlockEntities().values()) {
                    if (block instanceof LarderBlockEntity rack && !rack.isRemoved()
                            && town.contains(level,rack.getBlockPos()) && rack.issueRations()) return true;
                }
            }
        }
        return false;
    }
}
