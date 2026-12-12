package com.cybersicilian.exile_wilderness.world.landmark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The ocean-floor and buried kinds of the rebuilt vanilla structures (#157, docs/worldgen.md "Vanilla structures,
 * rebuilt"). Each keeps its vanilla loot tables, which the progression data pack remaps per act:
 * <ul>
 *   <li>{@link #founderedBarge}, for the shipwreck: a settlers' river barge gone down at the coast, mast fallen across
 *   it, its supply, map and strongbox chests;</li>
 *   <li>{@link #drownedQuarter}, for the ocean ruins: three broken Artificer houses on the sea floor, their floors silted
 *   over things to brush up, the drowned still keeping them;</li>
 *   <li>{@link #smugglersCache}, for the buried treasure: a strongroom dug under a beach, marked above by a cairn
 *   with a lantern on it;</li>
 *   <li>{@link #ashBuriedVillage}, for the trail ruins: a settlers' village buried by ash, its roofs and a tower top
 *   showing, its rooms full of gravel worth brushing.</li>
 * </ul>
 * Under water a hollow is flooded, never left as air. Local frame: origin on the ground (the sea floor) at the centre.
 */
final class SeaAndBuriedBuilders {
    private SeaAndBuriedBuilders() {
    }

    /** Water where the ground at the centre lies under it; air on land (a barge beached on the shore). */
    private static BlockState hollow(Placer pl) {
        return pl.waterOver(0, 0) > 0 ? Blocks.WATER.defaultBlockState() : Placer.air();
    }

    private static void open(Placer pl, int x0, int y0, int z0, int x1, int y1, int z1) {
        Ruin.fill(pl, x0, y0, z0, x1, y1, z1, hollow(pl));
    }

    private static BlockState log(Placer pl, Block log, Direction local) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, pl.turn(local).getAxis());
    }

    /** A brushable block holding a find from an archaeology table. */
    private static void brushable(Placer pl, LandmarkPiece piece, int x, int y, int z, Block block, ResourceKey<LootTable> table) {
        pl.set(x, y, z, block.defaultBlockState());
        BlockPos p = pl.world(x, y, z);
        if (pl.inside(p) && pl.level.getBlockEntity(p) instanceof BrushableBlockEntity be) {
            be.setLootTable(table, piece.seed ^ p.asLong());
        }
    }

    /** The shipwreck: a flat-bottomed barge, 5 by 15, sunk to its gunwales, the mast fallen across it. */
    static void founderedBarge(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        Ruin.fill(pl, -2, -1, -7, 2, -1, 7, plank);
        for (int z = -7; z <= 7; z++) {
            for (int y = 0; y <= 2; y++) {
                if (rnd.nextFloat() < 0.85f) {
                    pl.set(-2, y, z, plank);
                }
                if (rnd.nextFloat() < 0.85f) {
                    pl.set(2, y, z, plank);
                }
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 2; y++) {
                pl.set(x, y, -7, plank);
                pl.set(x, y, 7, plank);
            }
        }
        open(pl, -1, 0, -6, 1, 2, 6);
        // The deck over the stern half, broken through in places.
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 6; z++) {
                if (rnd.nextFloat() < 0.75f) {
                    pl.set(x, 3, z, Blocks.SPRUCE_SLAB.defaultBlockState());
                }
            }
        }
        pl.set(0, 0, -6, log(pl, Blocks.SPRUCE_LOG, Direction.UP));
        BlockState mast = log(pl, Blocks.STRIPPED_SPRUCE_LOG, Direction.EAST);
        for (int x = -6; x <= 5; x++) {
            pl.set(x, 3, -3, mast);
        }
        pl.loot(0, 0, 5, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.NORTH)),
                BuiltInLootTables.SHIPWRECK_TREASURE, rnd);
        pl.loot(-1, 0, -5, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP),
                BuiltInLootTables.SHIPWRECK_SUPPLY, rnd);
        pl.loot(1, 0, 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.WEST)),
                BuiltInLootTables.SHIPWRECK_MAP, rnd);
    }

    /** The ocean ruins: three broken houses of stone and prismarine, silted floors to brush, two drowned. */
    static void drownedQuarter(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        boolean cold = rnd.nextBoolean();
        int[][] houses = {{-6, -5}, {5, -3}, {-1, 6}};
        for (int i = 0; i < houses.length; i++) {
            int cx = houses[i][0];
            int cz = houses[i][1];
            int h = i == 0 ? 3 : 2;
            Ruin.floor(pl, cx - 3, cz - 3, cx + 3, cz + 3, -1, Blocks.STONE_BRICKS.defaultBlockState(),
                    Blocks.GRAVEL.defaultBlockState(), 3);
            for (int x = cx - 3; x <= cx + 3; x++) {
                for (int z = cz - 3; z <= cz + 3; z++) {
                    boolean wall = Math.max(Math.abs(x - cx), Math.abs(z - cz)) == 3;
                    if (!wall) {
                        continue;
                    }
                    int top = h - (rnd.nextFloat() < 0.4f ? 1 + rnd.nextInt(h) : 0); // tumbled
                    for (int y = 0; y < top; y++) {
                        pl.set(x, y, z, quarterStone(rnd));
                    }
                }
            }
            open(pl, cx - 2, 0, cz - 2, cx + 2, h, cz + 2);
            for (int k = 0; k < 3; k++) {
                brushable(pl, piece, cx - 2 + rnd.nextInt(5), 0, cz - 2 + rnd.nextInt(5), Blocks.SUSPICIOUS_GRAVEL,
                        cold ? BuiltInLootTables.OCEAN_RUIN_COLD_ARCHAEOLOGY : BuiltInLootTables.OCEAN_RUIN_WARM_ARCHAEOLOGY);
            }
            pl.set(cx, h, cz, Blocks.SEA_LANTERN.defaultBlockState());
        }
        pl.loot(-6, 0, -6, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                BuiltInLootTables.UNDERWATER_RUIN_BIG, rnd);
        pl.loot(5, 0, -2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                BuiltInLootTables.UNDERWATER_RUIN_SMALL, rnd);
        if (pl.waterOver(0, 0) > 2) {
            pl.spawn(EntityType.DROWNED, -6, 0, -4, rnd);
            pl.spawn(EntityType.DROWNED, -1, 0, 6, rnd);
        }
    }

    private static BlockState quarterStone(RandomSource rnd) {
        float f = rnd.nextFloat();
        return f < 0.4f ? Blocks.STONE_BRICKS.defaultBlockState() : f < 0.65f ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                : f < 0.85f ? Blocks.PRISMARINE_BRICKS.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
    }

    /** The buried treasure: a cairn with a lantern above, a shaft filled with sand, the strongroom under it. */
    static void smugglersCache(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState stone = Blocks.COBBLESTONE.defaultBlockState();
        pl.set(0, 0, 0, stone);
        pl.set(1, 0, 0, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        pl.set(0, 0, 1, stone);
        pl.set(0, 1, 0, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        pl.set(0, 2, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        // The strongroom, three by three, its roof five down; the shaft to it filled back with sand.
        Ruin.fill(pl, -2, -8, -2, 2, -4, 2, Blocks.SPRUCE_PLANKS.defaultBlockState());
        Ruin.clear(pl, -1, -7, -1, 1, -5, 1);
        Ruin.fill(pl, 0, -3, -1, 0, -1, -1, Blocks.SAND.defaultBlockState());
        pl.set(0, -4, -1, Blocks.SPRUCE_TRAPDOOR.defaultBlockState());
        pl.loot(0, -7, 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.NORTH)),
                BuiltInLootTables.BURIED_TREASURE, rnd);
        pl.set(-1, -7, 1, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        pl.set(1, -6, -1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** The trail ruins: four houses and a tower under ash and gravel, their roofs at the surface, finds in the fill. */
    static void ashBuriedVillage(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        int[][] houses = {{-8, -7}, {6, -8}, {-7, 7}, {7, 6}};
        for (int[] c : houses) {
            int cx = c[0];
            int cz = c[1];
            Ruin.fill(pl, cx - 3, -7, cz - 3, cx + 3, -7, cz + 3, Blocks.MUD_BRICKS.defaultBlockState());
            for (int y = -6; y <= -1; y++) {
                for (int x = cx - 3; x <= cx + 3; x++) {
                    for (int z = cz - 3; z <= cz + 3; z++) {
                        boolean wall = Math.max(Math.abs(x - cx), Math.abs(z - cz)) == 3;
                        pl.set(x, y, z, wall ? villageWall(rnd) : rnd.nextFloat() < 0.75f
                                ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
                    }
                }
            }
            for (int k = 0; k < 4; k++) {
                brushable(pl, piece, cx - 2 + rnd.nextInt(5), -6 + rnd.nextInt(4), cz - 2 + rnd.nextInt(5),
                        Blocks.SUSPICIOUS_GRAVEL, rnd.nextFloat() < 0.2f ? BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_RARE
                                : BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_COMMON);
            }
            // The roof ridge at the surface, terracotta tiles through the ash.
            for (int x = cx - 3; x <= cx + 3; x++) {
                if (rnd.nextFloat() < 0.6f) {
                    pl.set(x, 0, cz, Blocks.BROWN_TERRACOTTA.defaultBlockState());
                }
            }
        }
        // The tower: its top courses stand clear of the ash, a way down inside it to the buried lane.
        for (int y = -7; y <= 3; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == 2 && (y < 2 || rnd.nextFloat() < 0.6f)) {
                        pl.set(x, y, z, villageWall(rnd));
                    }
                }
            }
        }
        Ruin.clear(pl, -1, -6, -1, 1, 3, 1);
        Ruin.fill(pl, -1, -7, -1, 1, -7, 1, Blocks.MUD_BRICKS.defaultBlockState());
        for (int y = -6; y <= 1; y++) {
            pl.set(0, y, 1, Blocks.LADDER.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LadderBlock.FACING, pl.turn(Direction.NORTH)));
        }
        brushable(pl, piece, -1, -6, -1, Blocks.SUSPICIOUS_GRAVEL, BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_RARE);
    }

    private static BlockState villageWall(RandomSource rnd) {
        float f = rnd.nextFloat();
        return f < 0.45f ? Blocks.MUD_BRICKS.defaultBlockState() : f < 0.7f ? Blocks.TERRACOTTA.defaultBlockState()
                : f < 0.85f ? Blocks.PACKED_MUD.defaultBlockState() : Blocks.BRICKS.defaultBlockState();
    }
}
