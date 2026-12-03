package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The aerie on a major island: the old artificer order's lookout, in the bible's ruin palette (docs/worldgen.md,
 * "One palette"): cracked and mossy stone brick, weathered copper gone green, grates for windows, an unlit bulb.
 *
 * <p>A hall 7 by 7 inside its walls under a hipped roof of copper stairs, its door towards the lake and a worn path
 * round it, holding the sky chest (its loot table holds a mobility accessory and glowstone for an Aether portal's
 * frame), the keeper's lectern, a chart table and a barrel. Behind it rises the lookout: a stone tower entered by an
 * arch in the hall's back wall and climbed by a ladder to a railed deck under its own little roof, with a lightning
 * rod for a finial. It stands on the level pad the island's shape leaves. Local frame: y 0 is the floor, the door
 * faces south.
 */
final class Aerie {
    /** The hall's walls, out from its middle. */
    private static final int R = 3;
    private static final int EAVES = R + 1;
    /** The tower's middle (its ladder shaft): three across, its front row the hall's back wall. */
    private static final int TOWER_Z = -R - 1;
    /** The tower's walls stand to here; the deck is the course over them. */
    private static final int TOWER_TOP = 9;
    private static final int DECK = TOWER_TOP + 1;

    private Aerie() {
    }

    static void build(WorldGenLevel level, ChunkGenerator generator, BoundingBox chunkBox, IslandPlan plan,
                      IslandShape shape, RandomSource rnd) {
        IslandPlan.Hut hut = plan.hut();
        BlockPos origin = plan.origin().offset(hut.dx(), shape.padTop(), hut.dz());
        Placer pl = new Placer(level, generator, chunkBox, origin, hut.facing());
        clear(pl);
        hall(pl, rnd);
        roof(pl);
        tower(pl, rnd);
        furnish(pl, rnd, plan);
    }

    /** Air over the site, and a worn path round the walls and out of the door. */
    private static void clear(Placer pl) {
        for (int x = -EAVES; x <= EAVES; x++) {
            for (int z = TOWER_Z - 2; z <= EAVES + 1; z++) {
                for (int y = 1; y <= IslandPlan.Hut.HEIGHT; y++) {
                    pl.set(x, y, z, Placer.air());
                }
                boolean ring = Math.max(Math.abs(x), Math.abs(z)) == EAVES && !inTower(x, z);
                if (ring || x == 0 && z == EAVES + 1) {
                    pl.set(x, 0, z, Blocks.DIRT_PATH.defaultBlockState());
                }
            }
        }
    }

