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
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OrderBookGameTest {
    @GameTest(template = "empty", batch = "exile_machine_frame")
    public static void mixedDeckAndIndependentOrders(GameTestHelper h) {
        var f = FormGameTest.build(h, ResourceLocation.parse("exile_core:lumber_factory"), FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (int x : new int[]{-2, -1, 1, 2}) h.setBlock(c.offset(x, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "mill failed to form");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var at = h.absolutePos(c.offset(-2, 0, 1));
        var registries = h.getLevel().registryAccess();
        var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "QueueTester"));
        actor.getAbilities().mayBuild = true;
        class Desk {
            void fit(PanelGrade grade) {
                h.assertTrue(FrameSocket.mount(m, at, Direction.SOUTH, FacadeItem.stack(FrameSocket.Role.PANEL, grade)),
                        "failed to install " + grade);
            }
            QueueView view() { return new FormedHost(m).recipe().orders(); }
            boolean edit(String command) { return OrderBook.edit(m, actor, command, view().revision()); }
            FormedStock deck() { return FormedStock.read(m.data(), "mill", 12, registries).mixed(true); }
        }
        var desk = new Desk();
        desk.fit(PanelGrade.PRIMITIVE);
        h.assertTrue(desk.view() == null, "primitive orders");
        desk.fit(PanelGrade.BRASS);
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG));
        int stale = desk.view().revision();
        h.assertTrue(desk.edit("add:0:0") && !OrderBook.edit(m, actor, "remove:0:0", stale), "stale edit");
        h.assertTrue(!desk.edit("mode:0:0") && !desk.edit("add:0:0") && !desk.edit("add:1:0"), "brass limit");
        desk.fit(PanelGrade.BRONZE);
        h.assertTrue(desk.edit("add:0:1") && desk.edit("up:0:1") && !desk.edit("add:1:0"), "bronze sequence");
        desk.fit(PanelGrade.STEEL);
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPRUCE_LOG));
        h.assertTrue(desk.edit("add:1:0") && desk.edit("plan:1:0") && !desk.edit("priority:1:0")
                && !desk.edit("gate:1:0") && !desk.edit("add:2:0"), "steel limits");
        var deck = desk.deck();
        h.assertTrue(deck.load(new ItemStack(Items.BIRCH_LOG, 2), 3) == 2
                && deck.load(new ItemStack(Items.SPRUCE_LOG, 2), 3) == 1, "shared capacity");
        deck.write(m.data(), "mill", registries);
        m.data().putInt("charge", 16000);
        OrderBook.run(m);
        h.assertTrue(desk.view().active() == 1 && desk.view().rows().getLast().status() == QueueView.Status.CHAMBER
                && desk.deck().total() == 3, "frames granted a chamber");
        var chamber = c.offset(1, 0, 2);
        h.setBlock(chamber, BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:brass_processing_upgrade")).orElseThrow());
        MachineSettings.set(m, MachineSettings.RUN, 1);
        OrderBook.run(m);
        h.assertTrue(desk.view().active() == 2 && desk.deck().total() == 3 && m.data().getInt("charge") == 16000, "hold or preview paid");
        MachineSettings.set(m, MachineSettings.RUN, 0);
        h.assertTrue(!m.data().contains(ProcessWork.JOB), "preview or hold published material");
        h.assertTrue(OrderBook.nextStockSlot(m) == 1, "the idle birch stack hid the selected spruce");
        var save = m.saveWithId(registries);
        m.loadWithComponents(save, registries);
        h.assertTrue(desk.view().rows().size() == 3 && desk.view().rows().getLast().filter().is(Items.SPRUCE_LOG),
                "lost order or filter on reload");
        OrderBook.run(m);
        h.assertTrue(desk.deck().total() == 2 && desk.deck().kind().is(Items.BIRCH_LOG) && desk.deck().made() > 0
                && m.data().getInt("charge") < 16000 && desk.view().rows().size() == 2
                && desk.view().rows().getFirst().status() == QueueView.Status.INPUT, "missing oak stalled spruce");
        var paid = ProcessWork.Job.read(m.data(), registries);
        h.assertTrue(paid.inputs().size() == 1 && paid.inputs().getFirst().sample().is(Items.SPRUCE_LOG)
                && paid.inputs().getFirst().units() == 1 && !paid.outputs().isEmpty(), "wrong paid material");
        var spruce = PaidLanes.read(m.data(), paid);
        h.assertTrue(spruce.size() == 1 && spruce.getFirst().lane() == 1 && spruce.getFirst().plan() == 1
                && spruce.getFirst().input().sample().is(Items.SPRUCE_LOG) && spruce.getFirst().units() == 1
                && spruce.getFirst().reagent().isEmpty() && spruce.getFirst().fe() == 16000 - m.data().getInt("charge"),
                "idle lane borrowed the paid spruce pass");
        desk.fit(PanelGrade.COBALT);
        h.assertTrue(desk.view().lanes() == 4 && desk.edit("priority:0:0") && !desk.edit("gate:0:0"), "cobalt limits");
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BIRCH_LOG));
        h.assertTrue(desk.edit("filter:0:0") && desk.edit("mode-:0:0") && desk.edit("filter:0:1"), "maintain setup");
        OrderBook.run(m);
        h.assertTrue(desk.deck().total() == 1 && desk.view().rows().getFirst().status() == QueueView.Status.STOCKED,
                "maintain did not stop at its target");
        OrderBook.run(m);
        h.assertTrue(desk.deck().total() == 0 && desk.view().rows().size() == 1, "stocked order blocked next order");
        desk.fit(PanelGrade.DURATIUM);
        h.assertTrue(desk.view().lanes() == 8 && desk.edit("gate:0:0") && desk.edit("assist:0:0"), "duratium controls");
        desk.fit(PanelGrade.PRIMITIVE);
        h.assertTrue(desk.view().lanes() == 0 && !desk.edit("add:0:0") && desk.edit("toggle:0:0")
                && !OrderBook.enabled(m), "parked orders trapped the machine");
        desk.fit(PanelGrade.DURATIUM);
        h.assertTrue(desk.edit("toggle:0:0") && desk.edit("remove:0:0"), "lost parked order");
        deck = desk.deck();
        deck.load(new ItemStack(Items.OAK_LOG), 3);
        deck.write(m.data(), "mill", registries);
        OrderBook.run(m);
        h.assertTrue(OrderBook.enabled(m) && desk.deck().total() == 1 && desk.view().rows().isEmpty(), "empty list ran manual");
        actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG));
        h.assertTrue(desk.edit("add:0:0") && desk.edit("gate:0:0") && desk.edit("add:1:0"), "signal setup");
        OrderBook.run(m);
        h.assertTrue(desk.deck().total() == 0 && desk.view().rows().size() == 1
                && desk.view().rows().getFirst().status() == QueueView.Status.SIGNAL, "idle gate took stock");
        deck = desk.deck();
        deck.load(new ItemStack(Items.OAK_LOG, 3), 3);
        deck.write(m.data(), "mill", registries);
        h.assertTrue(desk.edit("gate-:0:0") && desk.edit("mode:0:0"), "repeat setup");
        OrderBook.run(m);
        h.assertTrue(desk.deck().total() == 1, "auto assign exceeded or missed the idle chamber");
        var paired = ProcessWork.Job.read(m.data(), registries);
        h.assertTrue(paired.inputs().size() == 1 && paired.inputs().getFirst().sample().is(Items.OAK_LOG)
                && paired.inputs().getFirst().units() == 2, "one paid lane overwrote another");
        var assisted = PaidLanes.read(m.data(), paired);
        h.assertTrue(assisted.size() == 2 && assisted.stream().allMatch(lane -> lane.lane() == 0
                && lane.units() == 1 && lane.input().units() == 1 && !lane.outputs().isEmpty()),
                "assisted passes must preserve the actual lane and separate logs");
        var copy = m.data().copy();
        var job = copy.getCompound(ProcessWork.JOB);
        var sent = new int[paired.outputs().size()];
        sent[0] = assisted.getFirst().outputs().getFirst().units();
        job.putIntArray("shipped", sent);
        var first = paired.outputs().getFirst().sample();
        var rest = PaidLanes.read(copy, ProcessWork.Job.read(copy, registries));
        h.assertTrue(rest.size() == 2 && rest.getFirst().unshipped().stream().noneMatch(g -> g.matches(first))
                && rest.getLast().unshipped().stream().anyMatch(g -> g.matches(first) && g.units() == sent[0]),
                "already shipped material appeared twice");
        var words = job.getIntArray("paid_lanes").clone();
        words[0] = -1;
        job.putIntArray("paid_lanes", words);
        h.assertTrue(PaidLanes.read(copy, ProcessWork.Job.read(copy, registries)).isEmpty(), "bad lane accepted");
        job.remove("paid_lanes");
        h.assertTrue(PaidLanes.read(copy, ProcessWork.Job.read(copy, registries)).isEmpty(),
                "old aggregate invented a lane");
        h.setBlock(chamber, net.minecraft.world.level.block.Blocks.AIR);
        h.assertTrue(desk.view().active() == 1, "removed chamber still available");
        FormGameTest.clear(h, f);
        h.succeed();
    }
}
