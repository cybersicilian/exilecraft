package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pottery.KilnHatchBlock;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The Work Crate (docs/station-work.md, #688): a hopper fills an <i>in</i> crate set against a kiln hatch, and the
 * crate is the hatch's supply; a crate away from any station takes nothing (the chest rule); an <i>out</i> crate is
 * emptied by a hopper and never filled by one.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WorkCrateGameTest {
    /** The hatch in the north wall of a brick box from z=1 to z=5, so the crate can stand in front of it at z=0. */
    private static final BlockPos HATCH = new BlockPos(2, 3, 1);
    private static final BlockPos FRONT = new BlockPos(2, 3, 0);

    private WorkCrateGameTest() {}

    private static void kiln(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++)
            for (int y = 1; y <= 5; y++)
                for (int z = 1; z <= 5; z++) {
                    boolean inside = x >= 1 && x <= 3 && y >= 2 && y <= 4 && z >= 2 && z <= 4;
                    helper.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : Blocks.BRICKS);
                }
        helper.setBlock(HATCH, PotteryRegistry.KILN_HATCH.get().defaultBlockState().setValue(KilnHatchBlock.FACING, Direction.NORTH));
    }

    private static WorkCrateBlockEntity crate(GameTestHelper helper, BlockPos at, WorkMark mark) {
        helper.setBlock(at, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, mark));
        return (WorkCrateBlockEntity) helper.getBlockEntity(at);
    }

    private static HopperBlockEntity hopper(GameTestHelper helper, BlockPos at, ItemStack holding) {
        helper.setBlock(at, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity h = (HopperBlockEntity) helper.getBlockEntity(at);
        h.setItem(0, holding);
        return h;
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    @GameTest(template = "room7", timeoutTicks = 200)
    public static void aHopperFillsAnInCrateAgainstAKilnHatch(GameTestHelper helper) {
        kiln(helper);
        WorkCrateBlockEntity crate = crate(helper, FRONT, WorkMark.IN);
        hopper(helper, FRONT.above(), new ItemStack(Items.SAND, 4));
        BlockPos hatch = helper.absolutePos(HATCH);
        if (WorkCrates.station(helper.getLevel(), helper.absolutePos(FRONT)).filter(hatch::equals).isEmpty()) {
            helper.fail("A crate in front of a kiln hatch should serve the hatch");
            return;
        }
        helper.succeedWhen(() -> {
            IItemHandler supply = WorkCrates.supply(helper.getLevel(), hatch);
            helper.assertTrue(count(supply, Items.SAND) == 4, "the hatch's supply should hold the hopper's 4 sand, has "
                    + count(supply, Items.SAND) + " (crate holds " + crate.getItem(0) + ")");
            helper.assertTrue(count(WorkCrates.output(helper.getLevel(), hatch), Items.SAND) == 0, "an in crate is not output");
        });
    }

    @GameTest(template = "room7", timeoutTicks = 100)
    public static void aCrateAwayFromAStationTakesNothing(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        WorkCrateBlockEntity crate = crate(helper, at, WorkMark.IN);
        HopperBlockEntity h = hopper(helper, at.above(), new ItemStack(Items.SAND, 4));
        helper.runAfterDelay(60, () -> {
            if (!crate.isEmpty() || h.getItem(0).getCount() != 4) {
                helper.fail("A Work Crate standing against no station took sand from a hopper");
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "room7", timeoutTicks = 200)
    public static void anOutCrateIsEmptiedButNeverFilled(GameTestHelper helper) {
        kiln(helper);
        WorkCrateBlockEntity crate = crate(helper, FRONT, WorkMark.OUT);
        HopperBlockEntity above = hopper(helper, FRONT.above(), new ItemStack(Items.SAND, 4));
        BlockPos hatch = helper.absolutePos(HATCH);
        ItemStack rest = net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(
                WorkCrates.output(helper.getLevel(), hatch), new ItemStack(Items.GLASS, 8), false);
        if (!rest.isEmpty() || crate.getItem(0).getCount() != 8) {
            helper.fail("The worker couldn't put 8 glass into the hatch's out crate");
            return;
        }
        HopperBlockEntity below = hopper(helper, FRONT.below(), ItemStack.EMPTY);
        helper.succeedWhen(() -> {
            helper.assertTrue(below.getItem(0).is(Items.GLASS) && below.getItem(0).getCount() == 8,
                    "a hopper under an out crate should empty it, has " + below.getItem(0));
            helper.assertTrue(above.getItem(0).getCount() == 4, "a hopper above an out crate filled it");
        });
    }
}
