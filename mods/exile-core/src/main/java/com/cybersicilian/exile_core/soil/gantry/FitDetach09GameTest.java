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
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitDetach09GameTest {
    private FitDetach09GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fitdetach09_resume", timeoutTicks = 100)
    public static void clearingFullBinResumesCropWork(GameTestHelper h) {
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
            BlockPos crop = row.get(0);
            level.setBlockAndUpdate(crop.below(), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(crop, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
            var bin = FieldGantry.bin(master, level);
            if (bin == null) throw new AssertionError("missing bin");
            for (int i = 0; i < bin.getSlots(); i++)
                h.assertTrue(bin.insertItem(i, new ItemStack(Items.COBBLESTONE, 64), false).isEmpty(), "fill bin");
            h.assertFalse(FieldGantry.hasRoom(bin), "bin has no empty slot");
            var blocked = FieldGantry.pass(master, level, 64, 1);
            h.assertTrue(blocked.step() == FieldGantry.Step.BIN_FULL && master.data().getInt(FieldGantry.COLUMN) == 0,
                    "occupied cell stops at the same cursor");
            h.assertTrue(((CropBlock) Blocks.WHEAT).isMaxAge(level.getBlockState(crop)), "blocked crop remains ripe");
            h.assertTrue(bin.extractItem(0, 64, false).getCount() == 64, "clear a full bin slot");
            var resumed = FieldGantry.pass(master, level, 64, 1);
            h.assertTrue(resumed.step() == FieldGantry.Step.WORKED && resumed.reaped() == 1,
                    "clearing the bin resumes actual crop work");
            h.assertTrue(master.data().getInt(FieldGantry.COLUMN) == 1, "cursor advances after harvest");
            h.assertTrue(level.getBlockState(crop).is(Blocks.WHEAT)
                    && !((CropBlock) Blocks.WHEAT).isMaxAge(level.getBlockState(crop)), "harvested crop is resown");
            boolean wheat = false;
            for (int i = 0; i < bin.getSlots(); i++) wheat |= bin.getStackInSlot(i).is(Items.WHEAT);
            h.assertTrue(wheat, "harvest reaches the bin");
            h.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(root.offset(bounds.minX()-1, bounds.minY(), bounds.minZ()-1),
                    root.offset(bounds.maxX()+1, bounds.maxY()+1, bounds.maxZ()+1))) level.removeBlock(p, false);
        }
    }
}
