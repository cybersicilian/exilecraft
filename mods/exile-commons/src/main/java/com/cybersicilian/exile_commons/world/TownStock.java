package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_core.api.ExileServices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Maps a town's ground to Core's physical storage service. */
public final class TownStock {
    private TownStock() {}

    private static BlockPos min(ServerLevel level, SettlementData.Town town) {
        int r = SettlementData.TOWN_RADIUS;
        return new BlockPos(town.center.getX() - r, level.getMinBuildHeight(), town.center.getZ() - r);
    }

    private static BlockPos max(ServerLevel level, SettlementData.Town town) {
        int r = SettlementData.TOWN_RADIUS;
        return new BlockPos(town.center.getX() + r, level.getMaxBuildHeight() - 1, town.center.getZ() + r);
    }

    /** Refresh the market's commodity totals from currently loaded physical storage. */
    public static void refresh(ServerLevel level, SettlementData.Town town) {
        for (var c : DailyTick.goods.all()) town.settlement.market.setStock(c.id(), 0);
        ExileServices.stockpiles().contents(level, min(level, town), max(level, town)).forEach((id, count) -> {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
            EconomyData.commodityFor(stack).ifPresent(c -> town.settlement.market.addStock(c.id(), count));
        });
    }

    /** Takes up to {@code count} items of {@code commodity} from the town's storage; returns how many it took. */
    public static int take(ServerLevel level, SettlementData.Town town, String commodity, int count, boolean simulate) {
        return ExileServices.stockpiles().take(level, min(level, town), max(level, town),
                s -> EconomyData.commodityFor(s).filter(c -> c.id().equals(commodity)).isPresent(), count, simulate).getCount();
    }

    /** Takes up to {@code count} items of {@code commodity} from the town's storage, as the stack it took (2026-12-07). */
    public static ItemStack takeStack(ServerLevel level, SettlementData.Town town, String commodity, int count) {
        return ExileServices.stockpiles().take(level, min(level, town), max(level, town),
                s -> EconomyData.commodityFor(s).filter(c -> c.id().equals(commodity)).isPresent(), count, false);
    }

    /** Returns how much of this stack did not fit. */
    public static ItemStack put(ServerLevel level, SettlementData.Town town, ItemStack stack, boolean simulate) {
        return ExileServices.stockpiles().put(level, min(level, town), max(level, town), stack.copy(), simulate);
    }
}
