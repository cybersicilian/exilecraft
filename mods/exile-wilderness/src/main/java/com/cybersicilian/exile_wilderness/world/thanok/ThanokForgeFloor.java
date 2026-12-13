package com.cybersicilian.exile_wilderness.world.thanok;

import static com.cybersicilian.exile_wilderness.world.thanok.ThanokPlan.*;

import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import com.cybersicilian.exile_wilderness.world.thanok.MinesOfThanok.Mason;
import com.cybersicilian.exile_wilderness.world.wonder.WonderBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * The Forge Floor (docs/places/mines-of-thanok.md § The parts): the magma channels made sure of and walled at their
 * banks, the river's bridges, and four forge-halls each astride a feeder, with the aqueduct that carries magma to its
 * roof on arches and the ore rail that runs past their doors.
 *
 * <p><b>Fair heat</b>: every bank within the floor has a wall, a bridge has parapets, and a feeder is decked wherever
 * a hall, its apron or the rail crosses it; the only open magma indoors is the hearth pit, ringed by a wall. <b>No
 * falls</b>: the channels' lava lies still in its bed, and the aqueducts' troughs are closed at both ends, so no lava
 * flows.
 *
 * <p>A hall's two {@code exile_legends:magma_hearth} blocks are the forges worked by fee (Exile Legends'
 * {@code thanok} package); a gang of bondsmen is chained to a shackle post by each door under an overseer's eye.
 */
final class ThanokForgeFloor {
    static final BlockState BRICK = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    static final BlockState TILE = Blocks.DEEPSLATE_TILES.defaultBlockState();
    static final BlockState CUT = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    static final BlockState CUT_BRICK = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    static final BlockState CUT_WALL = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
    static final BlockState FORGE = Blocks.NETHER_BRICKS.defaultBlockState();
    static final BlockState FORGE_WALL = Blocks.NETHER_BRICK_WALL.defaultBlockState();
    static final BlockState BASALT = Blocks.POLISHED_BASALT.defaultBlockState();
    static final BlockState MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState();
    static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
    static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();
    static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
    static final BlockState RAIL = Blocks.RAIL.defaultBlockState();
    static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState();
    /** Exile Legends' blocks, by id: the fee hearth and the gangs' shackle post; plain stand-ins without it. */
    static final String HEARTH = "exile_legends:magma_hearth";
    static final String SHACKLE = "exile_legends:shackle_post";
    static final String BONDSMAN = "exile_legends:bondsman";
    static final String OVERSEER = "exile_legends:overseer";
    /** The overseers' factor, who keeps their counter (#3460): in the Pithead's weigh house and the Gilded Hall. */
    static final String FACTOR = "exile_legends:factor";
    static final String LOOT = "exile_wilderness:chests/thanok/forge";

    /** A hall's walls stand this high over the floor; its roof is the next course, its parapet the one after. */
    static final int WALL_HIGH = 8;
    static final int ROOF = FLOOR + WALL_HIGH;
    /** The hearth pit's middle, and how far it reaches along the feeder. */
    static final int PIT_Z = -12;
    static final int PIT_HALF = 2;
    /** Aqueduct piers stand at these z, astride the feeder; the trough runs from the hall's wall to the last. */
    static final int[] PIERS = {12, 20, 28, 36, 42};
    static final int TROUGH_SOUTH = 43;

    private ThanokForgeFloor() {
    }

    static void build(Mason m) {
        KeepCanvas c = m.canvas();
        for (int x = m.x0(); x <= m.x1(); x++) {
            for (int z = m.z0(); z <= m.z1(); z++) {
                if (Part.FORGE_FLOOR.area.holds(x, z)) {
                    channels(c, x, z);
                }
            }
        }
        for (int fx : FEEDERS) {
            if (m.touches(fx - FORGE_HALF - 2, fx + FORGE_HALF + 2, FORGE_NORTH - 2, TROUGH_SOUTH + 1)) {
                hall(m, fx);
                aqueduct(c, fx);
            }
        }
        rail(c, m);
    }

