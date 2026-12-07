package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.units.ResonancePower;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * The Resonance Coil's tank and FE buffer. Each server tick it burns what {@link ResonancePower#burn} allows, then
 * pushes FE to every neighbour that takes it. Its faces only take Resonance and only give FE: one way.
 */
@KeepsState.Exempt("Its tank and FE buffer are working stock, lost when broken like a cauldron's water; its builder's Arcana "
        + "output is taken again when it is placed, and a coupling (Arcana's Resonant Coupling) is made again by hand.")
public class ResonanceCoilBlockEntity extends BlockEntity {
    private final FluidTank tank = new FluidTank(ResonancePower.TANK_MB, LiquidResonance::is) {
        @Override
        protected void onContentsChanged() { setChanged(); }
    };
    private final Buffer energy = new Buffer();
    private final IFluidHandler fluidFace = new FillOnly(tank);
    /** FE each mB makes: its builder's {@code arcana.resonance_output} ({@link ResonancePower#fePerMb}, #1266). */
    private int fePerMb = ResonancePower.FE_PER_MB;
    /** The coil this one is coupled to (Arcana's Resonant Coupling, #2421): each second the two level their tanks and buffers. */
    @Nullable
    private BlockPos partner;

    public ResonanceCoilBlockEntity(BlockPos pos, BlockState state) {
        super(ResonanceCoil.BE.get(), pos, state);
    }

    IFluidHandler fluidFace() { return fluidFace; }

    IEnergyStorage energyFace() { return energy; }

    /** Resonance in the tank, in mB. */
    public int resonance() { return tank.getFluidAmount(); }

    /** FE in the buffer. */
    public int energy() { return energy.getEnergyStored(); }

    /** FE each mB makes in this coil. */
    public int fePerMb() { return fePerMb; }

    /** Its builder's Arcana output bonus reaches it (0.3 at Arcana 99); never lowers it. */
    public void attune(double output) {
        int now = ResonancePower.fePerMb(output);
        if (now > fePerMb) {
            fePerMb = now;
            setChanged();
        }
    }

    /** The coil this one shares with, or null. */
    @Nullable
    public BlockPos partner() { return partner; }

    /** Couples this coil to the one at {@code to} (null undoes it). The other coil is coupled back by the caller. */
    public void couple(@Nullable BlockPos to) {
        partner = to == null ? null : to.immutable();
        setChanged();
    }

    /** Resonant Coupling: the fuller of two coupled coils gives half the difference, of Resonance and of FE, to the other. */
    private void share(Level level, BlockPos pos) {
        if (partner == null || !level.isLoaded(partner)) return;
        if (!(level.getBlockEntity(partner) instanceof ResonanceCoilBlockEntity other) || !pos.equals(other.partner)) {
            couple(null);   // the other coil is gone or coupled elsewhere
            return;
        }
        int mb = (tank.getFluidAmount() - other.tank.getFluidAmount()) / 2;
        if (mb > 0) {
            FluidStack moved = tank.drain(mb, IFluidHandler.FluidAction.SIMULATE);
            int took = other.tank.fill(moved, IFluidHandler.FluidAction.EXECUTE);
            if (took > 0) tank.drain(took, IFluidHandler.FluidAction.EXECUTE);
        }
        int fe = (energy.getEnergyStored() - other.energy.getEnergyStored()) / 2;
        if (fe > 0) {
            energy.set(energy.getEnergyStored() - fe);
            other.energy.make(fe);
            setChanged();
            other.setChanged();
        }
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, ResonanceCoilBlockEntity be) {
        be.tick(level, pos);
    }

    /** One tick: burn, then push. Public for the GameTest. */
    public void tick(Level level, BlockPos pos) {
        if (partner != null && level.getGameTime() % 20 == 0) share(level, pos);
        int mb = ResonancePower.burn(tank.getFluidAmount(), energy.getEnergyStored(), energy.getMaxEnergyStored(), fePerMb);
        if (mb > 0) {
            tank.drain(mb, IFluidHandler.FluidAction.EXECUTE);
            energy.make(ResonancePower.fe(mb, fePerMb));
            setChanged();
        }
        for (Direction d : Direction.values()) {
            if (energy.getEnergyStored() <= 0) return;
            IEnergyStorage out = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(d), d.getOpposite());
            if (out == null || !out.canReceive()) continue;
            int sent = out.receiveEnergy(energy.getEnergyStored(), false);
            if (sent > 0) energy.extractEnergy(sent, false);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("fe_per_mb", fePerMb);
        if (partner != null) tag.putLong("partner", partner.asLong());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
        energy.set(tag.getInt("energy"));
        partner = tag.contains("partner") ? BlockPos.of(tag.getLong("partner")) : null;
        if (tag.contains("fe_per_mb")) fePerMb = Math.max(ResonancePower.FE_PER_MB, tag.getInt("fe_per_mb"));
    }

    /** The FE buffer: neighbours may take from it, never put into it. */
    private final class Buffer extends EnergyStorage {
        Buffer() { super(ResonancePower.BUFFER_FE, 0, ResonancePower.BUFFER_FE); }

        void make(int fe) { energy = Math.min(capacity, energy + fe); }

        void set(int fe) { energy = Math.max(0, Math.min(capacity, fe)); }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            int taken = super.extractEnergy(amount, simulate);
            if (taken > 0 && !simulate) setChanged();
            return taken;
        }
    }

    /** The tank as a pipe sees it: Liquid Resonance in, nothing out. */
    private record FillOnly(FluidTank tank) implements IFluidHandler {
        @Override
        public int getTanks() { return 1; }

        @Override
        public FluidStack getFluidInTank(int i) { return tank.getFluid(); }

        @Override
        public int getTankCapacity(int i) { return tank.getCapacity(); }

        @Override
        public boolean isFluidValid(int i, FluidStack stack) { return LiquidResonance.is(stack); }

        @Override
        public int fill(FluidStack stack, FluidAction action) { return tank.fill(stack, action); }

        @Override
        public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }

        @Override
        public FluidStack drain(int max, FluidAction action) { return FluidStack.EMPTY; }
    }
}
