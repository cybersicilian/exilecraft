package com.cybersicilian.exile_core.compat.curios;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.BackSlot;
import com.cybersicilian.exile_core.inventory.ExileInventoryMenu;
import com.cybersicilian.exile_core.inventory.PackRows;
import com.cybersicilian.exile_core.storage.Carried;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlock;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModBlocks;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems;

/** Requires the pack's server config, Curios and Sophisticated Backpacks. */
final class PackTransferChecks {
    private PackTransferChecks() {}

    static void allTiers(GameTestHelper h) {
        check(h, ModItems.BACKPACK.get(), ModBlocks.BACKPACK.get(), 9);
        check(h, ModItems.IRON_BACKPACK.get(), ModBlocks.IRON_BACKPACK.get(), 18);
        check(h, ModItems.DIAMOND_BACKPACK.get(), ModBlocks.DIAMOND_BACKPACK.get(), 27);
        check(h, ModItems.NETHERITE_BACKPACK.get(), ModBlocks.NETHERITE_BACKPACK.get(), 36);
        h.succeed();
    }

    private static int cargo(ServerPlayer p) {
        return Carried.pack(p).stream().filter(s -> s.is(Items.COBBLESTONE)).mapToInt(ItemStack::getCount).sum();
    }

    private static void check(GameTestHelper h, Item item, BackpackBlock block, int slots) {
        ServerPlayer p = MockPlayers.join(h, "pack_" + slots);
        try {
            p.getInventory().clearContent();
            var back = KindSlotChecks.handler(p, "back").getStacks();
            back.setStackInSlot(0, ItemStack.EMPTY);
            h.assertTrue(BackSlot.wear(p, new ItemStack(item)), "wear " + slots);
            h.assertTrue(!BackSlot.wear(p, new ItemStack(item)), "second pack took the back slot");
            IItemHandler worn = PackRows.of(p);
            if (worn == null) { h.fail("missing worn pack"); return; }
            h.assertValueEqual(worn.getSlots(), slots, "tier capacity");
            h.assertTrue(!worn.insertItem(0, new ItemStack(ModItems.BACKPACK.get()), false).isEmpty(), "nested pack");
            // The pack tops up matching stacks first. Fill each cell to the live limit so slot zero
            // really is empty when we replace its contents with paper on the ground.
            var stone = new ItemStack(Items.COBBLESTONE);
            int perSlot = stone.getMaxStackSize();
            for (int i = 0; i < slots; i++) {
                h.assertTrue(worn.insertItem(i, stone.copyWithCount(perSlot), false).isEmpty(), "fill " + i);
                h.assertValueEqual(worn.getStackInSlot(i).getCount(), perSlot, "short stack in slot " + i);
            }
            h.assertValueEqual(cargo(p), slots * perSlot, "full pack counted once");
            var menu = new ExileInventoryMenu(1, p.getInventory(), AccessorySlots.column(p));
            menu.broadcastChanges();
            h.assertValueEqual(menu.packSize(), slots, "worn menu capacity");
            h.assertTrue(menu.getSlot(ExileInventoryMenu.PACK).getItem().is(Items.COBBLESTONE), "first pack row");
            ItemStack stack = BackSlot.get(p).copy();
            back.setStackInSlot(0, ItemStack.EMPTY);
            menu.broadcastChanges();
            h.assertValueEqual(menu.packSize(), 0, "removed pack still open");
            h.assertTrue(menu.getSlot(ExileInventoryMenu.PACK).getItem().isEmpty(), "stale pack contents");
            BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
            h.getLevel().setBlockAndUpdate(at, block.defaultBlockState());
            if (!(h.getLevel().getBlockEntity(at) instanceof BackpackBlockEntity placed)) {
                h.fail("missing pack block");
                return;
            }
            placed.setBackpack(stack);
            var box = placed.getBackpackWrapper().getInventoryHandler();
            h.assertValueEqual(cargo(p), 0, "placed cargo still counted");
            var removed = box.extractItem(0, perSlot, false);
            h.assertTrue(removed.is(Items.COBBLESTONE) && removed.getCount() == perSlot, "existing cargo lost");
            h.assertTrue(box.getStackInSlot(0).isEmpty(), "placed slot did not empty");
            h.assertTrue(!box.isItemValid(0, stone, p) && !box.isItemValid(0, stone), "placed pack accepts blocks");
            h.assertTrue(!box.insertItem(0, stone, false).isEmpty(), "automation inserted a block");
            h.assertTrue(box.insertItem(0, new ItemStack(Items.PAPER), false).isEmpty(), "ordinary item refused");
            h.assertTrue(box.getStackInSlot(0).is(Items.PAPER), "wrong slot changed while placed");
            p.setShiftKeyDown(true);
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STICK));
            var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
            BackpackBlock.playerInteract(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, at, hit));
            h.assertTrue(p.getMainHandItem().is(item) && h.getLevel().isEmptyBlock(at), "pickup failed");
            h.assertTrue(BackSlot.wear(p, p.getMainHandItem()), "could not re-equip pack");
            menu.broadcastChanges();
            h.assertValueEqual(menu.packSize(), slots, "re-equipped menu capacity");
            h.assertTrue(menu.getSlot(ExileInventoryMenu.PACK).getItem().is(Items.PAPER), "stale re-equipped pack");
            IItemHandler lifted = PackRows.of(p);
            if (lifted == null) { h.fail("missing lifted handler"); return; }
            h.assertTrue(lifted.extractItem(0, 1, false).is(Items.PAPER), "lost paper");
            h.assertTrue(lifted.getStackInSlot(0).isEmpty(), "extra cargo after taking the paper");
            h.assertTrue(lifted.insertItem(0, stone, false).isEmpty(), "placed restriction followed the player");
            h.assertValueEqual(cargo(p), (slots - 1) * perSlot + 1, "pickup changed count");
        } finally {
            MockPlayers.leave(p);
        }
    }
}
