package com.cybersicilian.exile.compat.manifold;

import io.github.stainlessstasis.manifold.factory_component.machine.MachinePace;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;

/** {@link ManifoldPaceGameTest}'s body: loaded only with Manifold and Exile Core. */
final class ManifoldPaceChecks {
    private ManifoldPaceChecks() {}

    /** A bare footprint has no site pace; a brass speed upgrade touching it (Act 1, under Act 6's grade) gives one. */
    static void aSpeedUpgradeGivesASitePace(GameTestHelper helper) {
        BlockPos machine = helper.absolutePos(new BlockPos(2, 2, 2));
        double bare = MachinePace.site(helper.getLevel(), List.of(machine));
        helper.assertTrue(bare == 0, "a bare machine has a site pace of " + bare);
        helper.setBlock(new BlockPos(3, 2, 2),
                BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("exile_core", "brass_speed_upgrade")));
        double paced = MachinePace.site(helper.getLevel(), List.of(machine));
        helper.assertTrue(paced > 0, "a brass speed upgrade touching the machine left its site pace at " + paced);
        // Four irrelevant fittings precede the speed upgrade in the perimeter search.
        var capacity = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("exile_core", "brass_capacity_upgrade"));
        for (var p : List.of(new BlockPos(2, 1, 2), new BlockPos(2, 2, 1),
                new BlockPos(1, 2, 2), new BlockPos(2, 2, 3))) helper.setBlock(p, capacity);
        helper.setBlock(new BlockPos(3, 2, 2), net.minecraft.world.level.block.Blocks.AIR);
        helper.setBlock(new BlockPos(2, 3, 2),
                BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("exile_core", "brass_speed_upgrade")));
        helper.assertTrue(MachinePace.site(helper.getLevel(), List.of(machine)) == paced,
                "unrelated fittings consumed the speed slot");
        helper.setBlock(new BlockPos(2, 3, 2), net.minecraft.world.level.block.Blocks.AIR);
        helper.assertTrue(MachinePace.site(helper.getLevel(), List.of(machine)) == 0, "removed drive still counts");
        helper.succeed();
    }
}
