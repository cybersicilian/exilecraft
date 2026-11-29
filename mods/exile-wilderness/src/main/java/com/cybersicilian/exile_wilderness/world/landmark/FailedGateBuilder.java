package com.cybersicilian.exile_wilderness.world.landmark;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The failed gate (replaces vanilla's ruined portals, all seven): a ring of Foundry obsidian banded in verdigris
 * copper, raised by the Artificers to open the way below without the Foundry. It took the note, opened a hand's
 * width and threw its bands off. The crying stone still weeps; the ground round it is scorched; the braziers are
 * cold. Its report says the way below opens only at the Foundry, which is the pack's rule (the Nether is reached
 * through the Sunken Foundry alone).
 *
 * <p>Local frame: origin on the ground at the gate's foot; the ring stands in the x-y plane at z 0.
 */
final class FailedGateBuilder {
    static final int PLINTH = 6;
    static final int CY = 5;

    private FailedGateBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        double collapse = rnd.nextDouble() * Math.PI * 2;
        BlockState brass = Placer.modBlock("create:brass_block", Blocks.RAW_GOLD_BLOCK);

        // The plinth: a disc of old stone, scorched toward its rim.
        for (int x = -PLINTH - 2; x <= PLINTH + 2; x++) {
            for (int z = -PLINTH - 2; z <= PLINTH + 2; z++) {
                double d = Math.hypot(x, z);
                if (d > PLINTH + 2.5) {
                    continue;
                }
                Ruin.clear(pl, x, 0, z, x, 11, z);
                if (d > PLINTH + 0.5 && rnd.nextFloat() < 0.5f) {
                    continue;
                }
                BlockState s;
                if (d <= PLINTH - 1.5) {
                    s = Ruin.stoneBrick(rnd);
                } else {
                    float f = rnd.nextFloat();
                    s = f < 0.4f ? Blocks.BLACKSTONE.defaultBlockState()
                            : f < 0.7f ? Blocks.COARSE_DIRT.defaultBlockState()
                            : f < 0.92f ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                            : Blocks.MAGMA_BLOCK.defaultBlockState();
                }
                pl.set(x, -1, z, s);
                pl.footing(x, -1, z, Blocks.COBBLESTONE.defaultBlockState(), 10);
            }
        }

        // The ring: obsidian with crying stone, copper bands at the quarters; the collapse side has fallen.
        for (int x = -5; x <= 5; x++) {
            for (int y = 0; y <= 10; y++) {
                double d = Math.hypot(x, y - CY);
                if (d < 3.2 || d >= 4.7) {
                    continue;
                }
                double a = Math.atan2(y - CY, x);
                double fall = fallen(a, collapse);
                if (fall > 0.2 && rnd.nextFloat() < fall * 1.3f) {
                    continue;
                }
                boolean band = Math.abs(Math.sin(2 * a)) < 0.18;
                BlockState s = band ? Ruin.verdigris(rnd)
                        : rnd.nextFloat() < 0.28f ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState();
                pl.set(x, y, 0, s);
            }
        }
        // What fell lies at its foot.
        double fx = Math.cos(collapse);
        for (int i = 0; i < 9; i++) {
            int x = (int) Math.round(fx * (2 + rnd.nextInt(4))) + rnd.nextInt(3) - 1;
            int z = rnd.nextInt(7) - 3;
            if (Math.hypot(x, z) < PLINTH - 1 && z != 0) {
                pl.set(x, 0, z, rnd.nextFloat() < 0.3f ? Blocks.CRYING_OBSIDIAN.defaultBlockState()
                        : rnd.nextBoolean() ? Blocks.OBSIDIAN.defaultBlockState() : Ruin.verdigris(rnd));
            }
        }

        // The cold braziers either side, and the tuning fork: two rods on a brass foot.
        for (int side = -1; side <= 1; side += 2) {
            pl.set(5 * side, 0, 2, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            pl.set(5 * side, 1, 2, brass);
            pl.set(5 * side, 2, 2, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        }
        pl.set(0, 0, 3, brass);
        pl.set(0, 1, 3, Blocks.LIGHTNING_ROD.defaultBlockState());
        pl.set(1, 0, 3, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING, pl.turn(Direction.EAST)));

        // The tuners' chest and the report.
        pl.loot(3, 0, -3, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                BuiltInLootTables.RUINED_PORTAL, rnd);
        Ruin.lectern(pl, -3, 0, -3, Direction.SOUTH, LandmarkLore.gateReport(piece, RandomSource.create(piece.seed)));

        Ruin.weather(pl, rnd, -PLINTH - 2, -1, -PLINTH - 2, PLINTH + 2, 11, PLINTH + 2, 0.05f, 0.08f, (x, z) -> false);
    }

    private static double fallen(double angle, double collapse) {
        double diff = Math.abs(Math.atan2(Math.sin(angle - collapse), Math.cos(angle - collapse)));
        return Math.max(0, 1 - diff / (Math.PI / 2));
    }
}
