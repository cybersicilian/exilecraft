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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitStock09GameTest {
    private FitStock09GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fit_stock_09", timeoutTicks = 100)
    public static void seedWithdrawnWhileBlockedCannotBeSown(GameTestHelper h) {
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
            var row = FieldGantry.rows(master).get(0);
            BlockPos crop = row.get(0), bare = row.get(1);
            level.setBlockAndUpdate(crop.below(), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(crop, Blocks.WHEAT.defaultBlockState());
            level.setBlockAndUpdate(bare.below(), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(bare, Blocks.AIR.defaultBlockState());
            IItemHandler bin = FieldGantry.bin(master, level);
            if (bin == null || bin.getSlots() < 2) throw new AssertionError("missing bin slots");
            h.assertTrue(bin.insertItem(0, new ItemStack(Items.WHEAT_SEEDS, 3), false).isEmpty(), "supply seed");
            for (int i = 1; i < bin.getSlots(); i++)
                h.assertTrue(bin.insertItem(i, new ItemStack(Items.COBBLESTONE, 64), false).isEmpty(), "fill remaining slots");
            h.assertFalse(FieldGantry.hasRoom(bin), "bin blocks crop work");
            var blocked = FieldGantry.pass(master, level, 64f, 1);
            h.assertTrue(blocked.step() == FieldGantry.Step.BIN_FULL && blocked.reaped() == 0 && blocked.sown() == 0
                    && master.data().getInt(FieldGantry.ROW) == 0 && master.data().getInt(FieldGantry.COLUMN) == 0,
                    "occupied crop blocks at the cursor");
            ItemStack withdrawn = bin.extractItem(0, 64, false);
            h.assertTrue(withdrawn.is(Items.WHEAT_SEEDS) && withdrawn.getCount() == 3, "withdraw actual seed during blockage");
            var retry = FieldGantry.pass(master, level, 64f, 2);
            h.assertTrue(retry.reaped() == 0 && retry.sown() == 0 && retry.step() == FieldGantry.Step.IDLE_ROW,
                    "advance over young crop and bare farmland without work");
            h.assertTrue(master.data().getInt(FieldGantry.ROW) == 0 && master.data().getInt(FieldGantry.COLUMN) == 2,
                    "both cells were visited");
            h.assertTrue(level.getBlockState(crop).equals(Blocks.WHEAT.defaultBlockState()) && level.getBlockState(bare).isAir(),
                    "young crop remains and no seed is fabricated");
            h.assertTrue(bin.getStackInSlot(0).isEmpty(), "withdrawn seed is not duplicated");
            for (int i = 1; i < bin.getSlots(); i++)
                h.assertTrue(bin.getStackInSlot(i).is(Items.COBBLESTONE) && bin.getStackInSlot(i).getCount() == 64,
                        "other stock is unchanged");
            h.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(root.offset(bounds.minX()-1, bounds.minY(), bounds.minZ()-1),
                    root.offset(bounds.maxX()+1, bounds.maxY()+1, bounds.maxZ()+1))) level.removeBlock(p, false);
        }
    }
}
