package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile.rules.world.Embankment;
import com.cybersicilian.exile.rules.world.WayOut.Land;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Earth banked round the Wake Hall's footing where the land falls away (Ian, 2026-12-02). The hall and its library
 * take the height of the one column at the centre, so on a knoll or over a slope their rubble foundation stood as a
 * sheer pillar. {@link Embankment} plans a bank that falls a block for each block out until it meets the ground, and
 * this lays it in each column's own soil: its top block on top (grass, sand, stone, whatever the land there is), the
 * block under that for a few blocks down, and stone in the heart. Under water it heaps the bed's sand or gravel, and
 * the rubble foundation disappears under it. Trunks it reaches stay standing, so the trees grow out of the bank; plants
 * it buries go. Ground at or above the bank is left as it is.
 */
final class WakeBank {
    /** How far out the bank may run from the footing: well inside the chunks the Foundry's build loads. */
    static final int REACH = 24;
    private static final int SOIL = 3; // the land's own soil this deep under the top block, then stone
    private static final int WEST = -WakeHall.R - 3;
    private static final int NORTH = -WakeHall.R - 3;
    private static final int SOUTH = WakeLibrary.SOUTH + WakeLibrary.APRON;

    private WakeBank() {
    }

    /** Banks earth round the hall and its library, whose floor is at {@code y}. */
    static void heap(FoundryBuilder b, int y) {
        ServerLevel level = b.level();
        int width = -2 * WEST + 1 + 2 * REACH;
        int depth = SOUTH - NORTH + 1 + 2 * REACH;
        int[] top = new int[width * depth];
        int[] footing = new int[top.length];
        Land land = new Land(WEST - REACH, NORTH - REACH, width, depth, top, new boolean[top.length]);
        for (int z = land.minZ(); z < land.minZ() + depth; z++) {
            for (int x = land.minX(); x < land.minX() + width; x++) {
                int i = land.index(x, z);
                footing[i] = founded(x, z) ? y : Embankment.NONE;
                top[i] = footing[i] == Embankment.NONE ? bed(level, x, z) : y;
            }
        }
        int[] bank = Embankment.heap(land, footing, REACH);
        for (int i = 0; i < bank.length; i++) {
            if (bank[i] != Embankment.NONE) {
                lay(b, i % width + land.minX(), i / width + land.minZ(), top[i], bank[i]);
            }
        }
    }

    /** Whether the hall or its library stands on (x, z): their plots, with the apron and the earth banked on them. */
    private static boolean founded(int x, int z) {
        boolean hall = Math.abs(x) <= -WEST && z >= NORTH && z <= -NORTH;
        boolean library = Math.abs(x) <= WakeLibrary.HALF + 3 && z >= WakeLibrary.NORTH && z <= SOUTH;
        return hall || library;
    }

    /** The column's solid ground, under its plants, trunks, leaves and water. */
    private static int bed(ServerLevel level, int x, int z) {
        int y = WakeGrove.surface(level, x, z) - 1;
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
    private static void lay(FoundryBuilder b, int x, int z, int ground, int bank) {
        ServerLevel level = b.level();
        BlockState skin = soil(level.getBlockState(new BlockPos(x, ground, z)), Blocks.GRASS_BLOCK.defaultBlockState());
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

    /** The land's own block, if it is earth or stone to heap; else the given fallback. */
    private static BlockState soil(BlockState s, BlockState fallback) {
        boolean earth = s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.CLAY);
        return earth && !s.hasBlockEntity() ? s : fallback;
    }
}
