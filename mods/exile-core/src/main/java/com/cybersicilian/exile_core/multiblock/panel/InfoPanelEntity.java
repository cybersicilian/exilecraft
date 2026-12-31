package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.wiring.PanelCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The item and placement survive a rebuild. A machine reading does not survive a cable cut. */
@KeepsState.Exempt("A loose panel drops as the same fitting. Channel and page are local detents. No contents or charge.")
public final class InfoPanelEntity extends BlockEntity {
    public static final int POLL_TICKS = 5;
    private long sampled = Long.MIN_VALUE;
    private DisplayView.Tuning tuning = DisplayView.Tuning.DEFAULT;
    private DisplayView view = DisplayView.EMPTY;

    public InfoPanelEntity(BlockPos pos, BlockState state) {
        super(FormRegistry.INFO_BE.get(),pos,state);
    }
    public DisplayView view() { return view; }

    public static void tick(Level level, BlockPos pos, BlockState state, InfoPanelEntity self) {
        if (level instanceof ServerLevel server && self.sampled != level.getGameTime()
                && (self.sampled == Long.MIN_VALUE || Math.floorMod(level.getGameTime(), POLL_TICKS) == 0))
            self.sample(server);
    }

    private static InfoPanelEntity loaded(ServerLevel level, BlockPos p) {
        return level.isLoaded(p) && level.getBlockEntity(p) instanceof InfoPanelEntity panel
                && !panel.isRemoved() && panel.getBlockState().getBlock() instanceof InfoPanelBlock ? panel : null;
    }

    /** Every ticking member can refresh the group, including the one across a chunk boundary.
     * The first pass stamps the others. No persistent leader or cached source to go stale. */
    private void sample(ServerLevel server) {
        var front = getBlockState().getValue(InfoPanelBlock.FACING);
        var group = DisplayWall.find(worldPosition, front, p -> {
            var panel = loaded(server, p);
            return panel == null ? null : panel.getBlockState().getValue(InfoPanelBlock.FACING);
        });
        if (group.overflow()) {
            publish(server,new DisplayView(0,0,1,tuning,new DisplayLinks.Result(
                    DisplayLinks.Status.WALL,tuning.channel(),0,null)));
            return;
        }
        if (group.seats().isEmpty()) return;
        var bus = PanelCircuit.poll(server,group.positions(),front);
        var settings = new java.util.HashMap<BlockPos,DisplayView.Tuning>();
        for (var seat : group.seats()) {
            var panel = loaded(server,seat.pos());
            if (panel != null && panel.getBlockState().getValue(InfoPanelBlock.FACING) == front)
                settings.put(seat.pos(),panel.tuning);
        }
        var faces = group.layout(front,bus,settings);
        for (var entry : faces.entrySet()) {
            var panel = loaded(server,entry.getKey());
            if (panel != null && panel.getBlockState().getValue(InfoPanelBlock.FACING) == front)
                panel.publish(server,entry.getValue());
        }
    }

    private void publish(ServerLevel server, DisplayView next) {
        sampled = server.getGameTime();
        if (view.equals(next)) return;
        int old = view.analog();
        view = next;
        BlockState state = getBlockState();
        server.sendBlockUpdated(worldPosition,state,state,Block.UPDATE_CLIENTS);
        if (old != next.analog()) server.updateNeighbourForOutputSignal(worldPosition,state.getBlock());
    }

    boolean press(ServerLevel server,DisplayKeys.Point point,boolean shift) {
        var expected = DisplayKeys.pick(view,point,shift);
        var link = view.link();
        sample(server);
        var next = DisplayKeys.pick(view,point,shift);
        // A changed wire or a missing instrument can move the whole key row.
        if (link.tuned()!=view.link().tuned() || link.status()!=view.link().status()
                || !next.equals(expected)) return false;
        if (next.equals(tuning)) return false;
        tuning = next;
        setChanged();
        sample(server);
        return true;
    }

    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider registries) {
        super.saveAdditional(t,registries);
        tuning.save(t);
    }

    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider registries) {
        super.loadAdditional(t,registries);
        tuning = DisplayView.Tuning.load(t);
        view = DisplayView.EMPTY;
        sampled = Long.MIN_VALUE;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return view.update(); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        view = DisplayView.read(tag);
    }
    @Override public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
                                       HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(),registries);
    }
}
