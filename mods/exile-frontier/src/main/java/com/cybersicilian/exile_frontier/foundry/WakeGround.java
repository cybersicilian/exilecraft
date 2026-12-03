package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile.rules.world.Grading;
import com.cybersicilian.exile.rules.world.WayOut.Land;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The ground round the Wake Hall, graded to the land (Ian, 2026-12-02). The hall and its library take the height of
 * the one column at the centre, so on a knoll their rubble foundation stood as a sheer pillar, and in a hillside their
 * plots were cut sheer, 24 blocks up. {@link Grading} plans a slope of a block for each block out from the footing,
 * until it meets the land as it was, and this moves the earth:
 *
 * <ul>
 *   <li>a <b>bank</b> where the land falls away, heaped in each column's own soil: its top block on top (grass, sand,
 *       stone, whatever the land there is), the block under that a few blocks down, stone in the heart. Under water
 *       it heaps the bed's sand or gravel. Trunks it reaches stay standing, so the trees grow out of the bank.</li>
 *   <li>a <b>cutting</b> where the land stands over the floor, cut back to the sky (its trees with it) and topped
 *       with the block the land had on top. Water is never cut. The plots themselves are opened to the sky too, where
 *       land stood over their clearing.</li>
 * </ul>
 *
 * <p>Land between the two is left as it is.
 */
final class WakeGround {
    /** How far out the grading may run from the footing: well inside the chunks the Foundry's build loads. */
    static final int REACH = 24;
    private static final int SOIL = 3; // the land's own soil this deep under a bank's top block, then stone
    private static final int WEST = -WakeHall.R - 3;
    private static final int NORTH = -WakeHall.R - 3;
    private static final int SOUTH = WakeLibrary.SOUTH + WakeLibrary.APRON;
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();

    private WakeGround() {
    }

    /** Grades the land round the hall and its library, whose floor is at {@code y}. */
    static void grade(FoundryBuilder b, int y) {
        ServerLevel level = b.level();
        int width = -2 * WEST + 1 + 2 * REACH;
        int depth = SOUTH - NORTH + 1 + 2 * REACH;
        int[] top = new int[width * depth];
        boolean[] wet = new boolean[top.length];
        int[] footing = new int[top.length];
        Land land = new Land(WEST - REACH, NORTH - REACH, width, depth, top, wet);
        for (int z = land.minZ(); z < land.minZ() + depth; z++) {
            for (int x = land.minX(); x < land.minX() + width; x++) {
                int i = land.index(x, z);
                footing[i] = founded(x, z) ? y : Grading.NONE;
                top[i] = footing[i] == Grading.NONE ? bed(level, x, z) : y;
                wet[i] = !level.getFluidState(new BlockPos(x, top[i] + 1, z)).isEmpty();
            }
        }
        int[] grade = Grading.grade(land, footing, REACH);
        for (int i = 0; i < grade.length; i++) {
            int x = i % width + land.minX();
            int z = i / width + land.minZ();
            if (footing[i] != Grading.NONE) {
                clear(b, x, z, y + WakeHall.CLEARED + 1); // land standing over the plot's clearing
            } else if (grade[i] != Grading.NONE && grade[i] > top[i]) {
                bank(b, x, z, top[i], grade[i]);
            } else if (grade[i] != Grading.NONE) {
                cut(b, x, z, top[i], grade[i]);
            }
        }
    }

    /** Whether the hall or its library stands on (x, z): their plots, with the apron and the earth banked on them. */
    private static boolean founded(int x, int z) {
        boolean hall = Math.abs(x) <= -WEST && z >= NORTH && z <= -NORTH;
        boolean library = Math.abs(x) <= WakeLibrary.HALF + 3 && z >= WakeLibrary.NORTH && z <= SOUTH;
        return hall || library;
    }

    /** The column's top block: earth, stone, a leaf or water. */
    private static int sky(ServerLevel level, int x, int z) {
        return WakeGrove.surface(level, x, z) - 1;
    }

    /** The column's solid ground, under its plants, trunks, leaves and water. */
    private static int bed(ServerLevel level, int x, int z) {
        int y = sky(level, x, z);
        while (y > level.getMinBuildHeight() && loose(level.getBlockState(new BlockPos(x, y, z)))) {
            y--;
        }
        return y;
    }

    /** What isn't ground: air, plants, water and what grows in it, trunks and leaves. */
    private static boolean loose(BlockState s) {
        return s.isAir() || s.canBeReplaced() || !s.blocksMotion() || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES);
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

    /** Clears the column from {@code from} up to its top block: earth, stone, trunks and leaves. */
    private static void clear(FoundryBuilder b, int x, int z, int from) {
        for (int y = sky(b.level(), x, z); y >= from; y--) {
            if (!b.level().getBlockState(new BlockPos(x, y, z)).isAir()) {
                b.set(x, y, z, Blocks.AIR);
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
