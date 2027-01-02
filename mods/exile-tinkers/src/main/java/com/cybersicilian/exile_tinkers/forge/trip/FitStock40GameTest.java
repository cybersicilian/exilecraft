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

@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class FitStock40GameTest {
    private FitStock40GameTest() {}

    @GameTest(template = "empty", timeoutTicks = 1600)
    public static void withdrawnWorkpieceCannotAdvance(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(TripHammerForge.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        boolean present = pattern.isPresent() && pattern.get().keys().values().stream()
                .allMatch(ms -> ms.isEmpty() || open(ms) || BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value())).isPresent());
        h.assertTrue(present && hammer.isPresent(), "forge fixture dependencies missing");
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
            h.assertTrue(head >= 0, "iron pick head provider missing");
            h.assertTrue(SmithyHub.pick(m, smith, head), "job did not start");
            SmithyJob job = SmithyHub.jobs(m).getFirst();
            h.succeedWhen(() -> {
                try {
                    h.assertTrue(job.at(SmithyJob.ANVIL), "job has not reached the anvil");
                    h.assertTrue(level.getBlockEntity(piecePos) instanceof WorkpieceBlockEntity, "workpiece missing");
                    WorkpieceBlockEntity piece = (WorkpieceBlockEntity) level.getBlockEntity(piecePos);
                    ItemStack removed = piece.takePiece();
                    h.assertFalse(removed.isEmpty(), "no input was withdrawn");
                    level.removeBlock(piecePos, false);
                    int left = job.job.left();
                    int stock = 0;
                    for (int i = 0; i < store.getSlots(); i++) stock += store.getStackInSlot(i).getCount();
                    h.assertTrue(stock + removed.getCount() == 16, "input custody changed before withdrawal");
                    h.assertTrue(TripHammerForge.speed(m) == 0f, "fixture drive is unexpectedly live");
                    for (int i = 0; i < 20; i++) new TripHammerForge().serverTick(m);
                    int after = 0;
                    for (int i = 0; i < store.getSlots(); i++) after += store.getStackInSlot(i).getCount();
                    h.assertTrue(after == stock && removed.getCount() + after == 16, "stock was lost or duplicated");
                    h.assertTrue(job.job.left() == left && job.made.isEmpty() && job.piece.isEmpty(), "job advanced or fabricated output");
                    h.assertTrue(level.getBlockEntity(bench) instanceof AssemblyBlockEntity a && a.parts().isEmpty(), "bench received output");
                    h.assertFalse(level.getBlockEntity(piecePos) instanceof WorkpieceBlockEntity, "workpiece reappeared");
                    h.assertTrue(TripHammerForge.speed(m) == 0f && m.data().getInt(TripHammerForge.PERIOD) == 0, "undriven power state changed");
                    MockPlayers.leave(smith);
                } catch (RuntimeException | AssertionError e) {
                    throw e;
                }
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
