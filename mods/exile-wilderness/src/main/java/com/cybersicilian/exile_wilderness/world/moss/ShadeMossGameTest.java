package com.cybersicilian.exile_wilderness.world.moss;

import com.cybersicilian.exile.rules.sky.Dir;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Moss on the shaded side (#1785): rock and thick trunks carry it on the shaded face only, thin trunks never. */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class ShadeMossGameTest {
    private ShadeMossGameTest() {
    }

    @GameTest(template = "empty")
    public static void mossKeepsToTheShadedSideOfRockAndThickTrunks(GameTestHelper h) {
        RandomSource random = RandomSource.create(5);
        for (int i = 0; i < 64; i++) {
            Direction f = ShadeMossFeature.face(new Dir(0.1, 0, -0.99), random);
            if (f != Direction.NORTH) h.fail("Shade to the north should choose the north face, chose " + f);
        }
        BlockPos rock = h.absolutePos(new BlockPos(1, 2, 1)), thin = h.absolutePos(new BlockPos(3, 2, 1));
        h.getLevel().setBlockAndUpdate(rock, Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(thin, Blocks.OAK_LOG.defaultBlockState());
        if (ShadeMossFeature.grows(h.getLevel(), thin, Direction.SOUTH)) h.fail("A trunk one log across should stay bare");
        h.getLevel().setBlockAndUpdate(thin.north(), Blocks.OAK_LOG.defaultBlockState());
        if (!ShadeMossFeature.grows(h.getLevel(), thin, Direction.SOUTH)) h.fail("A thick trunk should carry moss");
        ShadeMossFeature.patch(h.getLevel(), rock, Direction.SOUTH, (MultifaceBlock) Blocks.GLOW_LICHEN, random);
        if (!h.getLevel().getBlockState(rock.south()).is(Blocks.GLOW_LICHEN)) h.fail("No moss on the shaded face");
        else if (!MultifaceBlock.hasFace(h.getLevel().getBlockState(rock.south()), Direction.NORTH)) h.fail("The moss is not on the rock");
        // Not "is air": the harness boxes the template in with barriers, and one stands here.
        else if (h.getLevel().getBlockState(rock.north()).is(Blocks.GLOW_LICHEN)) h.fail("Moss on the sunny face");
        else h.succeed();
    }
}
