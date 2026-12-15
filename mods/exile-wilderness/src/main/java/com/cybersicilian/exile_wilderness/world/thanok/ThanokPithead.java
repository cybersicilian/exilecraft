package com.cybersicilian.exile_wilderness.world.thanok;

import static com.cybersicilian.exile_wilderness.world.thanok.ThanokPlan.*;

import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import com.cybersicilian.exile_wilderness.world.thanok.MinesOfThanok.Mason;
import com.cybersicilian.exile_wilderness.world.wonder.RopeLift;
import com.cybersicilian.exile_wilderness.world.wonder.RopeLiftBlocks;
import com.cybersicilian.exile_wilderness.world.wonder.WonderBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The Pithead (docs/places/mines-of-thanok.md § The parts): the walled yard on the mountain over the mines, and the
 * two ways down from it to the cavern floor, which stand in the cavern as two towers from floor to roof.
 *
 * <ul>
 *   <li><b>The chain lift</b>: Create's elevator in a lined shaft ({@link RopeLift}), its head and water-wheel drive
 *   in the lift house, its landing on the cavern floor.</li>
 *   <li><b>The stair</b>: a square stair round a solid newel in its own tower, half a block a step, so it is walked
 *   without a jump and is never shut: the lift is the quick way, the stair the sure one.</li>
 * </ul>
 *
 * The yard holds the weigh house, where the overseers' factor keeps their counter, and the guard post, and the
 * overseers stand at its gate.
 */
final class ThanokPithead {
    /** The yard reaches this far from the lift, and past the stair tower to the east. */
    static final int YARD = 14;
    /** The stair's sixteen cells round its newel, clockwise from the middle of the south side. */
    static final int[][] RING = {{0, 2}, {-1, 2}, {-2, 2}, {-2, 1}, {-2, 0}, {-2, -1}, {-2, -2}, {-1, -2}, {0, -2},
            {1, -2}, {2, -2}, {2, -1}, {2, 0}, {2, 1}, {2, 2}, {1, 2}};
    static final String LOOT = "exile_wilderness:chests/thanok/pithead";
    private static final BlockState BRICK = ThanokForgeFloor.BRICK;
    private static final BlockState TILE = ThanokForgeFloor.TILE;

    private ThanokPithead() {
    }

    static void build(Mason m, int ground) {
        KeepCanvas c = m.canvas();
        yard(c, m, ground);
        BlockPos axis = m.world(0, 0, PITHEAD_Z);
        RopeLiftBlocks.lay(m.level(), new RopeLift(axis.getX(), axis.getZ(), ground, FLOOR), BRICK, TILE, m.box());
        liftHouse(c, ground);
        stair(c, ground);
        weighHouse(m, ground);
        guardPost(c, ground);
        WonderBlocks.station(m.level(), m.box(), m.world(4, ground, PITHEAD_Z + YARD - 2), ThanokForgeFloor.OVERSEER, 0f);
        WonderBlocks.station(m.level(), m.box(), m.world(8, ground, PITHEAD_Z + YARD - 2), ThanokForgeFloor.OVERSEER, 0f);
    }

