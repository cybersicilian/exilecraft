package com.cybersicilian.exile_wilderness.world.landmark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * A stretch of the Artificers' relay line: five copper pylons in a row along the ridge, the row pointing at the
 * Sunken Foundry from wherever it stands, so following one leads home (docs/worldgen.md, "Storytelling through the
 * world"). Each pylon is a stone plinth, a verdigris shaft banded now and then in brass, a crossarm with chains
 * where the cables hung, and a rod on top. The farther from the centre, the more of them are broken off or lie
 * where they fell.
 *
 * <p>Local frame: origin on the ground at the middle pylon. Every pylon finds its own ground through the
 * generator's heights, so the line climbs and dips with the ridge and every chunk agrees where each one stands.
 */
final class RelayPylonBuilder {
    static final int COUNT = 5;
    static final int GAP = 14;

    private enum State { STANDING, BROKEN, TOPPLED }

    private RelayPylonBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockPos o = pl.origin;
        double len = Math.hypot(o.getX(), o.getZ());
        double[] home = pl.local(len < 1 ? 0 : -o.getX() / len, len < 1 ? 1 : -o.getZ() / len);
        // The crossarm runs across the line, on whichever local axis is nearer square to it.
        boolean armAlongX = Math.abs(home[1]) >= Math.abs(home[0]);
        float fallen = Math.max(0.15f, Math.min(0.8f, (float) (len - 600) / 5000f));
        for (int i = 0; i < COUNT; i++) {
            // Every draw happens before any skip, so each chunk replays the same line.
            double t = (i - (COUNT - 1) / 2.0) * GAP + (rnd.nextFloat() - 0.5f) * 3f;
            float roll = rnd.nextFloat();
            int height = 7 + rnd.nextInt(3);
            int stump = 1 + rnd.nextInt(3);
            int side = rnd.nextBoolean() ? 1 : -1;
            long seed = rnd.nextLong();
            int px = (int) Math.round(home[0] * t);
            int pz = (int) Math.round(home[1] * t);
            // Its farthest reach: the arm (2), a toppled shaft (height + 2), the weathering round it. Wholly outside
            // this chunk it lays nothing here, so it skips its ground reads (its own draws are made, above).
            int far = height + 3;
            if (!pl.touches(px - far, pz - far, px + far, pz + far)) {
                continue;
            }
            if (pl.waterOver(px, pz) > 0) {
                continue; // the line crossed water here; the pylon went with the bank
            }
            State state = roll < fallen * 0.5f ? State.TOPPLED : roll < fallen ? State.BROKEN : State.STANDING;
            pylon(pl, px, pz, height, stump, side, armAlongX, state, RandomSource.create(seed));
        }
    }

    private static void pylon(Placer pl, int px, int pz, int height, int stump, int side, boolean armAlongX, State state,
                              RandomSource r) {
        int g = pl.groundY(px, pz) - pl.origin.getY();
        BlockState brass = Placer.modBlock("create:brass_block", Blocks.RAW_GOLD_BLOCK);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (state == State.TOPPLED && r.nextInt(3) == 0) {
                    continue; // the plinth broke up when it went over
                }
                pl.set(px + dx, g, pz + dz, Ruin.stoneBrick(r));
                pl.footing(px + dx, g, pz + dz, Blocks.COBBLESTONE.defaultBlockState(), 6);
            }
        }
        int standing = switch (state) {
            case STANDING -> height;
            case BROKEN -> stump;
            case TOPPLED -> 0;
        };
        boolean band = r.nextInt(3) == 0;
        for (int k = 1; k <= standing; k++) {
            pl.set(px, g + k, pz, shaft(k, band, brass, r));
        }
        if (state == State.STANDING) {
            pl.set(px, g + height + 1, pz, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING, Direction.UP));
            for (int j = -2; j <= 2; j++) {
                if (j == 0) {
                    continue;
                }
                int ax = armAlongX ? px + j : px;
                int az = armAlongX ? pz : pz + j;
                pl.set(ax, g + height, az, Blocks.WEATHERED_CUT_COPPER_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                if (Math.abs(j) == 2 && r.nextInt(4) != 0) {
                    pl.set(ax, g + height - 1, az, Blocks.CHAIN.defaultBlockState());
                }
            }
        } else {
            // The rest of the shaft lies where it fell, across the line, ending in its rod.
            int lying = height - standing;
            for (int j = 1; j <= lying + 1; j++) {
                int lx = armAlongX ? px + side * (j + 1) : px;
                int lz = armAlongX ? pz : pz + side * (j + 1);
                int gy = pl.groundY(lx, lz) - pl.origin.getY();
                if (j <= lying) {
                    pl.set(lx, gy, lz, shaft(j + standing, band, brass, r));
                } else {
                    Direction along = pl.turn(armAlongX ? (side > 0 ? Direction.EAST : Direction.WEST) : (side > 0 ? Direction.SOUTH : Direction.NORTH));
                    pl.set(lx, gy, lz, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING, along));
                }
            }
        }
        Ruin.weather(pl, r, px - 2, g - 1, pz - 2, px + 2, g + height + 1, pz + 2, 0.08f, 0.15f, (x, z) -> false);
    }

    /** One block of shaft: grates every third block, a brass band low down on some, verdigris copper between. */
    private static BlockState shaft(int k, boolean band, BlockState brass, RandomSource r) {
        if (band && k == 2) {
            return brass;
        }
        if (k % 3 == 0) {
            return r.nextBoolean() ? Blocks.OXIDIZED_COPPER_GRATE.defaultBlockState() : Blocks.WEATHERED_COPPER_GRATE.defaultBlockState();
        }
        return r.nextInt(3) == 0 ? Blocks.WEATHERED_CUT_COPPER.defaultBlockState() : Blocks.OXIDIZED_CUT_COPPER.defaultBlockState();
    }
}
