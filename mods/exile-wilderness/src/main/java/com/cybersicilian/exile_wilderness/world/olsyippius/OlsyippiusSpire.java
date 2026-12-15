package com.cybersicilian.exile_wilderness.world.olsyippius;

import static com.cybersicilian.exile_wilderness.world.olsyippius.OlsyippiusPlan.*;

import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import com.cybersicilian.exile_wilderness.world.wonder.WonderBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The spire and the crown (docs/places/olsyippius.md § The parts): a needle of pale stone from the city's top terrace
 * to the crown's deck, banded with verdigris at each landing. Inside, round a core that holds the lifts' shafts, a
 * stair winds up clockwise half a block a step ({@link OlsyippiusPlan#surface}), walked without a jump from the door
 * to the deck: the lifts are the quick way, the stair the sure one, and the only one through the cloud. Balconies ring
 * the needle at four landings. The crown is a wide deck with a parapet under a copper canopy, the Founding Record on a
 * lectern at its middle.
 */
final class OlsyippiusSpire {
    static final BlockState PALE = Blocks.POLISHED_DIORITE.defaultBlockState();
    static final BlockState PAVING = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState COPPER = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
    private static final BlockState SLAB = Blocks.POLISHED_DIORITE_SLAB.defaultBlockState();
    private static final BlockState LIGHT = Blocks.SEA_LANTERN.defaultBlockState();
    private static final String COURSES = "minecraft:polished_diorite|minecraft:polished_diorite|minecraft:calcite|minecraft:diorite";
    /** The canopy's posts stand this far from the axis; its eaves reach one further. */
    private static final int POSTS = 11;
    private static final int CANOPY = CROWN + 6;

    private OlsyippiusSpire() {
    }

    /** The share of the spire in the chunk whose least corner is (x0, z0); the canvas keeps it to the piece's heights. */
    static void build(KeepCanvas c, int x0, int z0, boolean crown) {
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                double r = Math.hypot(x, z);
                if (r >= FOOT + 4) {
                    continue;
                }
                column(c, x, z, r);
                if (lane(x, z)) {
                    stair(c, x, z);
                }
                balconies(c, x, z, r);
                crown(c, x, z, r);
            }
        }
        if (crown) {
            c.lectern(0, CROWN, -3, Direction.SOUTH, OlsyippiusBooks.foundingRecord());
        }
    }

    /** One column of the plinth and the needle: core, lane and wall. */
    private static void column(KeepCanvas c, int x, int z, double r) {
        if (r > FOOT) {
            return;
        }
        for (int y = CITY; y < BASE; y++) {
            c.set(x, y, z, PALE);
        }
        boolean door = Math.abs(x) <= 1 && z > 0;
        for (int y = BASE; y < CROWN - 1; y++) {
            if (r < CORE) {
                boolean lit = r >= CORE - 1.2 && Math.floorMod(y, 6) == 3 && (WonderBlocks.hash(x, y, z) & 1) == 0;
                c.set(x, y, z, lit ? LIGHT : PALE);
            } else if (r < LANE) {
                c.set(x, y, z, KeepCanvas.AIR);
            } else if (r < needle(y)) {
                boolean open = door && y < BASE + 3;
                boolean band = Math.floorMod(y - BASE, TURN) == TURN - 1 && r >= needle(y) - 1;
                c.set(x, y, z, open ? KeepCanvas.AIR : band ? COPPER : WonderBlocks.vary(COURSES, x, y, z));
            }
        }
    }

    /** The steps of one lane column, every turn of the stair: a block or a slab on a block, and head room over it. */
    private static void stair(KeepCanvas c, int x, int z) {
        for (int turn = 0; turn <= (CROWN - BASE) * 2 / STEPS + 1; turn++) {
            int s = surface(x, z, turn);
            if (s < 0) {
                if (turn == 0) {
                    continue;
                }
                return;
            }
            int y = s >> 1;
            c.set(x, y - 1, z, PALE);
            if ((s & 1) == 1) {
                c.set(x, y, z, SLAB);
                y++;
            }
            for (int h = y; h < y + 3; h++) {
                c.set(x, h, z, KeepCanvas.AIR);
            }
        }
    }

    /** The balconies: a walk three wide round the needle with a parapet, on a corbel, and a door in the south wall. */
    private static void balconies(KeepCanvas c, int x, int z, double r) {
        for (int y : BALCONIES) {
            double wall = needle(y);
            if (r >= wall && r < wall + 3) {
                c.set(x, y - 1, z, PAVING);
                if (r < wall + 1.5) {
                    c.set(x, y - 2, z, PALE);
                }
                if (r >= wall + 2) {
                    c.set(x, y, z, PALE);
                }
            } else if (r >= LANE - 0.5 && r < wall && Math.abs(x) <= 1 && z > 0) {
                for (int h = y; h < y + 3; h++) {
                    c.set(x, h, z, KeepCanvas.AIR);
                }
            }
        }
    }

    /** The crown: the deck (the stair's last steps cut their own well in it), its parapet, and the canopy on its posts. */
    private static void crown(KeepCanvas c, int x, int z, double r) {
        if (r >= DECK) {
            return;
        }
        if (!lane(x, z) || surface(x, z, wellTurn(x, z)) < 2 * (CROWN - 3)) {
            c.set(x, CROWN - 1, z, r < LANE ? PALE : PAVING);
        }
        if (r >= needle(CROWN - 2) && r < DECK - 1) {
            c.set(x, CROWN - 2, z, PALE);
        }
        if (r >= DECK - 1) {
            c.set(x, CROWN, z, PALE);
            if (((x + z) & 1) == 0) {
                c.set(x, CROWN + 1, z, Blocks.DIORITE_WALL.defaultBlockState());
            }
        }
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 8 + i * Math.PI / 4;
            if (x == (int) Math.round(POSTS * Math.cos(a)) && z == (int) Math.round(POSTS * Math.sin(a))) {
                for (int y = CROWN; y < CANOPY; y++) {
                    c.set(x, y, z, PALE);
                }
            }
        }
        if (r <= POSTS + 1) {
            c.set(x, CANOPY + (int) ((POSTS + 1 - r) / 2.4), z, COPPER);
            if (x == 0 && z == 0) {
                c.set(0, CANOPY + 4, 0, LIGHT);
            }
        }
    }

    /** The last turn of the stair that has a step in a lane column. */
    private static int wellTurn(int x, int z) {
        int turn = (CROWN - BASE) * 2 / STEPS + 1;
        while (turn > 0 && surface(x, z, turn) < 0) {
            turn--;
        }
        return turn;
    }

    /**
     * The ways between the lifts and the stair: from each landing and head, south through the core to the lane, where
     * the stair stands at that floor. Cut after the lifts are laid.
     */
    static void passages(KeepCanvas c) {
        for (int[] lift : LIFTS) {
            for (int y : lift) {
                if (y < BASE) {
                    continue;
                }
                for (int x = -1; x <= 1; x++) {
                    for (int z = 4; z < CORE; z++) {
                        c.set(x, y - 1, z, PAVING);
                        for (int h = y; h < y + 3; h++) {
                            c.set(x, h, z, KeepCanvas.AIR);
                        }
                    }
                }
            }
        }
    }
}