    /** A channel column's magma and bed, its banks' walls, the river's bridges and the feeders' decks. */
    private static void channels(KeepCanvas c, int x, int z) {
        if (channel(x, z)) {
            c.set(x, CHANNEL_BED, z, MAGMA);
            for (int y = CHANNEL_BED + 1; y <= LAVA_TOP; y++) {
                c.set(x, y, z, LAVA);
            }
            int bridge = bridge(x, z);
            if (bridge != Integer.MIN_VALUE) {
                c.set(x, FLOOR - 1, z, BRICK);
                c.set(x, FLOOR - 2, z, Math.abs(x - bridge) == BRIDGE_HALF ? BRICK : KeepCanvas.AIR);
                if (Math.abs(x - bridge) == BRIDGE_HALF) {
                    c.set(x, FLOOR, z, CUT_WALL);
                }
            } else if (decked(x, z)) {
                c.set(x, FLOOR - 1, z, TILE);
            } else {
                for (int y = LAVA_TOP + 1; y < FLOOR + 3; y++) {
                    c.set(x, y, z, KeepCanvas.AIR); // open over the magma, whatever the terrain left
                }
            }
            return;
        }
        if (!bank(x, z)) {
            return;
        }
        c.set(x, FLOOR - 1, z, CUT);
        int bridge = bridge(x, z);
        boolean walkway = bridge != Integer.MIN_VALUE && Math.abs(x - bridge) < BRIDGE_HALF;
        boolean deck = decked(x + 1, z) || decked(x - 1, z) || decked(x, z + 1) || decked(x, z - 1);
        boolean inHall = forgeAt(x, z) != Integer.MIN_VALUE;
        if (!walkway && !deck && !inHall) {
            c.set(x, FLOOR, z, CUT_WALL);
        }
    }

