package com.hbm.ntm.rbmk;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a gauge or keypad shows, read from the nearest running reactor twice a second and sent to clients when it
 * changes. Gauge: {@link #first} the hottest column (°C), {@link #second} the heat limit. Keypad: the band's low and high
 * ends. {@link #status} is the reactor's {@link RbmkReactor.Status} ordinal, or −1 with no reactor in reach.
 */
public final class DisplayBlockEntity extends BlockEntity {
    static final int EVERY = 10;

    private int first, second, status = -1;

    public DisplayBlockEntity(BlockPos pos, BlockState state) { super(RbmkRegistry.DISPLAY_BE.get(), pos, state); }

    public int first() { return first; }

    public int second() { return second; }

    /** The reactor's status, or null with none in reach. */
    public RbmkReactor.Status status() { return status < 0 ? null : RbmkReactor.Status.values()[status]; }

    public DisplayBlock.Kind kind() { return getBlockState().getBlock() instanceof DisplayBlock d ? d.kind : DisplayBlock.Kind.GAUGE; }

    void serverTick(ServerLevel level) {
        if (level.getGameTime() % EVERY != 0) return;
        Optional<RbmkReactor> found = RbmkReactors.near(level, worldPosition, PanelBlock.REACH);
        int a = 0, b = 0, s = -1;
        if (found.isPresent()) {
            RbmkReactor r = found.get();
            s = r.status().ordinal();
            if (kind() == DisplayBlock.Kind.GAUGE) {
                a = (int) Math.round(r.last().hottest());
                b = (int) Math.round(r.heatLimit());
            } else {
                a = (int) Math.round(r.band().low());
                b = (int) Math.round(r.band().high());
            }
        }
        if (a == first && b == second && s == status) return;
        first = a;
        second = b;
        status = s;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.saveAdditional(tag, regs);
        tag.putInt("first", first);
        tag.putInt("second", second);
        tag.putInt("status", status);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.loadAdditional(tag, regs);
        first = tag.getInt("first");
        second = tag.getInt("second");
        status = tag.contains("status") ? tag.getInt("status") : -1;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider regs) { return saveWithoutMetadata(regs); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
