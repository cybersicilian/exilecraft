package com.cybersicilian.exile_wilderness.world.landmark;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The drowned bell tower: a settlers' bell tower standing in swamp shallows, half-sunk, its stair gone, its bell
 * still hung. The Tolling Ring's keeper left a log on a lectern at the landing. Seeded per copy: which wall side
 * fell, how far the water has risen, where the moss grows.
 *
 * <p>Local frame: origin at the water's surface at the tower's centre; the base is a 5x5 ring of stone brick sunk
 * to the mud, the belfry floor at y 7, the bell hung at y 9.
 */
final class BellTowerBuilder {
    static final int R = 2;
    static final int FLOOR = 7;

    private BellTowerBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -R - 2, 0, -R - 2, R + 2, FLOOR + 6, R + 2);
        int fell = rnd.nextInt(4);
        Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        // The shaft: a hollow ring of ruined brick from the mud to the belfry; one face has fallen in above the water.
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                boolean edge = Math.abs(x) == R || Math.abs(z) == R;
                if (!edge) {
                    continue;
                }
                int side = Math.abs(x) == R ? (x > 0 ? 1 : 3) : (z > 0 ? 2 : 0);
                boolean corner = Math.abs(x) == R && Math.abs(z) == R;
                int top = side == fell && !corner ? 1 + rnd.nextInt(3) : FLOOR - 1;
                Ruin.post(pl, x, 0, z, Ruin.stoneBrick(rnd), 14);
                for (int y = 1; y <= top; y++) {
                    if (!corner && y >= 2 && y <= 4 && (x == 0 || z == 0)) {
                        continue; // arched window slits
                    }
                    pl.set(x, y, z, rnd.nextInt(9) == 0 ? Blocks.AIR.defaultBlockState() : Ruin.stoneBrick(rnd));
                }
            }
        }
        // The belfry: a floor with a hatch where the stair was, four corner posts, a pyramid of roof gone at one side.
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                if (x == 0 && z == 0) {
                    continue;
                }
                if (rnd.nextInt(6) != 0) {
                    pl.set(x, FLOOR, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                }
            }
        }
        BlockState post = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        for (int[] c : new int[][] {{-R, -R}, {R, -R}, {-R, R}, {R, R}}) {
            for (int y = FLOOR + 1; y <= FLOOR + 4; y++) {
                pl.set(c[0], y, c[1], post);
            }
        }
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                if (rnd.nextInt(4) != 0 && Integer.signum(x) + 2 * Integer.signum(z) != fell) {
                    pl.set(x, FLOOR + 5 + (R - ring), z, Blocks.DARK_OAK_SLAB.defaultBlockState());
                }
            }
        }
        // The bell: hung from a beam across the posts, with its rope.
        for (int x = -R; x <= R; x++) {
            pl.set(x, FLOOR + 4, 0, post);
        }
        pl.set(0, FLOOR + 3, 0, Blocks.CHAIN.defaultBlockState());
        pl.set(0, FLOOR + 2, 0, Blocks.BELL.defaultBlockState());
        // The keeper's log on a lectern at the landing, and a lantern gone cold beside it.
        Ruin.lectern(pl, 1, FLOOR + 1, 1, sides[(fell + 2) % 4], LandmarkLore.bellKeeperLog(piece, RandomSource.create(piece.seed)));
        pl.set(-1, FLOOR + 1, 1, Blocks.LANTERN.defaultBlockState());
        Ruin.weather(pl, rnd, -R - 1, 0, -R - 1, R + 1, FLOOR + 6, R + 1, 0.18f, 0.12f, (x, z) -> false);
    }
}
