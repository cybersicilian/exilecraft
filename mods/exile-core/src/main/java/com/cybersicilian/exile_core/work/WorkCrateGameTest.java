package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pottery.KilnHatchBlock;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The Work Crate (docs/station-work.md, #688): a chute fills an <i>in</i> crate set against a kiln hatch, and the
 * crate is the hatch's supply; a crate away from any station takes nothing (the chest rule); an <i>out</i> crate is
 * emptied by a chute and never filled by one. (Hoppers move nothing in the pack, #959.)
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WorkCrateGameTest {
    /** The hatch in the north wall of a brick box from z=1 to z=5, so the crate can stand in front of it at z=0. */
    private static final BlockPos HATCH = new BlockPos(2, 3, 1);
    private static final BlockPos FRONT = new BlockPos(2, 3, 0);

    private WorkCrateGameTest() {}

    private static void kiln(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++)
            for (int y = 1; y <= 5; y++)
                for (int z = 1; z <= 5; z++) {
                    boolean inside = x >= 1 && x <= 3 && y >= 2 && y <= 4 && z >= 2 && z <= 4;
                    helper.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : PotteryRegistry.KILN_BRICKS.get());
                }
        helper.setBlock(HATCH, PotteryRegistry.KILN_HATCH.get().defaultBlockState().setValue(KilnHatchBlock.FACING, Direction.NORTH));
    }

    private static WorkCrateBlockEntity crate(GameTestHelper helper, BlockPos at, WorkMark mark) {
        helper.setBlock(at, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, mark));
        return (WorkCrateBlockEntity) helper.getBlockEntity(at);
    }

    /**
     * What a chute or funnel on {@code side} of the block at {@code at} sees: its item handler. Hoppers move nothing in
     * the pack (#959), so the tests move items through the same capability Create's logistics use.
     */
    private static IItemHandler side(GameTestHelper helper, BlockPos at, Direction side) {
        IItemHandler h = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(at), side);
        if (h == null) throw new IllegalStateException("no item handler at " + at + " from " + side);
        return h;
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    @GameTest(template = "room7")
    public static void aChuteFillsAnInCrateAgainstAKilnHatch(GameTestHelper helper) {
        kiln(helper);
        crate(helper, FRONT, WorkMark.IN);
        BlockPos hatch = helper.absolutePos(HATCH);
        helper.assertTrue(WorkCrates.station(helper.getLevel(), helper.absolutePos(FRONT)).filter(hatch::equals).isPresent(),
                "A crate in front of a kiln hatch should serve the hatch");
        ItemStack rest = ItemHandlerHelper.insertItem(side(helper, FRONT, Direction.UP), new ItemStack(Items.SAND, 4), false);
        helper.assertTrue(rest.isEmpty(), "an in crate takes sand from above, left " + rest);
        IItemHandler supply = WorkCrates.supply(helper.getLevel(), hatch);
        helper.assertTrue(count(supply, Items.SAND) == 4, "the hatch's supply should hold the 4 sand, has " + count(supply, Items.SAND));
        helper.assertTrue(count(WorkCrates.output(helper.getLevel(), hatch), Items.SAND) == 0, "an in crate is not output");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void aCrateAwayFromAStationTakesNothing(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        WorkCrateBlockEntity crate = crate(helper, at, WorkMark.IN);
        ItemStack rest = ItemHandlerHelper.insertItem(side(helper, at, Direction.UP), new ItemStack(Items.SAND, 4), false);
        helper.assertTrue(crate.isEmpty() && rest.getCount() == 4, "A Work Crate standing against no station took sand");
        helper.succeed();
    }

    /** #2568: away from a station its screen lets you take things out but not put them in, by click or shift-click. */
    @GameTest(template = "room7")
    public static void aCrateAwayFromAStationIsTakeOnlyByHand(GameTestHelper helper) {
        WorkCrateBlockEntity crate = crate(helper, new BlockPos(3, 2, 3), WorkMark.IN);
        crate.setItem(0, new ItemStack(Items.SAND, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(0, new ItemStack(Items.SAND, 4));
        AbstractContainerMenu menu = crate.createMenu(0, player.getInventory(), player);
        helper.assertFalse(menu.getSlot(1).mayPlace(new ItemStack(Items.SAND)), "an empty crate slot took sand away from a station");
        // the hotbar's first slot is the menu's last row: 9 crate slots + 27 main inventory slots
        menu.quickMoveStack(player, WorkCrateBlockEntity.SLOTS + 27);
        helper.assertTrue(crate.getItem(0).getCount() == 1, "a shift-click topped up the crate's sand away from a station");
        menu.quickMoveStack(player, 0);
        helper.assertTrue(crate.isEmpty(), "a shift-click should take the crate's sand out");
        menu.removed(player);
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void anOutCrateIsEmptiedButNeverFilled(GameTestHelper helper) {
        kiln(helper);
        WorkCrateBlockEntity crate = crate(helper, FRONT, WorkMark.OUT);
        BlockPos hatch = helper.absolutePos(HATCH);
        ItemStack rest = ItemHandlerHelper.insertItem(WorkCrates.output(helper.getLevel(), hatch), new ItemStack(Items.GLASS, 8), false);
        helper.assertTrue(rest.isEmpty() && crate.getItem(0).getCount() == 8, "The worker couldn't put 8 glass into the hatch's out crate");
        ItemStack refused = ItemHandlerHelper.insertItem(side(helper, FRONT, Direction.UP), new ItemStack(Items.SAND, 4), false);
        helper.assertTrue(refused.getCount() == 4, "a chute above an out crate filled it");
        ItemStack out = side(helper, FRONT, Direction.DOWN).extractItem(0, 64, false);
        helper.assertTrue(out.is(Items.GLASS) && out.getCount() == 8, "a chute under an out crate should empty it, got " + out);
        helper.succeed();
    }
}
