package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile.rules.work.Stone;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The stone ladder's first rungs (#2335, docs/progression/processing-ladders.md § Stone): cobblestone laid on the
 * mason table is dressed to stone bricks by six chisel strokes, which the cutting menu can't do, and the chisel
 * wears by one; the face turns to carved; the crank stone saw cuts a fed stack into slabs with wet sand, leaves a
 * gravel every eighth block, and cuts tiles once its fence is set. Worked by a townsperson-style worker, so no
 * calories enter the test. The chisel is a stand-in (shears): which items chisel is the tag's business, and the
 * Tinkers chisel joins it from Exile Tinkers (#2333). The table is a stand-in too: the dressing doesn't ask which
 * block it lies on, the mason table's tag only routes the clicks and the townsfolk to it.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StoneLadderGameTest {
    private static final BlockPos AT = new BlockPos(3, 2, 3);
    private static final BlockPos WORKER = new BlockPos(1, 2, 1);

    private StoneLadderGameTest() {}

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

    /** Extra stonecutting recipes can add a polished face before brick, or a different block for the same finish. */
    private static Item select(GameTestHelper helper, ServerLevel level, BlockPos pos, StoneDressing.Face face) {
        ItemStack wanted = StoneDressing.cut(level, new ItemStack(Items.STONE), face.word);
        helper.assertTrue(!wanted.isEmpty(), "no loaded stonecutting recipe for " + face);
        for (int i = 0; i < StoneDressing.Face.values().length; i++) {
            if (MasonTable.product(level, pos).is(wanted.getItem())) return wanted.getItem();
            helper.assertTrue(MasonTable.turn(level, pos), "could not turn to " + face);
        }
        throw new net.minecraft.gametest.framework.GameTestAssertException("missing face " + face + " for " + wanted);
    }

    @GameTest(template = "room7")
    public static void cobblestoneDressesToBricksAtTheMasonTable(GameTestHelper helper) {
        helper.setBlock(AT, Blocks.SMOOTH_STONE.defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(AT);
        List<ItemStack> got = new ArrayList<>();
        Worker who = worker(helper, got);
        ItemStack cobble = new ItemStack(Items.COBBLESTONE, 2);
        helper.assertTrue(!MasonTable.lay(level, pos, new ItemStack(Items.DIRT), who), "dirt is no stone to dress");
        helper.assertTrue(MasonTable.lay(level, pos, cobble, who), "the cobblestone goes on the table");
        helper.assertTrue(!MasonTable.lay(level, pos, cobble, who), "one block at a time");
        helper.assertTrue(cobble.getCount() == 1, "the block left the hand");
        Item brick = select(helper, level, pos, StoneDressing.Face.BRICK);
        ItemStack chisel = new ItemStack(Items.SHEARS);
        for (int i = 0; i < Stone.MASON_TABLE.strokes(); i++) helper.assertTrue(MasonTable.chisel(level, pos, chisel, who), "stroke " + i);
        helper.assertTrue(got.size() == 1 && count(got, brick) == 1, "expected one " + brick + ", got " + got);
        helper.assertTrue(chisel.getDamageValue() == 1, "the chisel wore by one");
        helper.assertTrue(!MasonTable.chisel(level, pos, chisel, who), "nothing left to dress");
        helper.assertTrue(MasonTable.tellAt(level, pos) == null, "a bare table reads nothing at rest");
        MasonTable.lay(level, pos, cobble, who);
        helper.assertTrue(MasonTable.tellAt(level, pos) != null, "a laid block reads its dial at rest (#2681)");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void theFaceTurnsToCarved(GameTestHelper helper) {
        helper.setBlock(AT, Blocks.SMOOTH_STONE.defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(AT);
        List<ItemStack> got = new ArrayList<>();
        Worker who = worker(helper, got);
        helper.assertTrue(!MasonTable.turn(level, pos), "nothing laid, nothing to turn");
        helper.assertTrue(MasonTable.lay(level, pos, new ItemStack(Items.STONE), who), "the stone goes on the table");
        ItemStack chisel = new ItemStack(Items.SHEARS);
        select(helper, level, pos, StoneDressing.Face.BRICK);
        helper.assertTrue(MasonTable.chisel(level, pos, chisel, who), "a first stroke");
        helper.assertTrue(MasonTable.turn(level, pos), "the face turns");
        ItemStack carved = StoneDressing.cut(level, new ItemStack(Items.STONE), StoneDressing.Face.CARVED.word);
        helper.assertTrue(!carved.isEmpty() && MasonTable.product(level, pos).is(carved.getItem()),
                "brick turns to carved, got " + MasonTable.product(level, pos));
        for (int i = 0; i < Stone.MASON_TABLE.strokes() - 1; i++) MasonTable.chisel(level, pos, chisel, who);
        helper.assertTrue(got.isEmpty(), "turning the face started the strokes over");
        MasonTable.chisel(level, pos, chisel, who);
        helper.assertTrue(got.size() == 1 && count(got, carved.getItem()) == 1, "one carved block");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void theCrankStoneSawCutsAWetStack(GameTestHelper helper) {
        helper.setBlock(AT, StoneRegistry.CRANK_STONE_SAW.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        CrankStoneSawBlockEntity saw = (CrankStoneSawBlockEntity) helper.getBlockEntity(AT);
        IItemHandler side = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(AT), Direction.UP);
        if (side == null) throw new IllegalStateException("the saw has no item handler");
        helper.assertTrue(side.insertItem(CrankStoneSawBlockEntity.BED, new ItemStack(Items.STICK), false).getCount() == 1, "sticks don't go on the bed");
        helper.assertTrue(side.insertItem(CrankStoneSawBlockEntity.BED, new ItemStack(Items.STONE, 8), false).isEmpty(), "eight stone go on");
        helper.assertTrue(helper.getBlockState(AT).getValue(CrankStoneSawBlock.LOADED), "the bed shows its load");
        List<ItemStack> got = new ArrayList<>();
        Worker who = worker(helper, got);
        helper.assertTrue(!saw.stroke(who, ItemStack.EMPTY), "no grit, no cut");
        helper.assertTrue(side.insertItem(CrankStoneSawBlockEntity.SAND, new ItemStack(Items.SAND, 2), false).isEmpty(), "sand goes in");
        helper.assertTrue(!saw.stroke(who, ItemStack.EMPTY), "dry, no cut");
        helper.assertTrue(saw.offer(who, new ItemStack(Items.WATER_BUCKET)), "the trough takes a bucket");
        for (int i = 0; i < 8 * Stone.CRANK_STONE_SAW.strokes(); i++) helper.assertTrue(saw.stroke(who, ItemStack.EMPTY), "turn " + i);
        helper.assertTrue(!saw.stroke(who, ItemStack.EMPTY), "an empty bed doesn't turn");
        int slabs = 0, gravel = 0;
        for (int i = CrankStoneSawBlockEntity.TRAY_FROM; i < side.getSlots(); i++) {
            ItemStack s = side.extractItem(i, 64, false);
            if (s.is(Items.STONE_SLAB)) slabs += s.getCount();
            if (s.is(Items.GRAVEL)) gravel += s.getCount();
        }
        helper.assertTrue(slabs == 16, "sixteen slabs from eight stone, got " + slabs);
        helper.assertTrue(gravel == 1, "a gravel of offcuts from eight blocks, got " + gravel);
        helper.assertTrue(side.getStackInSlot(CrankStoneSawBlockEntity.SAND).getCount() == 1, "eight cuts spent one sand");

        side.insertItem(CrankStoneSawBlockEntity.BED, new ItemStack(Items.COBBLED_DEEPSLATE), false);
        saw.toggle(who);
        helper.assertTrue(saw.tiles() && saw.product().is(Items.DEEPSLATE_TILES), "the fence set to tiles, got " + saw.product());
        for (int i = 0; i < Stone.CRANK_STONE_SAW.strokes(); i++) helper.assertTrue(saw.stroke(who, ItemStack.EMPTY), "tile turn " + i);
        helper.assertTrue(side.extractItem(CrankStoneSawBlockEntity.TRAY_FROM, 64, false).is(Items.DEEPSLATE_TILES), "a tile came out");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void pipesFillTheTrough(GameTestHelper helper) {
        helper.setBlock(AT, StoneRegistry.CRANK_STONE_SAW.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        IFluidHandler pipe = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(AT), Direction.UP);
        if (pipe == null) throw new IllegalStateException("the saw has no fluid handler");
        helper.assertTrue(pipe.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "no lava in the trough");
        helper.assertTrue(pipe.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "a bucket by pipe");
        int took = pipe.fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(took == 3000, "the trough holds four buckets, took " + took);
        helper.assertTrue(pipe.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "nothing drains out");
        CrankStoneSawBlockEntity saw = (CrankStoneSawBlockEntity) helper.getBlockEntity(AT);
        helper.assertTrue(!saw.offer(worker(helper, new ArrayList<>()), new ItemStack(Items.WATER_BUCKET)), "a full trough takes no bucket");
        helper.succeed();
    }
}
