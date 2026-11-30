package com.cybersicilian.exile_tinkers.station;

import com.cybersicilian.exile_core.work.StationWork;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Station work on the worktops (docs/station-work.md, #692): a worker that isn't a player fletches arrows and grinds
 * a pickaxe apart from a supply into an output, one {@link StationWork#step} at a time, through the calls the
 * player's clicks make. What it makes lies on the block until it takes it into the output.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class WorktopWorkGameTest {
    private static final BlockPos STATION = new BlockPos(1, 1, 1);

    private WorktopWorkGameTest() {
    }

    private static Worker worker(GameTestHelper helper) {
        return Worker.mob(helper.spawn(EntityType.ARMOR_STAND, STATION.east(2)), skill -> 1, stack -> stack);
    }

    private static ItemStackHandler supply(ItemStack... stacks) {
        ItemStackHandler h = new ItemStackHandler(9);
        for (int i = 0; i < stacks.length; i++) {
            h.setStackInSlot(i, stacks[i]);
        }
        return h;
    }

    /** Works {@code steps} steps; returns what the output holds after. */
    private static List<ItemStack> work(GameTestHelper helper, IItemHandler in, int steps) {
        Worker who = worker(helper);
        ItemStackHandler out = new ItemStackHandler(9);
        for (int i = 0; i < steps; i++) {
            StationWork.step(helper.getLevel(), helper.absolutePos(STATION), who, in, out);
        }
        List<ItemStack> got = new ArrayList<>();
        for (int i = 0; i < out.getSlots(); i++) {
            if (!out.getStackInSlot(i).isEmpty()) got.add(out.getStackInSlot(i));
        }
        return got;
    }

    private static boolean empty(IItemHandler h) {
        for (int i = 0; i < h.getSlots(); i++) {
            if (!h.getStackInSlot(i).isEmpty()) return false;
        }
        return true;
    }

    @GameTest(template = "empty")
    public static void aWorkerFletchesArrowsFromItsSupply(GameTestHelper helper) {
        helper.setBlock(STATION, Blocks.FLETCHING_TABLE);
        ItemStackHandler in = supply(StationGameTest.part("fletching", "tconstruct:feather", helper),
                StationGameTest.part("arrow_head", "tconstruct:flint", helper),
                StationGameTest.part("arrow_shaft", "tconstruct:wood", helper));
        // Three parts in, one fletch, the arrows out; the rest find nothing to do.
        List<ItemStack> out = work(helper, in, 8);
        helper.assertTrue(empty(in), "every part went on the table");
        helper.assertTrue(Worktop.items(helper.getLevel(), helper.absolutePos(STATION)).isEmpty(), "the table is clear");
        helper.assertTrue(out.size() == 1, "one stack of arrows out, got " + out);
        ItemStack arrows = out.getFirst();
        helper.assertTrue(arrows.is(BuiltInRegistries.ITEM.get(FletchingTable.ARROW)), "a Tinkers arrow");
        helper.assertTrue(arrows.getCount() == FletchingTable.ARROWS_PER_SET, "a full set of arrows");
        StationGameTest.assertMaterials(helper, ToolStack.from(arrows).getMaterials(), "tconstruct:flint",
                "tconstruct:wood", "tconstruct:feather");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aWorkerGrindsAPickaxeIntoItsParts(GameTestHelper helper) {
        helper.setBlock(STATION, Blocks.GRINDSTONE);
        ItemStackHandler in = supply(StationGameTest.pickaxe(helper));
        // One load, the cranks, three parts out.
        List<ItemStack> parts = work(helper, in, 1 + Grindstone.CRANKS + 3 + 2);
        helper.assertTrue(empty(in), "the pickaxe went on the wheel");
        helper.assertTrue(Worktop.items(helper.getLevel(), helper.absolutePos(STATION)).isEmpty(), "the wheel is clear");
        helper.assertTrue(parts.size() == 3, "head, handle and binding out, got " + parts);
        StationGameTest.assertPart(helper, parts, "pick_head", "tconstruct:copper");
        StationGameTest.assertPart(helper, parts, "tool_handle", "tconstruct:wood");
        StationGameTest.assertPart(helper, parts, "tool_binding", "tconstruct:string");
        helper.succeed();
    }
}
