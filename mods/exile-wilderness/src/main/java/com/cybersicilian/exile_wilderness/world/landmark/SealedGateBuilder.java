package com.cybersicilian.exile_wilderness.world.landmark;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The Sealed Gate (replaces the stronghold; Ian, 2026-12-01: "Ditch strongholds"): the one gate the Artificers raised
 * that did not fail. It opened on the End, and they took the eyes from its frames and sealed the vault under a
 * gatehouse. A spiral stair goes down to the vault: twelve End portal frames round a lava well, the order's record on a
 * lectern, and the chests the stronghold's tables fill (corridor and library, graded by ring). The frames still take
 * eyes only once the End is open (Exile Frontier's Act 8 hook), and eyes of ender fly toward the nearest gate
 * (LandmarkLocate). Some wall bricks hide silverfish, as the stronghold's did.
 *
 * <p>Local frame: origin on the ground at the gatehouse's centre, its door to the south (+z); the vault lies north of
 * the stair, its floor 16 below the ground.
 */
final class SealedGateBuilder {
    /** The vault's floor, and the portal's centre (local x 0). */
    private static final int FLOOR = -16;
    private static final int PORTAL_Z = -8;
    /** The stair's eight cells round its newel, one step down each. */
    private static final int[][] RING = {{0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}};

    private SealedGateBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        gatehouse(pl, rnd);
        stair(pl, rnd);
        vault(pl, rnd);
        portal(pl, rnd);
        pl.loot(5, FLOOR + 1, -12, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.WEST)),
                BuiltInLootTables.STRONGHOLD_LIBRARY, rnd);
        pl.loot(-5, FLOOR + 1, -4, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.EAST)),
                BuiltInLootTables.STRONGHOLD_CORRIDOR, rnd);
        Ruin.lectern(pl, 0, FLOOR + 1, -4, Direction.NORTH, LandmarkLore.sealedRecord(piece, RandomSource.create(piece.seed)));
        Ruin.weather(pl, rnd, -4, -1, -4, 4, 6, 4, 0.05f, 0.1f, (x, z) -> false);
    }

    /** A squat stone gatehouse, its roof half fallen, a copper band round it and the stair well open in its floor. */
    private static void gatehouse(Placer pl, RandomSource rnd) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                boolean wall = Math.abs(x) == 3 || Math.abs(z) == 3;
                Ruin.clear(pl, x, 0, z, x, 6, z);
                if (Math.abs(x) > 1 || Math.abs(z) > 1) {
                    pl.set(x, -1, z, Ruin.stoneBrick(rnd));
                }
                pl.footing(x, -1, z, Blocks.COBBLESTONE.defaultBlockState(), 10);
                if (!wall) {
                    if (rnd.nextFloat() < 0.45f) {
                        pl.set(x, 5, z, Blocks.STONE_BRICK_SLAB.defaultBlockState());
                    }
                    continue;
                }
                int top = 3 + rnd.nextInt(3);
                for (int y = 0; y <= top; y++) {
                    boolean door = z == 3 && x == 0 && y <= 1;
                    if (!door) {
                        pl.set(x, y, z, y == 3 ? Ruin.verdigris(rnd) : Ruin.stoneBrick(rnd));
                    }
                }
            }
        }
        pl.set(0, 2, 3, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
    }

    /** A newel stair in a walled shaft, from the gatehouse floor to the vault's, opening north into the vault. */
    private static void stair(Placer pl, RandomSource rnd) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean wall = Math.abs(x) == 2 || Math.abs(z) == 2;
                for (int y = FLOOR; y <= -1; y++) {
                    if (wall) {
                        if (y <= -2) {
                            pl.set(x, y, z, wallBrick(rnd));
                        }
                    } else {
                        pl.set(x, y, z, y == FLOOR || (x == 0 && z == 0) ? wallBrick(rnd) : Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        for (int k = 0; k <= -FLOOR - 2; k++) {
            int[] c = RING[k % RING.length];
            pl.set(c[0], -1 - k, c[1], Ruin.stoneBrick(rnd));
        }
        Ruin.clear(pl, -1, FLOOR + 1, -2, 1, FLOOR + 3, -2);
    }

    /** The vault: brick shell, four pillars, cobwebs in the corners, soul lanterns that never went out. */
    private static void vault(Placer pl, RandomSource rnd) {
        for (int x = -6; x <= 6; x++) {
            for (int z = -14; z <= -2; z++) {
                for (int y = FLOOR; y <= FLOOR + 7; y++) {
                    boolean shell = Math.abs(x) == 6 || z == -14 || z == -2 || y == FLOOR || y == FLOOR + 7;
                    if (shell) {
                        if (!(z == -2 && Math.abs(x) <= 1 && y > FLOOR && y <= FLOOR + 3)) {
                            pl.set(x, y, z, wallBrick(rnd));
                        }
                    } else {
                        pl.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int z : new int[]{-12, -4}) {
                for (int y = FLOOR + 1; y < FLOOR + 7; y++) {
                    pl.set(4 * sx, y, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                }
                pl.set(4 * sx, FLOOR + 1, z + (z < -8 ? 1 : -1), Blocks.SOUL_LANTERN.defaultBlockState());
                if (rnd.nextFloat() < 0.7f) {
                    pl.set(5 * sx, FLOOR + 6, z + (z < -8 ? -1 : 1), Blocks.COBWEB.defaultBlockState());
                }
            }
        }
    }

    /** Twelve frames facing the well (as eyes must be set: from inside the ring), a lava well under it. */
    private static void portal(Placer pl, RandomSource rnd) {
        int y = FLOOR + 1;
        for (int i = -1; i <= 1; i++) {
            frame(pl, rnd, i, y, PORTAL_Z - 2, Direction.SOUTH);
            frame(pl, rnd, i, y, PORTAL_Z + 2, Direction.NORTH);
            frame(pl, rnd, -2, y, PORTAL_Z + i, Direction.EAST);
            frame(pl, rnd, 2, y, PORTAL_Z + i, Direction.WEST);
            for (int j = -1; j <= 1; j++) {
                pl.set(i, FLOOR - 1, PORTAL_Z + j, Blocks.OBSIDIAN.defaultBlockState());
                pl.set(i, FLOOR, PORTAL_Z + j, Blocks.LAVA.defaultBlockState());
            }
        }
    }

    private static void frame(Placer pl, RandomSource rnd, int x, int y, int z, Direction towardWell) {
        pl.set(x, y, z, Blocks.END_PORTAL_FRAME.defaultBlockState()
                .setValue(EndPortalFrameBlock.FACING, pl.turn(towardWell))
                .setValue(EndPortalFrameBlock.HAS_EYE, rnd.nextFloat() < 0.1f));
    }

    /** Old stone brick, one in twelve with a silverfish inside. */
    private static BlockState wallBrick(RandomSource rnd) {
        BlockState s = Ruin.stoneBrick(rnd);
        if (rnd.nextFloat() >= 1 / 12f) {
            return s;
        }
        return s.is(Blocks.CRACKED_STONE_BRICKS) ? Blocks.INFESTED_CRACKED_STONE_BRICKS.defaultBlockState()
                : s.is(Blocks.MOSSY_STONE_BRICKS) ? Blocks.INFESTED_MOSSY_STONE_BRICKS.defaultBlockState()
                : Blocks.INFESTED_STONE_BRICKS.defaultBlockState();
    }
}
