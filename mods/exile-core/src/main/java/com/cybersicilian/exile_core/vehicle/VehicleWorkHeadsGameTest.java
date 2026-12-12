package com.cybersicilian.exile_core.vehicle;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.fire.FuelTable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests for the Act 4/5 vehicle work heads (#3071): loader bucket scoop + unload into a dump bed, excavator
 * bucket stone digging with FuelTable fuel, and dump bed tipping cargo out.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class VehicleWorkHeadsGameTest {
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void loaderBucketScoopsDirtAndUnloadsIntoDumpBed(GameTestHelper helper) {
        BlockPos bucketPos = new BlockPos(2, 1, 2);
        BlockPos bedPos = new BlockPos(2, 1, 3);
        BlockPos front = new BlockPos(2, 1, 1);
        helper.setBlock(bucketPos, WorkHeads.LOADER_BUCKET.get().defaultBlockState().setValue(WorkHeadBlock.FACING, Direction.NORTH));
        helper.setBlock(bedPos, WorkHeads.DUMP_BED.get().defaultBlockState().setValue(WorkHeadBlock.FACING, Direction.NORTH));
        helper.setBlock(front, Blocks.DIRT);
        helper.setBlock(front.west(), Blocks.SAND);
        helper.setBlock(front.east(), Blocks.GRAVEL);

        WorkHeadBlockEntity bucket = helper.getBlockEntity(bucketPos);
        WorkHeadBlockEntity bed = helper.getBlockEntity(bedPos);
        helper.assertTrue(bucket != null && bed != null, "work head block entities exist");

        int energy = FuelTable.energy(new ItemStack(Items.COAL));
        helper.assertTrue(bucket.addFuel(energy) > 0, "coal from FuelTable fuels loader bucket");

        int fuelBefore = bucket.fuel();
        int scooped = bucket.workStroke(helper.getLevel(), Direction.NORTH, null);
        helper.assertTrue(scooped >= 3, "loader bucket scooped the 3-wide front row");
        helper.assertTrue(bucket.fuel() < fuelBefore, "stroke spent fuel");
        helper.assertBlock(front, b -> b == Blocks.AIR, "front dirt cleared");

        int moved = bucket.unloadToBedOrStockpile(helper.getLevel(), Direction.NORTH, false);
        helper.assertTrue(moved >= 3, "bucket unloaded into adjacent dump bed");
        helper.assertTrue(bucket.loadCount() == 0, "bucket is empty after unload");
        helper.assertTrue(bed.loadCount() >= 3, "dump bed holds transferred cargo");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void excavatorBucketDigsStoneAndDumpBedTipsCargo(GameTestHelper helper) {
        BlockPos excPos = new BlockPos(2, 2, 3);
        BlockPos stonePos = new BlockPos(2, 2, 2);
        helper.setBlock(excPos, WorkHeads.EXCAVATOR_BUCKET.get().defaultBlockState().setValue(WorkHeadBlock.FACING, Direction.NORTH));
        helper.setBlock(stonePos, Blocks.COBBLESTONE);

        WorkHeadBlockEntity exc = helper.getBlockEntity(excPos);
        helper.assertTrue(exc != null, "excavator block entity exists");
        exc.addFuel(FuelTable.energy(new ItemStack(Items.COAL)));

        int dug = exc.workStroke(helper.getLevel(), Direction.NORTH, null);
        helper.assertTrue(dug >= 1, "excavator dug stone in front");
        helper.assertBlock(stonePos, b -> b == Blocks.AIR, "stone removed");

        BlockPos bedPos = new BlockPos(1, 2, 3);
        helper.setBlock(bedPos, WorkHeads.DUMP_BED.get().defaultBlockState().setValue(WorkHeadBlock.FACING, Direction.NORTH));
        WorkHeadBlockEntity bed = helper.getBlockEntity(bedPos);
        helper.assertTrue(bed != null, "dump bed exists");
        bed.insert(new ItemStack(Items.COBBLESTONE, 16));
        int tipped = bed.tip(helper.getLevel(), Direction.NORTH);
        helper.assertTrue(tipped == 16 && bed.loadCount() == 0, "dump bed tipped all 16 cobblestone");
        helper.succeed();
    }
}
