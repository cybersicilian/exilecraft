package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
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

/** Edge probes for the existing native Create drive and the basin's one paid batch. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MillstoneDriveEdgeGameTest {
    private MillstoneDriveEdgeGameTest() {}

    private static FormedMasterBlockEntity form(GameTestHelper h) {
        var frame = FormGameTest.build(h, MillstoneBasin.ID, FormGameTest.hammer());
        h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "basin did not form");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(frame.controller());
        h.assertTrue(m != null && BasinDrive.obstruction(m) == null, "basin clearance");
        var shaft = BasinDrive.shaft(m);
        h.getLevel().setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        h.getLevel().setBlockAndUpdate(shaft.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN));
        ((CreativeMotorBlockEntity) h.getLevel().getBlockEntity(shaft.above())).generatedSpeed.setValue(16);
        var port = MillstoneBasin.INSTANCE.ports(m).face("hopper");
        h.assertTrue(port != null && port.insertItem(0, new ItemStack(Items.COBBLESTONE, 8), false).isEmpty(),
                "feed rejected");
        return m;
    }

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="exile_basin_edge", timeoutTicks=700)
    public static void blockedOutletPreservesPaidWorkAndRestartsOnce(GameTestHelper h) {
        var m = form(h);
        var shaft = BasinDrive.shaft(m);
        var paid = new double[1];
        h.startSequence().thenWaitUntil(() -> h.assertTrue(m.data().getDouble("runner_work") > 0, "no paid work"))
            .thenExecute(() -> {
                var s = MillstoneBasin.stock(m);
                for (int i = 0; i < s.slots(); i++) s.lay(FormGameTest.fullStack(Items.STICK));
                MillstoneBasin.save(m, s);
                paid[0] = m.data().getDouble("runner_work");
            }).thenIdle(20).thenExecute(() -> {
                h.assertTrue(m.data().getDouble("runner_work") == paid[0], "blocked work changed");
                h.assertTrue(MillstoneBasin.stock(m).count() == 8 && FormedStress.at(m.level(), shaft, m.controllerPos()) == 0,
                        "blocked basin consumed feed or held load");
                var s = MillstoneBasin.stock(m);
                s.lift(-1);
                MillstoneBasin.save(m, s);
            }).thenWaitUntil(() -> h.assertTrue(MillstoneBasin.stock(m).count() == 0, "basin did not restart"))
            .thenIdle(30).thenExecute(() -> {
                var s = MillstoneBasin.stock(m);
                h.assertTrue(s.onTable(new ItemStack(Items.GRAVEL)) == 8 && s.made() == 8,
                        "output lost or duplicated after restart");
                h.assertTrue(FormedStress.at(m.level(), shaft, m.controllerPos()) == 0, "empty basin retained load");
            }).thenSucceed();
    }

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="exile_basin_edge", timeoutTicks=700)
    public static void overloadAndForeignLoadSurviveBasinRelease(GameTestHelper h) {
        var m = form(h);
        var shaft = BasinDrive.shaft(m);
        var foreign = shaft.relative(Direction.EAST);
        var paid = new double[1];
        h.startSequence().thenWaitUntil(() -> h.assertTrue(m.data().getDouble("runner_work") > 0, "no paid work"))
            .thenExecute(() -> {
                FormedStress.set(m.level(), shaft, foreign, 1_000_000);
                paid[0] = m.data().getDouble("runner_work");
            }).thenIdle(20).thenExecute(() -> {
                h.assertTrue(BasinDrive.speed(m, true) == 0 && m.data().getDouble("runner_work") == paid[0],
                        "overstressed basin advanced");
                h.assertTrue(FormedStress.at(m.level(), shaft, m.controllerPos()) == BasinDrive.load(m),
                        "overstressed basin lost its own load");
                BasinDrive.release(m);
                h.assertTrue(FormedStress.at(m.level(), shaft, foreign) == 1_000_000,
                        "basin release erased another owner");
                FormedStress.set(m.level(), shaft, foreign, 0);
            }).thenWaitUntil(() -> h.assertTrue(MillstoneBasin.stock(m).count() == 0, "overload recovery failed"))
            .thenIdle(20).thenExecute(() -> h.assertTrue(MillstoneBasin.stock(m).onTable(new ItemStack(Items.GRAVEL)) == 8,
                    "overload recovery lost or duplicated output"))
            .thenSucceed();
    }
}
