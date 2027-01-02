package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.gaswash.GasWashPlant;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the real formed producer and controller-owned queue; requires the full pack's gas tags. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WashcyclesGameTest {
    private WashcyclesGameTest() {}

    @GameTest(template = "empty", batch = "washcycles")
    public static void fittingsAndQueuedQuantity(GameTestHelper h) {
        var frame = FormGameTest.build(h, GasWashPlant.ID, FormGameTest.hammer());
        var c = frame.controller();
        var steel = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        h.setBlock(c.offset(-1, -2, 0), steel);
        h.setBlock(c.offset(0, -2, 0), steel);
        h.assertTrue(FormGameTest.strikeAt(h, c, frame.hammer()) == FormService.Outcome.FORMED, "plant formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var registry = h.getLevel().registryAccess();
        try {
            var acid = BuiltInRegistries.FLUID.getTag(GasWashPlant.ACID).orElseThrow().stream().findFirst().orElseThrow().value();
            var oxygen = BuiltInRegistries.FLUID.getTag(GasWashPlant.OXYGEN).orElseThrow().stream().findFirst().orElseThrow().value();
            var tank = GasWashPlant.manifold(m);
            int gas = GasWashPlant.gasPerOre();
            h.assertTrue(!GasWashPlant.acidGrade(m), "unexpected acid fitting");
            h.assertTrue(tank.fill(new FluidStack(acid, gas), FluidAction.EXECUTE) == 0, "acid admitted without fitting");
            var site = Fittings.port(m, "acid").orElseThrow();
            h.getLevel().setBlockAndUpdate(site.at(), BuiltInRegistries.BLOCK.get(site.mount().block()).defaultBlockState());
            h.assertTrue(GasWashPlant.acidGrade(m), "mounted acid pump not detected");
            h.assertTrue(tank.fill(new FluidStack(acid, gas), FluidAction.EXECUTE) == gas, "acid refused with pump");
            h.getLevel().setBlockAndUpdate(site.at(), Blocks.AIR.defaultBlockState());
            h.assertTrue(!GasWashPlant.acidGrade(m), "removed pump still fitted");
            h.assertTrue(tank.drain(gas, FluidAction.EXECUTE).getAmount() == gas, "trapped acid could not be recovered");
            h.assertTrue(tank.fill(new FluidStack(oxygen, 2 * gas), FluidAction.EXECUTE) == 2 * gas, "oxygen fill");

            var stock = GasWashPlant.stock(m);
            h.assertTrue(GasWashPlant.load(m, h.getLevel(), stock, new ItemStack(Items.RAW_IRON, 3)) == 3, "ore load");
            // load persists through the real StockPort, not through a synthetic queue snapshot.
            h.assertTrue(GasWashPlant.stock(m).total() == 3, "ore not saved to controller");
            h.assertTrue(GasWashPlant.wash(m, 1, false) == 0 && GasWashPlant.stock(m).total() == 3
                    && tank.getFluidInTank(0).getAmount() == 2 * gas, "unpowered manual wash debited");
            var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "WashQueueTester"));
            actor.getAbilities().mayBuild = true;
            var panel = h.absolutePos(c.offset(0, -2, 0));
            h.assertTrue(FrameSocket.mount(m, panel, Direction.SOUTH, FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.BRONZE)), "panel mount");
            actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAW_IRON));
            var view = new FormedHost(m).recipe().orders();
            h.assertTrue(OrderBook.edit(m, actor, "add:0:0", view.revision()), "queue add");
            view = new FormedHost(m).recipe().orders();
            h.assertTrue(OrderBook.edit(m, actor, "amount:0:0", view.revision()), "quantity two");
            view = new FormedHost(m).recipe().orders();
            h.assertTrue(view.rows().size() == 1 && view.rows().getFirst().amount() == 2
                    && view.rows().getFirst().plan().equals(net.minecraft.network.chat.Component.translatable("exile_core.gas_wash.production.wash")), "named two-ore plan");
            var key = view.rows().getFirst().orderKey();
            MachineSettings.set(m, MachineSettings.RUN, 0);
            OrderBook.run(m);
            h.assertTrue(GasWashPlant.stock(m).total() == 3 && GasWashPlant.stock(m).made() == 0
                    && tank.getFluidInTank(0).getAmount() == 2 * gas && m.data().getInt("charge") == 0,
                    "unpowered queue debited input or gas");
            h.assertTrue(new FormedHost(m).recipe().orders().rows().getFirst().status() == QueueView.Status.POWER, "power blockage");
            var saved = m.saveWithId(registry);
            m.loadWithComponents(saved, registry);
            h.assertTrue(new FormedHost(m).recipe().orders().find(key).isPresent(), "queue identity lost on reload");
            m.data().putInt("charge", 2 * GasWashPlant.fePerOre());
            var blocked = GasWashPlant.stock(m);
            for (int i = 0; i < blocked.slots(); i++) blocked.lay(FormGameTest.fullStack(Items.COBBLESTONE));
            blocked.write(m.data(), "wash", registry);
            OrderBook.run(m);
            h.assertTrue(GasWashPlant.stock(m).total() == 3 && m.data().getInt("charge") == 2 * GasWashPlant.fePerOre()
                    && tank.getFluidInTank(0).getAmount() == 2 * gas
                    && new FormedHost(m).recipe().orders().rows().getFirst().status() == QueueView.Status.FULL,
                    "full chute debited resources");
            blocked = GasWashPlant.stock(m);
            blocked.lift(-1);
            blocked.write(m.data(), "wash", registry);
            OrderBook.run(m);
            h.assertTrue(GasWashPlant.stock(m).total() == 1 && GasWashPlant.stock(m).made() == 2 * GasWashPlant.oxygenYield()
                    && tank.getFluidInTank(0).isEmpty() && m.data().getInt("charge") == 0, "retry did not pay exactly twice");
            h.assertTrue(new FormedHost(m).recipe().orders().rows().isEmpty(), "completed order retained");
            m.data().putInt("charge", GasWashPlant.fePerOre());
            h.assertTrue(tank.fill(new FluidStack(oxygen, gas), FluidAction.EXECUTE) == gas, "refill");
            OrderBook.run(m);
            h.assertTrue(GasWashPlant.stock(m).total() == 1 && GasWashPlant.stock(m).made() == 2 * GasWashPlant.oxygenYield()
                    && tank.getFluidInTank(0).getAmount() == gas && m.data().getInt("charge") == GasWashPlant.fePerOre(),
                    "empty queue produced again");
            saved = m.saveWithId(registry);
            m.loadWithComponents(saved, registry);
            OrderBook.run(m);
            h.assertTrue(GasWashPlant.stock(m).total() == 1 && GasWashPlant.stock(m).made() == 2 * GasWashPlant.oxygenYield(),
                    "reload duplicated completed production");
            h.assertTrue(tank.drain(gas, FluidAction.EXECUTE).getAmount() == gas, "oxygen recovery");
            h.getLevel().setBlockAndUpdate(site.at(), BuiltInRegistries.BLOCK.get(site.mount().block()).defaultBlockState());
            h.assertTrue(tank.fill(new FluidStack(acid, gas), FluidAction.EXECUTE) == gas, "acid retry fill");
            h.assertTrue(GasWashPlant.wash(m, 1, GasWashPlant.acidGrade(m)) == 1
                    && GasWashPlant.stock(m).total() == 0
                    && GasWashPlant.stock(m).made() == 2 * GasWashPlant.oxygenYield() + GasWashPlant.acidYield()
                    && tank.getFluidInTank(0).isEmpty() && m.data().getInt("charge") == 0, "acid wash payment and yield");
            h.getLevel().setBlockAndUpdate(site.at(), Blocks.AIR.defaultBlockState());
            h.succeed();
        } finally {
            FormGameTest.clear(h, frame);
            h.setBlock(c.offset(-1, -2, 0), Blocks.AIR);
            h.setBlock(c.offset(0, -2, 0), Blocks.AIR);
        }
    }
}
