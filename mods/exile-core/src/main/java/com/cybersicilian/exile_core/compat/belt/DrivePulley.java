package com.cybersicilian.exile_core.compat.belt;

import com.cybersicilian.exile.rules.belt.BeltDrive;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * One fitted drive pulley's state (#2383): its FE buffer and the signal it last read. It lives on the belt segment it
 * was fitted to ({@link BeltDriveHolder#exile$pulley()}), which offers its {@link #face() wire face} on every side;
 * {@link BeltDrives#tick} runs it. Its direction and Run/Hold are panel settings ({@link BeltDrivePanel}, #2680), kept in
 * the segment's panel data, so the wrench and the panel set the same thing.
 *
 * <p>With a beam face fitted (#2386, Belt Mk2) it takes a laser beam in place of the wire: the face covers the wire's
 * terminals, so it offers no wire face and holds no FE; each shot that lands is noted ({@link #take}) and runs the belt
 * on its own tick and the next ({@code BeltDrive.beamRuns}). It remembers the emitter the last shot came from, which the
 * factory engine draws from unattended.
 */
public final class DrivePulley {
    private static final String STORED = "Stored", BEAM = "Beam", FROM = "From";

    int stored;
    /** Whether anything beside it can give a signal; if not, it runs at the body's cap. */
    boolean controlled;
    int signal;
    /** The signed RPM it last set the belt to. */
    float running = Float.NaN;
    /** Whether a beam face is fitted: it runs on a beam, not a wire. */
    boolean beam;
    /** The tick the last shot landed on the face (-1: none since it loaded), and its FE. Light is not stored. */
    long landed = -1;
    long shot;
    /** The emitter the last shot came from, or null. */
    @Nullable BlockPos from;
    private final IEnergyStorage face = new Face();

    /** FE in the buffer. */
    public int stored() { return stored; }

    /** Whether a signal source stands beside it, and the signal it last read. */
    public boolean controlled() { return controlled; }

    public int signal() { return signal; }

    /** The signed RPM it last set the belt to; 0 before its first tick. */
    public float running() { return Float.isNaN(running) ? 0f : running; }

    /** The wire face: takes FE up to the buffer's room, gives none back. None with a beam face fitted. */
    public @Nullable IEnergyStorage face() { return beam ? null : face; }

    /** Whether a beam face is fitted (Belt Mk2). */
    public boolean beam() { return beam; }

    /** The emitter its last shot came from, or null. */
    public @Nullable BlockPos from() { return from; }

    /** Whether a shot landed on the face this tick or the last. */
    public boolean lit(long now) { return beam && landed >= 0 && now - landed < BeltDrive.BEAM_LIT_TICKS; }

    /** The FE of the last shot. */
    public long shot() { return shot; }

    /** Fits the beam face: the wire's FE goes, since the face covers its terminals. */
    void fitBeam() {
        beam = true;
        stored = 0;
    }

    /**
     * A shot of {@code fe} lands on the beam face on tick {@code now}, from {@code source} (null: unknown). The face spends
     * the whole shot, as a beam's target does; returns what it took (0 with no face).
     */
    long take(long fe, long now, @Nullable BlockPos source) {
        if (!beam || fe <= 0) return 0;
        landed = now;
        shot = fe;
        if (source != null) from = source;
        return fe;
    }

    /** Reads the signal beside {@code pos}: whether a signal source stands next to it, and the strongest signal in. */
    void look(Level level, BlockPos pos) {
        boolean any = false;
        for (Direction d : Direction.values()) {
            BlockPos q = pos.relative(d);
            if (level.isLoaded(q) && level.getBlockState(q).isSignalSource()) {
                any = true;
                break;
            }
        }
        controlled = any;
        signal = any ? level.getBestNeighborSignal(pos) : 0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (stored > 0) tag.putInt(STORED, stored);
        if (beam) tag.putBoolean(BEAM, true);
        if (from != null) tag.putLong(FROM, from.asLong());
        return tag;
    }

    public static DrivePulley load(CompoundTag tag) {
        DrivePulley p = new DrivePulley();
        p.stored = Math.max(0, Math.min(BeltDrive.BUFFER_FE, tag.getInt(STORED)));
        p.beam = tag.getBoolean(BEAM);
        p.from = tag.contains(FROM) ? BlockPos.of(tag.getLong(FROM)) : null;
        return p;
    }

    private final class Face implements IEnergyStorage {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int took = BeltDrive.accept(stored, amount);
            if (!simulate) stored += took;
            return took;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) { return 0; }

        @Override
        public int getEnergyStored() { return stored; }

        @Override
        public int getMaxEnergyStored() { return BeltDrive.BUFFER_FE; }

        @Override
        public boolean canExtract() { return false; }

        @Override
        public boolean canReceive() { return true; }
    }
}
