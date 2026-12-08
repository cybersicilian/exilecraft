package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.block.SeamBlocks;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Burrows (Ian, 2026-12-03: "Biter nests to be scattered around the world that are portals to the biter world rather
 * than other normal portals"; docs/globe.md § Burrows). The hive, MineTorio's biter world, is the globe's layer
 * between the crust and the Undergarden at 1:2; its only ways in from the overworld are the burrows scattered over the
 * Outlands (Act 7). A burrow is a 3x3 shaft {@link #DEPTH} blocks down under a mound of packed mud and old bones,
 * guarded by three of MineTorio's biter spawners, so the nest's biters and the blight round it come with it. At its
 * foot lies the mouth ({@link BurrowBlock}). Drop in and you come out on the rim of the matching burrow in the hive at
 * half the coordinates, dug the first time anyone comes through ({@link #findOrDig}); that one leads back up to twice
 * its own. The layout is drawn from the centre alone, so a burrow dug in generation and one dug for an arrival match.
 */
public final class Burrows {
    /** Overworld blocks per hive block: the hive is 1:2, between the crust (1:1) and the Undergarden (1:4). */
    public static final int SCALE = 2;
    /** Blocks from the ground down to the mouth: deep enough that the shaft's foot is dark from the rim. */
    static final int DEPTH = 9;
    /** Half the shaft's width: 3x3. */
    static final int HALF = 1;
    /** The packed-mud wall round the shaft, and the mound's outer ring at ground level. */
    private static final int WALL = HALF + 1;
    private static final int MOUND = WALL + 1;
    /** How far from the centre the nest's three spawners stand. */
    private static final int GUARD = 5;
    /** How far round the expected centre an arrival looks for a burrow already dug. */
    private static final int SEARCH = 3;
    private static final ResourceLocation SPAWNER = ResourceLocation.parse("minetorio:biter_spawner");

    private Burrows() {
    }

    /**
     * Whether a burrow fits with its ground at {@code top.below()}: land, not a tree, and the mound's corners within
     * three blocks of the centre's height.
     */
    static boolean fits(LevelReader level, BlockPos top, Heightmap.Types heightmap) {
        BlockState ground = level.getBlockState(top.below());
        if (!ground.getFluidState().isEmpty() || ground.isAir() || ground.is(BlockTags.LEAVES)
                || ground.is(BlockTags.LOGS)) {
            return false;
        }
        for (int[] corner : new int[][] {{-MOUND, -MOUND}, {MOUND, -MOUND}, {-MOUND, MOUND}, {MOUND, MOUND}}) {
            int y = level.getHeight(heightmap, top.getX() + corner[0], top.getZ() + corner[1]);
            if (Math.abs(y - top.getY()) > 3) {
                return false;
            }
        }
        return true;
    }

    /**
     * Digs a burrow whose centre's ground is {@code top.below()}: the mound, the lined shaft, the mouth at its foot
     * and, when {@code guarded}, the nest's spawners on the ground round it (read with {@code heightmap}).
     */
    static void dig(WorldGenLevel level, BlockPos top, boolean guarded, Heightmap.Types heightmap, int flags) {
        RandomSource random = RandomSource.create(Mth.getSeed(top.getX(), 0, top.getZ()));
        int ground = top.getY() - 1;
        BlockState mud = Blocks.PACKED_MUD.defaultBlockState();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -MOUND; dx <= MOUND; dx++) {
            for (int dz = -MOUND; dz <= MOUND; dz++) {
                int ring = Math.max(Math.abs(dx), Math.abs(dz));
                int x = top.getX() + dx;
                int z = top.getZ() + dz;
                // Clear grass, flowers and snow off the mound and out of the shaft's mouth.
                for (int y = ground + 1; y <= ground + 3; y++) {
                    at.set(x, y, z);
                    if (level.getBlockState(at).canBeReplaced()) {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), flags);
                    }
                }
                if (ring == MOUND) {
                    level.setBlock(at.set(x, ground, z), random.nextInt(6) == 0 ? bone(random) : mud, flags);
                    continue;
                }
                if (ring == WALL) {
                    for (int y = ground - DEPTH - 1; y <= ground; y++) {
                        level.setBlock(at.set(x, y, z), mud, flags);
                    }
                    if (random.nextInt(3) != 0) {
                        level.setBlock(at.set(x, ground + 1, z), mud, flags); // the lip, broken here and there
                    }
                    continue;
                }
                for (int y = ground - DEPTH + 1; y <= ground; y++) {
                    level.setBlock(at.set(x, y, z), Blocks.AIR.defaultBlockState(), flags);
                }
                level.setBlock(at.set(x, ground - DEPTH, z), SeamBlocks.BURROW.get().defaultBlockState(), flags);
                level.setBlock(at.set(x, ground - DEPTH - 1, z), mud, flags);
            }
        }
        if (guarded) {
            guard(level, top, random, heightmap, flags);
        }
    }

    /** Three of MineTorio's biter spawners round the mound, where the mod is loaded and the ground is dry. */
    private static void guard(WorldGenLevel level, BlockPos top, RandomSource random, Heightmap.Types heightmap,
            int flags) {
        Optional<Block> spawner = BuiltInRegistries.BLOCK.getOptional(SPAWNER);
        if (spawner.isEmpty()) {
            return;
        }
        double start = random.nextDouble() * Mth.TWO_PI;
        for (int i = 0; i < 3; i++) {
            double angle = start + i * Mth.TWO_PI / 3;
            int x = top.getX() + (int) Math.round(GUARD * Math.cos(angle));
            int z = top.getZ() + (int) Math.round(GUARD * Math.sin(angle));
            BlockPos on = new BlockPos(x, level.getHeight(heightmap, x, z), z);
            if (level.getBlockState(on.below()).getFluidState().isEmpty()) {
                level.setBlock(on, spawner.get().defaultBlockState(), flags);
            }
        }
    }

    private static BlockState bone(RandomSource random) {
        return Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                Direction.Axis.values()[random.nextInt(3)]);
    }

    /** The middle of the 3x3 mouth this mouth block belongs to (the block itself when it stands alone). */
    static BlockPos centreOf(LevelReader level, BlockPos mouth) {
        for (int ox = -HALF; ox <= HALF; ox++) {
            for (int oz = -HALF; oz <= HALF; oz++) {
                BlockPos centre = mouth.offset(ox, 0, oz);
                if (whole(level, centre)) {
                    return centre;
                }
            }
        }
        return mouth;
    }

    private static boolean whole(LevelReader level, BlockPos centre) {
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                if (!level.getBlockState(centre.offset(dx, 0, dz)).is(SeamBlocks.BURROW.get())) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * The burrow whose mouth's centre is at or near column (x, z), dug (unguarded) on the ground there if there is
     * none yet. Returns the mouth's centre.
     */
    static BlockPos findOrDig(ServerLevel level, int x, int z) {
        BlockPos found = find(level, x, z);
        if (found != null) {
            return found;
        }
        BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        dig(level, top, false, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Block.UPDATE_ALL);
        return top.below(DEPTH + 1);
    }

    /** A mouth near column (x, z), searched from the ground down past a burrow's depth; null when there is none. */
    static @Nullable BlockPos find(ServerLevel level, int x, int z) {
        for (int dx = -SEARCH; dx <= SEARCH; dx++) {
            for (int dz = -SEARCH; dz <= SEARCH; dz++) {
                int cx = x + dx;
                int cz = z + dz;
                int from = level.getHeight(Heightmap.Types.WORLD_SURFACE, cx, cz);
                int to = Math.max(level.getMinBuildHeight(), from - DEPTH - 16);
                for (int y = from; y >= to; y--) {
                    BlockPos at = new BlockPos(cx, y, cz);
                    if (level.getBlockState(at).is(SeamBlocks.BURROW.get())) {
                        return centreOf(level, at);
                    }
                }
            }
        }
        return null;
    }

    /** The block over the centre of the ground a burrow was dug from (its feature's origin), from its mouth's centre. */
    static BlockPos top(BlockPos mouth) {
        return mouth.above(DEPTH + 1);
    }

    /** Where to stand beside a burrow dug from {@code top}: on the mound's rim, east of the hole (#2764). */
    static BlockPos rim(BlockPos top) {
        return top.offset(MOUND, 0, 0);
    }

    /** Where an arrival stands: on the mound beside the hole, east of the mouth's centre. */
    static Vec3 landing(ServerLevel level, BlockPos mouth) {
        int x = mouth.getX() + MOUND;
        int z = mouth.getZ();
        return new Vec3(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
    }
}
