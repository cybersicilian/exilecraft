package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile_core.workshop.PowerLoom;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitStock37GameTest {
    private FitStock37GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fit_stock_37", timeoutTicks = 300)
    public static void withdrawnWarpCannotWeave(GameTestHelper h) {
        var f = FormGameTest.build(h, PowerLoom.ID, FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:brass_machine_frame")).orElseThrow();
        for (int x : new int[]{-1, 0, 1}) h.setBlock(c.offset(x, -1, 0), frame);
        for (int x : new int[]{-1, 1}) h.setBlock(c.offset(x, -1, -1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "loom formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        h.assertTrue(FrameSocket.mount(m, h.absolutePos(c.below()), Direction.SOUTH,
                FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.BRONZE)), "panel fit");
        MachineSettings.set(m, MachineSettings.RUN, 1);
        var shaft = m.worldPos(m.layout().cellsOf(PowerLoom.SHAFT).getFirst());
        var level = h.getLevel();
        level.setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        level.setBlockAndUpdate(shaft.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        ((CreativeMotorBlockEntity) level.getBlockEntity(shaft.above())).generatedSpeed.setValue(64);
        var yarn = new ItemStack(Items.STRING, 8);
        h.assertTrue(PowerLoom.load(m, PowerLoom.stock(m), yarn) == 8 && yarn.isEmpty(), "warp load");
        var stock = PowerLoom.stock(m);
        for (int i = 0; i < stock.slots(); i++) stock.lay(FormGameTest.fullStack(Items.STICK));
        stock.write(m.data(), "loom", level.registryAccess());
        m.changed();
        h.startSequence().thenWaitUntil(() -> h.assertTrue(PowerLoom.speed(m) >= PowerLoom.MIN_RPM, "drive not ready"))
            .thenExecute(() -> {
                MachineSettings.set(m, MachineSettings.RUN, 0);
                float speed = PowerLoom.speed(m);
                var line = PowerLoom.INSTANCE.production(m);
                h.assertTrue(line.pass(0, new ItemStack(Items.STRING), 1, 0, true).status() == Status.FULL
                        && PowerLoom.stock(m).count() == 8, "blocked pass changed yarn");
                var held = PowerLoom.stock(m);
                int tableBefore = held.made();
                var withdrawn = held.take(0);
                h.assertTrue(withdrawn.is(Items.STRING) && withdrawn.getCount() == 8 && held.total() == 0,
                        "withdrawal did not return all yarn");
                held.write(m.data(), "loom", level.registryAccess());
                m.changed();
                h.assertTrue(PowerLoom.INSTANCE.production(m).pass(0, new ItemStack(Items.STRING), 1, 0, true).units() == 0
                        && PowerLoom.stock(m).total() == 0 && PowerLoom.stock(m).made() == tableBefore,
                        "blocked empty warp changed stock");
                var cleared = PowerLoom.stock(m);
                cleared.lift(-1);
                cleared.write(m.data(), "loom", level.registryAccess());
                m.changed();
                h.assertTrue(PowerLoom.INSTANCE.production(m).pass(0, new ItemStack(Items.STRING), 1, 0, true).units() == 0
                        && PowerLoom.stock(m).total() == 0 && PowerLoom.stock(m).made() == 0
                        && withdrawn.getCount() == 8 && PowerLoom.speed(m) == speed
                        && !m.data().contains(ProcessWork.JOB), "empty warp fabricated output or changed drive");
            }).thenSucceed();
    }
}
