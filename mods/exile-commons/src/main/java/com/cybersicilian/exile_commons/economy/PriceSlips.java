package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.hints.GameplayDiscovery;
import com.cybersicilian.exile_core.inventory.PackRows;
import com.cybersicilian.exile_core.shop.PriceSlip;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Copying prices (#2125). With a book and quill in hand at the town's market, one blank sheet of parchment or paper
 * from the pack becomes a {@link PriceSlip} with the town, date and current prices
 * ({@link Market#price} at its {@code target}). Read on the Ledger's Plan page in another town. The market stall calls
 * it, and so does the market board (#2123, {@code world/MarketBoard}), which lists the same goods.
 */
public final class PriceSlips {
    private PriceSlips() {}

    /** Show both available writing materials above the stall if the customer lacks a blank sheet. */
    public static boolean copy(ServerLevel level, ServerPlayer p, SettlementData.Town town, BlockPos at) {
        Inventory inv = p.getInventory();
        IItemHandler pack = PackRows.of(p);
        ItemStack sheet = takeSheet(inv, pack);
        if (sheet.isEmpty()) {
            Cue.want(p, at, RoleMaterials.PARCHMENT.get(), Items.PAPER);
            return false;
        }
        ItemStack slip = slip(level, town).writeOn(sheet);
        if (!inv.add(slip) && !slip.isEmpty()) {
            if (pack != null) slip = ItemHandlerHelper.insertItemStacked(pack, slip, false);
            if (!slip.isEmpty()) p.drop(slip, false);
        }
        GameplayDiscovery.PRICES.record(p);
        level.playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.1F);
        return true;
    }

    /** Prefer loose sheets. Only the handler may withdraw a sheet from the worn pack. */
    static ItemStack takeSheet(Inventory inv, IItemHandler pack) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (RoleMaterials.blankSheet(stack)) return inv.removeItem(i, 1);
        }
        if (pack != null) {
            for (int i = 0; i < pack.getSlots(); i++) {
                if (!RoleMaterials.blankSheet(pack.getStackInSlot(i)) || !RoleMaterials.blankSheet(pack.extractItem(i, 1, true)))
                    continue;
                var sheet = pack.extractItem(i, 1, false);
                if (!sheet.isEmpty()) return sheet;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Today's slip for {@code town}: each good its tier deals in that has an item, at today's price. */
    public static PriceSlip slip(ServerLevel level, SettlementData.Town town) {
        List<PriceSlip.Price> prices = new ArrayList<>();
        for (Commodity c : dealt(town.settlement)) {
            TownShop.goods(c.id()).ifPresent(item -> prices.add(new PriceSlip.Price(item, now(town.settlement, c))));
        }
        return new PriceSlip(town.settlement.name, FoodStacks.today(level), prices);
    }

    /** The goods {@code s} deals in at its tier and that have an item to show, by id: a slip's and the market board's. */
    public static List<Commodity> dealt(Settlement s) {
        return DailyTick.goods.all().stream()
                .filter(c -> c.minTier().ordinal() <= s.tier.ordinal() && TownShop.goods(c.id()).isPresent())
                .sorted(Comparator.comparing(Commodity::id))
                .toList();
    }

    /** One good's price in {@code s} now, at its stock against what the town wants of it. */
    public static long now(Settlement s, Commodity c) {
        return s.market.price(c, s.target(c));
    }
}
