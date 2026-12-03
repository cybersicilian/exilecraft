package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The aerie on a major island: the old artificer order's lookout, in the bible's ruin palette (docs/worldgen.md,
 * "One palette"): cracked and mossy stone brick under a hipped roof of copper stairs gone green with weather, grates
 * for windows, an unlit bulb, a lightning rod for a finial. Its chest is the sky chest: its loot table (data) holds a
 * mobility accessory and glowstone for an Aether portal's frame. 7 by 7 inside its walls, its door towards the lake,
 * on the level pad the island's shape leaves for it.
 */
final class Aerie {
    private static final int R = 3;

    private Aerie() {
    }

    static void build(WorldGenLevel level, ChunkGenerator generator, BoundingBox chunkBox, IslandPlan plan,
                      IslandShape shape, RandomSource rnd) {
        IslandPlan.Hut hut = plan.hut();
        BlockPos origin = plan.origin().offset(hut.dx(), shape.padTop(), hut.dz());
        Placer pl = new Placer(level, generator, chunkBox, origin, hut.facing());
        BlockState[] bricks = {Blocks.STONE_BRICKS.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(),
                Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState()};
        int eaves = R + 1;
        // Clear the site and lay the floor on the pad.
        for (int x = -eaves; x <= eaves; x++) {
            for (int z = -eaves; z <= eaves; z++) {
                for (int y = 1; y <= IslandPlan.Hut.HEIGHT; y++) {
                    pl.set(x, y, z, Placer.air());
                }
                if (Math.max(Math.abs(x), Math.abs(z)) <= R) {
                    pl.set(x, 0, z, bricks[rnd.nextInt(bricks.length)]);
                }
            }
        }
        // Walls: copper corners, brick between, a grate in the middle of each side but the door's.
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                boolean edgeX = Math.abs(x) == R;
                boolean edgeZ = Math.abs(z) == R;
                if (!edgeX && !edgeZ) {
                    continue;
                }
                for (int y = 1; y <= 4; y++) {
                    BlockState s;
                    if (edgeX && edgeZ) {
                        s = Blocks.WEATHERED_CUT_COPPER.defaultBlockState();
                    } else if (z == R && x == 0 && y <= 2) {
                        s = Placer.air(); // the door
                    } else if (y == 2 && (x == 0 || z == 0)) {
                        s = Blocks.WEATHERED_COPPER_GRATE.defaultBlockState();
                    } else {
                        s = bricks[rnd.nextInt(bricks.length)];
                    }
                    pl.set(x, y, z, s);
                }
            }
        }
        // The ceiling over the walls, then a hipped roof: a course of stairs per ring, eaves out past the walls, full
        // blocks along the hips, a cap and the rod.
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                pl.set(x, 5, z, Blocks.WEATHERED_CUT_COPPER.defaultBlockState());
            }
        }
        for (int ring = eaves; ring >= 1; ring--) {
            int y = ring == eaves ? 5 : 6 + (R - ring);
            boolean weathered = ring >= R;
            BlockState stair = (weathered ? Blocks.WEATHERED_CUT_COPPER_STAIRS : Blocks.OXIDIZED_CUT_COPPER_STAIRS)
                    .defaultBlockState();
            BlockState hip = (weathered ? Blocks.WEATHERED_CUT_COPPER : Blocks.OXIDIZED_CUT_COPPER).defaultBlockState();
            for (int i = -ring; i <= ring; i++) {
                boolean corner = Math.abs(i) == ring;
                pl.set(i, y, -ring, corner ? hip : stair.setValue(StairBlock.FACING, pl.turn(Direction.SOUTH)));
                pl.set(i, y, ring, corner ? hip : stair.setValue(StairBlock.FACING, pl.turn(Direction.NORTH)));
                if (!corner) {
                    pl.set(-ring, y, i, stair.setValue(StairBlock.FACING, pl.turn(Direction.EAST)));
                    pl.set(ring, y, i, stair.setValue(StairBlock.FACING, pl.turn(Direction.WEST)));
                }
            }
        }
        pl.set(0, 9, 0, Blocks.OXIDIZED_CUT_COPPER.defaultBlockState());
        pl.set(0, 10, 0, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING, Direction.UP));
        // Inside: the unlit bulb, a little moss, and the sky chest against the back wall, facing the door.
        pl.set(0, 4, 0, Blocks.WEATHERED_COPPER_BULB.defaultBlockState());
        for (int i = 0; i < 3; i++) {
            if (rnd.nextBoolean()) {
                pl.set(rnd.nextInt(5) - 2, 1, rnd.nextInt(4) - 1, Blocks.MOSS_CARPET.defaultBlockState());
            }
        }
        pl.loot(0, 1, -(R - 1), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                plan.hut().loot(), rnd);
    }
}
