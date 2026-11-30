package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A surveyor's post of the Artificers' survey: a one-room hut, cobble below and spruce above, its roof fallen in on
 * one side. Inside, a chart table with a cold copper lamp on it (its cell ran dry), the survey note on a lectern
 * and a barrel of the surveyor's things. Outside, a benchmark stone. The note gives the way and the distance to
 * the Foundry from this post, and says the relay line runs along the ridges.
 *
 * <p>Local frame: origin on the ground at the hut's centre; the door faces +z.
 */
final class SurveyPostBuilder {
    static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/survey_post"));
    static final int R = 2;

    private SurveyPostBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        Ruin.clear(pl, -R - 2, 0, -R - 1, R + 2, 6, R + 3);
        Ruin.floor(pl, -R, -R, R, R, -1, planks, Blocks.COBBLESTONE.defaultBlockState(), 5);
        for (int y = 0; y <= 2; y++) {
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    boolean ex = Math.abs(x) == R;
                    boolean ez = Math.abs(z) == R;
                    if (!ex && !ez) {
                        continue;
                    }
                    if (z == R && x == 0 && y <= 1) {
                        continue; // door
                    }
                    if (y == 1 && ((ex && z == 0) || (z == -R && x == 0))) {
                        continue; // windows
                    }
                    pl.set(x, y, z, ex && ez ? log : y == 0 ? Ruin.stoneBrick(rnd) : planks);
                }
            }
        }
        // The roof, ridge along z; the side that fell in lies on the floor.
        int fell = rnd.nextBoolean() ? 1 : -1;
        for (int z = -R - 1; z <= R + 1; z++) {
            for (int x = -R - 1; x <= R + 1; x++) {
                int y = 3 + (R + 1 - Math.abs(x)) / 2;
                boolean gone = Integer.signum(x) == fell && rnd.nextInt(4) != 0;
                if (gone) {
                    continue;
                }
                pl.set(x, y, z, x == 0 ? planks : Ruin.stair(pl, Ruin.roof(pl, rnd), x < 0 ? Direction.EAST : Direction.WEST, false));
            }
        }
        for (int x = -1; x <= 1; x++) {
            pl.set(x, 3, -R, planks); // the gable ends
            pl.set(x, 3, R, planks);
        }
        for (int i = 0; i < 3; i++) {
            int x = fell * (1 + rnd.nextInt(R));
            int z = rnd.nextInt(2 * R - 1) - R + 1;
            pl.set(x, 0, z, rnd.nextBoolean() ? Blocks.SPRUCE_SLAB.defaultBlockState()
                    : Ruin.stair(pl, Ruin.roof(pl, rnd), Direction.NORTH, false));
        }
        // The chart table and its cold lamp, the note, the barrel.
        int tx = -fell;
        pl.set(tx, 0, -1, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        pl.furnish(DecorStyles.RUSTIC, "chair", tx, 0, 0, Direction.NORTH, rnd);
        pl.set(tx, 1, -1, Blocks.OXIDIZED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, false));
        Ruin.lectern(pl, 0, 0, -1, Direction.SOUTH, WaysideLore.surveyNote(piece, RandomSource.create(piece.seed)));
        pl.loot(tx, 0, 1, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), LOOT,
                RandomSource.create(piece.seed ^ 0x10075L));
        // The benchmark outside the door: a cut stone with a rod set in it, where the survey took its bearings.
        int bx = 2 * (rnd.nextBoolean() ? 1 : -1);
        pl.set(bx, 0, R + 2, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        pl.footing(bx, 0, R + 2, Blocks.COBBLESTONE.defaultBlockState(), 4);
        pl.set(bx, 1, R + 2, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING, Direction.UP));
        Ruin.weather(pl, rnd, -R - 1, -1, -R - 1, R + 1, 5, R + 2, 0.08f, 0.06f,
                (x, z) -> Math.abs(x) < R && Math.abs(z) < R && Integer.signum(x) != fell);
    }
}
