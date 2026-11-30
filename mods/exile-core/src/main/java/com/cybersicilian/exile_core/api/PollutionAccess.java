package com.cybersicilian.exile_core.api;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * The one way any mod reads (or adds to) the world's air pollution and garbage (design bible: Finite world,
 * Pollution and garbage). Exile Core owns the systems; the villages thread (Exile Commons) reads them for village
 * mood and needs, and later Frontier raids and the body's lung sickness read the same values. Air is a level per
 * chunk; "pressure" is that level on a 0 to 1 scale (0 clean, 1 heavy). The live instance is
 * {@link ExileServices#pollution()}; Exile Core's {@code pollution.PollutionService} implements it. On a client level
 * every read is 0.
 */
public interface PollutionAccess {
    /** The air level of the chunk holding {@code pos}. */
    double airAt(Level level, BlockPos pos);

    /** The mean air level over the square of chunks within {@code chunkRadius} of {@code center}'s chunk. */
    double meanAir(Level level, BlockPos center, int chunkRadius);

    /** 0 (clean) to 1 (heavy): the mean air over the chunk radius, through the pack's effect curve. */
    double pressure(Level level, BlockPos center, int chunkRadius);

    /** The share of normal crop growth at {@code pos} (1 clean, less in polluted air). */
    double cropGrowth(Level level, BlockPos pos);

    /** Adds air to the chunk holding {@code pos} now (negative scrubs). For lines that pollute by throughput. */
    void addAir(Level level, BlockPos pos, double amount);

    /** All the air the level has ever emitted (#1115); it only rises. */
    double cumulative(Level level);

    /** Raid evolution, 0 to 1, from {@link #cumulative}: Factorio's evolution, read by Legends' raid pressure. */
    double evolution(Level level);

    /**
     * What a raid on the smoke goes for (Factorio's attack groups, #1146): in the dirtiest chunk within
     * {@code chunkRadius} of {@code center}'s, its strongest emitter, else the chunk's middle on the surface. Empty
     * when every chunk in reach is clean.
     */
    Optional<BlockPos> polluter(Level level, BlockPos center, int chunkRadius);

    /** Garbage heaps (blocks in {@code #c:garbage}) in the loaded part of the box from {@code min} to {@code max}, inclusive. */
    int garbageIn(Level level, BlockPos min, BlockPos max);

    /** Until Exile Core installs the real one: clean air, no garbage. */
    PollutionAccess NONE = new PollutionAccess() {
        public double airAt(Level l, BlockPos p) { return 0; }

        public double meanAir(Level l, BlockPos c, int r) { return 0; }

        public double pressure(Level l, BlockPos c, int r) { return 0; }

        public double cropGrowth(Level l, BlockPos p) { return 1; }

        public void addAir(Level l, BlockPos p, double a) {}

        public double cumulative(Level l) { return 0; }

        public double evolution(Level l) { return 0; }

        public Optional<BlockPos> polluter(Level l, BlockPos c, int r) { return Optional.empty(); }

        public int garbageIn(Level l, BlockPos a, BlockPos b) { return 0; }
    };
}
