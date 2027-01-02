package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Candidate source fixture: a formed loom with a real Create shaft and motor. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Scenario37GameTest {
    private Scenario37GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "scenario37_0", timeoutTicks = 300)
    public static void zeroTuned(GameTestHelper h) { compare(h, 0); }
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "scenario37_1", timeoutTicks = 300)
    public static void oneTuned(GameTestHelper h) { compare(h, 1); }
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "scenario37_2", timeoutTicks = 300)
    public static void twoTuned(GameTestHelper h) { compare(h, 2); }
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "scenario37_3", timeoutTicks = 300)
    public static void threeTuned(GameTestHelper h) { compare(h, 3); }

    private static void compare(GameTestHelper h, int tuned) {
        var f = FormGameTest.build(h, PowerLoom.ID, FormGameTest.hammer());
        h.assertTrue(!f.hammer().isEmpty(), "forming hammer required");
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:brass_machine_frame")).orElseThrow();
        var plain = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:loom_heddle")).orElseThrow();
        var upgraded = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:tuned_loom_heddle")).orElseThrow();
        for (int x : new int[]{-1, 0, 1}) h.setBlock(c.offset(x, -1, 0), frame);
        for (int x : new int[]{-1, 1}) h.setBlock(c.offset(x, -1, -1), frame);
        int n = 0;
        for (var cell : MultiblockTable.INSTANCE.get(PowerLoom.ID).orElseThrow().pattern().cells(0)) {
            if (cell.key() == 'F') h.setBlock(c.offset(cell.dx(), cell.dy(), cell.dz()), n++ < tuned ? upgraded : plain);
        }
        h.assertTrue(n == 3, "expected three heddles");
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "loom formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        MachineSettings.set(m, MachineSettings.RUN, 1);
        var shaft = m.worldPos(m.layout().cellsOf(PowerLoom.SHAFT).getFirst());
        var level = h.getLevel();
        level.setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        level.setBlockAndUpdate(shaft.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        var motor = (CreativeMotorBlockEntity) level.getBlockEntity(shaft.above());
        motor.generatedSpeed.setValue(8);
        var yarn = new ItemStack(Items.STRING, 32);
        h.assertTrue(PowerLoom.load(m, PowerLoom.stock(m), yarn) == 32, "warp load");
        h.startSequence().thenWaitUntil(() -> h.assertTrue(PowerLoom.speed(m) > 0 && PowerLoom.speed(m) < PowerLoom.MIN_RPM, "low drive"))
            .thenExecute(() -> {
                h.assertTrue(PowerLoom.pass(m, PowerLoom.speed(m), 1) == 0 && PowerLoom.stock(m).count() == 32
                        && PowerLoom.stock(m).onTable(new ItemStack(Items.WHITE_WOOL)) == 0, "low speed changed stock");
                motor.generatedSpeed.setValue(16);
            })
            .thenWaitUntil(() -> h.assertTrue(PowerLoom.speed(m) == PowerLoom.MIN_RPM, "operating drive"))
            .thenExecute(() -> {
                int bolts = PowerLoom.BOLTS + tuned;
                h.assertTrue(PowerLoom.pass(m, PowerLoom.speed(m), 1) == bolts
                        && PowerLoom.stock(m).count() == 32 - 4 * bolts
                        && PowerLoom.stock(m).onTable(new ItemStack(Items.WHITE_WOOL)) == bolts, "tuned output");
                // Avoid neighbor notification until the interlock has read the absent kept shaft.
                level.setBlock(shaft, Blocks.AIR.defaultBlockState(), 2);
                h.assertTrue(PowerLoom.pass(m, PowerLoom.MIN_RPM, 1) == 0
                        && PowerLoom.stock(m).count() == 32 - 4 * bolts
                        && PowerLoom.stock(m).onTable(new ItemStack(Items.WHITE_WOOL)) == bolts, "missing shaft changed stock");
                level.setBlockAndUpdate(shaft.above(), Blocks.AIR.defaultBlockState());
                FormGameTest.clear(h, f);
            }).thenSucceed();
    }
}
