package com.cybersicilian.exile_core.compat.create.tank;

import com.cybersicilian.exile_core.compat.create.tank.TierTankBlock.Glazing;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** A native Create tower. Only the per-grade formation envelope, glass
 * panels and volume conversion differ. The controller remains the single
 * store, including across a world restart with lower configuration limits. */
public final class TierTankEntity extends FluidTankBlockEntity {
    private boolean heldForDrain;
    private boolean reading;

    TierTankEntity(BlockEntityType<?> type, BlockPos at, BlockState state) {
        super(type, at, state);
    }

    public TankTiers grade() { return ((TierTankBlock) getBlockState().getBlock()).grade(); }

    @Override
    protected SmartFluidTank createInventory() {
        return new RatedInventory(this);
    }

    @Override public int getMaxWidth() { return grade().width(); }

    @Override
    public int getMaxLength(Direction.Axis axis, int width) {
        return axis == Direction.Axis.Y ? grade().height() : getMaxWidth();
    }

    /** Keep native corners and wrenches on the original three widths. Wider
     * walls share one opening from sill to cap with no interior seams. */
    @Override
    public void setWindows(boolean enabled) {
        if (width <= 3) {
            super.setWindows(enabled);
            return;
        }
        window = enabled;
        if (level == null || !isController()) return;
        for (int x = 0; x < width; x++) for (int z = 0; z < width; z++) {
            var strip = enabled ? TierTankBlock.glazing(width, x, z) : Glazing.NATIVE;
            var shape = strip == Glazing.NATIVE ? FluidTankBlock.Shape.PLAIN : FluidTankBlock.Shape.WINDOW;
            for (int y = 0; y < height; y++) {
                var at = worldPosition.offset(x, y, z);
                var state = level.getBlockState(at);
                if (!state.is(getBlockState().getBlock())) continue;
                updateWindow(at, state, shape, strip);
            }
        }
    }

    @Override
    public void removeController(boolean keepFluids) {
        super.removeController(keepFluids);
        if (level == null || level.isClientSide || isRemoved()) return;
        var state = level.getBlockState(worldPosition);
        if (state.is(getBlockState().getBlock()) && state.hasProperty(TierTankBlock.GLAZING))
            updateWindow(worldPosition, state, state.getValue(FluidTankBlock.SHAPE), Glazing.NATIVE);
    }

    private void updateWindow(BlockPos at, BlockState state, FluidTankBlock.Shape shape, Glazing strip) {
        if (state.getValue(FluidTankBlock.SHAPE) == shape && state.getValue(TierTankBlock.GLAZING) == strip) return;
        level.setBlock(at, state.setValue(FluidTankBlock.SHAPE, shape).setValue(TierTankBlock.GLAZING, strip), 22);
        level.getChunkSource().getLightEngine().checkBlock(at);
    }

    /** Per block, not the controller total. ConnectivityHandler uses this when splitting. */
    @Override
    public int getTankSize(int tank) { return grade().perBlock(); }

    /** Create refreshes this field on controller and boiler changes, including capability invalidation. */
    IFluidHandler handler() { return fluidCapability; }

    @Override
    public FluidTankBlockEntity getControllerBE() {
        var current = super.getControllerBE();
        return current != null && current.getType() == getType() ? current : null;
    }

    public boolean overfull() {
        var owner = getControllerBE();
        if (owner == null) return true;
        var contents = owner.getTankInventory();
        return contents.getFluidAmount() > contents.getCapacity();
    }

    private boolean oversized() {
        return width > grade().width() || height > grade().height();
    }

    /** A saved tower outside the new dimensions still has real pipes and a
     * controller. Exclude it only from searches, new fills and movement. */
    public boolean isolated() {
        var current = getControllerBE();
        return !(current instanceof TierTankEntity owner) || owner.oversized()
                || owner.tankInventory.getFluidAmount() > owner.tankInventory.getCapacity();
    }

    /** Saturate the glass and the comparator, never the actual quantity. */
    @Override public float getFillState() { return Math.min(1f, super.getFillState()); }

    @Override
    protected void read(CompoundTag saved, HolderLookup.Provider registries, boolean clientPacket) {
        reading = true;
        try {
            super.read(saved, registries, clientPacket);
        } finally {
            reading = false;
        }
        heldForDrain = isController() && overfull();
    }

    @Override
    protected void updateConnectivity() {
        if (isController() && isolated()) {
            heldForDrain = overfull();
            updateConnectivity = false;
            return;
        }
        super.updateConnectivity();
    }

    @Override
    protected void onFluidStackChanged(FluidStack fluid) {
        super.onFluidStackChanged(fluid);
        if (heldForDrain && !isolated()) {
            heldForDrain = false;
            updateConnectivity = true;
        }
    }

    /** Create calls this outside the splitter, too. A resize alone never owns
     * a copy of the excess, so it must not discard it. */
    @Override
    public void applyFluidTankSize(int blocks) {
        ((RatedInventory) tankInventory).resize(Math.max(1, blocks));
        forceFluidLevelUpdate = true;
    }

    /** Called only by the verified split site after Create has copied the
     * contents and calculated the one-cell allowance. Remaining cells get
     * their portions from that copy. TankShares carries any displaced liquid. */
    public void handOffSplit() {
        int distributed = tankInventory.getFluidAmount() - tankInventory.getCapacity();
        if (distributed > 0) tankInventory.drain(distributed, IFluidHandler.FluidAction.EXECUTE);
    }

    private static final class RatedInventory extends SmartFluidTank {
        private final TierTankEntity owner;

        RatedInventory(TierTankEntity owner) {
            super(owner.grade().perBlock(), owner::onFluidStackChanged);
            this.owner = owner;
        }

        FluidTank resize(long cells) {
            return super.setCapacity(TankLimits.capacity(owner.grade().perBlock(), cells));
        }

        /** On disk and client sync Create assigns width/height, then passes
         * cells × copper mB as a signed int. Ignore that lossy product. */
        @Override
        public FluidTank setCapacity(int volume) {
            if (owner == null) return super.setCapacity(volume);
            if (owner.reading) return resize((long) owner.width * owner.width * owner.height);
            // Preserve the native units of any other standard sizing call.
            int copper = Math.max(1, FluidTankBlockEntity.getCapacityMultiplier());
            return resize(Math.max(1, volume / copper));
        }

        /** A lower server rating can leave existing fluid above the fill line.
         * Retain it through readFromNBT and expose only real, positive headroom. */
        @Override
        public int getSpace() {
            if (owner != null && owner.oversized()) return 0;
            return Math.max(0, super.getSpace());
        }

        @Override
        public int fill(FluidStack resource, IFluidHandler.FluidAction action) {
            return getSpace() == 0 ? 0 : super.fill(resource, action);
        }
    }
}
