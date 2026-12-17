package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Shows;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a market stall shows (#1838): the merchant's goods on its trays and its blind down while nobody keeps it. Looked
 * up now and then while someone is near; only whose it is gets saved, as the merchant's shop is the truth.
 */
@KeepsState.Exempt("keeps only its keeper: it shows the merchant's shop")
public final class MarketStallBlockEntity extends BlockEntity implements Moves, Shows {
    public static final int BLIND = 0;
    private static final int EVERY = 40, NEAR = 16;

    private final PartState parts = new PartState(1).rest(BLIND, 1);
    private List<ItemStack> goods = List.of();
    /** The trader the town put it up for, or null for one a player set down. */
    @javax.annotation.Nullable private java.util.UUID keeper;

    public MarketStallBlockEntity(BlockPos pos, BlockState state) { super(CommonsRegistries.MARKET_STALL_ENTITY.get(), pos, state); }

    @javax.annotation.Nullable public java.util.UUID keeper() { return keeper; }

    void keeper(java.util.UUID who) {
        keeper = who;
        setChanged();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, MarketStallBlockEntity stall) {
        if (!(level instanceof ServerLevel server) || (level.getGameTime() + pos.asLong()) % EVERY != 0
                || server.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, NEAR, false) == null) return;
        TownspersonEntity merchant = MarketStallBlock.merchant(server, pos);
        List<ItemStack> now = new ArrayList<>();
        if (merchant != null) {
            List<MarketStallBlock.Good> all = MarketStallBlock.goods(server, merchant);
            int trays = ((MarketStallBlock) state.getBlock()).rank.trays, from = MarketStallBlock.column(level, pos, state) * trays;
            for (int i = from; i < Math.min(all.size(), from + trays); i++) now.add(all.get(i).shown());
        }
        stall.parts.set(stall, BLIND, merchant == null ? 1 : 0);
        if (!same(now, stall.goods)) {
            stall.goods = List.copyOf(now);
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private static boolean same(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!ItemStack.isSameItemSameComponents(a.get(i), b.get(i))) return false;
        return true;
    }

    @Override
    public PartState parts() { return parts; }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    /** Each good stands on its tray, leaning back toward the buyer. */
    @Override
    public List<Shown> shown() {
        List<Shown> out = new ArrayList<>();
        boolean table = getBlockState().getBlock() instanceof MarketStallBlock b && b.rank == com.cybersicilian.exile_commons.economy.ShopRank.CELLAR;
        for (int i = 0; i < goods.size(); i++) {
            float x = 13 - 5 * (i % 3);
            if (table) out.add(new Shown(goods.get(i), x, 15, 6, -20, 0, 0, 0.4f));
            else out.add(i < 3 ? new Shown(goods.get(i), x, 7, 2.5f, -20, 0, 0, 0.4f)
                    : new Shown(goods.get(i), x, 12, 6, -20, 0, 0, 0.4f));
        }
        return out;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        ListTag list = new ListTag();
        for (ItemStack s : goods) list.add(s.save(registries));
        tag.put("goods", list);
        parts.write(tag);
        return tag;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (keeper != null) tag.putUUID("keeper", keeper);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        keeper = tag.hasUUID("keeper") ? tag.getUUID("keeper") : null;
        if (tag.contains("parts")) parts.read(tag);
        if (!tag.contains("goods")) return;
        List<ItemStack> read = new ArrayList<>();
        ListTag list = tag.getList("goods", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) ItemStack.parse(registries, list.getCompound(i)).ifPresent(read::add);
        goods = List.copyOf(read);
    }
}
