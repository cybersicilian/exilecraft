package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.work.StationWork;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A worker at a crafting stump (docs/station-work.md, #693): the out crate's lid sample names the result, the worker
 * lays the ingredients from the in crate and crafts, and the result goes into the out crate. A sample the stump's
 * assignment doesn't allow (a prep-table dish) is refused, and nothing leaves the in crate.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StumpWorkGameTest {
    private static final BlockPos STUMP = new BlockPos(2, 1, 2);
    private static final int STEPS = 12;

    private StumpWorkGameTest() {}

    /** A stump with an in crate west of it holding {@code stock}, and an out crate east of it sampled with {@code order}. */
    private static BlockPos station(GameTestHelper h, ItemStack order, ItemStack... stock) {
        h.setBlock(STUMP, CraftingRegistry.STUMPS.get("oak").get());
        h.setBlock(STUMP.west(), WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        h.setBlock(STUMP.east(), WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
        IItemHandler in = WorkCrates.supply(h.getLevel(), h.absolutePos(STUMP));
        for (ItemStack s : stock) ItemHandlerHelper.insertItem(in, s, false);
        WorkCrateBlock.setSample(h.getLevel(), h.absolutePos(STUMP.east()), order);
        return h.absolutePos(STUMP);
    }

    private static List<StationWork.Outcome> work(GameTestHelper h, BlockPos at) {
        Worker who = Worker.mob(h.spawn(EntityType.ARMOR_STAND, STUMP.south(2)), skill -> 1, stack -> stack);
        List<StationWork.Outcome> did = new ArrayList<>();
        for (int i = 0; i < STEPS; i++) {
            did.add(StationWork.step(h.getLevel(), at, who, WorkCrates.supply(h.getLevel(), at), WorkCrates.output(h.getLevel(), at)).outcome());
        }
        return did;
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    @GameTest(template = "room7")
    public static void aWorkerCraftsTheSampledRecipeIntoTheOutCrate(GameTestHelper h) {
        BlockPos at = station(h, new ItemStack(Items.STICK), new ItemStack(Items.OAK_PLANKS, 4));
        List<StationWork.Outcome> did = work(h, at);
        int sticks = count(WorkCrates.output(h.getLevel(), at), Items.STICK);
        // two sets of planks, so two crafts of four sticks; then nothing left to lay
        h.assertTrue(sticks == 8, "the out crate should hold 8 sticks, has " + sticks + " after " + did);
        h.assertTrue(count(WorkCrates.supply(h.getLevel(), at), Items.OAK_PLANKS) == 0, "every plank should be used");
        h.assertTrue(did.contains(StationWork.Outcome.STRUCK) && did.contains(StationWork.Outcome.TOOK), "it should craft and take: " + did);
        h.succeed();
    }

    @GameTest(template = "room7")
    public static void aWorkerRefusesAnotherStationsRecipe(GameTestHelper h) {
        var stew = h.getLevel().getRecipeManager().byKey(ResourceLocation.withDefaultNamespace("mushroom_stew")).orElse(null);
        h.assertTrue(stew != null, "the mushroom stew recipe is loaded");
        ResourceLocation owner = StationAssignments.INSTANCE.assign(stew, h.getLevel().registryAccess()).station();
        h.assertTrue(owner.equals(StationAssignments.PREP), "mushroom stew belongs to the prep table, not " + owner);
        BlockPos at = station(h, new ItemStack(Items.MUSHROOM_STEW),
                new ItemStack(Items.RED_MUSHROOM), new ItemStack(Items.BROWN_MUSHROOM), new ItemStack(Items.BOWL));
        if (!(h.getLevel().getBlockEntity(at) instanceof CraftingStumpBlockEntity stump)) {
            h.fail("no stump");
            return;
        }
        h.assertTrue(stump.next() instanceof Step.Blocked, "the stump should refuse the stew, wants " + stump.next());
        List<StationWork.Outcome> did = work(h, at);
        h.assertTrue(did.stream().allMatch(o -> o == StationWork.Outcome.BLOCKED), "every step should be refused: " + did);
        h.assertTrue(stump.gridEmpty(), "nothing should go on the grid");
        IItemHandler in = WorkCrates.supply(h.getLevel(), at);
        h.assertTrue(count(in, Items.RED_MUSHROOM) == 1 && count(in, Items.BROWN_MUSHROOM) == 1 && count(in, Items.BOWL) == 1,
                "the in crate should keep the stew's ingredients");
        h.succeed();
    }
}
