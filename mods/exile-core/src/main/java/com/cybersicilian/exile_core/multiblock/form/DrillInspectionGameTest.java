package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Inspect actual native storage and the first blocked scan column without mining. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DrillInspectionGameTest {
    private DrillInspectionGameTest() {}

    @GameTest(template = "empty", batch = "drill_inspection")
    public static void blockedColumnAndFullSpoil(GameTestHelper h) {
        var world = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 5, 7));
        var drill = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("oritech:deep_drill_block"))
                .orElseThrow().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        world.setBlockAndUpdate(root, drill);
        var owner = world.getBlockEntity(root);
        var obstruction = root.offset(0, -1, 1);
        world.setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
        var storage = world.getCapability(Capabilities.ItemHandler.BLOCK, root, Direction.NORTH);
        h.assertTrue(storage instanceof IItemHandlerModifiable && storage.getSlots() == 1, "native spoil slot missing");
        var modifiable = (IItemHandlerModifiable) storage;
        modifiable.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
        var reading = DrillService.inspect(owner, Direction.NORTH);
        String position = "(" + obstruction.getX() + ", " + obstruction.getY() + ", " + obstruction.getZ() + ")";
        h.assertTrue(reading != null && reading.contains("full (native work stops)")
                && reading.contains(position + " (minecraft:stone)"), "full stock or obstruction not reported");
        h.assertTrue(storage.getStackInSlot(0).getCount() == 64 && world.getBlockState(obstruction).is(Blocks.STONE),
                "inspection changed stock or obstruction");
        modifiable.setStackInSlot(0, ItemStack.EMPTY);
        world.setBlockAndUpdate(obstruction, Blocks.AIR.defaultBlockState());
        reading = DrillService.inspect(owner, Direction.NORTH);
        h.assertTrue(reading != null && reading.contains("Native spoil slot: empty")
                && !reading.contains(position + " (minecraft:stone)"), "cleared conditions still reported");
        h.succeed();
    }
}
