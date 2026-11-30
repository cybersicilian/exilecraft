package com.cybersicilian.exile_core.worktop;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

/** A piston that pushes a loaded fletching table leaves no display floating behind; the item drops instead (#437). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WorktopGameTest {
    private static final BlockPos PISTON = new BlockPos(0, 2, 3);
    private static final BlockPos TABLE = PISTON.east();

    private WorktopGameTest() {}

    @GameTest(template = "empty")
    public static void aPistonPushDropsWhatLiesOnTop(GameTestHelper helper) {
        helper.setBlock(PISTON, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        helper.setBlock(TABLE, Blocks.FLETCHING_TABLE);
        Worktop.place(helper.getLevel(), helper.absolutePos(TABLE), "feather", new ItemStack(Items.FEATHER),
                new Vector3f());
        if (Worktop.items(helper.getLevel(), helper.absolutePos(TABLE)).size() != 1) {
            helper.fail("The feather did not go on the table");
            return;
        }
        helper.setBlock(PISTON.below(), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.FLETCHING_TABLE, TABLE.east());
            AABB around = new AABB(helper.absolutePos(TABLE)).inflate(3);
            int displays = helper.getLevel().getEntitiesOfClass(Display.ItemDisplay.class, around,
                    d -> d.getPersistentData().contains(Worktop.TAG)).size();
            helper.assertTrue(displays == 0, displays + " worktop displays left after the push");
            boolean dropped = !helper.getLevel().getEntities(EntityType.ITEM, around,
                    e -> e.getItem().is(Items.FEATHER)).isEmpty();
            helper.assertTrue(dropped, "The feather was not dropped");
        });
    }

    /** A plain piston pulls nothing back as it retracts, so what lies on the table in front of its head stays put. */
    @GameTest(template = "empty")
    public static void aPlainPistonRetractingLeavesTheItems(GameTestHelper helper) {
        BlockPos head = PISTON.east(), table = head.east();
        helper.setBlock(table, Blocks.FLETCHING_TABLE);
        Worktop.place(helper.getLevel(), helper.absolutePos(table), "feather", new ItemStack(Items.FEATHER), new Vector3f());
        helper.setBlock(head, Blocks.PISTON_HEAD.defaultBlockState().setValue(PistonHeadBlock.FACING, Direction.EAST));
        // Extended with no power: it retracts as soon as it is placed.
        helper.setBlock(PISTON, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST)
                .setValue(PistonBaseBlock.EXTENDED, true));
        helper.runAfterDelay(10, () -> {
            helper.assertBlockPresent(Blocks.AIR, head);
            helper.assertBlockPresent(Blocks.FLETCHING_TABLE, table);
            int left = Worktop.items(helper.getLevel(), helper.absolutePos(table)).size();
            if (left != 1) helper.fail("The retracting piston took the feather off the table (" + left + " left)");
            else helper.succeed();
        });
    }
}
