package com.cybersicilian.exile_commons.world;

import net.minecraft.world.level.block.Block;
import net.minecraft.util.Mth;
import java.util.List;
import java.util.ArrayList;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.PriceBook;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.TradePrices;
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

/** A physical buffer for factory goods and their coin proceeds, shown in its tray and dish and weighed on its beam. */
public final class TradePostBlockEntity extends BlockEntity implements KeepsState, Moves, Shows {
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

    private final PartState parts = new PartState(1);

    public TradePostBlockEntity(BlockPos pos, BlockState state) {
        super(CommonsRegistries.TRADE_POST_ENTITY.get(), pos, state);
    }

    public IItemHandler items() { return inventory; }

    /** Everything in one slot, by hand. */
    ItemStack take(int slot) {
        ItemStack got = inventory.getStackInSlot(slot).copy();
        inventory.setStackInSlot(slot, ItemStack.EMPTY);
        return got;
    }

    @Override
    public PartState parts() { return parts; }

    /** The beam: level at 0.5, down on the goods' side toward 0, on the dish's toward 1. */
    @Override
    public float want(int part) {
        int coins = 0;
        for (int i = 1; i < inventory.getSlots(); i++) coins += inventory.getStackInSlot(i).getCount();
        return Mth.clamp(0.5f + 0.5f * (coins / 100f - inventory.getStackInSlot(0).getCount() / 64f), 0, 1);
    }

    @Override
    public List<Shown> shown() {
        List<Shown> out = new ArrayList<>();
        out.add(new Shown(inventory.getStackInSlot(0), 5.5f, 9.8f, 4.5f, 90, 0, 0, 0.4f));
        for (int i = 1; i < inventory.getSlots(); i++) {
            out.add(new Shown(inventory.getStackInSlot(i), 11 + (i - 1) % 2 * 2, 9.7f + 0.3f * ((i - 1) / 2), 6.2f + (i - 1) % 2 * 1.2f,
                    90, 40 * i, 0, 0.3f));
        }
        return out;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** The parchment and the automated tray always sell to the same market. */
    static SettlementData.Town buyer(ServerLevel level, BlockPos pos) {
        return SettlementData.get(level.getServer()).nearest(level, pos, REACH).orElse(null);
    }

    /** The scroll, its delivery check and the till must all quote the same next unit. */
    static long bid(com.cybersicilian.exile_commons.town.Settlement town, Commodity good) {
        return TradePrices.bid(town.market, good, town.market.stock(good.id()), town.target(good), 1, false);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TradePostBlockEntity post) {
        if (!(level instanceof ServerLevel server) || level.getGameTime() % 20 != 0) return;
        ItemStack input = post.inventory.getStackInSlot(0);
        if (input.isEmpty()) return;
        Commodity commodity = EconomyData.commodityFor(input).orElse(null);
        if (commodity == null) return;
        SettlementData data = SettlementData.get(server.getServer());
        SettlementData.Town town = buyer(server, pos);
        if (town == null || commodity.minTier().ordinal() > town.settlement.tier.ordinal()) return;
        TownStock.refresh(server, town);
        Market market = town.settlement.market;
        long price = bid(town.settlement, commodity);
        if (price <= 0 || market.treasury() < price || !post.canPay(price)) return;
        ItemStack one = input.copyWithCount(1);
        if (!TownStock.put(server, town, one, true).isEmpty()) return;
        if (!TownStock.put(server, town, one, false).isEmpty()) return;
        Market.Trade trade = market.sellToTown(commodity, 1, town.settlement.target(commodity), 1.0);
        if (trade.units() != 1) return;
        post.inventory.extractItem(0, 1, false);
        post.addCoins(trade.coins());
        PriceBook.traded(server.getServer(), town.settlement, commodity.id(), trade.units());
        data.setDirty();
    }

    boolean canPay(long amount) {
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
