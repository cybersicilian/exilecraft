package com.cybersicilian.exile_core.compat.belt;

import com.cybersicilian.exile.rules.belt.BeltDrive;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * One fitted drive pulley's state (#2383): its direction (set with the wrench), its FE buffer, and the signal it last
 * read. It lives on the belt segment it was fitted to ({@link BeltDriveHolder#exile$pulley()}), which offers its
 * {@link #face() wire face} on every side; {@link BeltDrives#tick} runs it.
 */
public final class DrivePulley {
    private static final String REVERSED = "Reversed", STORED = "Stored";

    boolean reversed;
    int stored;
    /** Whether anything beside it can give a signal; if not, it runs at the body's cap. */
    boolean controlled;
    int signal;
    /** The signed RPM it last set the belt to. */
    float running = Float.NaN;
    private final IEnergyStorage face = new Face();

    public boolean reversed() { return reversed; }

    /** The wire face: takes FE up to the buffer's room, gives none back. */
    public IEnergyStorage face() { return face; }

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
        if (reversed) tag.putBoolean(REVERSED, true);
        if (stored > 0) tag.putInt(STORED, stored);
        return tag;
    }

    public static DrivePulley load(CompoundTag tag) {
        DrivePulley p = new DrivePulley();
        p.reversed = tag.getBoolean(REVERSED);
        p.stored = Math.max(0, Math.min(BeltDrive.BUFFER_FE, tag.getInt(STORED)));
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
