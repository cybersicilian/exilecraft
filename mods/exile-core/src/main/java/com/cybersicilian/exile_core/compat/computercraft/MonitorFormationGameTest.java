package com.cybersicilian.exile_core.compat.computercraft;

import dan200.computercraft.shared.peripheral.monitor.MonitorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises CC's own monitor wall and dismantling; no copied screen or controller. */
@PrefixGameTestTemplate(false)
public final class MonitorFormationGameTest {
    private MonitorFormationGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs", timeoutTicks = 100)
    public static void normalWallContractsWhenMemberRemoved(GameTestHelper h) {
        var first = new BlockPos(2, 1, 2);
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "monitor_normal"));
        h.assertTrue(block != Blocks.AIR, "CC monitor is missing");
        h.setBlock(first, block);
        var world = h.getLevel();
        var a = h.absolutePos(first);
        var origin = (MonitorBlockEntity) world.getBlockEntity(a);
        var b = a.relative(origin.getRight());
        world.setBlockAndUpdate(b, block.defaultBlockState());
        h.runAfterDelay(20, () -> {
            var left = (MonitorBlockEntity) world.getBlockEntity(a);
            var right = (MonitorBlockEntity) world.getBlockEntity(b);
            h.assertTrue(left.getWidth() == 2 && right.getWidth() == 2 && left.getHeight() == 1,
                    "native monitors did not join into one wall");
            world.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
            h.runAfterDelay(20, () -> {
                var remaining = (MonitorBlockEntity) world.getBlockEntity(a);
                h.assertTrue(remaining.getWidth() == 1 && remaining.getHeight() == 1,
                        "native wall did not contract after removal");
                h.succeed();
            });
        });
    }
}
