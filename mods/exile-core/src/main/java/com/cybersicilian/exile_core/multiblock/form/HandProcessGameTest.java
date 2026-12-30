package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the real strike, part dispatch, inventory, effects and recovery on a survival player. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HandProcessGameTest {
    private HandProcessGameTest() {}

    @GameTest(template = "empty", batch = "hand_process", timeoutTicks = 200)
    public static void aStrokePaysOnce(GameTestHelper h) {
        var level = h.getLevel();
        var player = MockPlayers.join(h, "frame_hand");
        try {
            player.getInventory().selected = 8;
            var goal = player.server.getAdvancements().get(ResourceLocation.parse("exile_core:landfall/frame_gravel_riddle"));
            if (goal == null) throw new AssertionError("missing Gravel Riddle goal");
            var credit = player.getAdvancements().getOrStartProgress(goal).getCriterion("c0");
            if (credit == null) throw new AssertionError("missing work criterion");
            int checked = 0, unavailable = 0;
            for (var id : FormTable.INSTANCE.all().keySet()) {
                if (!(FormBehaviours.of(id).orElse(null) instanceof HandProcess job)) continue;
                // Core-only runs lack some suppliers. A typo in a loaded mod must still fail.
                var definition = com.cybersicilian.exile_core.multiblock.MultiblockTable.INSTANCE.get(id).orElseThrow();
                if (definition.pattern().keys().values().stream().filter(options -> !options.isEmpty())
                        .map(List::getFirst)
                        .filter(m -> m.kind() == com.cybersicilian.exile.rules.multiblock.BlockMatcher.Kind.EXACT)
                        .map(m -> ResourceLocation.parse(m.value()).getNamespace())
                        .anyMatch(ns -> !ns.equals("minecraft") && !net.neoforged.fml.ModList.get().isLoaded(ns))) {
                    unavailable++;
                    continue;
                }
                var frame = FormGameTest.build(h, id, FormGameTest.hammer());
                try {
                    var at = h.absolutePos(frame.controller());
                    var outcome = frame.hammer().isEmpty() ? FormService.strike(level, at, player, spec -> true)
                            : FormService.strike(level, at, player, frame.hammer());
                    h.assertTrue(outcome == FormService.Outcome.FORMED, id + " must form");
                    var master = (FormedMasterBlockEntity) level.getBlockEntity(at);
                    h.assertTrue(master != null && id.equals(master.definition()), id + " claimed by another frame");
                    var stroke = h.absolutePos(frame.struck());
                    var wrong = new ItemStack(Items.STICK);
                    FormGameTest.useOn(level, stroke, player, wrong);
                    h.assertTrue(wrong.getCount() == 1, id + " consumed the wrong material");
                    var pay = new ItemStack(job.input(), job.cost() * 2);
                    MachineSettings.set(master, MachineSettings.RUN, 1);
                    FormGameTest.useOn(level, stroke, player, pay);
                    h.assertTrue(pay.getCount() == job.cost() * 2, id + " consumed on hold");
                    MachineSettings.set(master, MachineSettings.RUN, 0);
                    if (master.originals().size() > 128) {
                        var client = new FormedMasterBlockEntity(at, master.getBlockState());
                        client.loadAdditional(master.getUpdateTag(level.registryAccess()), level.registryAccess());
                        h.assertTrue(client.originals().equals(master.originals()), id + " incomplete client frame");
                        var gap = master.layout().interior().stream().filter(c -> c.key() == 'X').findFirst().orElseThrow();
                        var pos = at.offset(gap.dx(), gap.dy(), gap.dz());
                        level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                        try {
                            FormGameTest.useOn(level, stroke, player, pay);
                            h.assertTrue(pay.getCount() == job.cost() * 2, id + " charged with a blocked stroke");
                        } finally {
                            level.removeBlock(pos, false);
                        }
                    }
                    boolean riddle = id.getPath().equals("gravel_riddle");
                    var panel = new FormedHost(master);
                    h.assertTrue(panel.settings().contains(MachineSettings.FEED)
                            && panel.settings().contains(MachineSettings.EJECT) == (job.result() instanceof HandProcess.Product),
                            id + " incorrect automation switches");
                    automate(h, job, master);
                    if (riddle) h.assertFalse(credit.isDone(), "forming, refusing or automating awarded work credit");
                    int before = job.result() instanceof HandProcess.Product p ? player.getInventory().countItem(p.item()) : 0;
                    if (riddle) {
                        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(at.above()));
                        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pay);
                        MachineSettings.set(master, MachineSettings.RUN, 1);
                        h.assertFalse(panel.act(player, MachinePanels.CRANK, MachinePanels.IN, 0), "cranked on hold");
                        MachineSettings.set(master, MachineSettings.RUN, 0);
                        h.assertTrue(panel.act(player, MachinePanels.CRANK, MachinePanels.IN, 0), "crank refused payment");
                        h.assertFalse(panel.act(player, MachinePanels.CRANK, MachinePanels.IN, 0), "cranked during recovery");
                    } else FormGameTest.useOn(level, stroke, player, pay);
                    h.assertTrue(pay.getCount() == job.cost(), id + " incorrect charge");
                    if (riddle) h.assertTrue(credit.isDone(), "real work failed to award the action");
                    FormGameTest.useOn(level, stroke, player, pay);
                    h.assertTrue(pay.getCount() == job.cost(), id + " doubled during recovery");
                    if (job.result() instanceof HandProcess.Product p)
                        h.assertTrue(player.getInventory().countItem(p.item()) == before + p.count(), id + " wrong yield");
                    if (job.result() instanceof HandProcess.Treatment t)
                        h.assertTrue(player.removeEffect(t.effect()), id + " missing effect");
                    checked++;
                } finally {
                    FormGameTest.clear(h, frame);
                }
            }
            // Two Works use Frontier inputs. The other eighteen processes load in Core alone.
            int expected = net.neoforged.fml.ModList.get().isLoaded("exile_frontier") ? 20 : 18;
            for (String family : java.util.List.of("storm_ground", "prism_veil", "starfire_temper", "escapement_mill")) {
                var compact = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, family);
                h.assertTrue(com.cybersicilian.exile_core.multiblock.MultiblockTable.INSTANCE.get(compact).isEmpty()
                        && FormTable.INSTANCE.get(compact).isEmpty(), "unexpected compact plan " + family);
            }
            h.assertTrue(checked > 0 && checked + unavailable >= expected, "missing hand processes, tested " + checked);
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    private static void automate(GameTestHelper h, HandProcess job, FormedMasterBlockEntity m) {
        var level = h.getLevel();
        var stock = job.ports(m);
        var at = m.worldPos(m.layout().cellsOf(stock.inlet()).getFirst());
        var inlet = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.UP);
        var payment = new ItemStack(job.input(), job.cost());
        var id = m.definition();
        h.assertTrue(inlet != null && inlet.insertItem(0, payment, true).isEmpty()
                && inlet.getStackInSlot(0).isEmpty(), id + " simulated charge");
        if (job.cost() > 1) {
            inlet.insertItem(0, payment.copyWithCount(job.cost() - 1), false);
            job.work(m, level);
            h.assertTrue(inlet.getStackInSlot(0).getCount() == job.cost() - 1, id + " spent partial charge");
        }
        h.assertTrue(inlet.insertItem(0, payment.copyWithCount(1), false).isEmpty()
                && inlet.extractItem(0, 1, false).isEmpty(), id + " inlet routing");
        MachineSettings.set(m, MachineSettings.RUN, 1);
        job.work(m, level);
        MachineSettings.set(m, MachineSettings.RUN, 0);
        MachineSettings.set(m, MachineSettings.REDSTONE, MachineSettings.powered(m) ? 2 : 1);
        job.work(m, level);
        MachineSettings.set(m, MachineSettings.REDSTONE, 0);
        h.assertTrue(inlet.getStackInSlot(0).getCount() == job.cost(), id + " worked through stop");
        if (job.result() instanceof HandProcess.Product product) {
            var where = m.worldPos(m.layout().cellsOf(stock.outlet()).getFirst());
            var out = level.getCapability(Capabilities.ItemHandler.BLOCK, where, Direction.DOWN);
            h.assertTrue(out != null && !out.insertItem(0, payment, false).isEmpty(), id + " missing or writable output");
            var full = stock.read().get();
            full.lay(new ItemStack(Items.STICK, 64));
            stock.save().accept(full);
            job.work(m, level);
            h.assertTrue(out.extractItem(0, 64, false).is(Items.STICK)
                    && inlet.getStackInSlot(0).getCount() == job.cost(), id + " paid into full output");
            if (!m.layout().requiredAir().isEmpty()) {
                var gap = m.layout().requiredAir().getFirst();
                var pos = m.controllerPos().offset(gap.dx(), gap.dy(), gap.dz());
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                try {
                    job.work(m, level);
                    h.assertTrue(inlet.getStackInSlot(0).getCount() == job.cost(), id + " stroke path blocked");
                } finally {
                    level.removeBlock(pos, false);
                }
            }
            job.work(m, level);
            var preview = out.extractItem(0, 64, true);
            h.assertTrue(inlet.getStackInSlot(0).isEmpty() && preview.is(product.item())
                    && preview.getCount() == product.count(), id + " wrong automated cost or yield");
            h.assertTrue(ItemStack.matches(preview, out.extractItem(0, 64, false))
                    && out.extractItem(0, 64, false).isEmpty(), id + " lost or duplicated product");
            inlet.insertItem(0, payment, false);
            job.work(m, level);
            h.assertTrue(inlet.getStackInSlot(0).getCount() == job.cost(), id + " skipped recovery");
            m.data().remove("stroke_ready");
        } else {
            job.work(m, level);
            h.assertTrue(inlet.getStackInSlot(0).getCount() == job.cost() && stock.outlet().isEmpty(),
                    id + " treated without a patient");
        }
        stock.save().accept(FormedStock.empty(stock.slots()));
    }
}
