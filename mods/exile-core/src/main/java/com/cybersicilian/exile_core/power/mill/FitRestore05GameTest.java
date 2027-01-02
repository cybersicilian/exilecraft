package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore05GameTest {
    private FitRestore05GameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="fit_restore05", timeoutTicks=700)
    public static void partiallyWorkedBasinReloadsAndPaysOnce(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(MillstoneBasin.ID), "missing basin provider");
        var frame = FormGameTest.build(h, MillstoneBasin.ID, FormGameTest.hammer());
        h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "basin did not form");
        var original = (FormedMasterBlockEntity) h.getBlockEntity(frame.controller());
        h.assertTrue(original != null && original.definition().equals(MillstoneBasin.ID)
                && BasinDrive.obstruction(original) == null, "wrong basin or obstructed runner");
        var level = h.getLevel();
        var controller = original.controllerPos();
        var member = frame.placed().keySet().stream().filter(p -> !p.equals(frame.controller()))
                .findFirst().orElseThrow();
        var part = (FormedPartBlockEntity) h.getBlockEntity(member);
        h.assertTrue(part != null && part.masterPos().equals(controller), "member has wrong owner");
        var shaft = BasinDrive.shaft(original);
        level.setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        level.setBlockAndUpdate(shaft.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN));
        ((CreativeMotorBlockEntity) level.getBlockEntity(shaft.above())).generatedSpeed.setValue(16);
        var port = MillstoneBasin.INSTANCE.ports(original).face("hopper");
        h.assertTrue(port != null && port.insertItem(0, new ItemStack(Items.COBBLESTONE, 8), false).isEmpty(),
                "feed rejected");
        var restored = new FormedMasterBlockEntity[1];
        h.startSequence().thenWaitUntil(() -> h.assertTrue(original.data().getDouble("runner_work") > 0
                && MillstoneBasin.stock(original).count() == 8, "no outstanding paid work"))
            .thenExecute(() -> {
                level.destroyBlock(shaft.above(), false);
                double work = original.data().getDouble("runner_work");
                var saved = original.saveWithFullMetadata(level.registryAccess());
                var loaded = BlockEntity.loadStatic(controller, level.getBlockState(controller), saved, level.registryAccess());
                h.assertTrue(loaded instanceof FormedMasterBlockEntity, "master failed to deserialize");
                level.removeBlockEntity(controller);
                level.setBlockEntity(loaded);
                restored[0] = (FormedMasterBlockEntity) loaded;
                var m = restored[0];
                var stock = MillstoneBasin.stock(m);
                h.assertTrue(m != original && m.controllerPos().equals(controller)
                        && m.definition().equals(MillstoneBasin.ID) && part.masterPos().equals(m.controllerPos()),
                        "restored basin owner changed");
                h.assertTrue(work > 0 && m.data().getDouble("runner_work") == work
                        && stock.count() == 8 && stock.kind().is(Items.COBBLESTONE)
                        && stock.onTable(new ItemStack(Items.GRAVEL)) == 0 && stock.made() == 0,
                        "reload changed work or stock");
                level.setBlockAndUpdate(shaft.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                        .setValue(BlockStateProperties.FACING, Direction.DOWN));
                ((CreativeMotorBlockEntity) level.getBlockEntity(shaft.above())).generatedSpeed.setValue(16);
            }).thenWaitUntil(() -> h.assertTrue(MillstoneBasin.stock(restored[0]).count() == 0,
                    "restored basin did not complete"))
            .thenIdle(30).thenExecute(() -> {
                var stock = MillstoneBasin.stock(restored[0]);
                h.assertTrue(stock.count() == 0 && stock.onTable(new ItemStack(Items.GRAVEL)) == 8
                        && stock.made() == 8 && part.masterPos().equals(restored[0].controllerPos()),
                        "reload lost or duplicated the batch or changed its owner");
            }).thenSucceed();
    }
}
