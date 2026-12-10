package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_core.compat.KineticSpeed;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A running Harmonizer (#3005). Every {@link #PERIOD} ticks it reads the fastest Create drive touching it (a fan or a
 * shaft, through {@link KineticSpeed}, so the Frontier needs no Create classes) and, while one turns, sweeps a ball of
 * {@link #radius} blocks round itself a slice at a time, tuning up to {@link #tunes} sour blocks a pass back
 * ({@link Harmonizers#tune}). A faster drive reaches further and works quicker. The sweep keeps its place, so every
 * block in reach is visited once a round however sour ground is laid out.
 *
 * <p>{@link #runTicks} counts how long it has run without stopping: the Backlash's "run uninterrupted for a time"
 * (world-and-events.md thin spot 6) reads it.
 */
public class HarmonizerBlockEntity extends BlockEntity {
    /** Ticks between passes. */
    static final int PERIOD = 10;
    /** Positions looked at in a pass (a radius-12 ball's cube takes about 15 passes, under 8 seconds). */
    static final int SCAN = 1024;
    static final int MIN_RADIUS = 4, MAX_RADIUS = 12;

    private int cursor;
    private long runTicks;

    public HarmonizerBlockEntity(BlockPos pos, BlockState state) {
        super(Harmonizers.HARMONIZER_ENTITY.get(), pos, state);
    }

    /** Reach in blocks: 4 at a crawl, 6 at 64 RPM, 8 at 128, 12 at 256. */
    static int radius(float rpm) {
        return Mth.clamp(MIN_RADIUS + (int) (rpm / 32f), MIN_RADIUS, MAX_RADIUS);
    }

    /** Sour blocks tuned back at most per pass: 1, 2 from 128 RPM, 3 at 256. */
    static int tunes(float rpm) {
        return 1 + Math.min(2, (int) (rpm / 128f));
    }

    /** How long it has run without stopping, in ticks. */
    public long runTicks() {
        return runTicks;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HarmonizerBlockEntity harmonizer) {
        if (!(level instanceof ServerLevel server) || Math.floorMod(level.getGameTime() + pos.asLong(), PERIOD) != 0) return;
        float rpm = 0f;
        for (Direction d : Direction.values()) rpm = Math.max(rpm, KineticSpeed.at(level, pos.relative(d)));
        boolean running = rpm > 0f;
        if (running != state.getValue(HarmonizerBlock.RUNNING)) {
            level.setBlock(pos, state.setValue(HarmonizerBlock.RUNNING, running), 3);
        }
        if (!running) {
            if (harmonizer.runTicks != 0) {
                harmonizer.runTicks = 0;
                harmonizer.setChanged();
            }
            return;
        }
        harmonizer.runTicks += PERIOD;
        harmonizer.sweep(server, pos, radius(rpm), tunes(rpm));
        harmonizer.setChanged();
    }

    /** One slice of the sweep through the cube round {@code pos}, skipping its corners outside the ball. */
    private void sweep(ServerLevel level, BlockPos pos, int r, int budget) {
        int side = 2 * r + 1, volume = side * side * side, reach = r * r;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < SCAN && budget > 0; i++) {
            if (cursor >= volume || cursor < 0) cursor = 0;
            int c = cursor++;
            int dx = c % side - r, dy = c / side % side - r, dz = c / (side * side) - r;
            if (dx * dx + dy * dy + dz * dz > reach) continue;
            at.setWithOffset(pos, dx, dy, dz);
            if (level.isLoaded(at) && Harmonizers.tune(level, at)) budget--;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Cursor", cursor);
        tag.putLong("RunTicks", runTicks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cursor = tag.getInt("Cursor");
        runTicks = tag.getLong("RunTicks");
    }
}
