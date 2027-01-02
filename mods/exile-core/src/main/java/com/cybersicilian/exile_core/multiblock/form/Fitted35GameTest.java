package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.lumber.LumberMill;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted35GameTest {
    private Fitted35GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fitted35_withdraw")
    public static void withdrawalWhileOrderAwaitsPower(GameTestHelper h) {
        var f = FormGameTest.build(h, LumberMill.ID, FormGameTest.hammer());
        h.assertTrue(!f.hammer().isEmpty(), "forming hammer required");
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (int x : new int[]{-2, -1, 1, 2}) h.setBlock(c.offset(x, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "mill formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        h.assertTrue(FrameSocket.mount(m, h.absolutePos(c.offset(-2, 0, 1)), Direction.SOUTH,
                FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.BRONZE)), "panel fitting");
        var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "Fitted35Tester"));
        actor.getAbilities().mayBuild = true;
        var mill = (LumberMill) FormBehaviours.of(LumberMill.ID).orElseThrow();
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG, 2));
        h.assertTrue(mill.act(m, actor, MachinePanels.PUT, MachinePanels.IN, 0), "load deck");
        var desk = new FormedHost(m);
        h.assertTrue(OrderBook.edit(m, actor, "add:0:0", desk.recipe().orders().revision()), "add order");
        MachineSettings.set(m, MachineSettings.RUN, 0);
        var row = desk.recipe().orders().rows().getFirst();
        var key = row.orderKey();
        h.assertTrue(row.status() == Status.POWER && row.remaining() == 1, "order must await power");
        OrderBook.run(m, 1);
        var stock = FormedStock.read(m.data(), "mill", 12, h.getLevel().registryAccess());
        h.assertTrue(stock.total() == 2 && stock.made() == 0, "unpowered order debited stock");
        int before = actor.getInventory().countItem(Items.OAK_LOG);
        h.assertTrue(mill.act(m, actor, MachinePanels.TAKE, MachinePanels.IN, 0), "withdraw deck");
        h.assertTrue(actor.getInventory().countItem(Items.OAK_LOG) == before + 2, "withdrawal did not return logs");
        var power = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                h.absolutePos(c.offset(0, 0, -1)), Direction.NORTH);
        h.assertTrue(power != null && power.receiveEnergy(400, false) == 400, "power feed");
        h.assertTrue(desk.recipe().orders().find(key).orElseThrow().status() == Status.INPUT, "withdrawn order must lack input");
        OrderBook.run(m, 1);
        stock = FormedStock.read(m.data(), "mill", 12, h.getLevel().registryAccess());
        row = desk.recipe().orders().find(key).orElseThrow();
        h.assertTrue(stock.total() == 0 && stock.made() == 0 && row.remaining() == 1
                && power.getEnergyStored() == 400, "withdrawn order spent stock or charge");
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG));
        h.assertTrue(mill.act(m, actor, MachinePanels.PUT, MachinePanels.IN, 0), "reload deck");
        h.assertTrue(desk.recipe().orders().find(key).orElseThrow().status() == Status.READY, "reloaded order not ready");
        OrderBook.run(m, 1);
        stock = FormedStock.read(m.data(), "mill", 12, h.getLevel().registryAccess());
        h.assertTrue(stock.total() == 0 && stock.onTable(new ItemStack(Items.OAK_PLANKS)) == 6
                && power.getEnergyStored() == 0 && desk.recipe().orders().find(key).isEmpty(), "paid retry");
        FormGameTest.clear(h, f);
        h.succeed();
    }
}
