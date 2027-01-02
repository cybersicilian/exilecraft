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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A working basin must unform when a physical member is lost. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Scenario05GameTest {
    private Scenario05GameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="scenario05", timeoutTicks=700)
    public static void memberLossAfterMillingRestoresTheFrame(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(MillstoneBasin.ID), "missing basin provider");
        var frame = FormGameTest.build(h, MillstoneBasin.ID, FormGameTest.hammer());
        h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "basin did not form");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(frame.controller());
        h.assertTrue(m != null && BasinDrive.obstruction(m) == null, "basin clearance");
        var shaft = BasinDrive.shaft(m);
        var level = h.getLevel();
        level.setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        level.setBlockAndUpdate(shaft.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN));
        ((CreativeMotorBlockEntity) level.getBlockEntity(shaft.above())).generatedSpeed.setValue(32);
        var port = MillstoneBasin.INSTANCE.ports(m).face("hopper");
        h.assertTrue(port != null && port.insertItem(0, new ItemStack(Items.COBBLESTONE, 8), false).isEmpty(), "feed rejected");
        var member = frame.placed().keySet().stream().filter(p -> !p.equals(frame.controller())).findFirst().orElseThrow();
        h.assertBlockPresent(FormRegistry.PART.get(), member);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(MillstoneBasin.stock(m).onTable(new ItemStack(Items.GRAVEL)) == 8,
                "basin did not produce gravel"))
            .thenExecute(() -> {
                level.destroyBlock(h.absolutePos(member), true);
                h.assertBlockNotPresent(FormRegistry.MASTER.get(), frame.controller());
                frame.placed().forEach((p, state) -> {
                    if (!p.equals(member)) h.assertBlockPresent(state.getBlock(), p);
                });
            }).thenSucceed();
    }
}
