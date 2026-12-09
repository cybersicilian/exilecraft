package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile.rules.work.Stock;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.dressing.DressingRegistry;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The metal stock ladder's rungs (docs/progression/processing-ladders.md, metal stock; #2337), each against the recipe
 * of the machine above it: an iron ingot beats into Create's iron sheet on the stone anvil; at the bench vise an ingot
 * draws into the rolling mill's rods and a sheet into its wire, and a rod files into screws; the crank drawing bench
 * rolls a fed stack of ingots into sheets and draws sheets into wire. Worked by a townsperson-style worker, so no
 * calories enter. Tools are stand-ins (shears): which items hammer and file is the tags' business. Runs without Create,
 * Crafts &amp; Additions or a screw item skip with a warning.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StockGameTest {
    private static final BlockPos AT = new BlockPos(3, 2, 3);
    private static final BlockPos WORKER = new BlockPos(1, 2, 1);
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);

    private StockGameTest() {}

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

    /** False (and the test passed as skipped) when {@code ok} is false. */
    private static boolean present(GameTestHelper helper, boolean ok, String what) {
        if (ok) return true;
        ExileCore.LOGGER.warn("Stock GameTest skipped: {}", what);
        helper.succeed();
        return false;
    }

    @GameTest(template = "room7")
    public static void anIngotBeatsIntoAPlateOnTheStoneAnvil(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        if (!present(helper, MetalStock.beats(level, IRON), "no create:pressing recipe for an iron ingot")) return;
        helper.setBlock(AT, DressingRegistry.SPALLING_STONE.get().defaultBlockState());
        BlockPos pos = helper.absolutePos(AT);
        List<ItemStack> got = new ArrayList<>();
        Worker who = worker(helper, got);
        ItemStack sheet = MetalStock.pressed(level, IRON);
        helper.assertTrue(!Beating.lay(level, pos, new ItemStack(Items.STICK), who), "a stick doesn't beat");
        ItemStack ingots = new ItemStack(Items.IRON_INGOT, 2);
        helper.assertTrue(Beating.lay(level, pos, ingots, who), "the ingot goes on the anvil");
        helper.assertTrue(!Beating.lay(level, pos, ingots, who), "one ingot at a time");
        helper.assertTrue(ingots.getCount() == 1, "the ingot left the hand");
        ItemStack hammer = new ItemStack(Items.SHEARS);
        for (int i = 0; i < Stock.BEATING.strokes(); i++) helper.assertTrue(Beating.strike(level, pos, hammer, who), "blow " + i);
        int want = Stock.BEATING.yield(sheet.getCount());
        helper.assertTrue(count(got, sheet.getItem()) == want, "plates " + want + ", got " + count(got, sheet.getItem()));
        helper.assertTrue(hammer.getDamageValue() == 1, "the hammer wore by one");
        helper.assertTrue(!Beating.strike(level, pos, hammer, who), "nothing left to beat");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void theViseDrawsRodsAndWireAndFilesScrews(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        if (!present(helper, MetalStock.draws(level, IRON), "no createaddition:rolling recipe for an iron ingot")) return;
        helper.setBlock(AT, StockRegistry.BENCH_VISE.get().defaultBlockState());
        BlockPos pos = helper.absolutePos(AT);
        List<ItemStack> got = new ArrayList<>();
        Worker who = worker(helper, got);
        ItemStack rods = MetalStock.rolled(level, IRON);
        helper.assertTrue(!BenchViseBlock.clamp(level, pos, new ItemStack(Items.STICK), who), "a stick neither draws nor files");
        helper.assertTrue(BenchViseBlock.clamp(level, pos, IRON.copy(), who), "the ingot is clamped");
        helper.assertTrue(!BenchViseBlock.clamp(level, pos, IRON.copy(), who), "one piece at a time");
        for (int i = 0; i < Stock.DRAWING.strokes(); i++) helper.assertTrue(BenchViseBlock.draw(level, pos, who), "pull " + i);
        helper.assertTrue(count(got, rods.getItem()) == Stock.DRAWING.yield(rods.getCount()), "rods from the ingot");
        helper.assertTrue(!BenchViseBlock.draw(level, pos, who), "nothing left to draw");

        ItemStack sheet = MetalStock.pressed(level, IRON);
        ItemStack wire = sheet.isEmpty() ? ItemStack.EMPTY : MetalStock.rolled(level, sheet);
        if (!wire.isEmpty()) {
            helper.assertTrue(BenchViseBlock.clamp(level, pos, sheet.copy(), who), "the plate is clamped");
            for (int i = 0; i < Stock.DRAWING.strokes(); i++) BenchViseBlock.draw(level, pos, who);
            helper.assertTrue(count(got, wire.getItem()) == Stock.DRAWING.yield(wire.getCount()), "wire from the plate");
        }

        ItemStack rod = rods.copyWithCount(1);
        ItemStack screws = MetalStock.filed(rod);
        if (screws.isEmpty()) {
            ExileCore.LOGGER.warn("Stock GameTest: filing skipped ({} is not in #exile_core:metal_stock/rods, or #c:screws is empty)", rod);
            helper.succeed();
            return;
        }
        helper.assertTrue(BenchViseBlock.clamp(level, pos, rod, who), "the rod is clamped");
        helper.assertTrue(!BenchViseBlock.draw(level, pos, who), "a rod is filed, not drawn");
        ItemStack file = new ItemStack(Items.SHEARS);
        for (int i = 0; i < Stock.FILING.strokes(); i++) helper.assertTrue(BenchViseBlock.file(level, pos, file, who), "stroke " + i);
        helper.assertTrue(count(got, screws.getItem()) == Stock.SCREWS_PER_ROD, "screws from the rod, got " + count(got, screws.getItem()));
        helper.assertTrue(file.getDamageValue() == 1, "the file wore by one");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void theDrawingBenchRollsPlatesAndDrawsWire(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        if (!present(helper, MetalStock.beats(level, IRON), "no create:pressing recipe for an iron ingot")) return;
        helper.setBlock(AT, StockRegistry.DRAWING_BENCH.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        DrawingBenchBlockEntity bench = (DrawingBenchBlockEntity) helper.getBlockEntity(AT);
        IItemHandler side = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(AT), Direction.UP);
        if (side == null) throw new IllegalStateException("the bench has no item handler");
        helper.assertTrue(side.insertItem(0, new ItemStack(Items.STICK), false).getCount() == 1, "sticks don't go in");
        helper.assertTrue(side.insertItem(0, new ItemStack(Items.IRON_INGOT, 2), false).isEmpty(), "two ingots go in");
        helper.assertTrue(side.insertItem(1, new ItemStack(Items.IRON_INGOT), false).getCount() == 1, "nothing goes into the tray");
        helper.assertTrue(helper.getBlockState(AT).getValue(DrawingBenchBlock.LOADED), "the feed shows its load");
        Worker who = worker(helper, new ArrayList<>());
        for (int i = 0; i < 2 * Stock.CRANK_BENCH.strokes(); i++) helper.assertTrue(bench.stroke(who, ItemStack.EMPTY), "turn " + i);
        helper.assertTrue(!bench.stroke(who, ItemStack.EMPTY), "an empty feed doesn't turn");
        ItemStack sheet = MetalStock.pressed(level, IRON);
        int plates = 0;
        for (int i = 1; i < side.getSlots(); i++) {
            ItemStack s = side.extractItem(i, 64, false);
            if (s.is(sheet.getItem())) plates += s.getCount();
        }
        helper.assertTrue(plates == 2 * Stock.CRANK_BENCH.yield(sheet.getCount()), "two plates from two ingots, got " + plates);
        helper.assertTrue(!helper.getBlockState(AT).getValue(DrawingBenchBlock.LOADED), "the feed is bare again");

        ItemStack wire = MetalStock.rolled(level, sheet);
        if (wire.isEmpty()) {
            ExileCore.LOGGER.warn("Stock GameTest: bench wire skipped (no createaddition:rolling recipe for {})", sheet);
            helper.succeed();
            return;
        }
        helper.assertTrue(side.insertItem(0, sheet.copyWithCount(1), false).isEmpty(), "a plate goes in");
        for (int i = 0; i < Stock.CRANK_BENCH.strokes(); i++) helper.assertTrue(bench.stroke(who, ItemStack.EMPTY), "wire turn " + i);
        int drawn = 0;
        for (int i = 1; i < side.getSlots(); i++) {
            ItemStack s = side.extractItem(i, 64, false);
            if (s.is(wire.getItem())) drawn += s.getCount();
        }
        helper.assertTrue(drawn == Stock.CRANK_BENCH.yield(wire.getCount()), "wire from the plate, got " + drawn);
        helper.succeed();
    }
}
