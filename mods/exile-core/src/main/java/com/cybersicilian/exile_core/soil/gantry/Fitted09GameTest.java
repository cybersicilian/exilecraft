package com.cybersicilian.exile_core.soil.gantry;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted09GameTest {
    private Fitted09GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fitted09_retained_reload", timeoutTicks = 100)
    public static void retainedLoadSurvivesSerializationAndDeliversOnce(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(FieldGantry.id(5)).orElseThrow().pattern();
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value())).orElseThrow();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "gantry dependencies must exist");
        var bounds = pattern.bounds(0);
        BlockPos root = h.absolutePos(new BlockPos(1 - bounds.minX(), 1 - bounds.minY(), 1 - bounds.minZ()));
        try {
            TestMultiblocks.build(level, pattern, root);
            h.assertTrue(FormService.strike(level, root.offset(2, 0, 0), h.makeMockPlayer(GameType.SURVIVAL), hammer)
                    == FormService.Outcome.FORMED, "gantry forms");
            if (!(level.getBlockEntity(root) instanceof FormedMasterBlockEntity master)) throw new AssertionError("missing master");
            IItemHandler bin = FieldGantry.bin(master, level);
            if (bin == null || bin.getSlots() == 0) throw new AssertionError("missing bin");
            for (int i = 0; i < bin.getSlots(); i++)
                h.assertTrue(bin.insertItem(i, new ItemStack(Items.COBBLESTONE, 64), false).isEmpty(), "fill bin");
            h.assertFalse(FieldGantry.hasRoom(bin), "bin is full");
            BlockPos target = FieldGantry.rows(master).get(0).get(0);
            level.setBlockAndUpdate(target, Blocks.AIR.defaultBlockState());
            new GantryLoad(master).keep(target, new ItemStack(Items.WHEAT, 2));
            int row = master.data().getInt(FieldGantry.ROW), column = master.data().getInt(FieldGantry.COLUMN);
            var blocked = FieldGantry.pass(master, level, 64f, 1);
            h.assertTrue(blocked.step() == FieldGantry.Step.BIN_FULL && GantryLoad.pending(master), "retained load blocked");
            var saved = master.saveWithoutMetadata(level.registryAccess());
            master.loadWithComponents(saved, level.registryAccess());
            bin = FieldGantry.bin(master, level);
            if (bin == null) throw new AssertionError("missing bin after load");
            h.assertTrue(GantryLoad.pending(master) && master.data().getInt(FieldGantry.ROW) == row
                    && master.data().getInt(FieldGantry.COLUMN) == column, "load and cursor survive serialization");
            var stillBlocked = FieldGantry.pass(master, level, 64f, 1);
            h.assertTrue(stillBlocked.step() == FieldGantry.Step.BIN_FULL && GantryLoad.pending(master)
                    && count(bin) == 0 && master.data().getInt(FieldGantry.ROW) == row
                    && master.data().getInt(FieldGantry.COLUMN) == column, "still blocked after load");
            h.assertTrue(bin.extractItem(0, 64, false).getCount() == 64, "make room in bin");
            var delivery = FieldGantry.pass(master, level, 64f, 1);
            h.assertTrue(delivery.step() == FieldGantry.Step.WORKED && delivery.reaped() == 0 && delivery.sown() == 0
                    && !GantryLoad.pending(master) && count(bin) == 2
                    && master.data().getInt(FieldGantry.ROW) == row && master.data().getInt(FieldGantry.COLUMN) == column,
                    "one delivery without crop work or cursor advance");
            FieldGantry.pass(master, level, 64f, 1);
            h.assertTrue(count(bin) == 2 && !GantryLoad.pending(master), "later pass does not deliver again");
            h.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(root.offset(bounds.minX()-1, bounds.minY(), bounds.minZ()-1),
                    root.offset(bounds.maxX()+1, bounds.maxY()+1, bounds.maxZ()+1))) level.removeBlock(p, false);
        }
    }

    private static int count(IItemHandler bin) {
        int total = 0;
        for (int i = 0; i < bin.getSlots(); i++)
            if (bin.getStackInSlot(i).is(Items.WHEAT)) total += bin.getStackInSlot(i).getCount();
        return total;
    }
}