    /** The yard: the mountain levelled to its ground, paved, and walled, with a gate in the south wall. */
    private static void yard(KeepCanvas c, Mason m, int ground) {
        int x0 = -YARD;
        int x1 = STAIR_DX + YARD;
        int z0 = PITHEAD_Z - YARD;
        int z1 = PITHEAD_Z + YARD;
        for (int x = Math.max(x0, m.x0()); x <= Math.min(x1, m.x1()); x++) {
            for (int z = Math.max(z0, m.z0()); z <= Math.min(z1, m.z1()); z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                boolean gate = z == z1 && Math.abs(x - 6) <= 2;
                c.found(x, ground - 1, z, 8, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                c.set(x, ground - 1, z, Math.floorMod(WonderBlocks.hash(x, 0, z), 5) == 0
                        ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : BRICK);
                for (int y = ground; y <= ground + MinesOfThanok.PITHEAD_HIGH; y++) {
                    BlockState s = KeepCanvas.AIR;
                    if (wall && !gate && y < ground + 4) {
                        s = BRICK;
                    } else if (wall && !gate && y == ground + 4 && ((x + z) & 1) == 0) {
                        s = Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();
                    } else if (gate && y == ground + 4) {
                        s = ThanokForgeFloor.BASALT;
                    }
                    c.set(x, y, z, s);
                }
            }
        }
    }

    /** The lift house round the lift's head: walls and a roof, a doorway south where you board. */
    private static void liftHouse(KeepCanvas c, int ground) {
        int r = RopeLift.REACH + 1;
        int top = ground + RopeLift.HEAD + 1;
        for (int x = -r; x <= r; x++) {
            for (int z = PITHEAD_Z - r; z <= PITHEAD_Z + r; z++) {
                boolean wall = Math.abs(x) == r || Math.abs(z - PITHEAD_Z) == r;
                if (wall) {
                    boolean door = z == PITHEAD_Z + r && Math.abs(x) <= 1;
                    for (int y = ground; y < top; y++) {
                        c.set(x, y, z, door && y < ground + 3 ? KeepCanvas.AIR : y == ground + 5 && ((x + z) & 3) == 0
                                ? ThanokForgeFloor.BARS : BRICK);
                    }
                }
                c.set(x, top, z, TILE);
            }
        }
    }

    /** The stair tower: seven square from the yard down to the cavern floor, a doorway south at the top and on every side at the foot. */
    private static void stair(KeepCanvas c, int ground) {
        int cx = STAIR_DX;
        int cz = PITHEAD_Z;
        int top = ground + 4;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int ring = Math.max(Math.abs(dx), Math.abs(dz));
                boolean mid = dx == 0 || dz == 0;
                for (int y = FLOOR - 1; y <= top; y++) {
                    BlockState s;
                    if (y == top || y == FLOOR - 1) {
                        s = y == top ? TILE : BRICK;
                    } else if (ring == 3) {
                        boolean foot = mid && y <= FLOOR + 1;
                        boolean head = mid && dz == 3 && y >= ground && y <= ground + 1;
                        s = foot || head ? KeepCanvas.AIR : BRICK;
                    } else if (ring == 2) {
                        s = KeepCanvas.AIR;
                    } else {
                        s = BRICK; // the newel
                    }
                    c.set(cx + dx, y, cz + dz, s);
                }
            }
        }
        BlockState slab = Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState();
        int steps = 2 * (ground - FLOOR);
        for (int n = 0; n <= steps; n++) {
            int[] cell = RING[n % RING.length];
            int x = cx + cell[0];
            int z = cz + cell[1];
            if (n % 2 == 0) {
                int y = ground - n / 2 - 1;
                c.set(x, y, z, BRICK);
                if (n % 32 == 16) {
                    c.set(x, y - 1, z, ThanokForgeFloor.LANTERN);
                }
            } else {
                c.set(x, ground - (n + 1) / 2, z, slab);
            }
        }
    }

    /** The weigh house in the yard's north-east corner: what comes up is weighed and written down here. */
    private static void weighHouse(Mason m, int ground) {
        KeepCanvas c = m.canvas();
        int x0 = STAIR_DX + YARD - 9;
        int x1 = STAIR_DX + YARD - 3;
        int z0 = PITHEAD_Z - YARD + 3;
        int z1 = PITHEAD_Z - YARD + 9;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                boolean door = z == z1 && x == (x0 + x1) / 2;
                for (int y = ground; y < ground + 4; y++) {
                    c.set(x, y, z, !wall || (door && y < ground + 2) ? KeepCanvas.AIR
                            : y == ground + 2 && ((x + z) & 1) == 0 ? ThanokForgeFloor.BARS : BRICK);
                }
                c.set(x, ground + 4, z, TILE);
            }
        }
        // The scale: a beam on a post with a pan of iron hung from each end.
        int sx = (x0 + x1) / 2;
        c.set(sx, ground, z0 + 2, Blocks.DARK_OAK_FENCE.defaultBlockState());
        c.set(sx, ground + 1, z0 + 2, Blocks.DARK_OAK_FENCE.defaultBlockState());
        for (int d : new int[] {-1, 1}) {
            c.set(sx + d, ground + 1, z0 + 2, Blocks.DARK_OAK_SLAB.defaultBlockState());
            c.set(sx + d, ground, z0 + 2, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState());
        }
        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
        WonderBlocks.loot(m.level(), m.box(), m.world(x0 + 1, ground, z0 + 1), barrel, LOOT, m.seed());
        c.set(x1 - 1, ground, z0 + 1, Blocks.IRON_BLOCK.defaultBlockState());
        c.set(x1 - 1, ground + 3, z1 - 1, ThanokForgeFloor.LANTERN);
        // The factor keeps the overseers' counter here: Thanok's ore, iron and coal for coin (#3460).
        WonderBlocks.station(m.level(), m.box(), m.world(sx, ground, z0 + 4), ThanokForgeFloor.FACTOR, 0f);
    }

    /** The guard post in the yard's south-west corner: a tower five square with a ladder to its fighting top. */
    private static void guardPost(KeepCanvas c, int ground) {
        int x0 = -YARD + 1;
        int z0 = PITHEAD_Z + YARD - 5;
        int top = ground + 9;
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST);
        for (int x = x0; x <= x0 + 4; x++) {
            for (int z = z0; z <= z0 + 4; z++) {
                boolean wall = x == x0 || x == x0 + 4 || z == z0 || z == z0 + 4;
                boolean door = x == x0 + 4 && z == z0 + 2;
                for (int y = ground; y <= top + 1; y++) {
                    BlockState s = KeepCanvas.AIR;
                    if (y == top) {
                        s = x == x0 + 1 && z == z0 + 2 ? KeepCanvas.AIR : TILE;
                    } else if (y == top + 1) {
                        s = wall && ((x + z) & 1) == 0 ? BRICK : KeepCanvas.AIR;
                    } else if (wall) {
                        s = door && y < ground + 2 ? KeepCanvas.AIR : y == ground + 6 && (x == x0 + 2 || z == z0 + 2)
                                ? KeepCanvas.AIR : BRICK;
                    }
                    c.set(x, y, z, s);
                }
            }
        }
        for (int y = ground; y <= top; y++) {
            c.set(x0 + 1, y, z0 + 2, ladder);
        }
    }
}
