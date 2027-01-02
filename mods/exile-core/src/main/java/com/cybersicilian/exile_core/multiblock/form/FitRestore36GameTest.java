package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore36GameTest {
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fitrestore36", timeoutTicks = 100)
    public static void shopOutstandingOrderSurvivesOwnerReload(GameTestHelper h) {
        var level = h.getLevel();
        var id = ResourceLocation.parse("exile_core:machine_shop");
        var f = FormGameTest.build(h, id, FormGameTest.hammer());
        try {
            var c = f.controller();
            var at = h.absolutePos(c);
            var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
            h.setBlock(c.offset(-1, 0, 1), frame);
            h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "shop formation");
            var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
            var actor = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FitRestore36"));
            actor.getAbilities().mayBuild = true;
            h.assertTrue(FrameSocket.mount(m, h.absolutePos(c.offset(-1, 0, 1)), Direction.SOUTH,
                    FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.STEEL)), "paid panel mount");
            var behaviour = FormBehaviours.of(m.definition()).orElseThrow();
            var tool = new ItemStack(Items.IRON_AXE);
            behaviour.use(m, "lathe", actor, InteractionHand.MAIN_HAND, tool,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            h.assertTrue(tool.isEmpty(), "paid plate tool");
            var rack = h.absolutePos(c.offset(-1, 0, 0));
            var iron = new ItemStack(Items.IRON_INGOT, 2);
            behaviour.use(m, "rack", actor, InteractionHand.MAIN_HAND, iron,
                    new BlockHitResult(Vec3.atCenterOf(rack), Direction.UP, rack, false));
            h.assertTrue(iron.isEmpty(), "stock and pressing recipe required");
            var power = level.getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(c.offset(0, 0, -1)), Direction.NORTH);
            h.assertTrue(power != null && power.receiveEnergy(1200, false) == 1200, "charge shop");
            var view = new FormedHost(m).recipe().orders();
            h.assertTrue(view != null && OrderBook.edit(m, actor, "add:0:0", view.revision()), "queue order");
            view = new FormedHost(m).recipe().orders();
            h.assertTrue(view.rows().size() == 1 && view.rows().getFirst().status() == QueueView.Status.READY, "ready order");
            var row = view.rows().getFirst();
            var reg = level.registryAccess();
            var before = FormedStock.read(m.data(), "shop", 12, reg).mixed(true);
            int count = before.count(), made = before.made(), charge = m.data().getInt("charge");
            var saved = m.saveWithFullMetadata(reg);
            var loaded = BlockEntity.loadStatic(at, level.getBlockState(at), saved, reg);
            h.assertTrue(loaded instanceof FormedMasterBlockEntity && loaded != m, "fresh owner deserialization");
            level.removeBlockEntity(at);
            level.setBlockEntity(loaded);
            var restored = (FormedMasterBlockEntity) level.getBlockEntity(at);
            var after = new FormedHost(restored).recipe().orders();
            var stock = FormedStock.read(restored.data(), "shop", 12, reg).mixed(true);
            h.assertTrue(restored == loaded && restored.getBlockPos().equals(at) && restored.definition().equals(id)
                    && after.rows().size() == 1 && after.rows().getFirst().orderKey().equals(row.orderKey())
                    && after.rows().getFirst().remaining() == row.remaining()
                    && after.rows().getFirst().status() == QueueView.Status.READY
                    && ItemStack.parseOptional(reg, restored.data().getCompound("shop_tool")).is(Items.IRON_AXE)
                    && stock.count() == count && stock.made() == made && restored.data().getInt("charge") == charge,
                    "owner, order or paid quantities changed on reload");
            OrderBook.run(restored, 1);
            stock = FormedStock.read(restored.data(), "shop", 12, reg).mixed(true);
            int doneCount = stock.count(), doneMade = stock.made(), doneCharge = restored.data().getInt("charge");
            h.assertTrue(new FormedHost(restored).recipe().orders().rows().isEmpty()
                    && doneCount < count && doneMade > made && doneCharge < charge, "restored order did not complete");
            OrderBook.run(restored, 1);
            stock = FormedStock.read(restored.data(), "shop", 12, reg).mixed(true);
            h.assertTrue(new FormedHost(restored).recipe().orders().rows().isEmpty()
                    && stock.count() == doneCount && stock.made() == doneMade
                    && restored.data().getInt("charge") == doneCharge, "completed order paid twice");
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }
}
