package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.FoodStacks;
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

/**
 * Copying a town's prices onto paper (#2125): with a book and quill in hand at the town's market, a sheet of plain paper
 * from the pack becomes a {@link PriceSlip}: the town's name, today, and each good the town deals in at today's price
 * ({@link Market#price} at its {@code target}). Read on the Ledger's Plan page in another town. The market stall calls
 * it now; the market board (#2123) calls the same when it stands.
 */
public final class PriceSlips {
    private PriceSlips() {}

    /** Copies {@code town}'s prices for {@code p} at {@code at}; false, with a paper shown over it, when they carry none. */
    public static boolean copy(ServerLevel level, ServerPlayer p, SettlementData.Town town, BlockPos at) {
        Inventory inv = p.getInventory();
        int sheet = -1;
        for (int i = 0; i < inv.getContainerSize() && sheet < 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.PAPER) && !s.has(PriceSlip.SLIP.get())) sheet = i;
        }
        if (sheet < 0) {
            Cue.want(p, at, new ItemStack(Items.PAPER));
            return false;
        }
        inv.getItem(sheet).shrink(1);
        ItemStack slip = slip(level, town).write();
        if (!inv.add(slip)) p.drop(slip, false);
        level.playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.1F);
        return true;
    }

    /** Today's slip for {@code town}: each good its tier deals in that has an item, at today's price. */
    public static PriceSlip slip(ServerLevel level, SettlementData.Town town) {
        List<PriceSlip.Price> prices = new ArrayList<>();
        DailyTick.goods.all().stream()
                .filter(c -> c.minTier().ordinal() <= town.settlement.tier.ordinal())
                .sorted(Comparator.comparing(Commodity::id))
                .forEach(c -> TownShop.goods(c.id()).ifPresent(item -> prices.add(new PriceSlip.Price(item,
                        town.settlement.market.price(c, town.settlement.target(c))))));
        return new PriceSlip(town.settlement.name, FoodStacks.today(level), prices);
    }
}
