package com.cybersicilian.exile_tinkers.upgrade;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Machine upgrades on Tinkers' heaters (#2408, {@link SmelteryUpgrades}): a brass speed upgrade (Act 1, under the
 * smeltery's Act 3 grade) touching a melter is read and shortens its work. The melter reads over its own block; the
 * smeltery and foundry over their structure's shell, through the same {@code MachineUpgradeHost} seam.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class SmelteryUpgradesGameTest {
    private static final BlockPos MELTER = new BlockPos(2, 2, 2);

    private SmelteryUpgradesGameTest() {}

    @GameTest(template = "empty")
    public static void aSpeedUpgradeQuickensTheMelter(GameTestHelper helper) {
        Block melter = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "seared_melter"));
        helper.assertTrue(melter != Blocks.AIR, "no Tinkers melter");
        helper.setBlock(MELTER, melter);
        helper.setBlock(MELTER.east(), BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("exile_core", "brass_speed_upgrade")));
        BlockEntity be = helper.getBlockEntity(MELTER);
        helper.assertTrue(be != null, "the melter has no block entity");
        UpgradeStats s = SmelteryUpgrades.of(be);
        helper.assertTrue(s.count() == 1 && s.workTime() < 1,
                "a brass speed upgrade touching the melter read " + s.count() + " upgrades, work time " + s.workTime());
        helper.succeed();
    }
}
