package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormSearch;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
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
            if (goal == null) throw new AssertionError("missing Sifter goal");
            var credit = player.getAdvancements().getOrStartProgress(goal).getCriterion("c0");
            if (credit == null) throw new AssertionError("missing work criterion");
            var assembly = player.server.getAdvancements().get(ResourceLocation.parse("exile_core:landfall/sifter_frame"));
            if (assembly == null) throw new AssertionError("missing Sifter assembly goal");
            var formed = player.getAdvancements().getOrStartProgress(assembly).getCriterion("c0");
            if (formed == null || formed.isDone()) throw new AssertionError("expected fresh assembly criterion");
            int checked = 0, unavailable = 0;
            for (var id : FormTable.INSTANCE.all().keySet()) {
                var installed = FormBehaviours.of(id).orElse(null);
                // Exercise the original hand action through the installed wrapper, with no frame.
                var job = installed instanceof GlazingLehr lehr ? lehr.unframed()
                        : installed instanceof HandProcess process ? process : null;
                if (job == null) continue;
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
                BlockPos channel = null;
                try {
                    var at = h.absolutePos(frame.controller());
                    if (net.minecraft.util.GsonHelper.getAsBoolean(definition.properties(), "strike_controller", false))
                        prepareFootprint(h, frame);
                    var outcome = frame.hammer().isEmpty() ? FormService.strike(level, at, player, spec -> true)
                            : FormService.strike(level, at, player, frame.hammer());
                    if (outcome != FormService.Outcome.FORMED)
                        h.fail(id + " must form, got " + outcome + " at " + at + ". " + explain(h, frame, definition.pattern()));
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
                    if (DressingFrames.BOX.equals(id)) {
                        for (Direction side : Direction.Plane.HORIZONTAL) {
                            if (level.isEmptyBlock(at.relative(side))) {
                                channel = at.relative(side);
                                break;
                            }
                        }
                        h.assertTrue(channel != null, "no open channel beside Rocker Box");
                    }
                    automate(h, job, master, channel);
                    if (riddle) {
                        h.assertTrue(formed.isDone(), "forming the Sifter did not record assembly");
                        sift(h, job, master);
                    }
                    HandFamilyChecks.verify(h, job, master, player);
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
                    if (job.result() instanceof HandProcess.Treatment t) {
                        var applied = player.getEffect(t.effect());
                        h.assertTrue(applied != null && applied.getDuration() == t.seconds() * 20,
                                id + " wrong treatment or duration");
                        h.assertTrue(player.removeEffect(t.effect()), id + " missing effect");
                    }
                    if (riddle) {
                        master.data().remove("stroke_ready");
                        int clay = player.getInventory().countItem(Items.CLAY_BALL);
                        var mud = new ItemStack(Items.MUD, 3);
                        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, mud);
                        h.assertTrue(panel.act(player, MachinePanels.CRANK, MachinePanels.IN, 0)
                                && mud.getCount() == 1 && player.getInventory().countItem(Items.CLAY_BALL) == clay + 1,
                                "Sifter crank spent the wrong feed");
                        h.assertFalse(panel.act(player, MachinePanels.CRANK, MachinePanels.IN, 0), "second crank");
                        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    }
                    checked++;
                } finally {
                    if (channel != null) level.removeBlock(channel, false);
                    FormGameTest.clear(h, frame);
                }
            }
            // Two Works use Frontier inputs. The other eighteen processes load in Core alone.
            int expected = net.neoforged.fml.ModList.get().isLoaded("exile_frontier") ? 20 : 18;
            if (net.neoforged.fml.ModList.get().isLoaded("create")) expected += 2;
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

    /** A long, irregular build can miss a whole corner chunk. The real strike checks the full rectangle. */
    private static void prepareFootprint(GameTestHelper h, FormGameTest.Frame frame) {
        var b = frame.bounds();
        var from = h.absolutePos(frame.controller().offset(b.minX(), 0, b.minZ()));
        var to = h.absolutePos(frame.controller().offset(b.maxX(), 0, b.maxZ()));
        var level = h.getLevel();
        var missing = ChunkPos.rangeClosed(new ChunkPos(from), new ChunkPos(to))
                .filter(c -> !level.hasChunk(c.x, c.z)).toList();
        if (!missing.isEmpty()) {
            ExileCore.LOGGER.info("Hand process test {} loading missing chunks {} before strike", frame.id(), missing);
            for (var c : missing) level.getChunk(c.x, c.z);
        }
        h.assertTrue(level.hasChunksAt(from, to), frame.id() + " incomplete test area from " + from + " to " + to);
    }

    /** Record the first bad cell before the fixture is cleared. Test coordinates include the template rotation. */
    private static String explain(GameTestHelper h, FormGameTest.Frame frame, MultiblockPattern pattern) {
        var missing = FormSearch.missing(pattern, (x, y, z) ->
                MultiblockService.info(h.getBlockState(frame.controller().offset(x, y, z))), 0);
        if (missing.isEmpty()) {
            var spec = FormTable.INSTANCE.get(frame.id()).orElseThrow();
            return "All cells match. Expected " + spec.tool() + ", held " + frame.hammer();
        }
        var first = missing.getFirst();
        var at = frame.controller().offset(first.dx(), first.dy(), first.dz());
        return missing.size() + " mismatches. First " + first.key() + " at " + h.absolutePos(at)
                + " expected " + pattern.keys().get(first.key()) + ", found " + h.getBlockState(at);
    }

    private static void sift(GameTestHelper h, HandProcess job, FormedMasterBlockEntity m) {
        var ports = job.ports(m);
        var in = ports.face(ports.inlet());
        var out = ports.face(ports.outlet());
        var level = h.getLevel();
        var stock = new ItemStack(Items.COARSE_DIRT);
        h.assertTrue(in.insertItem(0, stock, false).isEmpty()
                && !in.insertItem(0, new ItemStack(Items.MUD), false).isEmpty(), "mixed Sifter bed");
        job.work(m, level);
        h.assertTrue(in.getStackInSlot(0).getCount() == 1 && job.state(m).wanted().is(Items.COARSE_DIRT)
                && job.state(m).wanted().getCount() == 1, "short Sifter load");
        in.insertItem(0, stock, false);
        job.work(m, level);
        h.assertTrue(in.getStackInSlot(0).isEmpty() && out.getStackInSlot(0).is(Items.GRAVEL), "Sifter first catch");
        h.assertTrue(in.insertItem(0, new ItemStack(Items.MUD, 3), false).isEmpty(), "refill during recovery");
        job.work(m, level);
        var batch = job.recipe(m).batch();
        var tray = job.panelContents(m).getFirst();
        h.assertTrue(tray.key().equals("stroke.input") && tray.item().is(Items.COARSE_DIRT) && tray.amount() == 2
                && batch.costs().getFirst().icon().is(Items.COARSE_DIRT) && batch.costs().getFirst().amount() == 2
                && batch.products().getFirst().icon().is(Items.GRAVEL) && in.getStackInSlot(0).getCount() == 3,
                "refill relabelled or repaid the previous stroke");
        m.data().remove("stroke_ready");
        job.work(m, level);
        h.assertTrue(job.panelContents(m).isEmpty() && in.getStackInSlot(0).getCount() == 3
                && job.state(m).kind() == com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind.BLOCKED
                && out.extractItem(0, 64, false).getCount() == 1, "spent mud into incompatible tray");
        job.work(m, level);
        var clay = out.extractItem(0, 64, false);
        h.assertTrue(clay.is(Items.CLAY_BALL) && clay.getCount() == 1 && in.getStackInSlot(0).getCount() == 1,
                "lost remainder or clay");
        m.data().remove("stroke_ready");
        ports.save().accept(FormedStock.empty(ports.slots()));
        if (net.neoforged.fml.ModList.get().isLoaded("exile_tinkers")) {
            var sand = new ItemStack(Items.SAND, 3);
            sand.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Beach"));
            h.assertTrue(in.insertItem(0, sand, false).isEmpty(), "sand rejected");
            job.work(m, level);
            var stone = out.extractItem(0, 64, false);
            h.assertTrue(stone.getCount() == 1 && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stone.getItem())
                    .equals(ResourceLocation.parse("exile_tinkers:loose_stone"))
                    && ItemStack.isSameItemSameComponents(sand, job.panelContents(m).getFirst().item()),
                    "wrong sand catch or missing paid components");
            m.data().remove("stroke_ready");
        } else h.assertFalse(in.isItemValid(0, new ItemStack(Items.SAND)), "missing companion still charged sand");
        for (var row : java.util.Map.of("immersive_weathering:silt", Items.GRAVEL,
                "exile_wilderness:black_sand", Items.SAND, "exile_core:tailings", Items.SAND).entrySet()) {
            var id = ResourceLocation.parse(row.getKey());
            if (!net.neoforged.fml.ModList.get().isLoaded(id.getNamespace())) continue;
            var feed = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id).orElseThrow();
            h.assertTrue(in.insertItem(0, new ItemStack(feed), false).isEmpty(), "Sifter rejected " + id);
            job.work(m, level);
            var catchStack = out.extractItem(0, 64, false);
            h.assertTrue(in.getStackInSlot(0).isEmpty() && catchStack.is(row.getValue()) && catchStack.getCount() == 1,
                    "wrong catch for " + id);
            m.data().remove("stroke_ready");
        }
    }

    private static void automate(GameTestHelper h, HandProcess job, FormedMasterBlockEntity m, BlockPos channel) {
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
        if (channel != null) {
            job.work(m, level);
            h.assertTrue(inlet.getStackInSlot(0).getCount() == job.cost(), "dry box consumed ore");
            var water = Blocks.WATER.defaultBlockState();
            level.setBlockAndUpdate(channel, water);
            job.work(m, level);
            h.assertTrue(inlet.getStackInSlot(0).getCount() == job.cost(), "still water washed ore");
            level.setBlockAndUpdate(channel, water.setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 1));
        }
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
            full.lay(FormGameTest.fullStack(Items.STICK));
            stock.save().accept(full);
            job.work(m, level);
            h.assertTrue(out.extractItem(0, new ItemStack(Items.STICK).getMaxStackSize(), false).is(Items.STICK)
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
            h.assertTrue(ItemStack.matches(preview, out.extractItem(0, 64, false)), id + " lost product");
            if (DressingFrames.MILL.equals(id))
                h.assertTrue(ItemStack.matches(new ItemStack(Items.GRAVEL), out.extractItem(0, 64, false)),
                        "Arrastra must keep one gravel per crushed piece");
            h.assertTrue(out.extractItem(0, 64, false).isEmpty(), id + " duplicated product");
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
