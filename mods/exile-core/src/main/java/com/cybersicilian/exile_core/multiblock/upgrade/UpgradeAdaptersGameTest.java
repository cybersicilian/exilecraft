package com.cybersicilian.exile_core.multiblock.upgrade;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MachineUpgradeHost;
import com.cybersicilian.exile_core.pottery.KilnGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Other mods' machines read upgrades through the {@link MachineUpgradeHost} seam (#2408): Create's boiler and TFMG's
 * timed machines, Exile Core's mixins. Tinkers' heaters are checked in Exile Tinkers ({@code SmelteryUpgradesGameTest}),
 * Manifold's and Satiscraftory's in Exile Compat ({@code ManifoldPaceGameTest}). A check whose mod is not loaded passes
 * as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class UpgradeAdaptersGameTest {
    private UpgradeAdaptersGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSpeedUpgradeHeatsTheBoiler(GameTestHelper helper) {
        if (ModList.get().isLoaded("create")) BoilerUpgradeChecks.aSpeedUpgradeHeatsTheBoiler(helper);
        else helper.succeed();
    }

    /**
     * TFMG's coke oven is its own upgrade host ({@code TfmgTimerUpgradesMixin}): a brass speed upgrade beside it is read
     * with a work time under one, which its timer turns into extra steps.
     */
    @GameTest(template = "empty")
    public static void aSpeedUpgradeQuickensTheCokeOven(GameTestHelper helper) {
        Block oven = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("tfmg", "coke_oven"));
        if (!ModList.get().isLoaded("tfmg") || oven == Blocks.AIR) {
            helper.succeed();
            return;
        }
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, oven);
        helper.setBlock(at.east(), KilnGameTest.upgrade("brass_speed_upgrade"));
        if (!(helper.getBlockEntity(at) instanceof MachineUpgradeHost host)) {
            helper.fail("TFMG's coke oven is not an upgrade host: the mixin did not apply");
            return;
        }
        UpgradeStats s = host.readUpgrades(helper.getLevel()).stats();
        helper.assertTrue(s.count() == 1 && s.workTime() < 1, "a brass speed upgrade beside the coke oven read " + s.count()
                + " upgrades, work time " + s.workTime());
        helper.succeed();
    }
}