    /** The floor and walls: copper corners, a mossy base course, paired grate windows, the door, the tower's arch. */
    private static void hall(Placer pl, RandomSource rnd) {
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                pl.set(x, 0, z, brick(rnd, 0.2f));
                boolean edgeX = Math.abs(x) == R;
                boolean edgeZ = Math.abs(z) == R;
                if (!edgeX && !edgeZ) {
                    continue;
                }
                for (int y = 1; y <= 4; y++) {
                    BlockState s;
                    if (edgeX && edgeZ) {
                        s = Blocks.WEATHERED_CUT_COPPER.defaultBlockState();
                    } else if (x == 0 && y <= 2) {
                        s = Placer.air(); // the door in front, the arch to the tower behind
                    } else if ((y == 2 || y == 3) && (edgeX ? Math.abs(z) == 1 : Math.abs(x) == 2)) {
                        s = Blocks.WEATHERED_COPPER_GRATE.defaultBlockState();
                    } else {
                        s = brick(rnd, y == 1 ? 0.5f : 0.1f);
                    }
                    pl.set(x, y, z, s);
                }
            }
        }
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, pl.turn(Direction.NORTH));
        pl.set(0, 1, R, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        pl.set(0, 2, R, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** The ceiling over the walls, then the hipped roof: a course of stairs per ring, eaves past the walls, hips full. */
    private static void roof(Placer pl) {
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                pl.set(x, 5, z, Blocks.WEATHERED_CUT_COPPER.defaultBlockState());
            }
        }
        for (int ring = EAVES; ring >= 1; ring--) {
            int y = ring == EAVES ? 5 : 6 + (R - ring);
            boolean weathered = ring >= R;
            hipCourse(pl, ring, y, 0, weathered ? Blocks.WEATHERED_CUT_COPPER_STAIRS : Blocks.OXIDIZED_CUT_COPPER_STAIRS,
                    weathered ? Blocks.WEATHERED_CUT_COPPER : Blocks.OXIDIZED_CUT_COPPER);
        }
        pl.set(0, 9, 0, Blocks.OXIDIZED_CUT_COPPER.defaultBlockState());
    }

    /**
     * One ring of a hipped roof round (0, cz): stairs facing in along each side, full blocks on the corners. The
     * hall's roof (cz 0) leaves the tower's columns to the tower.
     */
    private static void hipCourse(Placer pl, int ring, int y, int cz, Block stairs, Block hip) {
        for (int x = -ring; x <= ring; x++) {
            for (int z = cz - ring; z <= cz + ring; z++) {
                if (Math.max(Math.abs(x), Math.abs(z - cz)) != ring || cz == 0 && inTower(x, z)) {
                    continue;
                }
                boolean corner = Math.abs(x) == ring && Math.abs(z - cz) == ring;
                pl.set(x, y, z, corner ? hip.defaultBlockState()
                        : stairs.defaultBlockState().setValue(StairBlock.FACING, pl.turn(inward(x, z - cz))));
            }
        }
    }

    /**
     * The lookout: walls to y 9 with copper corners and grate windows, the ladder up its middle from the hall's back
     * arch, a deck five across at y 10 with a grate railing, iron posts at its corners, and its own hipped cap with
     * the rod.
     */
    private static void tower(Placer pl, RandomSource rnd) {
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH));
        for (int x = -1; x <= 1; x++) {
            for (int z = TOWER_Z - 1; z <= TOWER_Z + 1; z++) {
                boolean shaft = x == 0 && z == TOWER_Z;
                boolean arch = x == 0 && z == TOWER_Z + 1;
                if (z < TOWER_Z + 1) {
                    pl.set(x, 0, z, brick(rnd, 0.2f)); // the hall's floor already runs under its front row
                }
                for (int y = 1; y <= TOWER_TOP; y++) {
                    BlockState s;
                    if (shaft) {
                        s = ladder;
                    } else if (arch && y <= 2) {
                        s = Placer.air();
                    } else if (Math.abs(x) == 1 && z != TOWER_Z) {
                        s = Blocks.WEATHERED_CUT_COPPER.defaultBlockState();
                    } else if ((y == 4 || y == 7) && !arch) {
                        s = Blocks.WEATHERED_COPPER_GRATE.defaultBlockState();
                    } else {
                        s = brick(rnd, y <= 2 ? 0.4f : 0.1f);
                    }
                    pl.set(x, y, z, s);
                }
            }
        }
        BlockState deck = Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int x = -2; x <= 2; x++) {
            for (int z = TOWER_Z - 2; z <= TOWER_Z + 2; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z - TOWER_Z));
                pl.set(x, DECK, z, ring == 0 ? ladder : ring == 1 ? Blocks.WEATHERED_CUT_COPPER.defaultBlockState() : deck);
                if (ring == 2) {
                    pl.set(x, DECK + 1, z, Blocks.WEATHERED_COPPER_GRATE.defaultBlockState());
                    if (Math.abs(x) == 2 && Math.abs(z - TOWER_Z) == 2) {
                        pl.set(x, DECK + 2, z, Blocks.IRON_BARS.defaultBlockState());
                    }
                }
            }
        }
        hipCourse(pl, 2, DECK + 3, TOWER_Z, Blocks.WEATHERED_CUT_COPPER_STAIRS, Blocks.WEATHERED_CUT_COPPER);
        hipCourse(pl, 1, DECK + 4, TOWER_Z, Blocks.OXIDIZED_CUT_COPPER_STAIRS, Blocks.OXIDIZED_CUT_COPPER);
        pl.set(0, DECK + 5, TOWER_Z, Blocks.OXIDIZED_CUT_COPPER.defaultBlockState());
        pl.set(0, DECK + 6, TOWER_Z, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING, Direction.UP));
    }

    /** Inside: the bulb, the lectern, a chart table, a barrel, cobwebs, a little moss; the sky chest last. */
    private static void furnish(Placer pl, RandomSource rnd, IslandPlan plan) {
        pl.set(0, 4, 0, Blocks.WEATHERED_COPPER_BULB.defaultBlockState());
        pl.set(-2, 1, -2, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, pl.turn(Direction.SOUTH)));
        pl.set(2, 1, 1, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        pl.set(-2, 1, 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        pl.set(-2, 4, 2, Blocks.COBWEB.defaultBlockState());
        pl.set(2, 4, -2, Blocks.COBWEB.defaultBlockState());
        for (int i = 0; i < 4; i++) {
            pl.set(rnd.nextInt(3) - 1, 1, rnd.nextInt(4) - 1, Blocks.MOSS_CARPET.defaultBlockState());
        }
        // Last: the loot draws from the random only in the chest's own chunk, so nothing may draw after it.
        pl.loot(2, 1, -2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                plan.hut().loot(), rnd);
    }

    /** Whether a column is the tower's: three across, behind the hall, its front row the hall's back wall. */
    private static boolean inTower(int x, int z) {
        return Math.abs(x) <= 1 && z >= TOWER_Z - 1 && z <= TOWER_Z + 1;
    }

    /** The direction from a column of a square ring towards its middle (a roof stair's high side). */
    private static Direction inward(int x, int z) {
        if (Math.abs(x) >= Math.abs(z)) {
            return x > 0 ? Direction.WEST : Direction.EAST;
        }
        return z > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    private static BlockState brick(RandomSource rnd, float mossy) {
        float r = rnd.nextFloat();
        Block b = r < mossy ? Blocks.MOSSY_STONE_BRICKS : r < mossy + 0.25f ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS;
        return b.defaultBlockState();
    }
}
