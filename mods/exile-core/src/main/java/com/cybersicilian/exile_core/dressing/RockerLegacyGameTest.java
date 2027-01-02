package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile.rules.work.Dressing;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.work.HeldPieceBlockEntity;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import com.cybersicilian.exile_core.worktop.Worktop;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

/** Legacy worktop migration keeps one piece and its unfinished work. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RockerLegacyGameTest {
    private static final BlockPos AT = new BlockPos(3, 2, 3);
    private RockerLegacyGameTest() {}

    @GameTest(template = "room7")
    public static void legacyWorkMovesOnce(GameTestHelper helper) {
        helper.setBlock(AT, DressingRegistry.ROCKER_BOX.get());
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(AT);
        HeldPieceBlockEntity box = (HeldPieceBlockEntity) helper.getBlockEntity(AT);
        Worktop.place(level, pos, "ore", new ItemStack(Items.RAW_IRON), new Vector3f());
        int progress = Dressing.ROCKER_BOX.strokes() - 1;
        Worktop.work(level, pos, "ore", progress);
        RockerBoxBlock.WORK.next(level, pos); // Resolves the old worktop slot.
        helper.assertTrue(box.piece().is(Items.RAW_IRON) && box.piece().getCount() == 1, "one legacy piece moved");
        helper.assertTrue(box.worked() == progress && Worktop.get(level, pos, "ore").isEmpty(), "work moved with the piece");
        RockerBoxBlock.WORK.next(level, pos);
        helper.assertTrue(box.worked() == progress && Worktop.items(level, pos).isEmpty(), "repeat does not duplicate or reset");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void migratedOreFinishesOnce(GameTestHelper helper) {
        helper.setBlock(AT, DressingRegistry.ROCKER_BOX.get());
        helper.setBlock(AT.east(), Blocks.WATER.defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(AT);
        ItemStack crushed = OreDressing.handBroken(level, new ItemStack(Items.RAW_IRON));
        ItemStack heavy = OreDressing.handWashed(level, crushed);
        helper.assertTrue(!crushed.isEmpty() && !heavy.isEmpty(), "Create crushing and washing recipes must be installed");
        Worktop.place(level, pos, "ore", crushed.copyWithCount(1), new Vector3f());
        Worktop.work(level, pos, "ore", Dressing.ROCKER_BOX.strokes() - 1);
        List<ItemStack> received = new ArrayList<>();
        Worker worker = Worker.mob(helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(1, 2, 1)), skill -> 1, stack -> {
            received.add(stack.copy());
            return ItemStack.EMPTY;
        });
        helper.assertTrue(RockerBoxBlock.rock(level, pos, worker), "one remaining rock completes the migrated ore");
        int count = received.stream().filter(stack -> stack.is(heavy.getItem())).mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(count == Dressing.ROCKER_BOX.yield(heavy.getCount()), "one native washing result");
        helper.assertTrue(!RockerBoxBlock.rock(level, pos, worker) && Worktop.items(level, pos).isEmpty(), "no second result or legacy piece");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void occupiedBoxDoesNotConsumeLegacyPiece(GameTestHelper helper) {
        helper.setBlock(AT, DressingRegistry.ROCKER_BOX.get());
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(AT);
        HeldPieceBlockEntity box = (HeldPieceBlockEntity) helper.getBlockEntity(AT);
        box.put(new ItemStack(Items.RAW_GOLD));
        box.work(1);
        Worktop.place(level, pos, "ore", new ItemStack(Items.RAW_IRON), new Vector3f());
        Worktop.work(level, pos, "ore", 2);
        RockerBoxBlock.WORK.next(level, pos);
        helper.assertTrue(box.piece().is(Items.RAW_GOLD) && box.worked() == 1, "existing owner unchanged");
        helper.assertTrue(Worktop.get(level, pos, "ore").is(Items.RAW_IRON) && Worktop.worked(level, pos, "ore") == 2, "legacy piece stays intact");
        helper.succeed();
    }
}
