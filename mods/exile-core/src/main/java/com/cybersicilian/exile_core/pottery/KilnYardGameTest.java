package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The kiln yard (#2673): a chest in the yard holds unfired bowls, charcoal, wheat and a flint and steel. On full loads
 * the courier carries the bowls in and waits, the pieces stopped for a full load; told to fire, it packs fuel and
 * kindling and lights it as a hand would, for the hand's whole firing time, and gives the flint and steel back worn by
 * one. Fired, the bowls go back to the chest and show as done. Every piece is a row throughout. The yard is ticked
 * directly (it keeps its own clock), on a plain kiln as in {@link KilnGameTest}; the formed kiln ticks it the same way.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KilnYardGameTest {
    private static final BlockPos HATCH = new BlockPos(2, 3, 0), CHEST = new BlockPos(6, 1, 0);
    private static final int MAX_TICKS = 3000;

    private KilnYardGameTest() {}

    @GameTest(template = "room7")
    public static void aYardLoadFiresInTheHandsTimeAndEveryPieceShowsItsStage(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++)
            for (int y = 1; y <= 5; y++)
                for (int z = 0; z <= 4; z++) {
                    boolean inside = x >= 1 && x <= 3 && y >= 2 && y <= 4 && z >= 1 && z <= 3;
                    helper.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : PotteryRegistry.KILN_BRICKS.get());
                }
        helper.setBlock(HATCH, PotteryRegistry.KILN_HATCH.get().defaultBlockState().setValue(KilnHatchBlock.FACING, Direction.NORTH));
        helper.setBlock(CHEST, Blocks.CHEST);
        ServerLevel level = helper.getLevel();
        KilnHatchBlockEntity kiln = (KilnHatchBlockEntity) helper.getBlockEntity(HATCH);
        IItemHandler chest = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CHEST), null);
        helper.assertTrue(chest != null, "the chest has no item handler");
        kiln.scan();
        chest.insertItem(0, new ItemStack(PotteryRegistry.UNFIRED_BOWL.get(), 8), false);
        chest.insertItem(1, new ItemStack(Items.CHARCOAL, 64), false);
        chest.insertItem(2, new ItemStack(Items.WHEAT, 8), false);
        chest.insertItem(3, new ItemStack(Items.FLINT_AND_STEEL), false);
        CompoundTag data = new CompoundTag();

        List<MachinePanel.Job> before = KilnYard.jobs(level, kiln, data, KilnYard.Mode.FULL);
        helper.assertTrue(before.size() == 1 && before.get(0).chips().size() == 4
                && before.get(0).chips().get(0).status() == ProcessJob.Status.RUNNING, "the bowls in the chest are one row, at their carry in");

        // Full loads: the bowls go in, and the kiln waits for more rather than firing eight bowls.
        run(level, kiln, data, KilnYard.Mode.FULL, () -> kiln.pieceCount() == 8 && !data.getCompound(KilnYard.TAG).contains("carry")
                && KilnYard.FULL_LOAD.equals(data.getCompound(KilnYard.TAG).getString("why")));
        helper.assertTrue(kiln.pieceCount() == 8 && kiln.energy() == 0 && !kiln.lit(), "on full loads eight bowls wait unfuelled");
        StageBoard.Row<KilnYard.Piece> waiting = KilnYard.firstStopped(level, kiln, data, KilnYard.Mode.FULL);
        helper.assertTrue(waiting != null && waiting.chips().get(1).status() == ProcessJob.Status.STOPPED
                && KilnYard.FULL_LOAD.equals(waiting.chips().get(1).why()), "the bowls in the kiln are stopped for a full load");

        // Told to fire: fuel, kindling, the igniter, lit for the hand's whole firing time.
        int hand = kiln.firingTicks(kiln.pieces());
        run(level, kiln, data, KilnYard.Mode.NOW, kiln::lit);
        helper.assertTrue(kiln.lit(), "told to fire, the yard never lit the kiln");
        helper.assertTrue(kiln.burnLeft() == hand, "the yard's firing runs " + kiln.burnLeft() + " ticks, the hand's " + hand);
        run(level, kiln, data, KilnYard.Mode.NOW, () -> !data.getCompound(KilnYard.TAG).contains("carry"));
        helper.assertTrue(count(chest, Items.FLINT_AND_STEEL) == 1, "the flint and steel came back to the chest");
        List<MachinePanel.Job> firing = KilnYard.jobs(level, kiln, data, KilnYard.Mode.FULL);
        helper.assertTrue(firing.size() == 1 && firing.get(0).chips().get(1).status() == ProcessJob.Status.RUNNING
                && !firing.get(0).chips().get(1).figure().isEmpty(), "the bowls show as firing, with the time left");

        // Fired: carried back out to the chest, and shown as done.
        kiln.fire();
        run(level, kiln, data, KilnYard.Mode.FULL, () -> kiln.pieces().isEmpty() && !data.getCompound(KilnYard.TAG).contains("carry"));
        helper.assertTrue(count(chest, Items.BOWL) == 8, "eight fired bowls should be in the chest, found " + count(chest, Items.BOWL));
        List<StageBoard.Entry<KilnYard.Piece>> done = KilnYard.entries(level, kiln, data, KilnYard.Mode.FULL);
        helper.assertTrue(done.size() == 1 && done.get(0).job().at(ProcessJob.Kind.COLLECT), "the fired bowls show as done");
        helper.succeed();
    }

    /** Ticks the yard until {@code until} holds, at most {@link #MAX_TICKS}. */
    private static void run(ServerLevel level, KilnHatchBlockEntity kiln, CompoundTag data, KilnYard.Mode mode, BooleanSupplier until) {
        for (int i = 0; i < MAX_TICKS && !until.getAsBoolean(); i++) KilnYard.tick(level, kiln, data, mode);
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }
}
