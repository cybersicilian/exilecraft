package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * #84: food stacks that differ only by their stamp stack in containers, keeping the older day and the lower grade
 * whichever way round they meet ({@link FoodMerge}); exact matching still tells them apart; and a chest in a cold room
 * marks its food as stored at the room's rate, which settles to a later batch day when it leaves ({@link FoodKeeping}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FoodStorageGameTest {
    private static final BlockPos CHEST = new BlockPos(1, 2, 1), HOPPER_FED = new BlockPos(3, 2, 1);
    private static final BlockPos COLD_CHEST = new BlockPos(0, 2, 0); // inside Arena.icedGlassRoom
    private static final int OLD_DAYS = 3, OLD_GRADE = 0, NEW_GRADE = 2, STORED_DAYS = 4;

    private FoodStorageGameTest() {}

    @GameTest(template = "empty")
    public static void stampedFoodStacksInAChest(GameTestHelper helper) {
        long today = FoodStacks.today(helper.getLevel());
        ItemStack old = beef(today - OLD_DAYS, OLD_GRADE, 5), fresh = beef(today, NEW_GRADE, 7);
        helper.assertTrue(ItemStack.isSameItemSameComponents(old, fresh), "Two batches of beef do not count as one item");
        helper.assertFalse(ItemStack.matches(old.copyWithCount(1), fresh.copyWithCount(1)), "Exact matching ignores the stamp");

        helper.setBlock(CHEST, Blocks.CHEST);
        IItemHandler chest = handler(helper);
        ItemHandlerHelper.insertItem(chest, fresh.copy(), false);  // fresh first: the old batch must not freshen
        ItemHandlerHelper.insertItem(chest, old.copy(), false);
        expectOne(helper, chest, 12, today - OLD_DAYS, "item handler, fresh then old");

        helper.setBlock(HOPPER_FED, Blocks.CHEST);
        Container box = (Container) helper.getBlockEntity(HOPPER_FED);
        HopperBlockEntity.addItem(null, box, old.copy(), null);     // the hopper's own path
        HopperBlockEntity.addItem(null, box, fresh.copy(), null);
        expectOne(helper, handler(helper, HOPPER_FED), 12, today - OLD_DAYS, "hopper, old then fresh");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aColdRoomChestKeepsFoodLonger(GameTestHelper helper) {
        Arena.icedGlassRoom(helper);
        helper.setBlock(COLD_CHEST, Blocks.CHEST);
        long today = FoodStacks.today(helper.getLevel());
        helper.runAfterDelay(2, () -> {
            IItemHandler chest = handler(helper, COLD_CHEST);
            ItemHandlerHelper.insertItem(chest, beef(today - OLD_DAYS, 0, 4), false);
            FoodKeeping.keepAround(helper.getLevel(), helper.absolutePos(COLD_CHEST), 2);
            FoodStamp kept = chest.getStackInSlot(0).get(ExileFood.STAMP.get());
            helper.assertTrue(kept != null && kept.stored() && kept.storedDay() == today && kept.storedRate() < 1f,
                    "The cold-room chest did not mark its beef as stored slower than warm: " + kept);
            double rate = kept.storedRate();

            // as if it went in STORED_DAYS ago: leaving now, it has aged only the rate's share of those days
            ItemStack out = chest.getStackInSlot(0).copy();
            out.set(ExileFood.STAMP.get(), new FoodStamp(kept.batchDay(), 0, 0, kept.freshDays(), kept.rotDays(),
                    kept.rots(), today - STORED_DAYS, kept.storedRate()));
            FoodKeeping.settle(out, today);
            FoodStamp settled = out.get(ExileFood.STAMP.get());
            long expected = Spoilage.leaveStorage(today - OLD_DAYS, STORED_DAYS, rate);
            helper.assertTrue(settled != null && !settled.stored() && settled.batchDay() == expected && expected > today - OLD_DAYS,
                    "Beef stored " + STORED_DAYS + " days at rate " + rate + " settled to " + settled + ", not day " + expected);
            helper.succeed();
        });
    }

    private static ItemStack beef(long day, int grade, int count) {
        ItemStack beef = new ItemStack(Items.COOKED_BEEF, count);
        Spoilage.Shelf shelf = FoodStacks.shelf(FoodStacks.food(beef));
        if (shelf.neverSpoils()) throw new GameTestAssertException("Cooked beef has no shelf life in the food table");
        beef.set(ExileFood.STAMP.get(), FoodStamp.of(day, grade, 0, shelf));
        return beef;
    }

    private static void expectOne(GameTestHelper helper, IItemHandler chest, int count, long day, String how) {
        ItemStack first = chest.getStackInSlot(0);
        FoodStamp s = first.get(ExileFood.STAMP.get());
        helper.assertTrue(first.getCount() == count && chest.getStackInSlot(1).isEmpty(),
                how + ": the chest holds " + first.getCount() + " and " + chest.getStackInSlot(1).getCount() + ", not one stack of " + count);
        helper.assertTrue(s != null && s.batchDay() == day && s.grade() == Math.min(OLD_GRADE, NEW_GRADE),
                how + ": the merged stamp is " + s + ", not day " + day + " at the lower grade");
    }

    private static IItemHandler handler(GameTestHelper helper) { return handler(helper, CHEST); }

    private static IItemHandler handler(GameTestHelper helper, BlockPos pos) {
        IItemHandler h = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), null);
        if (h == null) throw new GameTestAssertException("No item handler at " + pos);
        return h;
    }
}
