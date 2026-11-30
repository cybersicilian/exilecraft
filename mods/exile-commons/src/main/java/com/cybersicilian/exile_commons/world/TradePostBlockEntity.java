package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/** A physical buffer for factory goods and their coin proceeds. */
public final class TradePostBlockEntity extends BlockEntity implements KeepsState {
    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of("inventory"); }

    private static final double REACH = 1_000_000;
    private final ItemStackHandler inventory = new ItemStackHandler(5) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && EconomyData.commodityFor(stack).isPresent();
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == 0 ? super.insertItem(slot, stack, simulate) : stack;
        }
    };

    public TradePostBlockEntity(BlockPos pos, BlockState state) {
        super(CommonsRegistries.TRADE_POST_ENTITY.get(), pos, state);
    }

    public IItemHandler items() { return inventory; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TradePostBlockEntity post) {
        if (!(level instanceof ServerLevel server) || level.getGameTime() % 20 != 0) return;
        ItemStack input = post.inventory.getStackInSlot(0);
        if (input.isEmpty()) return;
        Commodity commodity = EconomyData.commodityFor(input).orElse(null);
        if (commodity == null) return;
        SettlementData data = SettlementData.get(server.getServer());
        SettlementData.Town town = data.nearest(server, pos, REACH).orElse(null);
        if (town == null || commodity.minTier().ordinal() > town.settlement.tier.ordinal()) return;
        TownStock.refresh(server, town);
        Market market = town.settlement.market;
        long price = market.price(commodity, town.settlement.target(commodity));
        if (market.treasury() < price || !post.canPay(price)) return;
        ItemStack one = input.copyWithCount(1);
        if (!TownStock.put(server, town, one, true).isEmpty()) return;
        if (!TownStock.put(server, town, one, false).isEmpty()) return;
        Market.Trade trade = market.sellToTown(commodity, 1, town.settlement.target(commodity), 1.0);
        if (trade.units() != 1) return;
        post.inventory.extractItem(0, 1, false);
        post.addCoins(trade.coins());
        data.setDirty();
    }

    private boolean canPay(long amount) {
        long[] counts = Coins.split(amount);
        for (int i = 0; i < counts.length; i++) {
            ItemStack held = inventory.getStackInSlot(i + 1);
            if (counts[i] > 0 && ((!held.isEmpty() && !held.is(CommonsRegistries.coin(Coins.Kind.values()[i])))
                    || counts[i] + held.getCount() > CommonsRegistries.coin(Coins.Kind.values()[i]).getDefaultMaxStackSize())) return false;
        }
        return true;
    }

    private void addCoins(long amount) {
        long[] counts = Coins.split(amount);
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] == 0) continue;
            ItemStack held = inventory.getStackInSlot(i + 1);
            if (held.isEmpty()) inventory.setStackInSlot(i + 1,
                    new ItemStack(CommonsRegistries.coin(Coins.Kind.values()[i]), (int) counts[i]));
            else { held.grow((int) counts[i]); setChanged(); }
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("inventory"));
    }
}
