package com.cybersicilian.exile_tinkers.forge.trip;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Assembly;
import com.cybersicilian.exile_tinkers.forge.Forge;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Run save and resume in separate JVMs against an unchanged copy of a fresh test world. */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore40GameTest {
    private static final BlockPos C = new BlockPos(88, 74, 88);
    private static final BlockPos CHEST = C.offset(-3, -1, 2);
    private static final String OWNER = "fit40_expected_owner", PIECES = "fit40_expected_pieces", STOCK = "fit40_expected_stock";

    @GameTest(template = "empty", batch = "handoff", timeoutTicks = 200)
    public static void forgeJobAcrossRestart(GameTestHelper h) {
        String phase = System.getProperty("exile.test.phase", "");
        boolean write = phase.equals("save");
        h.assertTrue(write || phase.equals("resume"), "expected dedicated save or resume run");
        h.assertTrue(h.absolutePos(BlockPos.ZERO).distSqr(C) > 1024, "fixture intersects test structure");
        var level = h.getLevel();
        level.setChunkForced(5, 5, true);
        level.getChunkAt(C);
        if (write) {
            h.assertTrue(level.getBlockState(C).isAir(), "not a fresh test world");
            MultiblockPattern p = MultiblockTable.INSTANCE.get(TripHammerForge.ID).orElseThrow().pattern();
            for (MultiblockPattern.Cell cell : p.cells(0))
                level.setBlockAndUpdate(C.offset(cell.dx(), cell.dy(), cell.dz()), state(p.keys().get(cell.key())));
            level.setBlockAndUpdate(C, state(p.keys().get(p.controller())));
            level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(C.offset(3, -1, 2), Assembly.ASSEMBLY.get().defaultBlockState());
            var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                    .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value())).orElseThrow();
            var smith = MockPlayers.join(h, "fit_restore_40");
            try {
                h.assertTrue(FormService.strike(level, C.offset(1, 0, 0), smith, hammer) == FormService.Outcome.FORMED, "forge did not form");
                if (!(level.getBlockEntity(C) instanceof FormedMasterBlockEntity m)) throw new AssertionError("missing master");
                BlockPos anvil = TripHammerForge.anvil(m);
                level.setBlockAndUpdate(anvil.below(), Forge.IRON_ANVIL.get().defaultBlockState());
                smith.teleportTo(anvil.getX() + 0.5, anvil.getY(), anvil.getZ() + 1.5);
                var store = level.getCapability(Capabilities.ItemHandler.BLOCK, CHEST, null);
                h.assertTrue(store != null && ItemHandlerHelper.insertItemStacked(store, new ItemStack(Items.IRON_INGOT, 16), false).isEmpty(), "stock setup");
                var picks = SmithyHub.picks(m);
                int head = -1;
                for (int i = 0; i < picks.size() && head < 0; i++)
                    if ("tconstruct:pick_head".equals(BuiltInRegistries.ITEM.getKey(picks.get(i).part().result()).toString())) head = i;
                h.assertTrue(head >= 0 && SmithyHub.pick(m, smith, head), "pick head job did not start");
                var jobs = SmithyHub.jobs(m);
                h.assertTrue(jobs.size() == 1 && smith.getUUID().equals(jobs.get(0).smith), "job owner");
                int pieces = jobs.get(0).piece.getCount();
                int stock = countIron(store);
                h.assertTrue(pieces > 0 && pieces + stock == 16, "initial custody");
                m.data().putUUID(OWNER, smith.getUUID());
                m.data().putInt(PIECES, pieces);
                m.data().putInt(STOCK, stock);
                m.changed();
            } finally {
                MockPlayers.leave(smith);
            }
        }
        if (!(level.getBlockEntity(C) instanceof FormedMasterBlockEntity m)) throw new AssertionError("saved master missing");
        h.assertTrue(TripHammerForge.ID.equals(m.definition()), "wrong formed owner");
        var store = level.getCapability(Capabilities.ItemHandler.BLOCK, CHEST, null);
        h.assertTrue(store != null && m.data().hasUUID(OWNER), "fixture state missing");
        var jobs = SmithyHub.jobs(m);
        h.assertTrue(jobs.size() == 1 && m.data().getUUID(OWNER).equals(jobs.get(0).smith), "owner or job lost");
        h.assertTrue(jobs.get(0).piece.is(Items.IRON_INGOT) && jobs.get(0).piece.getCount() == m.data().getInt(PIECES)
                && countIron(store) == m.data().getInt(STOCK) && countIron(store) + jobs.get(0).piece.getCount() == 16, "quantity changed");
        SmithyHub.save(m);
        var again = SmithyHub.jobs(m);
        h.assertTrue(again.size() == 1 && m.data().getUUID(OWNER).equals(again.get(0).smith)
                && again.get(0).piece.getCount() == m.data().getInt(PIECES) && countIron(store) == m.data().getInt(STOCK), "repeat read/save duplicated work or stock");
        level.setChunkForced(5, 5, false);
        System.out.println("FIT40-BOOT " + phase + " OK");
        h.succeed();
    }

    private static int countIron(net.neoforged.neoforge.items.IItemHandler store) {
        int count = 0;
        for (int i = 0; i < store.getSlots(); i++) if (store.getStackInSlot(i).is(Items.IRON_INGOT)) count += store.getStackInSlot(i).getCount();
        return count;
    }

    private static BlockState state(List<BlockMatcher> matchers) {
        if (matchers == null || matchers.isEmpty()) return Blocks.AIR.defaultBlockState();
        for (BlockMatcher matcher : matchers)
            if (matcher.kind() == BlockMatcher.Kind.AIR || matcher.kind() == BlockMatcher.Kind.ANY) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(matchers.get(0).value())).orElseThrow().defaultBlockState();
    }
}
