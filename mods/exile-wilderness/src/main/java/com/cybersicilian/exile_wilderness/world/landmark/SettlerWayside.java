package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The settlers' wayside: the small things people leave along the way. A camp gone cold, a shrine someone may still
 * light, a well that reaches the water, a hunter's stand. Each is a few dozen blocks, built from the survivor
 * palette (spruce, cobblestone, stone brick, wool), and each gives a little: a bed, water, a pack, a lookout.
 *
 * <p>Local frame: origin on the ground at the centre (y 0 is the first free block); the front faces +z. Layout
 * decisions draw from {@code rnd} in a fixed order, so every chunk replays them; loot seeds and weathering, which
 * only run where the chunk is, come last or from their own random.
 */
final class SettlerWayside {
    static final ResourceKey<LootTable> CAMP_LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/cold_camp"));
    static final ResourceKey<LootTable> STAND_LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/hunters_stand"));

    private SettlerWayside() {
    }

    /** A dead fire on trampled earth, a lean-to over a bedroll and the pack, logs to sit on; sometimes a grave. */
    static void coldCamp(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState spruce = Blocks.SPRUCE_PLANKS.defaultBlockState();
        Ruin.clear(pl, -5, 0, -4, 5, 4, 4);
        // Trampled earth round the fire.
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                if (x * x + z * z <= 6 + rnd.nextInt(4)) {
                    pl.set(x, -1, z, rnd.nextInt(3) == 0 ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
                }
            }
        }
        pl.set(0, 0, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        // Logs to sit on, one each side of the fire.
        BlockState seatZ = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, pl.turn(Direction.SOUTH).getAxis());
        BlockState seatX = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, pl.turn(Direction.EAST).getAxis());
        pl.set(2, 0, -1, seatZ);
        pl.set(2, 0, 0, seatZ);
        pl.set(0, 0, 2, seatX);
        pl.set(1, 0, 2, seatX);
        // The lean-to on the west side: two posts, a roof that falls away to the back, the bedroll and the pack.
        BlockState post = Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState());
        for (int z : new int[] {-2, 2}) {
            pl.set(-3, 0, z, post);
            pl.set(-3, 1, z, post);
        }
        for (int z = -2; z <= 2; z++) {
            pl.set(-3, 2, z, Blocks.SPRUCE_SLAB.defaultBlockState());
            pl.set(-4, 1, z, Ruin.stair(pl, Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.EAST, false));
            pl.set(-5, 0, z, Ruin.stair(pl, Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.EAST, false));
            pl.footing(-5, 0, z, spruce, 4);
        }
        Block bed = rnd.nextBoolean() ? Blocks.BROWN_BED : Blocks.GRAY_BED;
        Direction head = pl.turn(Direction.NORTH);
        pl.set(-4, 0, 0, bed.defaultBlockState().setValue(BedBlock.FACING, head).setValue(BedBlock.PART, BedPart.FOOT));
        pl.set(-4, 0, -1, bed.defaultBlockState().setValue(BedBlock.FACING, head).setValue(BedBlock.PART, BedPart.HEAD));
        // A woodpile nobody burned.
        int logs = 2 + rnd.nextInt(3);
        for (int i = 0; i < logs; i++) {
            pl.set(3, i / 2, 2 + i % 2, seatZ);
        }
        boolean grave = rnd.nextInt(3) == 0;
        if (grave) {
            // Others came here before you, and didn't last.
            pl.set(3, -1, -3, Blocks.PODZOL.defaultBlockState());
            pl.set(4, -1, -3, Blocks.PODZOL.defaultBlockState());
            pl.set(3, 0, -3, Blocks.COARSE_DIRT.defaultBlockState());
            pl.set(5, 0, -3, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
            pl.footing(5, 0, -3, Blocks.COBBLESTONE.defaultBlockState(), 3);
        }
        pl.loot(-4, 0, 1, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), CAMP_LOOT,
                RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -5, -1, -4, 5, 3, 4, 0.03f, 0.05f, (x, z) -> x <= -3 && Math.abs(z) <= 2);
    }

    /** A stone niche under a little spruce roof, candles in it (lit, a third of the time), flowers either side. */
    static void shrine(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -2, 0, -2, 2, 4, 2);
        Ruin.fill(pl, -1, 0, -1, 1, 0, 0, Ruin::stoneBrick, rnd);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 0; z++) {
                pl.footing(x, 0, z, Blocks.COBBLESTONE.defaultBlockState(), 5);
            }
        }
        Ruin.fill(pl, -1, 1, -1, 1, 2, -1, Ruin::stoneBrick, rnd);
        pl.set(0, 2, -1, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        Ruin.fill(pl, -1, 1, 0, -1, 2, 0, Ruin::stoneBrick, rnd);
        Ruin.fill(pl, 1, 1, 0, 1, 2, 0, Ruin::stoneBrick, rnd);
        // The roof: a small gable over the niche.
        for (int z = -1; z <= 1; z++) {
            pl.set(-1, 3, z, Ruin.stair(pl, Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.EAST, false));
            pl.set(1, 3, z, Ruin.stair(pl, Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.WEST, false));
            pl.set(0, 3, z, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        }
        pl.set(0, 4, 0, Blocks.SPRUCE_SLAB.defaultBlockState());
        // Someone may still come by. A tended shrine keeps a Wayside Statue in its niche (Paragliders: four Spirit Orbs
        // buy a heart there, #653), its candles lit either side; without Paragliders it keeps its candle and flowers.
        boolean tended = rnd.nextInt(3) == 0;
        BlockState candle = Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 1 + rnd.nextInt(4)).setValue(CandleBlock.LIT, tended);
        BlockState statue = tended ? WaysideStatue.facing(pl.turn(Direction.SOUTH)) : null;
        pl.set(0, 1, 0, statue != null ? statue : candle);
        pl.set(0, 0, 1, Ruin.stair(pl, Blocks.STONE_BRICK_STAIRS.defaultBlockState(), Direction.NORTH, false));
        Block[] pots = {Blocks.POTTED_CORNFLOWER, Blocks.POTTED_POPPY, Blocks.POTTED_DANDELION, Blocks.POTTED_OXEYE_DAISY,
                Blocks.POTTED_AZURE_BLUET, Blocks.POTTED_DEAD_BUSH};
        pl.set(-2, 0, 0, statue != null ? candle : pots[tended ? rnd.nextInt(pots.length - 1) : pots.length - 1].defaultBlockState());
        pl.set(2, 0, 0, statue != null ? candle : pots[tended ? rnd.nextInt(pots.length - 1) : pots.length - 1].defaultBlockState());
        pl.footing(-2, 0, 0, Blocks.COBBLESTONE.defaultBlockState(), 3);
        pl.footing(2, 0, 0, Blocks.COBBLESTONE.defaultBlockState(), 3);
        Ruin.weather(pl, rnd, -2, 0, -2, 2, 4, 2, tended ? 0.02f : 0.12f, 0.1f, (x, z) -> x == 0 && z == 0);
    }

    /**
     * A well head over a lined shaft down to the water table (sea level, or 44 blocks at most), with two blocks of
     * standing water at the bottom: finite water, already found. A windlass beam and a chain over it, a full
     * cauldron beside it.
     */
    static void well(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        int sea = pl.generator.getSeaLevel();
        int depth = Math.max(5, Math.min(44, pl.origin.getY() - (sea - 2)));
        depth = Math.min(depth, pl.origin.getY() - pl.level.getMinBuildHeight() - 3); // never through the world's floor
        Ruin.clear(pl, -2, 0, -2, 2, 5, 2);
        for (int y = -depth - 1; y <= 0; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x == 0 && z == 0) {
                        if (y == -depth - 1) {
                            pl.set(0, y, 0, Blocks.GRAVEL.defaultBlockState());
                        } else if (y <= -depth + 1) {
                            pl.set(0, y, 0, Blocks.WATER.defaultBlockState());
                        } else {
                            pl.set(0, y, 0, Placer.air());
                        }
                    } else {
                        pl.set(x, y, z, y >= -2 ? Ruin.stoneBrick(rnd) : rnd.nextInt(4) == 0
                                ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            }
        }
        // The head: a ring of slabs, two posts, the beam and a gable over it, a chain down the shaft.
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if ((x != 0 || z != 0) && !(z == 0 && x != 0)) {
                    pl.set(x, 1, z, Blocks.STONE_BRICK_SLAB.defaultBlockState());
                }
            }
        }
        BlockState post = Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState());
        for (int x : new int[] {-1, 1}) {
            for (int y = 1; y <= 3; y++) {
                pl.set(x, y, 0, post);
            }
        }
        pl.set(-1, 4, 0, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, pl.turn(Direction.EAST).getAxis()));
        pl.set(0, 4, 0, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, pl.turn(Direction.EAST).getAxis()));
        pl.set(1, 4, 0, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, pl.turn(Direction.EAST).getAxis()));
        for (int x = -1; x <= 1; x++) {
            pl.set(x, 4, -1, Ruin.stair(pl, Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.SOUTH, false));
            pl.set(x, 4, 1, Ruin.stair(pl, Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.NORTH, false));
            pl.set(x, 5, 0, Blocks.SPRUCE_SLAB.defaultBlockState());
        }
        int chain = 1 + rnd.nextInt(3);
        for (int y = 3; y > 3 - chain; y--) {
            pl.set(0, y, 0, Blocks.CHAIN.defaultBlockState());
        }
        pl.set(2, 0, 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 1 + rnd.nextInt(3)));
        pl.footing(2, 0, 1, Blocks.COBBLESTONE.defaultBlockState(), 4);
        Ruin.weather(pl, rnd, -2, -1, -2, 2, 5, 2, 0.08f, 0.1f, (x, z) -> x == 0 && z == 0);
    }

    /** Four posts up to a railed platform under a slab roof, a ladder up one corner; a drying rack and a barrel below. */
    static void huntersStand(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        Ruin.clear(pl, -3, 0, -3, 3, 8, 3);
        for (int x : new int[] {-1, 1}) {
            for (int z : new int[] {-1, 1}) {
                Ruin.post(pl, x, 3, z, log, 8);
                for (int y = 0; y < 3; y++) {
                    pl.set(x, y, z, log);
                }
                pl.set(x, 5, z, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState()));
                pl.set(x, 6, z, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState()));
            }
        }
        Ruin.fill(pl, -1, 4, -1, 1, 4, 1, planks);
        // The railing: fences joined along each side, a gap at the ladder.
        pl.set(-1, 5, 0, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState(), Direction.NORTH, Direction.SOUTH));
        pl.set(1, 5, 0, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState(), Direction.NORTH, Direction.SOUTH));
        pl.set(0, 5, -1, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState(), Direction.EAST, Direction.WEST));
        pl.set(-1, 5, -1, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState(), Direction.SOUTH, Direction.EAST));
        pl.set(1, 5, -1, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState(), Direction.SOUTH, Direction.WEST));
        pl.set(-1, 5, 1, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState(), Direction.NORTH));
        pl.set(1, 5, 1, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState(), Direction.NORTH));
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH));
        for (int y = 0; y <= 4; y++) {
            pl.set(0, y, 2, ladder);
            pl.set(0, y, 1, planks); // what the ladder hangs on
        }
        pl.set(0, 5, 1, Placer.air());
        // The roof, with one slab gone to the weather.
        int missing = rnd.nextInt(9);
        for (int i = 0; i < 9; i++) {
            if (i != missing) {
                pl.set(i % 3 - 1, 7, i / 3 - 1, Blocks.SPRUCE_SLAB.defaultBlockState());
            }
        }
        // The drying rack: two posts and a pole, with a hide's worth of leather in the barrel beside it.
        pl.set(3, 0, -1, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState()));
        pl.set(3, 0, 1, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState()));
        pl.set(3, 1, -1, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState(), Direction.SOUTH));
        pl.set(3, 1, 0, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState(), Direction.NORTH, Direction.SOUTH));
        pl.set(3, 1, 1, Ruin.joined(pl, Blocks.SPRUCE_FENCE.defaultBlockState(), Direction.NORTH));
        if (rnd.nextBoolean()) {
            pl.set(-3, 0, 0, Blocks.HAY_BLOCK.defaultBlockState());
        }
        pl.loot(-2, 0, 2, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), STAND_LOOT,
                RandomSource.create(piece.seed));
        Ruin.weather(pl, rnd, -3, 0, -3, 3, 7, 3, 0.06f, 0.06f, (x, z) -> false);
    }
}
