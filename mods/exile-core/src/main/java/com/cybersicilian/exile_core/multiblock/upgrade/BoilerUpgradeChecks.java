package com.cybersicilian.exile_core.multiblock.upgrade;

import com.cybersicilian.exile_core.pottery.KilnGameTest;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.gametest.framework.GameTestHelper;

/** {@link UpgradeAdaptersGameTest}'s Create boiler check: loaded only with Create. */
final class BoilerUpgradeChecks {
    private static final BlockPos TANK = new BlockPos(2, 2, 2);

    private BoilerUpgradeChecks() {}

    /**
     * A one-block boiler over a seething blaze burner has the burner's heat; a brass speed upgrade against the tank
     * (Act 1, under the boiler's Act 2) raises it once the watch reads again ({@code BoilerUpgradesMixin}).
     */
    static void aSpeedUpgradeHeatsTheBoiler(GameTestHelper helper) {
        helper.setBlock(TANK.below(), seething());
        helper.setBlock(TANK, create("fluid_tank"));
        helper.runAfterDelay(5, () -> {   // the tank names its controller on its first ticks
            int bare = heat(helper);
            helper.assertTrue(bare > 0, "a boiler over a seething burner has no heat");
            helper.setBlock(TANK.east(), KilnGameTest.upgrade("brass_speed_upgrade"));
            helper.runAfterDelay(UpgradeWatch.PERIOD + 1, () -> {
                int up = heat(helper);
                helper.assertTrue(up > bare, "a brass speed upgrade on the tank left its heat at " + up + " of " + bare);
                helper.succeed();
            });
        });
    }

    private static net.minecraft.world.level.block.state.BlockState seething() {
        return create("blaze_burner").setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SEETHING);
    }

    /** The boiler's heat now: the burner set seething again (it cools with no fuel), its heaters summed. */
    private static int heat(GameTestHelper helper) {
        helper.setBlock(TANK.below(), seething());
        if (!(helper.getBlockEntity(TANK) instanceof FluidTankBlockEntity tank)) throw new IllegalStateException("no fluid tank entity");
        tank.boiler.updateTemperature(tank);
        return tank.boiler.activeHeat;
    }

    /** Create's block by id: its Registrate entries (AllBlocks) are not on exile-core's compile classpath. */
    private static BlockState create(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", id)).defaultBlockState();
    }
}
