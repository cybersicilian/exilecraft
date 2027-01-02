package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Passive limits only: no native machine is placed, started, fueled or altered. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OritechServiceLimitsGameTest {
    private OritechServiceLimitsGameTest() {}

    @GameTest(template = "empty", batch = "oritech_service_limits")
    public static void counterfeitOwnerAndMissingStationFailClosed(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(root, Blocks.CHEST.defaultBlockState());
        var chest = level.getBlockEntity(root);
        h.assertTrue(chest != null, "fixture chest missing");
        h.assertTrue(!NativeRoutes.permits("oritech:deep_drill_block", chest, Direction.NORTH, FrameSocket.Role.OUTPUT),
                "a different block entity was accepted as a drill");
        h.assertTrue(DrillService.inspect(chest, Direction.NORTH) == null, "counterfeit drill produced a scan");
        h.assertTrue(OrbitStation.report(level, root, Direction.NORTH) == null, "counterfeit accelerator reported");
        h.assertTrue(ContainmentStation.report(level, root, Direction.NORTH) == null, "counterfeit reactor reported");
        var player = MockPlayers.join(h, "OritechServiceLimits");
        try {
            player.setPos(root.getBottomCenter());
            h.assertTrue(!NativeRoutes.diagnose(player, root, Direction.NORTH, null),
                    "diagnostic accepted a missing paid access");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "oritech_service_limits")
    public static void drillOutputNeverAcceptsInputAndRechecksShape(GameTestHelper h) {
        var nativeHandler = new ItemStackHandler(1);
        nativeHandler.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 4));
        var output = NativeRoutes.items("oritech:deep_drill_block", nativeHandler, false, Direction.NORTH);
        h.assertTrue(output != null && output.getSlots() == 1, "one-slot output unavailable");
        var offered = new ItemStack(Items.DIRT, 2);
        h.assertTrue(output.insertItem(0, offered, false).getCount() == 2 && !output.isItemValid(0, offered),
                "output accepted an insertion");
        h.assertTrue(output.extractItem(0, 2, true).getCount() == 2
                && nativeHandler.getStackInSlot(0).getCount() == 4, "simulation changed stock");
        h.assertTrue(output.extractItem(1, 1, false).isEmpty() && output.extractItem(0, 0, false).isEmpty(),
                "invalid extraction succeeded");
        h.assertTrue(NativeRoutes.items("oritech:deep_drill_block", nativeHandler, true, Direction.NORTH) == null,
                "drill exposed an input route");
        var wrongShape = NativeRoutes.items("oritech:deep_drill_block", new ItemStackHandler(2), false, Direction.NORTH);
        h.assertTrue(wrongShape != null && wrongShape.getSlots() == 0
                && wrongShape.extractItem(0, 1, false).isEmpty(), "wrong native slot shape exposed");
        h.succeed();
    }
}
