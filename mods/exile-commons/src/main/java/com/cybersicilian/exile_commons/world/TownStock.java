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

    /**
     * Brings the market's stock up to what the town's loaded storage holds, and never down (2026-12-11, "NPCs never
     * have shops with stock"). The town's ledger, or the economy's database when it is linked, is the truth
     * (docs/economy.md § What runs where): its stock is everything the town has, made by its people's work, and the
     * goods in its stockpiles and storehouses are the part a player can see. So a good the stores hold counts at least
     * that much, and a good the ledger holds beyond them is in the workshops and back rooms.
     *
     * <p>This used to set every good to what the stores held, starting from zero. A town whose goods were all on the
     * books (every generated town: their stock comes from the daily step, not from items) lost its whole stock each
     * time someone opened a shop, the market counter or an Export Post priced against it, so every shop was sold out,
     * and a linked town sent that loss to the database as players' trades.
     */
    public static void refresh(ServerLevel level, SettlementData.Town town) {
        java.util.Map<String, Long> held = new java.util.HashMap<>();
        ExileServices.stockpiles().contents(level, min(level, town), max(level, town)).forEach((id, count) -> {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
            EconomyData.commodityFor(stack).ifPresent(c -> held.merge(c.id(), count, Long::sum));
        });
        held.forEach((good, count) -> {
            if (town.settlement.market.stock(good) < count) town.settlement.market.setStock(good, count);
        });
    }

    /**
     * The room {@code person} keeps as their own workplace (their shop, forge or kitchen, {@link TownRooms}), if the
     * survey gave them one: its shelves are where their goods sit first.
     */
    public static java.util.Optional<SettlementData.Town.PlacedRoom> shelf(SettlementData.Town town, java.util.UUID person) {
        return java.util.Optional.ofNullable(town.workrooms.get(person));
    }

    /**
     * Hands over up to {@code count} of a commodity a shopkeeper sold: off their own shelves first, then out of the
     * town's stores; returns how many items came out of storage. The rest were on the books only (in the workshop),
     * and the shop hands over new-made goods for them, so a sale never waits on a stockpile.
     */
    public static int sellFrom(ServerLevel level, SettlementData.Town town, java.util.UUID keeper, String commodity, int count) {
        int took = 0;
        var room = shelf(town, keeper);
        if (room.isPresent()) {
            took += ExileServices.stockpiles().take(level, room.get().min(), room.get().max(),
                    s -> EconomyData.commodityFor(s).filter(c -> c.id().equals(commodity)).isPresent(), count, false).getCount();
            StoreKeeping.moved(town, commodity, -took);
        }
        if (took < count) took += take(level, town, commodity, count - took, false);
        return took;
    }

    /**
     * Stores goods a shopkeeper bought: onto their own shelves first, then into the town's stores; what fits nowhere is
     * taken into the workshop, on the books only. Returns what did not fit anywhere in storage.
     */
    public static ItemStack buyInto(ServerLevel level, SettlementData.Town town, java.util.UUID keeper, ItemStack stack) {
        ItemStack rest = stack.copy();
        var room = shelf(town, keeper);
        if (room.isPresent()) {
            rest = ExileServices.stockpiles().put(level, room.get().min(), room.get().max(), rest, false);
            StoreKeeping.moved(town, stack, stack.getCount() - rest.getCount());
        }
        if (!rest.isEmpty()) rest = put(level, town, rest, false);
        return rest;
    }

    /** Takes up to {@code count} items of {@code commodity} from the town's storage; returns how many it took. */
    public static int take(ServerLevel level, SettlementData.Town town, String commodity, int count, boolean simulate) {
        int took = ExileServices.stockpiles().take(level, min(level, town), max(level, town),
                s -> EconomyData.commodityFor(s).filter(c -> c.id().equals(commodity)).isPresent(), count, simulate).getCount();
        if (!simulate) StoreKeeping.moved(town, commodity, -took);
        return took;
    }

    /** Takes up to {@code count} items of {@code commodity} from the town's storage, as the stack it took (2026-12-07). */
    public static ItemStack takeStack(ServerLevel level, SettlementData.Town town, String commodity, int count) {
        ItemStack took = ExileServices.stockpiles().take(level, min(level, town), max(level, town),
                s -> EconomyData.commodityFor(s).filter(c -> c.id().equals(commodity)).isPresent(), count, false);
        StoreKeeping.moved(town, commodity, -took.getCount());
        return took;
    }

    /** Returns how much of this stack did not fit. */
    public static ItemStack put(ServerLevel level, SettlementData.Town town, ItemStack stack, boolean simulate) {
        ItemStack rest = ExileServices.stockpiles().put(level, min(level, town), max(level, town), stack.copy(), simulate);
        if (!simulate) StoreKeeping.moved(town, stack, stack.getCount() - rest.getCount());
        return rest;
    }

    /**
     * As {@link #put}, for goods the town's keepers carry out of the books into its stores ({@link StoreKeeping}): not
     * noted as moved by trade, since the keeping's own look already counts them.
     */
    static ItemStack putQuiet(ServerLevel level, SettlementData.Town town, ItemStack stack) {
        return ExileServices.stockpiles().put(level, min(level, town), max(level, town), stack.copy(), false);
    }
}
