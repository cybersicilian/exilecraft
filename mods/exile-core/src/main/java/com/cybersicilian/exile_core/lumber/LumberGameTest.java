package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile.rules.work.Lumber;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The wood ladder's first rungs (docs/progression/processing-ladders.md): a log on the sawhorse saws into six oak
 * planks after five strokes and wears the saw by one; logs fed to the crank sawmill through its item handler come out
 * of its tray as planks after four turns each, and the carriage takes nothing that doesn't saw. Worked by a
 * townsperson-style worker, so no calories or hunger enter the test. The saw is a stand-in (shears): which items saw
 * is the tag's business, and the Tinkers saw joins it from Exile Tinkers.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LumberGameTest {
    private static final BlockPos AT = new BlockPos(3, 2, 3);
    private static final BlockPos WORKER = new BlockPos(1, 2, 1);

    private LumberGameTest() {}

    private static Worker worker(GameTestHelper helper, List<ItemStack> got) {
        Villager body = helper.spawnWithNoFreeWill(EntityType.VILLAGER, WORKER);
        return Worker.mob(body, skill -> 1, s -> {
            got.add(s.copy());
            return ItemStack.EMPTY;
        });
    }

    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = "room7")
    public static void aLogSawsIntoSixPlanksOnTheSawhorse(GameTestHelper helper) {
        helper.setBlock(AT, LumberRegistry.SAWHORSE.get().defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(AT);
        List<ItemStack> got = new ArrayList<>();
        Worker who = worker(helper, got);
        ItemStack logs = new ItemStack(Items.OAK_LOG, 2);
        helper.assertTrue(SawhorseBlock.lay(level, pos, logs, who), "the log goes on the horse");
        helper.assertTrue(!SawhorseBlock.lay(level, pos, logs, who), "one log at a time");
        helper.assertTrue(logs.getCount() == 1, "the log left the hand");
        ItemStack saw = new ItemStack(Items.SHEARS);
        for (int i = 0; i < Lumber.SAWHORSE.strokes(); i++) helper.assertTrue(SawhorseBlock.saw(level, pos, saw, who), "stroke " + i);
        helper.assertTrue(count(got, Items.OAK_PLANKS) == 6, "six planks, got " + count(got, Items.OAK_PLANKS));
        helper.assertTrue(saw.getDamageValue() == 1, "the saw wore by one");
        helper.assertTrue(!SawhorseBlock.saw(level, pos, saw, who), "nothing left to saw");
        helper.assertTrue(!SawhorseBlock.lay(level, pos, new ItemStack(Items.STICK), who), "a stick is no log");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void theCrankSawmillRipsAFedStack(GameTestHelper helper) {
        helper.setBlock(AT, LumberRegistry.CRANK_SAWMILL.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.NORTH));
        CrankSawmillBlockEntity mill = (CrankSawmillBlockEntity) helper.getBlockEntity(AT);
        IItemHandler side = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(AT), Direction.UP);
        if (side == null) throw new IllegalStateException("the mill has no item handler");
        helper.assertTrue(side.insertItem(0, new ItemStack(Items.STICK), false).getCount() == 1, "sticks don't go on the carriage");
        helper.assertTrue(side.insertItem(0, new ItemStack(Items.SPRUCE_LOG, 2), false).isEmpty(), "two logs go on");
        helper.assertTrue(side.insertItem(1, new ItemStack(Items.SPRUCE_LOG), false).getCount() == 1, "nothing goes into the tray");
        helper.assertTrue(helper.getBlockState(AT).getValue(CrankSawmillBlock.LOADED), "the carriage shows its load");
        List<ItemStack> got = new ArrayList<>();
        Worker who = worker(helper, got);
        for (int i = 0; i < 2 * Lumber.CRANK_SAWMILL.strokes(); i++) helper.assertTrue(mill.stroke(who, ItemStack.EMPTY), "turn " + i);
        helper.assertTrue(!mill.stroke(who, ItemStack.EMPTY), "an empty carriage doesn't turn");
        helper.assertTrue(side.extractItem(0, 64, false).isEmpty(), "logs never come out through the handler");
        int planks = 0;
        for (int i = 1; i < side.getSlots(); i++) {
            ItemStack s = side.extractItem(i, 64, false);
            if (s.is(Items.SPRUCE_PLANKS)) planks += s.getCount();
        }
        helper.assertTrue(planks == 12, "twelve planks from two logs, got " + planks);
        helper.assertTrue(!helper.getBlockState(AT).getValue(CrankSawmillBlock.LOADED), "the carriage is bare again");
        helper.succeed();
    }
}
