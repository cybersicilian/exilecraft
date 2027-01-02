package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Exercises the actual selected route and the same detached ports used by funnels. */
final class HandFamilyChecks {
    private HandFamilyChecks() {}

    static void verify(GameTestHelper h, HandProcess machine, FormedMasterBlockEntity m, ServerPlayer player) {
        for (var row : machine.alternatives()) {
            var feed = new ItemStack(row.input(), row.cost());
            h.assertTrue(machine.select(feed) == row && machine.ports(m).accepts().test(feed), "wrong feed " + feed);
            if (row.result() instanceof HandProcess.Treatment effect) {
                h.assertTrue(effect.seconds() > 0 && row.result().products().isEmpty(), "treatment issued stock");
                continue;
            }
            process(h, machine, m, row, 100);
        }
        if (machine.screens().isEmpty()) return;
        var where = m.worldPos(m.layout().cellsOf("plate").getFirst());
        var hand = InteractionHand.MAIN_HAND;
        var old = player.getItemInHand(hand);
        var position = player.position();
        boolean shift = player.isShiftKeyDown();
        player.setPos(Vec3.atCenterOf(where.above()));
        try {
            for (var screen : machine.screens()) {
                player.setShiftKeyDown(false);
                var mesh = new ItemStack(screen.mesh(), screen.count());
                player.setItemInHand(hand, mesh);
                h.assertTrue(StrokeScreen.adjust(machine, m, "plate", player, mesh, where)
                        && player.getItemInHand(hand).isEmpty(), "wire not consumed");
                h.assertTrue(StrokeScreen.stored(m, StrokeScreen.INSERT).getCount() == screen.count(), "wire lost");
                for (var cut : screen.dry()) process(h, machine, m, cut, screen.percent());
                for (var cut : screen.wash()) {
                    var water = new ItemStack(Items.WATER_BUCKET);
                    player.setItemInHand(hand, water);
                    h.assertTrue(StrokeScreen.adjust(machine, m, "plate", player, water, where)
                            && StrokeScreen.stored(m, StrokeScreen.VESSEL).is(Items.WATER_BUCKET), "vessel not seated");
                    process(h, machine, m, cut, screen.percent());
                    h.assertTrue(StrokeScreen.stored(m, StrokeScreen.VESSEL).is(Items.BUCKET), "water paid twice");
                }
                player.setShiftKeyDown(true);
                if (!screen.wash().isEmpty()) retrieve(h, player, m, machine, Items.BUCKET, 1);
                retrieve(h, player, m, machine, screen.mesh(), screen.count());
                h.assertFalse(m.data().contains(StrokeScreen.INSERT) || m.data().contains(StrokeScreen.VESSEL),
                        "second refund possible");
            }
        } finally {
            player.setShiftKeyDown(shift);
            player.setItemInHand(hand, old);
            player.setPos(position);
        }
    }

    private static void retrieve(GameTestHelper h, ServerPlayer player, FormedMasterBlockEntity m, HandProcess machine,
                                 net.minecraft.world.item.Item type, int count) {
        var at = m.worldPos(m.layout().cellsOf("plate").getFirst());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.assertTrue(StrokeScreen.adjust(machine, m, "plate", player, player.getMainHandItem(), at)
                && player.getMainHandItem().is(type) && player.getMainHandItem().getCount() == count, "incorrect refund");
    }

    private static void process(GameTestHelper h, HandProcess machine, FormedMasterBlockEntity m,
                                HandProcess row, int percent) {
        var ports = machine.ports(m);
        var in = ports.face(ports.inlet());
        var out = ports.face(ports.outlet());
        var feed = new ItemStack(row.input(), row.cost());
        m.data().remove("stroke_ready");
        var selected = StrokeScreen.select(machine, m, feed);
        h.assertTrue(selected != null && selected.cost() == row.cost() && selected.rinse() == row.rinse()
                && selected.recovery() == (row.recovery() * percent + 99) / 100, "wrong speed or rinse " + feed);
        h.assertTrue(in.insertItem(0, feed, true).isEmpty() && in.getStackInSlot(0).isEmpty(), "simulation spent material");
        h.assertTrue(in.insertItem(0, feed, false).isEmpty(), "route refused " + feed);
        var expected = row.result().products();
        // Jam the last fraction. A clear main outlet cannot make a partial purchase legal.
        var held = expected.getLast();
        var trial = ports.read().get();
        trial.lay(held.copyWithCount(held.getMaxStackSize()));
        ports.save().accept(trial);
        machine.work(m, h.getLevel());
        h.assertTrue(ItemStack.matches(in.getStackInSlot(0), feed)
                && out.extractItem(0, 64, false).getCount() == held.getMaxStackSize(), "paid into jam " + feed);
        MachineSettings.set(m, MachineSettings.RUN, 1);
        machine.work(m, h.getLevel());
        MachineSettings.set(m, MachineSettings.RUN, 0);
        h.assertTrue(ItemStack.matches(in.getStackInSlot(0), feed)
                && (!row.rinse() || StrokeScreen.stored(m, StrokeScreen.VESSEL).is(Items.WATER_BUCKET)), "paid on hold");
        machine.work(m, h.getLevel());
        h.assertTrue(in.getStackInSlot(0).isEmpty() && machine.progress(m) < 1, "missed operation " + feed);
        var copy = ProcessWork.snapshot(m.data(), h.getLevel().getGameTime(), false);
        var restored = FormedStock.read(copy, "stroke_stock", StrokeCatch.SLOTS, h.getLevel().registryAccess());
        h.assertTrue(restored.table().size() == expected.size(), "save lost fraction");
        for (int i = expected.size() - 1; i >= 0; i--) {
            var item = expected.get(i);
            h.assertTrue(ItemStack.matches(item, restored.table().get(i)) && ItemStack.matches(item, out.extractItem(i, 64, true))
                    && ItemStack.matches(item, out.extractItem(i, 64, false)), "wrong product " + item);
        }
        h.assertTrue(ports.read().get().table().isEmpty(), "repeated delivery");
        m.data().remove("stroke_ready");
    }
}
