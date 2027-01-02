package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OrderReturnCycleGameTest {
    @GameTest(template = "empty", batch = "exile_machine_frame")
    public static void paidReceiptFollowsOrder(GameTestHelper h) {
        var f = FormGameTest.build(h, ResourceLocation.parse("exile_core:lumber_factory"), FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (int x : new int[]{-2, -1, 1, 2}) h.setBlock(c.offset(x, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "mill failed to form");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var registries = h.getLevel().registryAccess();
        var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "OrderKeyTester"));
        actor.getAbilities().mayBuild = true;
        var at = h.absolutePos(c.offset(-2, 0, 1));
        h.assertTrue(FrameSocket.mount(m, at, Direction.SOUTH, FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.BRONZE)), "panel");
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG));
        class Desk {
            void edit(String command) {
                int rev = new FormedHost(m).recipe().orders().revision();
                h.assertTrue(OrderBook.edit(m, actor, command, rev), command);
            }
            net.minecraft.nbt.ListTag orders() { return m.data().getCompound("production_orders").getList("orders", Tag.TAG_COMPOUND); }
            UUID key(int i) { return orders().getCompound(i).getUUID("order_key"); }
            com.cybersicilian.exile_core.multiblock.panel.QueueView view() {
                return new FormedHost(m).recipe().orders();
            }
            void open() { view(); }
        }
        var desk = new Desk();
        desk.edit("add:0:0");
        desk.edit("add:0:1");
        UUID a = desk.key(0), b = desk.key(1);
        h.assertTrue(!a.equals(b), "new entries share identity");
        var before = desk.view();
        desk.edit("up:0:1");
        h.assertTrue(before.find(a).orElseThrow().position() == 0 && desk.view().find(a).orElseThrow().position() == 1,
                "snapshot lost queued identity on reorder");
        h.assertTrue(!OrderBook.edit(m, actor, "remove:0:0", before.revision()), "stale selection accepted");
        h.assertTrue(desk.key(0).equals(b) && desk.key(1).equals(a), "reorder changed identity");
        MachineSettings.set(m, MachineSettings.RUN, 0);
        OrderBook.run(m, 1);
        h.assertTrue(!m.data().getCompound("production_orders").contains("dispatch_receipts"), "blocked dispatch created receipt");
        var deck = FormedStock.read(m.data(), "mill", 12, registries).mixed(true);
        h.assertTrue(deck.load(new ItemStack(Items.OAK_LOG, 2), 3) == 2, "stock load");
        deck.write(m.data(), "mill", registries);
        m.data().putInt("charge", 16000);
        MachineSettings.set(m, MachineSettings.RUN, 0);
        OrderBook.run(m, 1);
        h.assertTrue(FormedStock.read(m.data(), "mill", 12, registries).total() == 1, "first order did not debit one log");
        var receipts = m.data().getCompound("production_orders").getList("dispatch_receipts", Tag.TAG_COMPOUND);
        h.assertTrue(receipts.size() == 1 && receipts.getCompound(0).getUUID("order_key").equals(b)
                && receipts.getCompound(0).getLong("units") > 0, "receipt missed reordered completed order");
        h.assertTrue(desk.view().find(b).isEmpty() && desk.view().find(a).isPresent(), "completion redirected identity");
        var broadcast = m.getUpdateTag(registries).getCompound("data").getCompound("production_orders");
        h.assertTrue(!broadcast.contains("dispatch_receipts"), "tracking update leaked receipt");
        h.assertTrue(m.data().getCompound("production_orders").contains("dispatch_receipts"), "tracking update altered source");
        var saved = m.saveWithId(registries);
        m.loadWithComponents(saved, registries);
        receipts = m.data().getCompound("production_orders").getList("dispatch_receipts", Tag.TAG_COMPOUND);
        h.assertTrue(receipts.size() == 1 && receipts.getCompound(0).getUUID("order_key").equals(b), "receipt lost on reload");
        h.assertTrue(FormedStock.read(m.data(), "mill", 12, registries).total() == 1, "reload changed remaining stock");
        desk.edit("mode:0:0");
        UUID repeat = desk.key(0);
        OrderBook.run(m, 1);
        h.assertTrue(FormedStock.read(m.data(), "mill", 12, registries).total() == 0, "retry did not debit remaining log");
        receipts = m.data().getCompound("production_orders").getList("dispatch_receipts", Tag.TAG_COMPOUND);
        h.assertTrue(receipts.size() == 1 && receipts.getCompound(0).getUUID("order_key").equals(repeat), "repeat receipt");
        h.assertTrue(desk.view().find(repeat).isPresent(), "repeat identity lost");
        FormGameTest.clear(h, f);
        h.succeed();
    }
}
