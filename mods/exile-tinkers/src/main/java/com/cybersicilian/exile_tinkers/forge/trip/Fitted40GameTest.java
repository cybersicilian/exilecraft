package com.cybersicilian.exile_tinkers.forge.trip;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted40GameTest {
    private Fitted40GameTest() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fittedBellowsRemovalLeavesMotionStopped(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MultiblockPattern p = MultiblockTable.INSTANCE.get(TripHammerForge.ID)
                .orElseThrow(() -> new AssertionError("trip hammer definition missing")).pattern();
        ItemStack hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()))
                .orElseThrow(() -> new AssertionError("forming hammer missing"));
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(4 - b.minX(), 2 - b.minY(), 2 - b.minZ()));
        for (MultiblockPattern.Cell c : p.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), state(p.keys().get(c.key())));
        level.setBlockAndUpdate(controller, state(p.keys().get(p.controller())));
        ServerPlayer smith = MockPlayers.join(h, "fitted40");
        try {
            h.assertTrue(FormService.strike(level, controller.offset(1, 0, 0), smith, hammer)
                    == FormService.Outcome.FORMED, "forge did not form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
                throw new AssertionError("formed forge has no master");
            var fans = master.layout().cellsOf(TripHammerForge.BELLOWS);
            h.assertTrue(fans.size() == 1, "expected one fitted bellows");
            BlockPos fan = master.worldPos(fans.get(0));
            h.assertTrue(level.getBlockEntity(fan) instanceof FormedPartBlockEntity, "bellows is not a fitted part");
            h.assertTrue(TripHammerForge.speed(master) == 0f, "fixture unexpectedly has a live drive");
            new TripHammerForge().serverTick(master);
            h.assertTrue(master.data().getInt(TripHammerForge.PERIOD) == 0, "undriven forge was moving");
            level.removeBlock(fan, false);
            h.assertFalse(level.getBlockEntity(fan) instanceof FormedPartBlockEntity, "bellows was not removed");
            if (level.getBlockEntity(controller) instanceof FormedMasterBlockEntity remaining) {
                h.assertTrue(TripHammerForge.speed(remaining) == 0f, "drive started after member loss");
                new TripHammerForge().serverTick(remaining);
                h.assertTrue(remaining.data().getInt(TripHammerForge.PERIOD) == 0, "motion continued after member loss");
            }
            h.succeed();
        } finally {
            MockPlayers.leave(smith);
        }
    }

    private static BlockState state(List<BlockMatcher> matchers) {
        if (matchers == null || matchers.isEmpty() || matchers.stream().anyMatch(m ->
                m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY))
            return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(matchers.get(0).value()))
                .orElseThrow(() -> new AssertionError("fixture block missing: " + matchers.get(0).value()))
                .defaultBlockState();
    }
}
