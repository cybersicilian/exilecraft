package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.NestCreep;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Nests creep (biters played for horror, docs/progression/families/factory-sim.md): each pollution step, every loaded
 * nest of the table's {@code nests} rows (MineTorio's biter spawner) blights a few random columns round itself, and
 * now and then founds a new nest a step toward the strongest polluter in reach ({@link NestCreep}). The nests come
 * from the step's one block entity pass ({@link PollutionService}), so nothing ticks per block; with no nest rows (the
 * nests' mod absent) this does nothing. A nest row's own {@code blights} win over the table's: MineTorio's biter
 * spawner turns the ground round it to Exile Frontier's sour ground (biters come from the Dissonance), by data alone,
 * so without Frontier those rows drop and the global blight (coarse dirt, dead bushes) runs instead.
 */
final class NestBlight {
    /** Blocks down a blighted column one sample reaches: a plant, the ground under it, or a crown's top leaves. */
    private static final int DEPTH = PollutionService.WITHER_DEPTH + 1;
    /** No new nest this close to another (MineTorio's own expansion keeps the same gap). */
    private static final int NEST_GAP = 8;
    /** The ring counted against a nest row's {@code max_nearby}. */
    private static final int CROWD = 48;
    /** How far a creeping line may bend off the straight line to its polluter, either way. */
    private static final double WOBBLE = Math.PI / 6;

    private NestBlight() {}

    static void step(ServerLevel level, List<BlockPos> nests, PollutionService air) {
        PollutionTable table = PollutionTable.INSTANCE;
        if (nests.isEmpty()) return;
        double stepSeconds = table.model().stepSeconds();
        for (BlockPos nest : List.copyOf(nests)) {
            BlockState state = level.getBlockState(nest);
            PollutionTable.Nest row = table.nest(state);
            if (row == null) continue;
            blight(level, nest, row, table);
            if (level.random.nextDouble() < NestCreep.chance(stepSeconds, row.creepMinutes())) {
                creep(level, nest, state, row, nests, air).ifPresent(nests::add);
            }
        }
    }

    /**
     * Blights a nest row's columns: leaves wither, then plants and ground turn by the row's own {@code blights}, or
     * failing those the table's global ones (the biter spawner's own rows sour the ground: the Dissonance spreads from
     * every nest, DESIGN-CALLS 2026-12-12).
     */
    static void blight(ServerLevel level, BlockPos nest, PollutionTable.Nest row, PollutionTable table) {
        RandomSource rng = level.random;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < row.blightColumns(); i++) {
            int[] c = NestCreep.column(row.blightRadius(), rng.nextDouble(), rng.nextDouble());
            int x = nest.getX() + c[0], z = nest.getZ() + c[1];
            if (!level.isLoaded(pos.set(x, nest.getY(), z)) || !level.shouldTickBlocksAt(ChunkPos.asLong(x >> 4, z >> 4))) continue;
            pos.set(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
            for (int n = 0; n < DEPTH; n++, pos.move(Direction.DOWN)) {
                BlockState here = level.getBlockState(pos);
                BlockState dead = table.withered(here);
                if (dead != null) {
                    level.setBlock(pos, dead, Block.UPDATE_CLIENTS); // a dead crown, as the air's withering leaves it
                    continue;
                }
                dead = row.blighted(here); // the nest's own rows first (the biter spawner's sour the ground)
                if (dead == null) dead = table.blighted(here);
                if (dead == null) {
                    if (here.isAir() || here.is(BlockTags.LEAVES)) continue; // through gaps and already-dead leaves
                    break;
                }
                level.setBlock(pos, dead, Block.UPDATE_ALL);
            }
        }
    }

    /**
     * Founds a new nest a step toward the strongest polluter within the row's reach, if the spot is fit (MineTorio's
     * own rules for a founded nest: loaded, firm dry ground that isn't leaves, room above, no player near, no nest
     * close) and the spawn ring and the crowd allow it. Returns where it stands.
     */
    static Optional<BlockPos> creep(ServerLevel level, BlockPos nest, BlockState nestState, PollutionTable.Nest row,
                                    List<BlockPos> nests, PollutionService air) {
        Optional<BlockPos> polluter = air.polluter(level, nest, row.reachChunks());
        if (polluter.isEmpty()) return Optional.empty();
        double wobble = (level.random.nextDouble() * 2 - 1) * WOBBLE;
        Optional<int[]> xz = NestCreep.spot(nest.getX(), nest.getZ(), polluter.get().getX(), polluter.get().getZ(),
                row.creepStep(), row.stopShort(), wobble);
        if (xz.isEmpty()) return Optional.empty();
        int x = xz.get()[0], z = xz.get()[1];
        BlockPos spawn = level.getSharedSpawnPos();
        if (!NestCreep.farFromSpawn(x, z, spawn.getX(), spawn.getZ(), row.minSpawnDistance())) return Optional.empty();
        BlockPos probe = new BlockPos(x, nest.getY(), z);
        if (!level.isLoaded(probe) || !level.shouldTickBlocksAt(ChunkPos.asLong(x >> 4, z >> 4))) return Optional.empty();
        BlockPos at = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, probe);
        BlockState ground = level.getBlockState(at.below());
        if (!ground.getFluidState().isEmpty() || ground.is(BlockTags.LEAVES)
                || !ground.isFaceSturdy(level, at.below(), Direction.UP) || !level.getBlockState(at).canBeReplaced()) {
            return Optional.empty();
        }
        if (level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), row.playerClearance(), false) != null) return Optional.empty();
        int crowd = 0;
        for (BlockPos other : nests) {
            double d = other.distSqr(at);
            if (d < NEST_GAP * NEST_GAP) return Optional.empty();
            if (d < CROWD * CROWD) crowd++;
        }
        if (crowd >= row.maxNearby()) return Optional.empty();
        level.setBlockAndUpdate(at, nestState.getBlock().defaultBlockState());
        ExileCore.LOGGER.debug("A nest at {} crept to {} toward the polluter at {}", nest, at, polluter.get());
        return Optional.of(at.immutable());
    }
}
