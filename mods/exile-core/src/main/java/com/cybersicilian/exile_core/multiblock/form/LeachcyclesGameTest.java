package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.dissolving.DissolvingPlant;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.QueueView;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the real plant and its order book; requires the complete modded recipe and fluid tags. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LeachcyclesGameTest {
    private LeachcyclesGameTest() {}

    @GameTest(template = "empty", batch = "exile_machine_frame")
    public static void quarantinedAcidBlocksQueuedDissolveUntilRetry(GameTestHelper h) {
        var f = FormGameTest.build(h, DissolvingPlant.ID, FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:bronze_machine_frame")).orElseThrow();
        h.setBlock(c.offset(-1, 0, 1), frame);
        try {
            h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "plant formation");
            var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
            var reg = h.getLevel().registryAccess();
            var ore = new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("superbwarfare:scheelite")).orElseThrow(), 2);
            var expected = DissolvingPlant.product(ore);
            h.assertTrue(!expected.isEmpty(), "scheelite must have a configured product");
            var acid = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("chemlib:hydrochloric_acid_fluid")).orElseThrow();
            h.assertTrue(acid.defaultFluidState().is(DissolvingPlant.ACID), "hydrochloric acid tag missing");
            int mb = DissolvingPlant.acidPerOre(), fe = DissolvingPlant.fePerOre();
            h.assertTrue(DissolvingPlant.load(m, DissolvingPlant.stock(m), ore) == 2 && ore.isEmpty(), "washer load");
            h.assertTrue(DissolvingPlant.tank(m).fill(new FluidStack(acid, mb * 2), FluidAction.EXECUTE) == mb * 2, "acid fill");
            m.data().putInt("charge", fe * 2);
            var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "LeachTester"));
            actor.getAbilities().mayBuild = true;
            h.assertTrue(FrameSocket.mount(m, h.absolutePos(c.offset(-1, 0, 1)), Direction.SOUTH,
                    FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.BRONZE)), "panel mount");
            actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("superbwarfare:scheelite"))));
            var view = new FormedHost(m).recipe().orders();
            h.assertTrue(view != null && OrderBook.edit(m, actor, "add:0:0", view.revision()), "add order");
            view = new FormedHost(m).recipe().orders();
            var key = view.rows().getFirst().orderKey();
            h.assertTrue(view.rows().getFirst().plan().equals(net.minecraft.network.chat.Component.translatable("exile_core.machine.production.dissolve")), "named plan");
            // The recovery slot is the producer's quarantine, not usable process acid.
            FormedFluidFaces.Tank.put(m, "leach_recovery", Integer.MAX_VALUE, new FluidStack(Fluids.WATER, 1));
            h.assertTrue(DissolvingPlant.dissolve(m, 1) == 0, "manual production bypassed quarantine");
            OrderBook.run(m);
            view = new FormedHost(m).recipe().orders();
            h.assertTrue(view.rows().size() == 1 && view.rows().getFirst().orderKey().equals(key)
                    && view.rows().getFirst().status() == QueueView.Status.FULL, "blocked order changed authority");
            h.assertTrue(DissolvingPlant.stock(m).total() == 2 && DissolvingPlant.stock(m).made() == 0
                    && FormedFluidFaces.Tank.held(m, "acid").getAmount() == mb * 2
                    && FormedEnergyFaces.Charge.stored(m, "charge") == fe * 2
                    && !m.data().contains(ProcessWork.JOB), "blocked pass debited resources");
            var saved = m.saveWithId(reg);
            m.loadWithComponents(saved, reg);
            h.assertTrue(new FormedHost(m).recipe().orders().rows().getFirst().orderKey().equals(key)
                    && FormedFluidFaces.Tank.held(m, "leach_recovery").getAmount() == 1, "reload lost authority or recovery");
            FormedFluidFaces.Tank.use(m, "leach_recovery", 1);
            OrderBook.run(m);
            var stock = DissolvingPlant.stock(m);
            h.assertTrue(stock.total() == 1 && stock.made() == 1 && stock.table().getFirst().is(expected.getItem())
                    && FormedFluidFaces.Tank.held(m, "acid").getAmount() == mb
                    && FormedEnergyFaces.Charge.stored(m, "charge") == fe, "retry did not produce one dust for one ore");
            var paid = ProcessWork.Job.read(m.data(), reg);
            h.assertTrue(paid.inputs().size() == 1 && paid.inputs().getFirst().sample().is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("superbwarfare:scheelite")))
                    && paid.inputs().getFirst().units() == 1 && paid.outputs().size() == 1
                    && paid.outputs().getFirst().sample().is(expected.getItem()) && paid.outputs().getFirst().units() == 1
                    && paid.reagents().size() == 1 && paid.reagents().getFirst().getFluid() == acid
                    && paid.reagents().getFirst().getAmount() == mb, "paid job cargo");
            h.assertTrue(new FormedHost(m).recipe().orders().rows().isEmpty(), "completed order retained");
            OrderBook.run(m);
            h.assertTrue(DissolvingPlant.stock(m).total() == 1 && DissolvingPlant.stock(m).made() == 1
                    && FormedFluidFaces.Tank.held(m, "acid").getAmount() == mb
                    && FormedEnergyFaces.Charge.stored(m, "charge") == fe, "empty queue produced twice");
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }
}
