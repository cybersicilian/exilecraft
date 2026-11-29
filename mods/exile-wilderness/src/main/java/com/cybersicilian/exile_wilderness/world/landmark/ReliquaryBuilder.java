package com.cybersicilian.exile_wilderness.world.landmark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The reliquary (replaces vanilla's desert pyramid): an Artificer tomb, a stepped sandstone pyramid half drowned in
 * the dunes, capped in verdigris with a tuning spire. Steps lead down to a pillared hall where the sand has drifted
 * in over things worth brushing; a ladder drops to the sealed vault, where a tuner lies on a bier between four
 * chests and the Order's own guard waits under a plate in the floor.
 *
 * <p>Local frame: origin on the sand at the pyramid's centre; tiers step up from y -4; the stair down is toward +z.
 */
final class ReliquaryBuilder {
    private ReliquaryBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        // 1. Six tiers, two high, each two in from the one below; the lower two sit in the sand.
        for (int i = 0; i <= 5; i++) {
            int h = 10 - 2 * i;
            for (int y = -4 + 2 * i; y <= -3 + 2 * i; y++) {
                for (int x = -h; x <= h; x++) {
                    for (int z = -h; z <= h; z++) {
                        boolean face = Math.abs(x) == h || Math.abs(z) == h;
                        if (face && y == -3 + 2 * i && rnd.nextFloat() < 0.06f * i) {
                            pl.set(x, y, z, Blocks.SAND.defaultBlockState()); // weathered off, drifted in
                            continue;
                        }
                        pl.set(x, y, z, face && y == -3 + 2 * i ? Blocks.CUT_SANDSTONE.defaultBlockState() : sandstone(rnd));
                    }
                }
            }
            if (i == 0) {
                Ruin.floor(pl, -h, -h, h, h, -5, Blocks.SANDSTONE.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState(), 8);
            }
        }
        // The cap and the tuning spire.
        Ruin.fill(pl, -1, 8, -1, 1, 8, 1, Ruin::verdigris, rnd);
        pl.set(0, 9, 0, Blocks.OXIDIZED_CUT_COPPER.defaultBlockState());
        pl.set(0, 10, 0, Blocks.LIGHTNING_ROD.defaultBlockState());

        // 2. The hall: pillars, a mosaic floor, sand drifted along the walls, some of it worth brushing.
        Ruin.clear(pl, -4, -3, -4, 4, 1, 4);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                boolean centre = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                boolean ring = Math.max(Math.abs(x), Math.abs(z)) == 2;
                pl.set(x, -4, z, centre ? Ruin.verdigris(rnd) : ring ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            }
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                for (int y = -3; y <= 1; y++) {
                    pl.set(3 * sx, y, 3 * sz, y == 1 ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.CUT_SANDSTONE.defaultBlockState());
                }
            }
        }
        for (int i = 0; i < 16; i++) {
            int x = rnd.nextInt(9) - 4;
            int z = rnd.nextInt(9) - 4;
            if (Math.max(Math.abs(x), Math.abs(z)) != 4 || (z == 4 && Math.abs(x) <= 1)) {
                continue;
            }
            if (rnd.nextFloat() < 0.4f) {
                pl.set(x, -3, z, Blocks.SUSPICIOUS_SAND.defaultBlockState());
                BlockPos p = pl.world(x, -3, z);
                if (pl.inside(p) && pl.level.getBlockEntity(p) instanceof BrushableBlockEntity be) {
                    be.setLootTable(BuiltInLootTables.DESERT_PYRAMID_ARCHAEOLOGY, piece.seed ^ p.asLong());
                }
            } else {
                pl.set(x, -3, z, Blocks.SAND.defaultBlockState());
            }
        }

        // 3. The way in: a passage out through the tiers, its own walls and roof in the sand, then steps up.
        Ruin.clear(pl, -1, -3, 5, 1, -1, 10);
        for (int z = 5; z <= 13; z++) {
            for (int y = -3; y <= 0; y++) {
                if (z > 8) {
                    pl.set(-2, y, z, Blocks.CUT_SANDSTONE.defaultBlockState());
                    pl.set(2, y, z, Blocks.CUT_SANDSTONE.defaultBlockState());
                }
            }
            pl.set(-1, -4, z, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            pl.set(0, -4, z, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            pl.set(1, -4, z, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = 8; z <= 10; z++) {
                pl.set(x, 0, z, Blocks.CUT_SANDSTONE.defaultBlockState()); // the passage roof, where the tiers don't cover it
            }
            for (int s = 0; s < 3; s++) {
                int z = 11 + s;
                int y = -3 + s;
                pl.set(x, y, z, Ruin.stair(pl, Blocks.SANDSTONE_STAIRS.defaultBlockState(), Direction.SOUTH, false));
                Ruin.clear(pl, x, y + 1, z, x, 2, z);
            }
            Ruin.clear(pl, x, 0, 14, x, 2, 15);
        }
        // The lintel over the door, banded in copper.
        for (int x = -2; x <= 2; x++) {
            pl.set(x, 0, 7, Ruin.verdigris(rnd));
        }

        // 4. The vault: a ladder down from the hall's heart, a bier, four chests, and the plate over the guard.
        Ruin.fill(pl, -4, -11, -4, 4, -5, 4, Blocks.SANDSTONE.defaultBlockState());
        Ruin.clear(pl, -3, -9, -3, 3, -6, 3);
        Ruin.fill(pl, -3, -10, -3, 3, -10, 3, Blocks.CUT_SANDSTONE.defaultBlockState());
        Ruin.fill(pl, 0, -9, -1, 0, -6, -1, Blocks.CHISELED_SANDSTONE.defaultBlockState());
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH));
        for (int y = -9; y <= -4; y++) {
            pl.set(0, y, 0, ladder);
        }
        pl.set(0, -4, -1, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                pl.loot(3 * sx, -9, 3 * sz, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(sz < 0 ? Direction.SOUTH : Direction.NORTH)),
                        BuiltInLootTables.DESERT_PYRAMID, rnd);
            }
        }
        // The bier against the back wall, candles at its head, the rite on a lectern beside it.
        for (int x = -1; x <= 1; x++) {
            pl.set(x, -9, -3, Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE));
            pl.set(x, -8, -3, x == 0 ? Blocks.LIGHTNING_ROD.defaultBlockState() : Blocks.CANDLE.defaultBlockState()
                    .setValue(BlockStateProperties.CANDLES, 1 + rnd.nextInt(3)));
        }
        Ruin.lectern(pl, 2, -9, -2, Direction.SOUTH, LandmarkLore.reliquaryRite(piece, RandomSource.create(piece.seed)));
        // The guard: a plate where the ladder lands, the Order's charges under the floor.
        pl.set(0, -9, 1, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        pl.set(0, -11, 1, Blocks.TNT.defaultBlockState());
        pl.set(1, -11, 1, Blocks.TNT.defaultBlockState());
        pl.set(-1, -11, 1, Blocks.TNT.defaultBlockState());
        pl.set(0, -11, 2, Blocks.TNT.defaultBlockState());
    }

    private static BlockState sandstone(RandomSource rnd) {
        float f = rnd.nextFloat();
        return f < 0.7f ? Blocks.SANDSTONE.defaultBlockState() : f < 0.9f ? Blocks.SMOOTH_SANDSTONE.defaultBlockState() : Blocks.CUT_SANDSTONE.defaultBlockState();
    }
}
