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
public final class OrderKeyGameTest {
    /** Install the real paid desk in producer fixtures without opening the production mounting API. */
    public static boolean fitPanel(FormedMasterBlockEntity m, net.minecraft.core.BlockPos at, Direction side, PanelGrade grade) {
        return FrameSocket.mount(m, at, side, FacadeItem.stack(FrameSocket.Role.PANEL, grade));
    }

    @GameTest(template = "empty", batch = "exile_machine_frame")
    public static void stableOrderKeys(GameTestHelper h) {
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
        desk.edit("amount:0:0");
        UUID replacement = desk.key(0);
        h.assertTrue(!replacement.equals(b) && desk.key(1).equals(a), "replacement did not retire identity");
        h.assertTrue(desk.view().find(b).isEmpty(), "replaced order resolved");
        desk.orders().getCompound(0).putUUID("order_key", a);
        var repaired = desk.view();
        h.assertTrue(repaired.find(a).isEmpty() && !desk.key(0).equals(desk.key(1)), "ambiguous key retained");
        a = desk.key(1);
        desk.edit("remove:0:0");
        h.assertTrue(desk.orders().size() == 1 && desk.key(0).equals(a), "remove did not retire identity");
        desk.orders().getCompound(0).remove("order_key");
        desk.open();
        UUID legacy = desk.key(0);
        desk.open();
        h.assertTrue(desk.key(0).equals(legacy), "legacy identity changed on second open");
        var saved = m.saveWithId(registries);
        m.loadWithComponents(saved, registries);
        desk.open();
        h.assertTrue(desk.key(0).equals(legacy), "legacy identity changed on reload");
        h.assertTrue(desk.view().find(legacy).isPresent(), "migrated order missing from authorized snapshot");
        desk.edit("mode:0:0");
        UUID repeat = desk.key(0);
        h.assertTrue(!repeat.equals(legacy), "mode replacement retained identity");
        var deck = FormedStock.read(m.data(), "mill", 12, registries).mixed(true);
        h.assertTrue(deck.load(new ItemStack(Items.OAK_LOG, 2), 3) == 2, "stock load");
        deck.write(m.data(), "mill", registries);
        m.data().putInt("charge", 16000);
        MachineSettings.set(m, MachineSettings.RUN, 0);
        OrderBook.run(m);
        h.assertTrue(desk.orders().size() == 1 && desk.key(0).equals(repeat), "repeat changed identity");
        saved = m.saveWithId(registries);
        m.loadWithComponents(saved, registries);
        h.assertTrue(desk.key(0).equals(repeat), "repeat identity changed on reload");
        desk.edit("mode-:0:0");
        UUID make = desk.key(0);
        OrderBook.run(m);
        h.assertTrue(desk.orders().isEmpty(), "completed make retained identity " + make);
        h.assertTrue(desk.view().find(make).isEmpty(), "completed order redirected");
        FormGameTest.clear(h, f);
        h.succeed();
    }
}
