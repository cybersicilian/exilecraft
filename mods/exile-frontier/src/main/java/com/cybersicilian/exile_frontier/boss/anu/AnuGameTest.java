package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Anu's lever, headless (docs/bosses/27-anu.md, #3099): blows on one side of him tip the beam, the heavy pan grounds,
 * and only the heart's pan spills the heart. He is spawned with no AI, so nothing but the test turns the scales: it
 * strikes a side through {@link AnuScales#struck} and runs {@link AnuScales#tick} itself.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AnuGameTest {
    private AnuGameTest() {
    }

    /** The heart hangs on his left: the left pan grounded stuns him, then the heart spills, then he regathers it. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "anu_scales")
    public static void heartSideGroundsAndSpills(GameTestHelper helper) {
        hall(helper, anu -> {
            ServerLevel level = helper.getLevel();
            AnuScales scales = anu.scales();
            helper.assertTrue(scales.heartLeft(), "the heart does not start on his left");
            strike(anu, true);
            helper.assertTrue(scales.lean() >= 1.0F, "one side's blows did not tip the beam all the way");
            scales.tick(level);
            helper.assertTrue(scales.state() == AnuScales.State.GROUNDED, "full lean did not ground the pan");
            helper.assertTrue(scales.stunned() && scales.down(), "a grounded pan did not stun him");
            helper.assertFalse(scales.spilled(), "the heart spilled before the stun ran out");
            for (int t = 0; t < AnuRig.GROUND_TICKS; t++) scales.tick(level);
            helper.assertTrue(scales.spilled(), "the heart's pan grounded and the heart never spilled");
            strike(anu, false);
            helper.assertTrue(scales.lean() == 0.0F, "a blow counted on the beam while a pan was down");
            for (int t = 0; t < AnuScales.SPILL; t++) scales.tick(level);
            helper.assertFalse(scales.spilled(), "the spill window never closed");
            helper.assertTrue(scales.state() == AnuScales.State.REGATHER, "he did not regather his heart");
            for (int t = 0; t < AnuRig.REGATHER_TICKS; t++) scales.tick(level);
            helper.assertTrue(scales.state() == AnuScales.State.LEVEL, "the beam never came level again");
        });
    }

    /** The feather's pan grounded stuns him for its shorter time and spills nothing. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "anu_scales")
    public static void featherSideGroundsWithoutSpilling(GameTestHelper helper) {
        hall(helper, anu -> {
            ServerLevel level = helper.getLevel();
            AnuScales scales = anu.scales();
            strike(anu, false);
            scales.tick(level);
            helper.assertTrue(scales.state() == AnuScales.State.GROUNDED, "full lean did not ground the feather's pan");
            for (int t = 0; t < AnuScales.STUN_FEATHER; t++) {
                helper.assertFalse(scales.spilled(), "the feather's pan spilled the heart");
                scales.tick(level);
            }
            helper.assertTrue(scales.state() == AnuScales.State.REGATHER, "the feather's stun did not end in a regather");
        });
    }

    /** Even blows on both sides leave the beam level. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "anu_scales")
    public static void evenBlowsKeepTheBeamLevel(GameTestHelper helper) {
        hall(helper, anu -> {
            strike(anu, true);
            strike(anu, false);
            helper.assertTrue(anu.scales().lean() == 0.0F, "even blows tipped the beam");
            anu.scales().tick(helper.getLevel());
            helper.assertTrue(anu.scales().state() == AnuScales.State.LEVEL, "even blows grounded a pan");
        });
    }

    /** A blow worth the least a side must take, from two blocks off his left or his right hand. */
    private static void strike(AnuEntity anu, boolean left) {
        Vec3 hand = Vec3.directionFromRotation(0.0F, anu.getYRot() - 90.0F);
        Vec3 from = anu.position().add(hand.scale(left ? 2.0 : -2.0));
        anu.scales().struck(from, AnuScales.LEAST * anu.getMaxHealth() + 1.0F, null);
    }

    private static void hall(GameTestHelper helper, java.util.function.Consumer<AnuEntity> test) {
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(9, 8, 9), () -> {
            for (int x = 0; x < 9; x++) {
                for (int z = 0; z < 9; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.SOUL_SOIL);
            }
            AnuEntity anu = helper.spawn(FrontierRegistries.ANU.get(), new BlockPos(4, 1, 4));
            anu.setNoAi(true);
            test.accept(anu);
            anu.discard();
            helper.succeed();
        });
    }
}