    /** The feeder whose forge-hall holds a column (walls included), or {@link Integer#MIN_VALUE}. */
    static int forgeAt(int x, int z) {
        if (z < FORGE_NORTH || z > FORGE_SOUTH) {
            return Integer.MIN_VALUE;
        }
        for (int fx : FEEDERS) {
            if (Math.abs(x - fx) <= FORGE_HALF) {
                return fx;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** One forge-hall astride the feeder at fx. */
    private static void hall(Mason m, int fx) {
        KeepCanvas c = m.canvas();
        int x0 = fx - FORGE_HALF;
        int x1 = fx + FORGE_HALF;
        for (int x = Math.max(x0, m.x0()); x <= Math.min(x1, m.x1()); x++) {
            for (int z = Math.max(FORGE_NORTH, m.z0()); z <= Math.min(FORGE_SOUTH, m.z1()); z++) {
                boolean wall = x == x0 || x == x1 || z == FORGE_NORTH || z == FORGE_SOUTH;
                boolean corner = (x == x0 || x == x1) && (z == FORGE_NORTH || z == FORGE_SOUTH);
                boolean pit = Math.abs(x - fx) <= 1 && Math.abs(z - PIT_Z) <= PIT_HALF;
                boolean pitRim = !pit && Math.abs(x - fx) <= 2 && Math.abs(z - PIT_Z) <= PIT_HALF + 1;
                boolean door = z == FORGE_SOUTH && Math.abs(x - fx) <= 2;
                boolean flue = Math.abs(x - fx) <= 1 && Math.abs(z - PIT_Z) <= 1;
                // The floor: tiles, open over the magma at the hearth pit.
                if (pit) {
                    for (int y = LAVA_TOP + 1; y < FLOOR; y++) {
                        c.set(x, y, z, KeepCanvas.AIR);
                    }
                } else {
                    c.set(x, FLOOR - 1, z, wall ? CUT : TILE);
                }
                for (int y = FLOOR; y < ROOF; y++) {
                    BlockState s = KeepCanvas.AIR;
                    if (wall) {
                        boolean slit = !corner && y == FLOOR + 4 && Math.floorMod(x + z, 4) == 0;
                        boolean open = door && y < FLOOR + 6;
                        s = open ? KeepCanvas.AIR : slit ? BARS : corner ? BASALT : y < FLOOR + 2 ? CUT_BRICK : FORGE;
                    } else if (pitRim && y == FLOOR && !hearth(x - fx, z)) {
                        s = FORGE_WALL;
                    }
                    c.set(x, y, z, s);
                }
                // The roof, open over the pit as a flue with a low chimney; a parapet round its edge.
                if (flue) {
                    c.set(x, ROOF, z, KeepCanvas.AIR);
                } else {
                    c.set(x, ROOF, z, TILE);
                    boolean chimney = Math.abs(x - fx) <= 2 && Math.abs(z - PIT_Z) <= 2;
                    if (wall || chimney) {
                        c.set(x, ROOF + 1, z, wall ? CUT_BRICK : FORGE);
                    }
                    if (chimney) {
                        c.set(x, ROOF + 2, z, FORGE);
                        c.set(x, ROOF + 3, z, FORGE_WALL);
                    }
                }
            }
        }
        // The two hearths the fee opens, either side of the pit; anvils, a drop hammer, the quench pool, stores.
        BlockState hearth = WonderBlocks.state(HEARTH, Blocks.BLAST_FURNACE.defaultBlockState());
        c.set(fx - 2, FLOOR, PIT_Z, hearth);
        c.set(fx + 2, FLOOR, PIT_Z, hearth);
        BlockState anvil = WonderBlocks.first("exile_core:bench_vise", Blocks.SMITHING_TABLE.defaultBlockState());
        for (int side : new int[] {-1, 1}) {
            c.set(fx + side * 5, FLOOR, PIT_Z, anvil);
            c.set(fx + side * 5, FLOOR, PIT_Z - 6, anvil);
            // A drop hammer over the anvil by the pit: an iron head on a chain from the roof.
            c.set(fx + side * 5, FLOOR + 2, PIT_Z, Blocks.IRON_BLOCK.defaultBlockState());
            for (int y = FLOOR + 3; y < ROOF; y++) {
                c.set(fx + side * 5, y, PIT_Z, CHAIN);
            }
            c.set(fx + side * 7, ROOF - 1, FORGE_NORTH + 4, LANTERN);
            c.set(fx + side * 7, ROOF - 1, FORGE_SOUTH - 4, LANTERN);
        }
        // The quench pool against the west wall: still water two wide, sunk in the floor.
        for (int z = PIT_Z + 6; z <= PIT_Z + 8; z++) {
            for (int x = fx - 8; x <= fx - 7; x++) {
                c.set(x, FLOOR - 2, z, CUT);
                c.set(x, FLOOR - 1, z, Blocks.WATER.defaultBlockState());
            }
        }
        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
        WonderBlocks.loot(m.level(), m.box(), m.world(fx + 8, FLOOR, FORGE_NORTH + 2), barrel, LOOT, m.seed());
        WonderBlocks.loot(m.level(), m.box(), m.world(fx - 8, FLOOR, FORGE_NORTH + 2), barrel, LOOT, m.seed());
        c.set(fx + 8, FLOOR, FORGE_NORTH + 4, Blocks.COAL_BLOCK.defaultBlockState());
        c.set(fx + 7, FLOOR, FORGE_NORTH + 2, Blocks.COAL_BLOCK.defaultBlockState());
        // The gang by the door: a shackle post, three bondsmen and their overseer.
        int postX = fx + 6;
        int postZ = FORGE_SOUTH + 2;
        c.set(postX, FLOOR, postZ, WonderBlocks.state(SHACKLE, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState()));
        for (int i = 0; i < 3; i++) {
            WonderBlocks.station(m.level(), m.box(), m.world(postX - 1 + i, FLOOR, postZ + 1), BONDSMAN, 180f);
        }
        WonderBlocks.station(m.level(), m.box(), m.world(fx - 6, FLOOR, postZ + 1), OVERSEER, 0f);
    }

    /** Whether a spot beside the pit (dx from the feeder) holds a hearth, so the pit's rim wall leaves it clear. */
    private static boolean hearth(int dx, int z) {
        return Math.abs(dx) == 2 && z == PIT_Z;
    }

    /** The aqueduct to a hall's roof: piers and arches astride the feeder, a closed trough of magma along their tops. */
    private static void aqueduct(KeepCanvas c, int fx) {
        int trough = ROOF + 1;
        for (int z = FORGE_SOUTH + 1; z <= TROUGH_SOUTH; z++) {
            for (int dx = -1; dx <= 1; dx++) {
                c.set(fx + dx, trough - 1, z, CUT_BRICK);
            }
            boolean end = z == TROUGH_SOUTH;
            c.set(fx - 1, trough, z, CUT_BRICK);
            c.set(fx + 1, trough, z, CUT_BRICK);
            c.set(fx, trough, z, end ? CUT_BRICK : LAVA);
        }
        BlockState archEast = Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState()
                .setValue(BlockStateProperties.HALF, Half.TOP).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
        BlockState archWest = archEast.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST);
        for (int z : PIERS) {
            for (int side : new int[] {-1, 1}) {
                int px = fx + side * (FEEDER_HALF + 2);
                c.found(px, FLOOR, z, 4, BRICK);
                for (int y = FLOOR; y < trough; y++) {
                    c.set(px, y, z, y == FLOOR ? CUT : BRICK);
                }
                // The arch springs inward from each pier's head to the trough's bed.
                c.set(px - side, trough - 2, z, side < 0 ? archWest : archEast);
                c.set(px - side, trough - 1, z, BRICK);
                c.set(px - 2 * side, trough - 1, z, BRICK);
            }
        }
    }

    /** The ore rail past the halls' doors, on the floor and the feeders' decks. */
    private static void rail(KeepCanvas c, Mason m) {
        if (RAIL_Z < m.z0() || RAIL_Z > m.z1()) {
            return;
        }
        for (int x = Math.max(-104, m.x0()); x <= Math.min(104, m.x1()); x++) {
            BlockState below = c.get(x, FLOOR - 1, RAIL_Z);
            if (below.isAir() || !below.getFluidState().isEmpty()) {
                c.set(x, FLOOR - 1, RAIL_Z, TILE);
            }
            c.set(x, FLOOR, RAIL_Z, RAIL);
        }
    }
}
