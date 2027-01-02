package com.cybersicilian.exile_core.soil.reclaimer;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.continence.ExileContinence;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.multiblock.form.*;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Real order book and physical outlet; the motor supplies the press's native shaft. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ReclaimerOrderCycleGameTest {
    private ReclaimerOrderCycleGameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="reclaimer_order", timeoutTicks=100)
    public static void conventionalSettlingDoesNotNeedBeam(GameTestHelper h) {
        var f = FormGameTest.build(h, Reclaimer.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "reclaimer formation");
            var m = (FormedMasterBlockEntity) h.getBlockEntity(f.controller());
            h.assertFalse(PanelControl.modular(m), "conventional fixture required");
            var spec = ReclaimerSpec.of(m.definition());
            var inlet = Reclaimer.items(m, h.getLevel(), Reclaimer.INLET);
            h.assertTrue(inlet != null && ItemHandlerHelper.insertItemStacked(inlet,
                    new ItemStack(ExileContinence.NIGHT_SOIL.get(), 1), false).isEmpty(), "sewage admitted");
            var dark = Reclaimer.cycle(m, h.getLevel(), 1);
            h.assertTrue(dark.sewage() == 1 && dark.pressed() == 0 && Reclaimer.charge(m) == 0,
                    "unpowered settling must not press");
            h.assertTrue(Reclaimer.water(m, h.getLevel()).getFluidInTank(0).getAmount() == spec.waterPerSewage(), "settled water");
        } finally {
            FormGameTest.clear(h, f);
        }
        h.succeed();
    }

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="reclaimer_order", timeoutTicks=300)
    public static void soilOrderBlocksAndRetriesWithoutSpendingFertiliserInputs(GameTestHelper h) {
        var f = FormGameTest.build(h, Reclaimer.ID, FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        h.setBlock(c.offset(-1, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "reclaimer formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var spec = ReclaimerSpec.of(m.definition());
        h.assertTrue(spec.soil().present() && spec.fertiliser().present(), "both products required");
        var inlet = Reclaimer.items(m, h.getLevel(), Reclaimer.INLET);
        var outlet = Reclaimer.items(m, h.getLevel(), Reclaimer.OUTLET);
        h.assertTrue(inlet != null && outlet != null, "physical ports required");
        var marked = new ItemStack(ExileFood.ROT.get(), 8);
        marked.set(DataComponents.CUSTOM_NAME, Component.literal("Soil Lot"));
        h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet, marked, false).isEmpty(), "scraps admitted");
        h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet, new ItemStack(Items.BONE_MEAL, 2), false).isEmpty(), "sludge admitted");
        h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet, new ItemStack(ExileContinence.NIGHT_SOIL.get(), 1), false).isEmpty(), "sewage admitted");
        h.assertTrue(Reclaimer.intake(m, h.getLevel(), spec) == 1, "fixture intake");
        var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "PressOrderTester"));
        actor.getAbilities().mayBuild = true;
        h.assertTrue(OrderKeyGameTest.fitPanel(m, h.absolutePos(c.offset(-1, 0, 1)), Direction.SOUTH, PanelGrade.STEEL), "panel mount");
        // Deliberately leave the manual setting at fertiliser while ordering soil.
        MachineSettings.set(m, ReclaimerPanel.PRESS_SETTING, 1);
        var view = new FormedHost(m).recipe().orders();
        h.assertTrue(OrderBook.edit(m, actor, "add:0:0", view.revision()), "soil order");
        MachineSettings.set(m, ReclaimerPanel.PRESS_SETTING, 0);
        var key = new FormedHost(m).recipe().orders().rows().getFirst().orderKey();
        BeamCharge.fill(m, Reclaimer.CHARGE_FE, Reclaimer.CHARGE_FE);
        var drive = ReclaimerDrives.at(m, ReclaimerDrives.width(m)).press();
        var shaft = drive.shaft();
        h.getLevel().setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        h.getLevel().setBlockAndUpdate(shaft.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        ((CreativeMotorBlockEntity) h.getLevel().getBlockEntity(shaft.above())).generatedSpeed.setValue(16);
        for (int i = 0; i < outlet.getSlots(); i++)
            h.assertTrue(outlet.insertItem(i, new ItemStack(Items.COBBLESTONE, 64), false).isEmpty(), "fill outlet");
        m.data().putDouble(drive.key(), 1200.0 * drive.turns());
        h.assertTrue(!m.data().getList("drum_scraps", 10).isEmpty() && !m.data().getList(Reclaimer.SLUDGE_STACKS, 10).isEmpty(), "component lots captured");
        var before = m.data().copy();
        double solids = ReclaimerReserve.balance(m);
        int sludge = Reclaimer.sludge(m);
        long charge = Reclaimer.charge(m);
        h.startSequence().thenIdle(20).thenExecute(() -> {
            OrderBook.run(m, 1);
            var blocked = new FormedHost(m).recipe().orders();
            h.assertTrue(blocked.rows().size() == 1 && blocked.rows().getFirst().orderKey().equals(key)
                    && blocked.rows().getFirst().status() == QueueView.Status.FULL, "blocked order retained");
            h.assertTrue(m.data().getDouble(drive.key()) == before.getDouble(drive.key())
                    && Reclaimer.charge(m) == charge && ReclaimerReserve.balance(m) == solids && Reclaimer.sludge(m) == sludge,
                    "blocked delivery spent stroke, beam or stock");
            h.assertTrue(m.data().getList("drum_scraps", 10).equals(before.getList("drum_scraps", 10))
                    && m.data().getList(Reclaimer.SLUDGE_STACKS, 10).equals(before.getList(Reclaimer.SLUDGE_STACKS, 10)), "blocked lots changed");
            for (int i = 0; i < outlet.getSlots(); i++) outlet.extractItem(i, 64, false);
            OrderBook.run(m, 1);
            h.assertTrue(new FormedHost(m).recipe().orders().rows().isEmpty(), "soil order did not complete");
            int soil = 0, fertiliser = 0;
            for (int i = 0; i < outlet.getSlots(); i++) {
                var stack = outlet.getStackInSlot(i);
                if (stack.is(spec.soil().item())) soil += stack.getCount();
                if (stack.is(spec.fertiliser().item())) fertiliser += stack.getCount();
            }
            h.assertTrue(soil == 1 && fertiliser == 0 && ReclaimerReserve.balance(m) == solids - spec.soil().solids()
                    && Reclaimer.sludge(m) == sludge && Reclaimer.charge(m) == charge - Reclaimer.PRESS_FE,
                    "soil retry must deliver and debit exactly its own recipe");
            OrderBook.run(m, 1);
            h.assertTrue(Reclaimer.charge(m) == charge - Reclaimer.PRESS_FE, "completed order ran twice");
            FormGameTest.clear(h, f);
        }).thenSucceed();
    }

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="reclaimer_order", timeoutTicks=300)
    public static void fitted11WithdrawnSludgeDoesNotSpend(GameTestHelper h) {
        var f = FormGameTest.build(h, Reclaimer.ID, FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        h.setBlock(c.offset(-1, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "reclaimer formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var spec = ReclaimerSpec.of(m.definition());
        var product = spec.fertiliser();
        h.assertTrue(product.present() && product.solids() > 0 && product.sludge() > 0, "fertiliser requires both inputs");
        var inlet = Reclaimer.items(m, h.getLevel(), Reclaimer.INLET);
        var outlet = Reclaimer.items(m, h.getLevel(), Reclaimer.OUTLET);
        h.assertTrue(inlet != null && outlet != null, "physical ports required");
        h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet, new ItemStack(ExileFood.ROT.get(), 32), false).isEmpty(), "scraps admitted");
        h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet, new ItemStack(spec.sludge(), 1), false).isEmpty(), "sludge admitted");
        int withdrawn = 0;
        for (int i = 0; i < inlet.getSlots(); i++) {
            if (inlet.getStackInSlot(i).is(spec.sludge())) withdrawn += inlet.extractItem(i, 64, false).getCount();
        }
        h.assertTrue(withdrawn == 1, "withdraw exactly the required inlet sludge");
        Reclaimer.intake(m, h.getLevel(), spec);
        h.assertTrue(ReclaimerReserve.balance(m) >= product.solids() && Reclaimer.sludge(m) == 0, "only sludge is missing");
        var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "Fitted11Tester"));
        actor.getAbilities().mayBuild = true;
        h.assertTrue(OrderKeyGameTest.fitPanel(m, h.absolutePos(c.offset(-1, 0, 1)), Direction.SOUTH, PanelGrade.STEEL), "panel mount");
        MachineSettings.set(m, ReclaimerPanel.PRESS_SETTING, 0);
        var view = new FormedHost(m).recipe().orders();
        h.assertTrue(OrderBook.edit(m, actor, "add:0:0", view.revision()), "fertiliser order");
        BeamCharge.fill(m, Reclaimer.CHARGE_FE, Reclaimer.CHARGE_FE);
        var drive = ReclaimerDrives.at(m, ReclaimerDrives.width(m)).press();
        var shaft = drive.shaft();
        h.getLevel().setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        h.getLevel().setBlockAndUpdate(shaft.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        ((CreativeMotorBlockEntity) h.getLevel().getBlockEntity(shaft.above())).generatedSpeed.setValue(16);
        m.data().putDouble(drive.key(), 1200.0 * drive.turns());
        h.assertTrue(Reclaimer.charge(m) >= Reclaimer.PRESS_FE, "press charge available");
        for (int i = 0; i < outlet.getSlots(); i++) h.assertTrue(outlet.getStackInSlot(i).isEmpty(), "outlet initially empty");
        h.assertTrue(m.data().getDouble(drive.key()) > 0, "press stroke available");
        var before = m.data().copy();
        double solids = ReclaimerReserve.balance(m);
        long charge = Reclaimer.charge(m);
        h.startSequence().thenIdle(20).thenExecute(() -> {
            try {
            var blocked = new FormedHost(m).recipe().orders();
            h.assertTrue(blocked.rows().size() == 1 && blocked.rows().getFirst().status() == QueueView.Status.INPUT, "missing sludge must block the order");
            OrderBook.run(m, 1);
            h.assertTrue(new FormedHost(m).recipe().orders().rows().size() == 1
                    && new FormedHost(m).recipe().orders().rows().getFirst().status() == QueueView.Status.INPUT, "order remains blocked");
            h.assertTrue(Reclaimer.charge(m) == charge && ReclaimerReserve.balance(m) == solids
                    && Reclaimer.sludge(m) == 0 && m.data().getDouble(drive.key()) == before.getDouble(drive.key()), "missing input spent power, stock or stroke");
            h.assertTrue(m.data().getList("drum_scraps", 10).equals(before.getList("drum_scraps", 10))
                    && m.data().getList(Reclaimer.SLUDGE_STACKS, 10).equals(before.getList(Reclaimer.SLUDGE_STACKS, 10)), "input lots changed");
            for (int i = 0; i < outlet.getSlots(); i++) h.assertTrue(outlet.getStackInSlot(i).isEmpty(), "unexpected output");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet, new ItemStack(spec.sludge(), product.sludge()), false).isEmpty(), "replacement sludge admitted");
            Reclaimer.intake(m, h.getLevel(), spec);
            h.assertTrue(Reclaimer.sludge(m) >= product.sludge(), "replacement sludge retained");
            OrderBook.run(m, 1);
            h.assertTrue(new FormedHost(m).recipe().orders().rows().isEmpty(), "restored order did not complete");
            int produced = 0;
            for (int i = 0; i < outlet.getSlots(); i++) {
                var stack = outlet.getStackInSlot(i);
                if (stack.is(product.item())) produced += stack.getCount();
            }
            h.assertTrue(produced == 1 && Reclaimer.charge(m) == charge - Reclaimer.PRESS_FE
                    && ReclaimerReserve.balance(m) == solids - product.solids()
                    && Reclaimer.sludge(m) == 0, "retry did not produce and debit exactly once");
            OrderBook.run(m, 1);
            h.assertTrue(Reclaimer.charge(m) == charge - Reclaimer.PRESS_FE, "completed order ran twice");
            } finally {
                h.getLevel().removeBlock(shaft.above(), false);
                h.getLevel().removeBlock(shaft, false);
                FormGameTest.clear(h, f);
            }
        }).thenSucceed();
    }
}
