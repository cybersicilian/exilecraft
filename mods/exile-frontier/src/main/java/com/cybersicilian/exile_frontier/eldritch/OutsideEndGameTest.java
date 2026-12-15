package com.cybersicilian.exile_frontier.eldritch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The End restyled (#2380), headless: a slab of End stone hung in the air takes the skin on top, bruised flesh under
 * it and on its underside, and keeps its End stone core; a column with a plant on it is left alone; the bell flares
 * at its tip; the eye stone's gaze and the hanging root's growth follow their rules.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OutsideEndGameTest {
    private OutsideEndGameTest() {}

    @GameTest(template = "empty", batch = "outside_end")
    public static void aSlabOfEndStoneTakesTheSkin(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 8, 2));
        int thick = 10;
        for (int y = 0; y < thick; y++) level.setBlockAndUpdate(base.above(y), Blocks.END_STONE.defaultBlockState());
        BlockPos planted = base.east(2);
        for (int y = 0; y < thick; y++) level.setBlockAndUpdate(planted.above(y), Blocks.END_STONE.defaultBlockState());
        level.setBlockAndUpdate(planted.above(thick), Blocks.CHORUS_PLANT.defaultBlockState());

        RandomSource random = RandomSource.create(2380L);
        boolean changed = OutsideEndFeature.restyleColumn(level, base.getX(), base.getZ(), base.getY() + thick,
                OutsideEndFeature.Skin.BONE, random);
        helper.assertTrue(changed, "the column was not restyled");
        helper.assertTrue(level.getBlockState(base.above(thick - 1)).is(OutsideStone.BONE_STONE.get()), "no skin on top");
        for (int d = 1; d <= OutsideEndFeature.FLESH; d++) {
            helper.assertTrue(level.getBlockState(base.above(thick - 1 - d)).is(OutsideStone.BRUISED_STONE.get()),
                    "no flesh " + d + " under the skin");
        }
        helper.assertTrue(level.getBlockState(base.above(thick - 2 - OutsideEndFeature.FLESH)).is(Blocks.END_STONE),
                "the core is not End stone");
        helper.assertTrue(level.getBlockState(base).is(OutsideStone.BRUISED_STONE.get()), "the underside is not bruised");

        OutsideEndFeature.restyleColumn(level, planted.getX(), planted.getZ(), planted.getY() + thick + 1,
                OutsideEndFeature.Skin.BONE, random);
        helper.assertTrue(level.getBlockState(planted.above(thick - 1)).is(Blocks.END_STONE),
                "the End stone under a chorus plant was restyled");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "outside_end")
    public static void theSkinAndTheBellFollowTheirRules(GameTestHelper helper) {
        helper.assertTrue(OutsideEndFeature.skin(0.0, 0.0, 0.01) == OutsideEndFeature.Skin.VEIN, "a vein line is not a vein");
        helper.assertTrue(OutsideEndFeature.skin(0.6, 0.0, 0.5) == OutsideEndFeature.Skin.SLICK, "a pool is not slick");
        helper.assertTrue(OutsideEndFeature.skin(-0.6, 0.3, 0.5) == OutsideEndFeature.Skin.BRUISE, "a fleck is not a bruise");
        helper.assertTrue(OutsideEndFeature.skin(0.0, 0.0, 0.5) == OutsideEndFeature.Skin.BONE, "plain skin is not bone");
        double waist = OutsideEndFeature.bellRadius(4.0, 0.7), tip = OutsideEndFeature.bellRadius(4.0, 1.0);
        helper.assertTrue(waist < OutsideEndFeature.bellRadius(4.0, 0.0), "the bell does not taper");
        helper.assertTrue(tip > waist, "the bell does not flare at its tip");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "outside_end")
    public static void theEyeKnowsAGazeAndTheRootGrowsDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos eye = helper.absolutePos(new BlockPos(2, 3, 2));
        Vec3 from = Vec3.atCenterOf(eye.north(6));
        helper.assertTrue(EyeStoneBlock.looksAt(from, new Vec3(0, 0, 1), eye), "a straight gaze is not seen");
        helper.assertTrue(!EyeStoneBlock.looksAt(from, new Vec3(1, 0, 0), eye), "a sideways gaze is seen");
        level.setBlockAndUpdate(eye, OutsideStone.EYE_STONE.get().defaultBlockState());
        helper.assertTrue(level.getBlockState(eye).getSignal(level, eye, net.minecraft.core.Direction.UP) == 0,
                "an unwatched eye gives a signal");
        BlockState watched = level.getBlockState(eye).setValue(EyeStoneBlock.WATCHED, true);
        helper.assertTrue(watched.getSignal(level, eye, net.minecraft.core.Direction.UP) == 15, "a watched eye gives none");

        BlockPos anchor = helper.absolutePos(new BlockPos(5, 9, 5));
        HangingRootBlock root = OutsideStone.HANGING_ROOT.get();
        level.setBlockAndUpdate(anchor, OutsideStone.BRUISED_STONE.get().defaultBlockState());
        level.setBlockAndUpdate(anchor.below(), root.defaultBlockState());
        helper.assertTrue(root.canLengthen(level, anchor.below()), "a root under stone cannot lengthen");
        for (int i = 2; i <= HangingRootBlock.LONGEST; i++) level.setBlockAndUpdate(anchor.below(i), root.defaultBlockState());
        helper.assertTrue(!root.canLengthen(level, anchor.below(HangingRootBlock.LONGEST)), "a full strand lengthens");
        BlockPos loose = helper.absolutePos(new BlockPos(7, 9, 7));
        level.setBlockAndUpdate(loose, root.defaultBlockState());
        helper.assertTrue(!root.canLengthen(level, loose), "a root hanging from nothing lengthens");
        helper.succeed();
    }
}
