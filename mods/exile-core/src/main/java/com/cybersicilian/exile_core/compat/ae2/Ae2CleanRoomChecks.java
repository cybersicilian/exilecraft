package com.cybersicilian.exile_core.compat.ae2;

import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.blockentity.misc.InscriberRecipes;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.cybersicilian.exile.rules.CleanRoom.Test;
import com.cybersicilian.exile.rules.CleanRoom.Verdict;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestRooms;
import com.cybersicilian.exile_core.world.CleanRooms;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/**
 * The body of {@link Ae2BeamGameTest#inscriberMakesNoProcessorOutsideACleanRoom} (#450, {@code InscriberCleanRoomMixin});
 * only loaded when AE2 is. An inscriber in a sealed stone box (not clean: no filter, stone walls) loaded for a logic
 * processor has no task, though AE2 finds the recipe; loaded for printed silicon (not a precision part) it has one.
 * In a room the clean room data calls clean ({@link TestRooms#cleanBox}, #3038) the logic processor has its task;
 * that room's filter is Create's encased fan, so that case needs Create in the run too ({@code -PwithMagic}).
 */
final class Ae2CleanRoomChecks {
    private static final int TOP = 0, BOTTOM = 1, MIDDLE = 2;

    private Ae2CleanRoomChecks() {}

    static void inscriberMakesNoProcessorOutsideACleanRoom(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        try {
            TestRooms.stoneBox(level, o);
            BlockPos at = o.offset(TestRooms.MACHINE);
            InscriberBlockEntity inscriber = inscriber(level, at);
            h.assertFalse(CleanRooms.judge(level, at).clean(), "a stone box with no filter judged clean");

            loadLogicProcessor(h, level, inscriber);
            h.assertTrue(inscriber.getTask() == null, "the inscriber took a logic processor task outside a clean room");

            ItemStack press = AEItems.SILICON_PRESS.stack(), silicon = AEItems.SILICON.stack();
            h.assertTrue(InscriberRecipes.findRecipe(level, silicon, press, ItemStack.EMPTY, true) != null,
                    "AE2 has no inscriber recipe for printed silicon");
            load(inscriber, press, ItemStack.EMPTY, silicon);
            h.assertTrue(inscriber.getTask() != null, "the inscriber refused printed silicon, which needs no clean room");
            h.succeed();
        } finally {
            TestRooms.clear(level, o);
        }
    }

    /** The pass case (#3038): in a room the clean room data calls clean, the inscriber takes the logic processor. */
    static void inscriberMakesAProcessorInACleanRoom(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        try {
            Optional<String> cannot = TestRooms.cleanBox(level, o);
            if (cannot.isPresent()) { // the filter's mod is not in this run: skip, with the reason in the log
                ExileCore.LOGGER.info("inscriberMakesAProcessorInACleanRoom skipped: can't build a clean room in this run: {}", cannot.get());
                h.succeed();
                return;
            }
            BlockPos at = o.offset(TestRooms.MACHINE);
            InscriberBlockEntity inscriber = inscriber(level, at);
            Verdict verdict = CleanRooms.judge(level, at);
            h.assertTrue(verdict.clean(), "the clean box failed " + verdict.failed().map(Test::id).orElse("?") + ": " + verdict);

            loadLogicProcessor(h, level, inscriber);
            h.assertTrue(inscriber.getTask() != null, "the inscriber refused a logic processor in a clean room");
            h.succeed();
        } finally {
            TestRooms.clear(level, o);
        }
    }

    private static InscriberBlockEntity inscriber(ServerLevel level, BlockPos at) {
        level.setBlock(at, AEBlocks.INSCRIBER.block().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof InscriberBlockEntity inscriber) return inscriber;
        throw new GameTestAssertException("no inscriber block entity at " + at);
    }

    /** Loads printed logic, redstone and printed silicon, after checking AE2 has that recipe. */
    private static void loadLogicProcessor(GameTestHelper h, ServerLevel level, InscriberBlockEntity inscriber) {
        ItemStack top = AEItems.LOGIC_PROCESSOR_PRINT.stack(), bottom = AEItems.SILICON_PRINT.stack();
        ItemStack middle = new ItemStack(Items.REDSTONE);
        h.assertTrue(InscriberRecipes.findRecipe(level, middle, top, bottom, true) != null,
                "AE2 has no inscriber recipe for a logic processor (printed logic, redstone, printed silicon)");
        load(inscriber, top, bottom, middle);
    }

    /** Sets the three input slots; each change drops the inscriber's cached task. */
    private static void load(InscriberBlockEntity inscriber, ItemStack top, ItemStack bottom, ItemStack middle) {
        var inv = inscriber.getInternalInventory();
        inv.setItemDirect(TOP, top.copy());
        inv.setItemDirect(BOTTOM, bottom.copy());
        inv.setItemDirect(MIDDLE, middle.copy());
    }
}
