package com.jamming_dino.jd_resource_nodes.block.entity;

import com.jamming_dino.jd_resource_nodes.NodeActivationState;
import com.jamming_dino.jd_resource_nodes.ResourceNodes;
import com.jamming_dino.jd_resource_nodes.ResourceNodesConfig;
import com.jamming_dino.jd_resource_nodes.block.ResourceNodeBlock;
import com.jamming_dino.jd_resource_nodes.strain.NodeStrain;
import com.jamming_dino.jd_resource_nodes.strain.Purity;
import com.jamming_dino.jd_resource_nodes.world.NodeIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ResourceNodeBlockEntity extends BlockEntity {
    private int timer = 0;
    private boolean permanentlyRemoved = false;
    // Friendsgiving fork (FORK.md, change 2): harvests' worth of strain this node carries (NodeStrain).
    private double strain = 0;

    public ResourceNodeBlockEntity(BlockPos pos, BlockState state) {
        super(ResourceNodes.RESOURCE_NODE_BE.get(), pos, state);
    }

    public void activate(int ticks) {
        this.timer = ticks;
        setChanged();
    }

    public int getTimer() {
        return this.timer;
    }

    public void setPermanentlyRemoved(boolean removed) {
        this.permanentlyRemoved = removed;
    }

    public boolean isPermanentlyRemoved() {
        return permanentlyRemoved;
    }

    // --- Friendsgiving fork (FORK.md, change 2): strain ---

    public double getStrain() {
        return strain;
    }

    public void setStrain(double strain) {
        this.strain = Math.max(0, strain);
        setChanged();
    }

    public Purity purity() {
        return getBlockState().getBlock() instanceof ResourceNodeBlock node ? node.getTier().purity() : Purity.NORMAL;
    }

    public boolean isSpent() {
        return ResourceNodesConfig.strain().isSpent(strain, purity());
    }

    /**
     * One harvest: adds strain and starts the refill, stretched by the strain the node carried when mined. A harvest
     * that spends the node leaves no timer, so it stays its base block.
     */
    public void harvest() {
        NodeStrain rule = ResourceNodesConfig.strain();
        int refill = rule.refillTicks(ResourceNodesConfig.getRegenerateTicks(), strain, purity());
        strain = rule.afterHarvest(strain);
        timer = rule.isSpent(strain, purity()) ? 0 : refill;
        setChanged();
    }

    /** Takes up to {@code relief} harvests of strain off; returns what it took. Callers go through NodeStrainAccess. */
    public double relieve(double relief) {
        double before = strain;
        double after = ResourceNodesConfig.strain().relieve(strain, relief);
        if (after != before) setStrain(after);
        return before - after;
    }

    // --- Friendsgiving fork (FORK.md, change 9): the node index (NodeIndex, read through api/NodeFinder) ---

    private boolean unloading;

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server && getBlockState().getBlock() instanceof ResourceNodeBlock block
                && NodeActivationState.isNodeEnabled(server, block)) {
            NodeIndex.get(server).put(worldPosition, new NodeIndex.Entry(block.getOutputItemId(), purity()));
        }
    }

    @Override
    public void onChunkUnloaded() {
        unloading = true;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!unloading && level instanceof ServerLevel server) NodeIndex.get(server).remove(worldPosition);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ResourceNodeBlockEntity be) {
        if (level.isClientSide) return;

        // A spent node stays its base block and never counts down.
        if (be.isSpent()) {
            be.timer = 0;
            return;
        }

        // Regenerating with no timer: a spent node a pressurizer has revived (or an old save). Start its refill now.
        if (be.timer <= 0) {
            be.activate(ResourceNodesConfig.strain().refillTicks(ResourceNodesConfig.getRegenerateTicks(), be.strain, be.purity()));
            return;
        }

        be.timer--;
        if (be.timer <= 0) {
            // When timer hits 0, turn off "Regenerating"
            level.setBlockAndUpdate(pos, state.setValue(ResourceNodeBlock.REGENERATING, false));
        }
        be.setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Timer", timer);
        tag.putDouble("Strain", strain);
        // We don't save permanentlyRemoved because it's transient logic for breaking
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.timer = tag.getInt("Timer");
        this.strain = Math.max(0, tag.getDouble("Strain"));
    }
}
