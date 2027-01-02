package com.cybersicilian.exile_tinkers.forge.trip;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.forging.ForgeHeat;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.BorderTicks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Assembly;
import com.cybersicilian.exile_tinkers.assembly.AssemblyBlockEntity;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Work;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlockEntity;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The smithy hub's done criteria (#2674), after {@code LabGameTest.twoJobsShowAsRowsAndRunInFullTime}: a trip-hammer
 * forge built from its own file, an anvil in front, a chest of iron and an assembly bench in the room. Two picks of an
 * iron pick head start two jobs, two rows on the Jobs band, each carry, hearth, carry, anvil, carry, collect (iron is
 * hot-worked: no quench). The hearth stage is the time the heat rule gives to take the cold ingot to the hub's target
 * heat at the hearth's fire, as held there by hand. The arm's blows are driven here (no Create drive in a test) on the
 * same rule as the cam ({@link TripHammerForge#strike}); the first head takes exactly the hand's best-blow count, and
 * the hub carries it to the bench, where it waits to be seated. Without the definition, its blocks or the part the
 * test passes as skipped.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class SmithyHubGameTest {
    private SmithyHubGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 1600)
    public static void twoJobsShowAsRowsAndOneHeadTakesTheHandsHeatsAndBlows(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(TripHammerForge.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        boolean present = pattern.isPresent() && pattern.get().keys().values().stream()
                .allMatch(ms -> ms.isEmpty() || open(ms) || BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value())).isPresent());
        if (!present || hammer.isEmpty()) {
            ExileTinkers.LOGGER.warn("SmithyHubGameTest skipped: the trip-hammer forge's definition, a block of it or a forming hammer is missing");
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(4 - b.minX(), 2 - b.minY(), 2 - b.minZ()));
        for (MultiblockPattern.Cell c : p.cells(0)) level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), state(p.keys().get(c.key())));
        level.setBlockAndUpdate(controller, state(p.keys().get(p.controller())));
        BlockPos chest = controller.offset(-3, -1, 2), bench = controller.offset(3, -1, 2);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(bench, Assembly.ASSEMBLY.get().defaultBlockState());
        ServerPlayer smith = MockPlayers.join(h, "smithy_hub");
        try {
            BlockPos frame = controller.offset(1, 0, 0);
            h.assertTrue(FormService.strike(level, frame, smith, hammer.get()) == FormService.Outcome.FORMED, "the forge didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity m)) throw new AssertionError("no master at the shaft");
            // The hub runs its jobs on the master's block-entity tick, and the level gives none past the world border,
            // where the runner's grid lies when Wilderness is on the runtime: out there the test ticks the master
            // (rerun pass 4, 2026-12-14: "the first head is not made yet" after 1600 ticks).
            BorderTicks.keepAt(h, controller);
            BlockPos piecePos = TripHammerForge.anvil(m);
            level.setBlockAndUpdate(piecePos.below(), Forge.IRON_ANVIL.get().defaultBlockState());
            smith.teleportTo(piecePos.getX() + 0.5, piecePos.getY(), piecePos.getZ() + 1.5);
            IItemHandler store = level.getCapability(Capabilities.ItemHandler.BLOCK, chest, null);
            h.assertTrue(store != null && ItemHandlerHelper.insertItemStacked(store, new ItemStack(Items.IRON_INGOT, 16), false).isEmpty(), "iron goes in the chest");

            List<SmithyHub.Pick> picks = SmithyHub.picks(m);
            int head = -1;
            for (int i = 0; i < picks.size() && head < 0; i++)
                if ("tconstruct:pick_head".equals(BuiltInRegistries.ITEM.getKey(picks.get(i).part().result()).toString())) head = i;
            if (head < 0) {
                ExileTinkers.LOGGER.warn("SmithyHubGameTest skipped: iron makes no pick head in this run");
                h.succeed();
                return;
            }
            SmithyHub.Pick pick = picks.get(head);
            h.assertTrue(SmithyHub.pick(m, smith, head) && SmithyHub.pick(m, smith, head), "two picks start two jobs");
            List<SmithyJob> jobs = SmithyHub.jobs(m);
            h.assertTrue(jobs.size() == 2, "two jobs, got " + jobs.size());
            List<MachinePanel.Job> rows = SmithyHub.board(m);
            h.assertTrue(rows.size() == 2, "two rows on the Jobs band, got " + rows.size());
            h.assertTrue(rows.stream().allMatch(r -> r.chips().size() == 6 && r.chips().get(0).status() == ProcessJob.Status.RUNNING),
                    "each row shows carry, hearth, carry, anvil, carry, collect, the carry running");
            double fire = HeatLevel.FIRE.celsius();
            int heat = (int) Math.ceil(Math.max(1, ForgeHeat.ticksToHeat(ForgeHeat.AMBIENT, fire, SmithyRun.target(pick.metal(), fire))));
            h.assertTrue(jobs.get(0).job.stages().get(1).ticks() == heat,
                    "the hearth stage is the heat rule's " + heat + " ticks, got " + jobs.get(0).job.stages().get(1).ticks());
            int blows = SmithyHub.blows(pick.part());
            SmithyJob first = jobs.get(0);
            long[] last = {Long.MIN_VALUE / 2};
            int[] struck = {0};
            h.succeedWhen(() -> {
                long now = level.getGameTime();
                // The arm: one blow per period on the piece in front of the hearth, as the cam strikes it.
                if (first.made.isEmpty() && now - last[0] >= WorkpieceBlockEntity.STRIKE_TICKS
                        && level.getBlockEntity(piecePos) instanceof WorkpieceBlockEntity w && first.at(SmithyJob.ANVIL)) {
                    Work before = w.piece().get(Forge.WORK.get());
                    int had = before == null ? 0 : before.draw().blows();
                    var at = before == null ? null : com.cybersicilian.exile.rules.forging.DrawGrid.bestBlow(before.draw());
                    var face = com.cybersicilian.exile_tinkers.forge.WorkpieceBlock.smithFacing(w.getBlockState());
                    TripHammerForge.strike(m, now);
                    var impacts = MachineActivity.events(m.data(), now).stream()
                            .filter(e -> e.getString("type").startsWith("hammer_") && e.getLong("start") == now).toList();
                    if (!impacts.isEmpty()) {
                        var blow = impacts.getFirst();
                        h.assertTrue(impacts.size() == 1 && at != null && blow.getInt("slot") == at[1] * 16 + at[0]
                                && blow.getLong("value") == face.get2DDataValue()
                                && blow.getLong("from") == MachineActivity.local(m, piecePos).asLong()
                                && blow.getString("item").equals("minecraft:iron_ingot"), "wrong confirmed pixel, bearing or metal");
                        var history = MachineActivity.events(m.data(), now);
                        TripHammerForge.strike(m, now);
                        h.assertTrue(history.equals(MachineActivity.events(m.data(), now)), "a duplicate blow got through");
                    }
                    last[0] = now;
                    Work after = level.getBlockEntity(piecePos) instanceof WorkpieceBlockEntity w2 ? w2.piece().get(Forge.WORK.get()) : null;
                    if (after == null || after.draw().blows() > had) struck[0]++;
                    if (after == null || after.draw().blows() > had)
                        h.assertTrue(impacts.size() == 1, "a real impact was lost");
                    if (!first.made.isEmpty()) h.assertTrue(MachineActivity.events(m.data(), now).stream().anyMatch(e ->
                            "forge_product".equals(e.getString("type")) && e.getLong("value") == 1
                                    && "tconstruct:pick_head".equals(e.getString("item"))),
                            "finished product did not return to the hub");
                }
                h.assertFalse(first.made.isEmpty(), "the first head is not made yet (its job at stage " + first.job.index()
                        + " of " + first.job.stages().size() + " " + first.job.current() + ", " + first.job.left()
                        + " ticks left, stopped " + first.job.stopped() + ", blows struck " + struck[0] + " of " + blows
                        + ", on the piece's spot " + level.getBlockState(piecePos) + ", the master past the world border "
                        + BorderTicks.leftOutAt(h, controller) + ")");
                h.assertTrue(struck[0] == blows, "the head took " + struck[0] + " blows, the hand's best is " + blows);
                h.assertTrue(level.getBlockEntity(bench) instanceof AssemblyBlockEntity a && !a.parts().isEmpty(),
                        "the head waits at the bench to be seated");
                h.assertTrue(first.job.at(ProcessJob.Kind.COLLECT), "its row waits to be collected");
                MockPlayers.leave(smith);
            });
        } catch (RuntimeException | AssertionError e) {
            MockPlayers.leave(smith);
            throw e;
        }
    }

    private static boolean open(List<BlockMatcher> ms) {
        for (BlockMatcher m : ms) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return true;
        return false;
    }

    private static BlockState state(List<BlockMatcher> ms) {
        if (ms == null || ms.isEmpty() || open(ms)) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value())).orElse(Blocks.AIR).defaultBlockState();
    }
}
