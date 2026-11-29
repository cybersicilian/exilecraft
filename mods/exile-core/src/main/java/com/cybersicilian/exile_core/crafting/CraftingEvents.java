package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The hands-on side of crafting: the inventory's grid shrinks to its top-left cell, the crafting stump is worked
 * by using it (top face: the grid; sides: craft, or the recipe-card rack), and the vanilla crafting table no longer
 * opens (it is still made on a stump, as a part other recipes ask for). Interactions are claimed here, before
 * item use, so sneak-using a cell with coins in hand reaches the stump.
 */
public final class CraftingEvents {
    /** Menu slots 2 to 4 of the player's inventory menu: the 2x2 grid minus its top-left cell (slot 1). */
    private static final int FIRST_LOCKED = 2, LAST_LOCKED = 4;

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        boolean sneak = player.isShiftKeyDown();
        if (state.is(Blocks.CRAFTING_TABLE)) {
            if (sneak && !held.isEmpty()) return; // placing a block against it
            claim(event);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, pos);   // the old table is shut; the stump is the bench
            return;
        }
        if (!(state.getBlock() instanceof CraftingStumpBlock)) return;
        BlockHitResult hit = event.getHitVec();
        if (hit.getDirection() == Direction.UP) {
            int[] cell = CraftingStumpBlock.cellAt(state, pos, hit.getLocation());
            if (cell == null) return;
            claim(event);
            if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity stump)) return;
            int r = cell[0], c = cell[1];
            if (!stump.owns(r, c)) {
                if (sneak) stump.buy(sp, r, c);
                else stump.showCost(sp, r, c);
            } else if (held.isEmpty()) {
                stump.take(sp, r, c);
            } else {
                stump.place(sp, held, r, c, sneak);
            }
            return;
        }
        if (sneak && !held.isEmpty()) return; // placing a block against the stump's side
        claim(event);
        if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity stump)) return;
        if (!stump.result().isEmpty()) stump.craft(sp, sneak);
        else if (sneak && stump.gridEmpty() && stump.last() != null) stump.craft(sp, true); // another batch of the last recipe
        else RecipeRack.open(sp, stump);
    }

    private static void claim(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Every player (both sides, every time one is made) gets the one-cell grid. */
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Player player) lockHandGrid(player.inventoryMenu);
    }

    static void lockHandGrid(InventoryMenu menu) {
        for (int i = FIRST_LOCKED; i <= LAST_LOCKED; i++) {
            Slot old = menu.slots.get(i);
            if (old instanceof LockedSlot) continue;
            LockedSlot locked = new LockedSlot(old.container, old.getContainerSlot(), old.x, old.y);
            locked.index = old.index;
            menu.slots.set(i, locked);
        }
    }

    /** A cell of the inventory grid that is inlaid wood now: hidden, and it takes nothing. */
    public static final class LockedSlot extends Slot {
        public LockedSlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }

        @Override
        public boolean isActive() { return false; }

        @Override
        public boolean mayPlace(ItemStack stack) { return false; }
    }
}
