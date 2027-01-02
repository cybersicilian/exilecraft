package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted36GameTest {
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fitted36", timeoutTicks = 100)
    public static void savedToolAndEmptyQueuedRack(GameTestHelper h) {
        var level = h.getLevel();
        var f = FormGameTest.build(h, ResourceLocation.parse("exile_core:machine_shop"), FormGameTest.hammer());
        h.assertTrue(!f.hammer().isEmpty(), "forming hammer required");
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        h.setBlock(c.offset(-1, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "shop formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var actor = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Fitted36"));
        actor.getAbilities().mayBuild = true;
        h.assertTrue(FrameSocket.mount(m, h.absolutePos(c.offset(-1, 0, 1)), Direction.SOUTH,
                FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.STEEL)), "paid panel mount");
        var behaviour = FormBehaviours.of(m.definition()).orElseThrow();
        var lathe = h.absolutePos(c);
        var hit = new BlockHitResult(Vec3.atCenterOf(lathe), Direction.UP, lathe, false);
        var axe = new ItemStack(Items.IRON_AXE);
        behaviour.use(m, "lathe", actor, InteractionHand.MAIN_HAND, axe, hit);
        h.assertTrue(axe.isEmpty(), "first tool was not paid");
        var pick = new ItemStack(Items.IRON_PICKAXE);
        behaviour.use(m, "lathe", actor, InteractionHand.MAIN_HAND, pick, hit);
        h.assertTrue(pick.isEmpty() && actor.getInventory().contains(new ItemStack(Items.IRON_AXE)), "swap did not return first tool");
        var axe2 = new ItemStack(Items.IRON_AXE);
        behaviour.use(m, "lathe", actor, InteractionHand.MAIN_HAND, axe2, hit);
        h.assertTrue(axe2.isEmpty() && actor.getInventory().contains(new ItemStack(Items.IRON_PICKAXE)), "swap did not return second tool");
        var rack = h.absolutePos(c.offset(-1, 0, 0));
        var stockHit = new BlockHitResult(Vec3.atCenterOf(rack), Direction.UP, rack, false);
        var iron = new ItemStack(Items.IRON_INGOT, 2);
        behaviour.use(m, "rack", actor, InteractionHand.MAIN_HAND, iron, stockHit);
        h.assertTrue(iron.isEmpty(), "iron and pressing recipe required");
        var power = level.getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(c.offset(0, 0, -1)), Direction.NORTH);
        h.assertTrue(power != null && power.receiveEnergy(1200, false) == 1200, "power face must accept charge");
        MachineSettings.set(m, MachineSettings.RUN, 0);
        var view = new FormedHost(m).recipe().orders();
        h.assertTrue(view != null && OrderBook.edit(m, actor, "add:0:0", view.revision()), "queue order");
        view = new FormedHost(m).recipe().orders();
        h.assertTrue(view.rows().size() == 1 && view.rows().getFirst().status() == QueueView.Status.READY, "funded order must be ready");
        var reg = level.registryAccess();
        var saved = m.saveWithId(reg);
        m.loadWithComponents(saved, reg);
        h.assertTrue(ItemStack.parseOptional(reg, m.data().getCompound("shop_tool")).is(Items.IRON_AXE), "reload lost tool");
        view = new FormedHost(m).recipe().orders();
        h.assertTrue(view.rows().size() == 1 && view.rows().getFirst().status() == QueueView.Status.READY, "reload lost ready order");
        var stock = FormedStock.read(m.data(), "shop", 12, reg).mixed(true);
        h.assertTrue(stock.clearBed().stream().mapToInt(ItemStack::getCount).sum() == 2, "remove loaded rack input");
        stock.write(m.data(), "shop", reg);
        int charge = m.data().getInt("charge");
        int left = view.rows().getFirst().remaining();
        OrderBook.run(m, 1);
        view = new FormedHost(m).recipe().orders();
        stock = FormedStock.read(m.data(), "shop", 12, reg).mixed(true);
        h.assertTrue(view.rows().size() == 1 && view.rows().getFirst().status() == QueueView.Status.INPUT
                && view.rows().getFirst().remaining() == left && stock.count() == 0 && stock.made() == 0
                && m.data().getInt("charge") == charge, "empty rack caused a ghost debit or output");
        var replacement = new ItemStack(Items.IRON_INGOT, 2);
        behaviour.use(m, "rack", actor, InteractionHand.MAIN_HAND, replacement, stockHit);
        h.assertTrue(replacement.isEmpty(), "restore input");
        OrderBook.run(m, 1);
        stock = FormedStock.read(m.data(), "shop", 12, reg).mixed(true);
        h.assertTrue(new FormedHost(m).recipe().orders().rows().isEmpty() && stock.count() == 1
                && stock.made() > 0 && m.data().getInt("charge") < charge, "restored order did not do paid work");
        FormGameTest.clear(h, f);
        h.succeed();
    }
}
