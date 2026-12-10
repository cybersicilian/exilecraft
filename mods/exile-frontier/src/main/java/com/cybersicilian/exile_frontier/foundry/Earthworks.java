package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile.rules.world.Grading;
import com.cybersicilian.exile.rules.world.WayOut.Land;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Moves the earth round whatever the Foundry's builders set on the land (the Wake Hall, the Wake Road, its ruins), so
 * nothing stands on a sheer pillar or in a sheer pit (Ian, 2026-12-02). {@link Grading} plans the slope, a block for
 * each block out from the footing until it meets the land as it was, and this lays it:
 *
 * <ul>
 *   <li>a <b>bank</b> where the land falls away, heaped in each column's own soil: its top block on top (grass, sand,
 *       stone, whatever the land there is), the block under that a few blocks down, stone in the heart. Under water
 *       it heaps the bed's sand or gravel. Trunks it reaches stay standing, so the trees grow out of the bank.</li>
 *   <li>a <b>cutting</b> where the land stands over the footing, cut back to the sky (its trees with it) and topped
 *       with the block the land had on top. Water is never cut.</li>
 * </ul>
 *
 * <p>Land between the two, and every column of the footing, is left as it is.
 */
final class Earthworks {
    private static final int SOIL = 3; // the land's own soil this deep under a bank's top block, then stone
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();

    /** The floor something stands on at a column (its top block), or {@link Grading#NONE} for open land. */
    @FunctionalInterface
    interface Footing {
        int floor(int x, int z);
    }

    private Earthworks() {
    }

    /** Grades the land from (minX, minZ) to (maxX, maxZ), inclusive, round the footing, up to {@code reach} out. */
    static void grade(FoundryBuilder b, int minX, int minZ, int maxX, int maxZ, Footing footing, int reach) {
        ServerLevel level = b.level();
        int width = maxX - minX + 1;
        int depth = maxZ - minZ + 1;
        int[] top = new int[width * depth];
        boolean[] wet = new boolean[top.length];
        int[] floors = new int[top.length];
        Land land = new Land(minX, minZ, width, depth, top, wet);
        for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
                int i = land.index(x, z);
                floors[i] = footing.floor(x, z);
                top[i] = floors[i] == Grading.NONE ? bed(level, x, z) : floors[i];
                wet[i] = !level.getFluidState(new BlockPos(x, top[i] + 1, z)).isEmpty();
            }
        }
        int[] grade = Grading.grade(land, floors, reach);
        for (int i = 0; i < grade.length; i++) {
            int x = i % width + minX;
            int z = i / width + minZ;
            if (grade[i] == Grading.NONE) {
                continue;
            }
            if (grade[i] > top[i]) {
                bank(b, x, z, top[i], grade[i]);
            } else {
                cut(b, x, z, top[i], grade[i]);
            }
        }
    }

    /** The column's top block: earth, stone, a leaf or water. */
    static int sky(ServerLevel level, int x, int z) {
        return WakeGrove.surface(level, x, z) - 1;
    }

    /** The column's solid ground, under its plants, trunks, leaves and water. */
    static int bed(ServerLevel level, int x, int z) {
        int y = sky(level, x, z);
        while (y > level.getMinBuildHeight() && loose(level.getBlockState(new BlockPos(x, y, z)))) {
            y--;
        }
        return y;
    }

    /** What isn't ground: air, plants, water and what grows in it, trunks and leaves. */
    static boolean loose(BlockState s) {
        return s.isAir() || s.canBeReplaced() || !s.blocksMotion() || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES);
    }

    /**
     * Clears the column from {@code from} up to its top block: earth, stone, trunks, leaves and the plants on them.
     * From the world-surface heightmap, not {@link #sky}'s motion-blocking one: grass, flowers and coppice stools block
     * no motion, so a cutting cleared from under them left them hanging in the air.
     */
    static void clear(FoundryBuilder b, int x, int z, int from) {
        int top = b.level().getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
        for (int y = top; y >= from; y--) {
            if (!b.level().getBlockState(new BlockPos(x, y, z)).isAir()) {
                b.set(x, y, z, Blocks.AIR);
            }
        }
    }

    /** Fills the column under {@code y} down to its ground with the soil it has, so nothing built there floats. */
    static void found(FoundryBuilder b, int x, int z, int y) {
        int ground = bed(b.level(), x, z);
        if (ground < y - 1) {
            bank(b, x, z, ground, y - 1);
        }
    }

    /** The column's own top block, if it is earth or stone; else grass. */
    static BlockState skin(ServerLevel level, int x, int z) {
        return soil(level.getBlockState(new BlockPos(x, bed(level, x, z), z)), GRASS);
    }

    /** Heaps one column from its ground at {@code ground} up to {@code bank}, in the soil it already has. */
    private static void bank(FoundryBuilder b, int x, int z, int ground, int bank) {
        ServerLevel level = b.level();
        BlockState skin = soil(level.getBlockState(new BlockPos(x, ground, z)), GRASS);
        BlockState body = soil(level.getBlockState(new BlockPos(x, ground - 1, z)), Blocks.DIRT.defaultBlockState());
        boolean snowy = level.getBlockState(new BlockPos(x, ground + 1, z)).is(Blocks.SNOW);
        for (int y = bank; y > ground; y--) {
            BlockState here = level.getBlockState(new BlockPos(x, y, z));
            if (here.is(BlockTags.LOGS) || !loose(here)) {
                continue; // a trunk, or a stone the walk down passed over: it stays in the bank
            }
            b.set(x, y, z, y == bank ? skin : bank - y <= SOIL ? body : Blocks.STONE.defaultBlockState());
        }
        BlockState over = level.getBlockState(new BlockPos(x, bank + 1, z));
        if (!over.isAir() && over.canBeReplaced() && over.getFluidState().isEmpty()) {
            b.set(x, bank + 1, z, Blocks.AIR); // the top half of a tall plant it buried
        }
        if (snowy && level.getBlockState(new BlockPos(x, bank + 1, z)).isAir()) {
            b.set(x, bank + 1, z, Blocks.SNOW);
        }
    }

    /** Cuts one column down from its ground at {@code ground} to {@code cut}, topped with the block its top was. */
    private static void cut(FoundryBuilder b, int x, int z, int ground, int cut) {
        ServerLevel level = b.level();
        BlockState skin = soil(level.getBlockState(new BlockPos(x, ground, z)), GRASS);
        boolean snowy = level.getBlockState(new BlockPos(x, ground + 1, z)).is(Blocks.SNOW);
        clear(b, x, z, cut + 1);
        if (!loose(level.getBlockState(new BlockPos(x, cut, z)))) { // not where the cut opens a cave
            b.set(x, cut, z, skin);
            if (snowy) {
                b.set(x, cut + 1, z, Blocks.SNOW);
            }
        }
    }

    /** The land's own block, if it is earth or stone to heap or to top a cutting with; else the given fallback. */
    private static BlockState soil(BlockState s, BlockState fallback) {
        boolean earth = s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.CLAY);
        return earth && !s.hasBlockEntity() ? s : fallback;
    }
}
