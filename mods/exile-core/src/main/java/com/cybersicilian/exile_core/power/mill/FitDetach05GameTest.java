package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitDetach05GameTest {
    private FitDetach05GameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="fit_detach05", timeoutTicks=700)
    public static void memberLossClosesCachedBasinFeed(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(MillstoneBasin.ID), "missing basin provider");
        var frame = FormGameTest.build(h, MillstoneBasin.ID, FormGameTest.hammer());
        h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "basin did not form");
        var owner = (FormedMasterBlockEntity) h.getBlockEntity(frame.controller());
        h.assertTrue(owner != null && owner.definition().equals(MillstoneBasin.ID), "wrong basin owner");
        h.assertTrue(BasinDrive.obstruction(owner) == null, "basin clearance");
        var level = h.getLevel();
        var hopper = owner.worldPos(owner.layout().cellsOf("hopper").getFirst());
        var cached = level.getCapability(Capabilities.ItemHandler.BLOCK, hopper, Direction.UP);
        h.assertTrue(cached != null, "missing formed hopper capability");
        h.assertTrue(cached.insertItem(0, new ItemStack(Items.COBBLESTONE, 8), false).isEmpty(), "feed rejected");
        var shaft = BasinDrive.shaft(owner);
        level.setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        level.setBlockAndUpdate(shaft.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN));
        ((CreativeMotorBlockEntity) level.getBlockEntity(shaft.above())).generatedSpeed.setValue(32);
        var member = frame.placed().keySet().stream()
                .filter(p -> !p.equals(frame.controller()) && !h.absolutePos(p).equals(hopper))
                .findFirst().orElseThrow();
        h.assertBlockPresent(FormRegistry.PART.get(), member);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(
                MillstoneBasin.stock(owner).onTable(new ItemStack(Items.GRAVEL)) == 8, "basin did not mill"))
            .thenExecute(() -> {
                level.destroyBlock(h.absolutePos(member), true);
                h.assertBlockNotPresent(FormRegistry.MASTER.get(), frame.controller());
                h.assertTrue(cached.insertItem(0, new ItemStack(Items.COBBLESTONE), false).getCount() == 1,
                        "cached feed accepted after member loss");
                h.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, hopper, Direction.UP) == null,
                        "unformed hopper still exposes feed");
                h.setBlock(member, frame.placed().get(member));
                h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "restored basin did not form");
                var restored = (FormedMasterBlockEntity) h.getBlockEntity(frame.controller());
                h.assertTrue(restored != null && restored != owner && restored.definition().equals(MillstoneBasin.ID),
                        "restoration did not create a new basin owner");
                h.assertTrue(cached.insertItem(0, new ItemStack(Items.COBBLESTONE), false).getCount() == 1,
                        "old feed revived after restoration");
                var fresh = level.getCapability(Capabilities.ItemHandler.BLOCK, hopper, Direction.UP);
                h.assertTrue(fresh != null && fresh.insertItem(0, new ItemStack(Items.COBBLESTONE), false).isEmpty(),
                        "reacquired feed rejected input");
                h.assertTrue(MillstoneBasin.stock(restored).count() == 1, "fresh feed missed restored owner");
            }).thenSucceed();
    }
}
