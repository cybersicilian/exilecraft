package com.cybersicilian.exile_core.world.irrigation;

import com.cybersicilian.exile.rules.Irrigation;
import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.soil.SoilFertility;
import com.cybersicilian.exile_core.soil.SoilTable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * An olla's or drip line's water (#475 steps 3 and 4): 1,000 mB, taken in from a bucket or a pipe and never given
 * back to one. While it holds water it keeps the 8 farmland blocks round it moist; each stage a crop on them grows
 * draws from it ({@link #pay}). A drip line also carries one dissolved amendment at a time, fed to the soil of each
 * crop it waters over {@link Irrigation#FERTIGATION_DOSES} stages.
 */
@KeepsState.Exempt("A worksite set in a field: its water and dissolved feed stay with the ground it waters.")
public final class WatererBlockEntity extends BlockEntity {
    public static final int TANK_MB = 1000;
    /** Ticks between moistening passes. */
    static final int PASS = 100;

    private final WatererBlock.Kind kind;
    private final FluidTank tank;
    private int doses;
    private double doseN, doseP, doseK;

    public WatererBlockEntity(BlockPos pos, BlockState state) {
        super(Irrigators.BE.get(), pos, state);
        this.kind = ((WatererBlock) state.getBlock()).kind();
        this.tank = new FluidTank(TANK_MB, s -> s.getFluid() == Fluids.WATER) {
            @Override
            public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }

            @Override
            protected void onContentsChanged() { setChanged(); }
        };
    }

    public WatererBlock.Kind kind() { return kind; }

    public IFluidHandler handler() { return tank; }

    public int stored() { return tank.getFluidAmount(); }

    /** Stages of dissolved amendment left in a drip line. */
    public int doses() { return doses; }

    private void spend(int mb) {
        int kept = Math.max(0, tank.getFluidAmount() - mb);
        tank.setFluid(kept <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, kept));
        setChanged();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, WatererBlockEntity be) {
        if (level.getGameTime() % PASS != (pos.asLong() & 63) % PASS || be.stored() <= 0) return;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof FarmBlock && s.getValue(FarmBlock.MOISTURE) < FarmBlock.MAX_MOISTURE)
                level.setBlock(p, s.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Pays what it can of a stage's draw for {@code crop}; returns the mB of {@code stageDrawMb} still to be found.
     * A drip line that gave water also carries one dose of its dissolved amendment to the crop's soil.
     */
    int pay(ServerLevel level, BlockPos crop, int stageDrawMb) {
        int want = kind == WatererBlock.Kind.OLLA ? Irrigation.ollaDraw(stageDrawMb) : stageDrawMb;
        Irrigation.Paid paid = Irrigation.payFromWaterer(stageDrawMb, want, stored());
        if (paid.givenMb() <= 0) return paid.leftMb();
        spend(paid.givenMb());
        if (doses > 0) {
            BlockPos soil = SoilFertility.soilUnder(level, crop);
            if (soil != null) {
                SoilFertility.amend(level, soil.above(), 0, new SoilNutrients(doseN, doseP, doseK));
                doses--;
            }
        }
        return paid.leftMb();
    }

    /** Dissolves one amendment into a drip line holding water with none dissolved; false when it cannot take it. */
    public boolean dissolve(SoilTable.Amendment a) {
        if (kind != WatererBlock.Kind.DRIP_LINE || doses > 0 || stored() <= 0) return false;
        int side = 2 * a.radius() + 1;
        SoilNutrients dose = Irrigation.fertigationDose(a.add(), side * side);
        doseN = dose.nitrogen();
        doseP = dose.phosphorus();
        doseK = dose.potassium();
        doses = Irrigation.FERTIGATION_DOSES;
        setChanged();
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("mb", tank.getFluidAmount());
        tag.putInt("doses", doses);
        tag.putDouble("n", doseN);
        tag.putDouble("p", doseP);
        tag.putDouble("k", doseK);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int mb = tag.getInt("mb");
        tank.setFluid(mb > 0 ? new FluidStack(Fluids.WATER, Math.min(mb, TANK_MB)) : FluidStack.EMPTY);
        doses = tag.getInt("doses");
        doseN = clamp(tag.getDouble("n"));
        doseP = clamp(tag.getDouble("p"));
        doseK = clamp(tag.getDouble("k"));
    }

    private static double clamp(double v) { return Double.isFinite(v) ? Math.max(0, Math.min(1, v)) : 0; }
}
