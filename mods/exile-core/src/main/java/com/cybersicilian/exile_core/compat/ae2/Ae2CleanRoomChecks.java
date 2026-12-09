package com.cybersicilian.exile_core.compat.ae2;

import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.blockentity.misc.InscriberRecipes;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.cybersicilian.exile_core.world.CleanRooms;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The body of {@link Ae2BeamGameTest#inscriberMakesNoProcessorOutsideACleanRoom} (#450, {@code InscriberCleanRoomMixin});
 * only loaded when AE2 is. An inscriber in a sealed stone box (not clean: no filter, stone walls) loaded for a logic
 * processor has no task, though AE2 finds the recipe; loaded for printed silicon (not a precision part) it has one.
 * The clean case's numbers are the rule's own tests ({@code libs/exile-rules} {@code CleanRoomTest}).
 */
final class Ae2CleanRoomChecks {
    private static final int TOP = 0, BOTTOM = 1, MIDDLE = 2;

    private Ae2CleanRoomChecks() {}

    static void inscriberMakesNoProcessorOutsideACleanRoom(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        try {
            stoneBox(level, o);
            BlockPos at = o.offset(2, 1, 2);
            level.setBlock(at, AEBlocks.INSCRIBER.block().defaultBlockState(), Block.UPDATE_ALL);
            if (!(level.getBlockEntity(at) instanceof InscriberBlockEntity inscriber)) {
                h.fail("no inscriber block entity at " + at);
                return;
            }
            h.assertTrue(!CleanRooms.judge(level, at).clean(), "a stone box with no filter judged clean");

            ItemStack top = AEItems.LOGIC_PROCESSOR_PRINT.stack(), bottom = AEItems.SILICON_PRINT.stack();
            ItemStack middle = new ItemStack(Items.REDSTONE);
            h.assertTrue(InscriberRecipes.findRecipe(level, middle, top, bottom, true) != null,
                    "AE2 has no inscriber recipe for a logic processor (printed logic, redstone, printed silicon)");
            load(inscriber, top, bottom, middle);
            h.assertTrue(inscriber.getTask() == null, "the inscriber took a logic processor task outside a clean room");

            ItemStack press = AEItems.SILICON_PRESS.stack(), silicon = AEItems.SILICON.stack();
            h.assertTrue(InscriberRecipes.findRecipe(level, silicon, press, ItemStack.EMPTY, true) != null,
                    "AE2 has no inscriber recipe for printed silicon");
            load(inscriber, press, ItemStack.EMPTY, silicon);
            h.assertTrue(inscriber.getTask() != null, "the inscriber refused printed silicon, which needs no clean room");
            h.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(o, o.offset(4, 4, 4))) level.removeBlock(p, false);
        }
    }

    /** Sets the three input slots; each change drops the inscriber's cached task. */
    private static void load(InscriberBlockEntity inscriber, ItemStack top, ItemStack bottom, ItemStack middle) {
        var inv = inscriber.getInternalInventory();
        inv.setItemDirect(TOP, top.copy());
        inv.setItemDirect(BOTTOM, bottom.copy());
        inv.setItemDirect(MIDDLE, middle.copy());
    }

    /** A stone box 3x3x3 inside with one iron door: sealed, but not clean. */
    private static void stoneBox(ServerLevel level, BlockPos o) {
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(4, 4, 4))) {
            boolean shell = p.getX() == o.getX() || p.getX() == o.getX() + 4 || p.getY() == o.getY() || p.getY() == o.getY() + 4
                    || p.getZ() == o.getZ() || p.getZ() == o.getZ() + 4;
            level.setBlock(p, shell ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockPos door = o.offset(2, 1, 0);
        level.setBlock(door, Blocks.IRON_DOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(door.above(), Blocks.IRON_DOOR.defaultBlockState()
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
    }
}
