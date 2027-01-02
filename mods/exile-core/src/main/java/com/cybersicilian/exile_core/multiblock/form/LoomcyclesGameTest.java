package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile_core.workshop.PowerLoom;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Source fixture: actual loom production and one physical Create drive. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LoomcyclesGameTest {
    private LoomcyclesGameTest() {}

    private static FormedMasterBlockEntity form(GameTestHelper h) {
        var f = FormGameTest.build(h, PowerLoom.ID, FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:brass_machine_frame")).orElseThrow();
        for (int x : new int[]{-1, 0, 1}) h.setBlock(c.offset(x, -1, 0), frame);
        for (int x : new int[]{-1, 1}) h.setBlock(c.offset(x, -1, -1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "loom formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        h.assertTrue(m.originalAt(h.absolutePos(c.below()).subtract(m.controllerPos())).is(frame), "frame original lost");
        h.assertTrue(FrameSocket.mount(m, h.absolutePos(c.below()), Direction.SOUTH,
                FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.BRONZE)), "panel fit");
        MachineSettings.set(m, MachineSettings.RUN, 1); // Hold while the kinetic network settles.
        return m;
    }

    private static void full(FormedMasterBlockEntity m) {
        var stock = PowerLoom.stock(m);
        for (int i = 0; i < stock.slots(); i++) stock.lay(FormGameTest.fullStack(Items.STICK));
        stock.write(m.data(), "loom", m.level().registryAccess());
        m.changed();
    }

    private static void clearTable(FormedMasterBlockEntity m) {
        var stock = PowerLoom.stock(m);
        stock.lift(-1);
        stock.write(m.data(), "loom", m.level().registryAccess());
        m.changed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_loom_cycles")
    public static void manualBlockedThenRetry(GameTestHelper h) {
        var m = form(h);
        var yarn = new ItemStack(Items.STRING, 8);
        h.assertTrue(PowerLoom.load(m, PowerLoom.stock(m), yarn) == 8 && yarn.isEmpty(), "warp load");
        full(m);
        h.assertTrue(PowerLoom.pass(m, 64, 1) == 0 && PowerLoom.stock(m).count() == 8
                && !m.data().contains(ProcessWork.JOB), "blocked pass debited yarn");
        clearTable(m);
        h.assertTrue(PowerLoom.pass(m, 0, 1) == 0 && PowerLoom.stock(m).count() == 8, "unpowered pass");
        h.assertTrue(PowerLoom.pass(m, 64, 1) == 2 && PowerLoom.stock(m).count() == 0
                && PowerLoom.stock(m).onTable(new ItemStack(Items.WHITE_WOOL)) == 2, "manual retry");
        h.assertTrue(PowerLoom.pass(m, 64, 1) == 0
                && PowerLoom.stock(m).onTable(new ItemStack(Items.WHITE_WOOL)) == 2, "manual duplicate");
        var job = ProcessWork.Job.read(m.data(), m.level().registryAccess());
        h.assertTrue(job.inputs().size() == 1 && job.inputs().getFirst().sample().is(Items.STRING)
                && job.inputs().getFirst().units() == 8 && job.outputs().size() == 1
                && job.outputs().getFirst().sample().is(Items.WHITE_WOOL) && job.outputs().getFirst().units() == 2,
                "manual paid batch");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_loom_cycles", timeoutTicks = 300)
    public static void queuedBlockedRetryAndReload(GameTestHelper h) {
        var m = form(h);
        var shaft = m.worldPos(m.layout().cellsOf(PowerLoom.SHAFT).getFirst());
        var level = h.getLevel();
        level.setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        level.setBlockAndUpdate(shaft.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        ((CreativeMotorBlockEntity) level.getBlockEntity(shaft.above())).generatedSpeed.setValue(64);
        var actor = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "LoomQueueTester"));
        actor.getAbilities().mayBuild = true;
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STRING));
        var yarn = new ItemStack(Items.STRING, 8);
        h.assertTrue(PowerLoom.load(m, PowerLoom.stock(m), yarn) == 8, "warp load");
        full(m);
        var desk = new FormedHost(m);
        h.assertTrue(OrderBook.edit(m, actor, "add:0:0", desk.recipe().orders().revision()), "add order");
        var row = desk.recipe().orders().rows().getFirst();
        var key = row.orderKey();
        h.assertTrue(row.filter().is(Items.STRING) && row.plan().getString().equals(
                net.minecraft.network.chat.Component.translatable("exile_core.machine.production.weave").getString()), "named weave plan");
        h.startSequence().thenWaitUntil(() -> h.assertTrue(PowerLoom.speed(m) >= PowerLoom.MIN_RPM, "drive not ready"))
            .thenExecute(() -> {
                MachineSettings.set(m, MachineSettings.RUN, 0);
                var line = PowerLoom.INSTANCE.production(m);
                h.assertTrue(line.pass(0, new ItemStack(Items.STRING), 1, 0, false).status() == Status.FULL,
                        "full quote");
                h.assertTrue(line.pass(0, new ItemStack(Items.STRING), 1, 0, true).status() == Status.FULL
                        && PowerLoom.stock(m).count() == 8, "blocked line debited yarn");
                OrderBook.run(m, 1);
                h.assertTrue(PowerLoom.stock(m).count() == 8 && !m.data().contains(ProcessWork.JOB)
                        && desk.recipe().orders().rows().getFirst().orderKey().equals(key), "blocked order paid or changed owner");
                var warp = m.worldPos(m.layout().cellsOf(PowerLoom.WARP).getFirst()).subtract(m.controllerPos());
                var originalWarp = m.originalAt(warp);
                var saved = m.saveWithId(level.registryAccess());
                m.loadWithComponents(saved, level.registryAccess());
                h.assertTrue(desk.recipe().orders().rows().getFirst().orderKey().equals(key)
                        && PowerLoom.stock(m).count() == 8 && m.originalAt(warp).equals(originalWarp),
                        "reload lost order, warp, or original authority");
                clearTable(m);
                OrderBook.run(m, 1);
                var stock = PowerLoom.stock(m);
                var job = ProcessWork.Job.read(m.data(), level.registryAccess());
                h.assertTrue(stock.count() == 4 && stock.onTable(new ItemStack(Items.WHITE_WOOL)) == 1
                        && job.inputs().size() == 1 && job.inputs().getFirst().sample().is(Items.STRING)
                        && job.inputs().getFirst().units() == 4 && job.outputs().size() == 1
                        && job.outputs().getFirst().sample().is(Items.WHITE_WOOL) && job.outputs().getFirst().units() == 1,
                        "retry did not commit one paid bolt");
                h.assertTrue(desk.recipe().orders().rows().isEmpty() && OrderBook.enabled(m), "order not completed");
                OrderBook.run(m, 1);
                h.assertTrue(PowerLoom.stock(m).count() == 4
                        && PowerLoom.stock(m).onTable(new ItemStack(Items.WHITE_WOOL)) == 1, "empty queue produced again");
                var next = PowerLoom.INSTANCE.production(m);
                h.assertTrue(next.pass(0, new ItemStack(Items.STRING), 1, 0, true).units() == 1
                        && next.pass(0, new ItemStack(Items.STRING), 1, 0, true).units() == 0,
                        "one line spent twice");
                h.assertTrue(PowerLoom.stock(m).count() == 0
                        && PowerLoom.stock(m).onTable(new ItemStack(Items.WHITE_WOOL)) == 2, "line output duplicated");
            }).thenSucceed();
    }
}
