package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.lumber.LumberMill;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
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
public final class FitRestore35GameTest {
    private FitRestore35GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fit_restore35")
    public static void lumberStockAndOrderSurviveReload(GameTestHelper h) {
        var f = FormGameTest.build(h, LumberMill.ID, FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (int x : new int[]{-2, -1, 1, 2}) h.setBlock(c.offset(x, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "mill formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var registry = h.getLevel().registryAccess();
        h.assertTrue(FrameSocket.mount(m, h.absolutePos(c.offset(-2, 0, 1)), Direction.SOUTH,
                FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.BRONZE)), "panel fitting");
        var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "FitRestore35"));
        actor.getAbilities().mayBuild = true;
        var mill = (LumberMill) FormBehaviours.of(LumberMill.ID).orElseThrow();
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG, 2));
        h.assertTrue(mill.act(m, actor, MachinePanels.PUT, MachinePanels.IN, 0), "load deck");
        var desk = new FormedHost(m);
        h.assertTrue(OrderBook.edit(m, actor, "add:0:0", desk.recipe().orders().revision()), "add order");
        MachineSettings.set(m, MachineSettings.RUN, 0);
        var key = desk.recipe().orders().rows().getFirst().orderKey();
        var owner = m.controllerPos();
        h.assertTrue(FormedStock.read(m.data(), "mill", 12, registry).total() == 2, "initial stock");
        var saved = m.saveWithId(registry);
        m.loadWithComponents(saved, registry);
        var row = new FormedHost(m).recipe().orders().find(key).orElseThrow();
        h.assertTrue(m.definition().equals(LumberMill.ID) && m.controllerPos().equals(owner)
                && row.orderKey().equals(key) && row.remaining() == 1, "reload changed owner or order");
        var stock = FormedStock.read(m.data(), "mill", 12, registry);
        h.assertTrue(stock.total() == 2 && stock.made() == 0, "reload changed stock");
        var power = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                h.absolutePos(c.offset(0, 0, -1)), Direction.NORTH);
        h.assertTrue(power != null && power.receiveEnergy(400, false) == 400, "power feed");
        OrderBook.run(m, 1);
        stock = FormedStock.read(m.data(), "mill", 12, registry);
        h.assertTrue(stock.total() == 1 && stock.onTable(new ItemStack(Items.OAK_PLANKS)) == 6
                && power.getEnergyStored() == 0 && new FormedHost(m).recipe().orders().find(key).isEmpty(),
                "reloaded order did not complete exactly once");
        saved = m.saveWithId(registry);
        m.loadWithComponents(saved, registry);
        power = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                h.absolutePos(c.offset(0, 0, -1)), Direction.NORTH);
        h.assertTrue(power != null && power.receiveEnergy(400, false) == 400, "retry power feed");
        OrderBook.run(m, 1);
        stock = FormedStock.read(m.data(), "mill", 12, registry);
        h.assertTrue(power.getEnergyStored() == 400 && m.definition().equals(LumberMill.ID) && m.controllerPos().equals(owner)
                && stock.total() == 1 && stock.onTable(new ItemStack(Items.OAK_PLANKS)) == 6
                && new FormedHost(m).recipe().orders().find(key).isEmpty(), "reload duplicated completed work");
        FormGameTest.clear(h, f);
        h.succeed();
    }
}
