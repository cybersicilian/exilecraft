package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.crafting.RackHost;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.storage.Shelf;
import com.cybersicilian.exile_core.storage.TableShelf;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Alchemy bench's block entity: it keeps the courier's refused loads and prepaid liquid and stands up the recipe-card rack
 * ({@link RackHost}) as the apothecary's hub (Ian, 2026-12-03). Picks go to {@link ApothecaryBench#pick}. Its plate opens
 * the apothecary's panel ({@link ApothecaryPanel}), and while it runs its courier fills and bottles the room's
 * cauldrons ({@link ApothecaryHub}, #2675); that state lives in the panel's attachment. Under the top it keeps a
 * {@link Shelf} (#1863), drawn where its things stand and lent to the room as any container.
 */
public final class AlchemyBenchBlockEntity extends BlockEntity implements RackHost, MachineHost.Hosted, Shows, TableShelf.Host, KeepsState {
    /** The shelf and ordinary carries spill separately. Preserve prepaid water and any refused parcel. */
    @Override public boolean changedByRemoval() { return true; }

    @Override
    public CompoundTag travelling(BlockEntity be, CompoundTag saved, HolderLookup.Provider registries) {
        return ApothecaryHub.travelling(new ApothecaryPanel(this).data(), registries);
    }

    /** How often the plate is read again while nothing is clicked. */
    private static final long PLATE_TICKS = 100;

    /** The shelf under the top (#1863): saved, sent to clients and spilled when the bench is broken. */
    private final Shelf shelf = new Shelf(TableShelf.ROUND, this::shelfChanged);

    public AlchemyBenchBlockEntity(BlockPos pos, BlockState state) { super(AlchemyRegistry.BENCH_BE.get(), pos, state); }

    // ---- The shelf (#1863) ------------------------------------------------------------------------------------

    @Override
    public Shelf shelf() { return shelf; }

    @Override
    public List<Shown> shown() { return shelf.shown(); }

    /** Saved and sent: clients draw what stands on the shelf. */
    private void shelfChanged() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        shelf.save(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        shelf.load(tag, registries);
        if (tag.contains("ApothecaryMeasure") || tag.contains("ApothecaryParcel")) {
            var data = new ApothecaryPanel(this).data();
            CourierWater.restore(data, tag);
            VialDelivery.restore(data, tag, worldPosition, registries);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        shelf.save(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) { shelf.load(tag, registries); }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        shelf.load(pkt.getTag(), registries);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AlchemyBenchBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        ApothecaryPanel panel = new ApothecaryPanel(be);
        if (MachineSettings.running(panel) && ApothecaryHub.tick(sl, pos, panel.data())) be.setChanged();
        if ((level.getGameTime() + pos.asLong()) % PLATE_TICKS == 0) panel.refreshPlate();
    }

    @Override
    public void pickCard(ServerPlayer player, ResourceLocation recipe, boolean max) {
        ApothecaryBench.pick(player, worldPosition, recipe, max);
    }

    /** The apothecary's panel (#2675), opened from the plate on the bench. */
    @Override
    public Optional<MachineHost> machineHost() { return Optional.of(new ApothecaryPanel(this)); }
}
