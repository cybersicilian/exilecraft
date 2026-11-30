package com.cybersicilian.exile_core.compat.movement;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A stopped encased fan raises no updraft; a turning one is no longer stilled (#970). Names Create's blocks by id, so
 * it passes (skips) without Create ({@code -PwithMagic}); the wind itself is read when Paraglider is in the run too
 * ({@code -PwithMovement}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FanUpdraftGameTest {
    private FanUpdraftGameTest() {}

    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)); }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aStoppedFanRaisesNoUpdraft(GameTestHelper helper) {
        Block fan = block("create:encased_fan"), motor = block("create:creative_motor");
        if (fan == Blocks.AIR || motor == Blocks.AIR) {
            helper.succeed();
            return;
        }
        BlockPos rel = new BlockPos(1, 2, 1), at = helper.absolutePos(rel);
        helper.setBlock(rel, up(fan.defaultBlockState()));
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(FanUpdrafts.stilled(helper.getLevel(), at), "a fan with no power is stilled");
            if (ModList.get().isLoaded("paraglider")) {
                Player near = FakePlayerFactory.getMinecraft(helper.getLevel());
                near.moveTo(at.getX() + 2.5, at.getY(), at.getZ() + 0.5);
                double lift = FanUpdrafts.Probe.updraftAbove(helper.getLevel(), at, near);
                helper.assertTrue(lift <= 0, "a stopped fan lifts a glider: " + lift);
            }
            helper.setBlock(rel.below(), up(motor.defaultBlockState()));
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(!FanUpdrafts.stilled(helper.getLevel(), at), "a fan the motor turns is not stilled");
                helper.succeed();
            });
        });
    }

    private static BlockState up(BlockState s) {
        return s.hasProperty(BlockStateProperties.FACING) ? s.setValue(BlockStateProperties.FACING, Direction.UP) : s;
    }
}
