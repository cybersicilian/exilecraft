package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile.rules.power.Breaker;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * The breaker's works. It holds at most one tick of current ({@link Breaker#RATED_FE}): the line fills it (pushed in
 * on top, or pulled from a battery there) and each tick it pushes what it holds down into the load. When the load took
 * it all and still wants more, the tick is short ({@link Breaker#isShort}); storage below doesn't count as load (it
 * would always want more), so batteries go on the line side. Steady strain crackles, then trips: the handle drops and
 * nothing passes either way until it is thrown back. Engineering's Fuse Box: a breaker its holder set down throws
 * itself back once the fault that tripped it has cleared (never one opened by hand), that is when the load fits the supply and rating for
 * {@link #CLEARED} ticks running, so they needn't walk back to it.
 */
@KeepsState.Exempt("It holds one tick of current in passing; whether it is tripped is its block state, reset by placing.")
public class BreakerBlockEntity extends BlockEntity implements Moves {
    private static final int WARN_EVERY = 20;
    /** Fuse Box: ticks the fault must stay cleared before the breaker throws itself back (two seconds). */
    static final int CLEARED = 40;
    /** Persistent-data flag: tripped by a fault, not opened by hand (a hand-opened breaker never closes itself). */
    private static final String FAULTED = "exile_breaker_faulted";
    private final PartState parts = new PartState(1);
    private int held;
    /** FE a pulling carrier drew from the load face since the last tick; it counts as passed. */
    private int drawn;
    private int strain;
    /** While tripped: the most FE a line offered in one call since the last tick, and ticks the fault has been clear. */
    private int offered, clearFor;
    private final IEnergyStorage line = new Face(true), load = new Face(false);

    public BreakerBlockEntity(BlockPos pos, BlockState state) {
        super(Wiring.BREAKER_BE.get(), pos, state);
    }

    /** The FE face on {@code side}: the line takes current in, the load gives it out, the rest show nothing. */
    @Nullable IEnergyStorage energyFace(@Nullable Direction side) {
        return side == BreakerBlock.LINE ? line : side == BreakerBlock.LOAD ? load : null;
    }

    public boolean tripped() { return getBlockState().getValue(BreakerBlock.TRIPPED); }

    @Override
    public PartState parts() { return parts; }

    /** The handle: dropped when tripped. */
    @Override
    public float want(int part) { return tripped() ? 1 : 0; }

    public int strain() { return strain; }

    /** A dropped handle can also be an intentional disconnect. Only overloads earn reset XP. */
    boolean faulted() { return tripped() && getPersistentData().getBoolean(FAULTED); }

    static void serverTick(Level level, BlockPos pos, BlockState state, BreakerBlockEntity be) {
        if (level instanceof ServerLevel sl) be.tick(sl);
    }

    /** One tick: draw from the line, pass it to the load, weigh the strain. Public for the GameTest. */
    public void tick(ServerLevel level) {
        if (tripped()) {
            mend(level);
            return;
        }
        IEnergyStorage src = neighbour(level, BreakerBlock.LINE);
        int room = Breaker.room(held, drawn);
        if (src != null && src.canExtract() && room > 0) held += src.extractEnergy(room, false);
        IEnergyStorage to = neighbour(level, BreakerBlock.LOAD);
        int passed = drawn, demand = demand(to);
        drawn = 0;
        if (to != null && to.canReceive()) {
            int pushed = held > 0 ? to.receiveEnergy(held, false) : 0;
            held -= pushed;
            passed += pushed;
        }
        strain = Breaker.strain(strain, Breaker.overloaded(passed, held, demand));
        if (Breaker.trips(strain)) {
            set(level, true);
            getPersistentData().putBoolean(FAULTED, true);
            Cue.burst(level, front(0.6), SoundEvents.LEVER_CLICK, 1.0f, 0.5f, ParticleTypes.ELECTRIC_SPARK, 14);
            Cue.motes(level, front(0.6), ParticleTypes.SMOKE, 6, 0.2);
        } else if (strain >= Breaker.WARN_STRAIN && level.getGameTime() % WARN_EVERY == 0) {
            Cue.motes(level, front(0.55), ParticleTypes.ELECTRIC_SPARK, 3, 0.15);
        }
    }

    // Many receivers cap each call separately. Probing after a real delivery would count a second
    // full request even when this tick's delivery already met the receiver's entire transfer rate.
    private static int demand(@Nullable IEnergyStorage to) {
        return to != null && to.canReceive() && !to.canExtract() ? to.receiveEnergy(Breaker.PROBE_FE, true) : 0;
    }

    /** Fuse Box: while tripped, watch whether the load still wants more than the line offers; once clear long enough, close. */
    private void mend(ServerLevel level) {
        if (!getPersistentData().getBoolean(FAULTED)) return;
        int supply = offered;
        offered = 0;
        IEnergyStorage src = neighbour(level, BreakerBlock.LINE);
        if (src != null && src.canExtract()) supply = Math.max(supply, src.extractEnergy(Breaker.RATED_FE, true));
        IEnergyStorage to = neighbour(level, BreakerBlock.LOAD);
        clearFor = Breaker.cleared(supply, demand(to)) ? clearFor + 1 : 0;
        if (clearFor < CLEARED) return;
        clearFor = 0;   // asked again only after another clear spell
        if (!com.cybersicilian.exile_core.skills.EngineeringPerks.fuseBox(level, this)) return;
        set(level, false);
        Cue.burst(level, front(0.55), SoundEvents.LEVER_CLICK, 0.8f, 0.8f, ParticleTypes.CRIT, 3);
    }

    /** A player threw the handle: a tripped breaker closes with its strain gone, a closed one opens. */
    public void throwHandle(ServerLevel level) {
        boolean close = tripped();
        set(level, !close);
        Cue.burst(level, front(0.55), SoundEvents.LEVER_CLICK, 0.8f, close ? 0.8f : 0.6f, ParticleTypes.CRIT, close ? 3 : 0);
    }

    private void set(ServerLevel level, boolean tripped) {
        strain = 0;
        held = 0;
        drawn = 0;
        offered = 0;
        clearFor = 0;
        getPersistentData().remove(FAULTED);
        level.setBlock(worldPosition, getBlockState().setValue(BreakerBlock.TRIPPED, tripped), Block.UPDATE_ALL);
        setChanged();
    }

    private Vec3 front(double out) {
        Direction f = getBlockState().getValue(BreakerBlock.FACING);
        return Vec3.atCenterOf(worldPosition).add(f.getStepX() * out, 0.1, f.getStepZ() * out);
    }

    private @Nullable IEnergyStorage neighbour(Level level, Direction side) {
        BlockPos n = worldPosition.relative(side);
        return level.isLoaded(n) ? level.getCapability(Capabilities.EnergyStorage.BLOCK, n, side.getOpposite()) : null;
    }

    /** The line face takes current in (up to one tick's rating); the load face lets a pulling carrier draw it out. */
    private final class Face implements IEnergyStorage {
        private final boolean in;

        Face(boolean in) { this.in = in; }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            if (!in || amount <= 0) return 0;
            if (tripped()) {
                offered = Math.max(offered, amount);   // what the line would give, read by Fuse Box
                return 0;
            }
            int took = Math.min(amount, Breaker.room(held, drawn));
            if (!simulate && took > 0) held += took;
            return Math.max(0, took);
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            if (in || tripped() || amount <= 0) return 0;
            int gave = Math.min(amount, held);
            if (!simulate) {
                held -= gave;
                drawn += gave;
            }
            return gave;
        }

        @Override
        public int getEnergyStored() { return held; }

        @Override
        public int getMaxEnergyStored() { return Breaker.RATED_FE; }

        @Override
        public boolean canExtract() { return !in && !tripped(); }

        @Override
        public boolean canReceive() {
            // Push-only wires skip the offer probe unless the face is visible. A tripped
            // breaker still accepts zero FE. Manual opens stay disconnected.
            return in && (!tripped() || faulted());
        }
    }
}
