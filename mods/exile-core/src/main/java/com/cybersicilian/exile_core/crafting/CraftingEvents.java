package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The hands-on side of crafting: vanilla's 2x2 hand grid is shut, the crafting stump is worked
 * by using it (top face: the grid; sides: craft, or the recipe-card rack; under a bench's top: its shelf), and the vanilla crafting table no longer
 * opens (it is still made on a stump, as a part other recipes ask for). Interactions are claimed here, before
 * item use, so sneak-using a cell with coins in hand reaches the stump.
 */
public final class CraftingEvents {

    /** Carry On runs before normal block use. Reserve only bare grid squares, leaving other hits for lifting. */
    public static boolean tryInlay(PlayerInteractEvent.RightClickBlock event, ServerPlayer player) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                || event.getHitVec().getDirection() != Direction.UP) return false;
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof CraftingStumpBlockEntity stump)
                || stump.kind().tray()) return false;
        int[] cell = CraftingStumpBlock.cellAt(stump.getBlockState(), event.getPos(), event.getHitVec().getLocation());
        if (cell == null || stump.grid().owns(cell[0], cell[1])) return false;
        claim(event);
        if (!stump.justCut()) stump.buy(player, cell[0], cell[1]);
        return true;
    }

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        Player player = event.getEntity();
        // Old beacons can be mined and fitted directly. Do not offer the payment screen or place new ones.
        if (state.is(Blocks.BEACON) || event.getItemStack().is(Items.BEACON)) {
            claim(event);
            if (player instanceof ServerPlayer sp) {
                if (event.getHand() == InteractionHand.MAIN_HAND && event.getItemStack().is(Items.BEACON)
                        && CraftingStumpBlock.kind(state) == StationKind.HEARTBLOOD_ALTAR)
                    HeartbloodCircle.basin(sp,pos,event.getItemStack());
                else sp.displayClientMessage(Component.translatable(HeartbloodCircle.KEY+"star.legacy"),true);
            }
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ItemStack held = player.getMainHandItem();
        boolean sneak = player.isShiftKeyDown();
        if (state.is(Blocks.CRAFTING_TABLE)) {
            if (sneak && !held.isEmpty()) return; // placing a block against it
            claim(event);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, pos, Why.PLACE);   // the old table is shut; the stump is the bench
            return;
        }
        if (!(state.getBlock() instanceof CraftingStumpBlock)) return;
        // Let Botania handle both sacrifices on the actual altar, including arena failure feedback.
        if (!held.isEmpty() && CraftingStumpBlock.kind(state) == StationKind.HEARTBLOOD_ALTAR && StarAura.active(level,pos)) {
            var item = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
            if (item.equals("botania:terrasteel_ingot") || item.equals("botania:gaia_ingot")) return;
        }
        BlockHitResult hit = event.getHitVec();
        if (hit.getDirection() == Direction.UP) {
            int[] cell = CraftingStumpBlock.cellAt(state, pos, hit.getLocation());
            if (cell == null) return;
            claim(event);
            if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity stump)) return;
            if (stump.justCut()) return;
            stump.refreshTier();   // the tier its room carries now: a tray's places, a grid's ring
            int r = cell[0], c = cell[1];
            if (stump.kind() == StationKind.HEARTBLOOD_ALTAR && r == 2 && stump.item(r, c).isEmpty()) {
                HeartbloodCircle.basin(sp, pos, held);
            } else if (stump.kind().tray() && !stump.owns(r, c)) {
                // past the tray's places: the bare work surface (what a lower tier left there can be taken back)
                if (!stump.item(r, c).isEmpty()) stump.take(sp, r, c);
                else StationPanel.explainTier(sp, stump, 0, r * stump.size() + c + 1);
            } else if (!stump.owns(r, c)) {
                if (sneak) stump.buy(sp, r, c);
                else stump.showCost(sp, r, c);
            } else if (com.cybersicilian.exile_core.spellcraft.deck.DeckWorktop.use(sp, stump, held, r, c, sneak)) {
                // a card set along the vessel lying on an Arcana bench's cell, or the last one taken off (#1518)
            } else if (held.isEmpty()) {
                stump.take(sp, r, c);
            } else if (com.cybersicilian.exile_core.food.kitchen.Handwork.work(sp, stump, held, r, c)) {
                // a hand tool worked the ingredient on this cell (rolling pin, mortar and pestle)
            } else {
                stump.place(sp, held, r, c, sneak);
            }
            return;
        }
        if (sneak && !held.isEmpty()) return; // placing a block against the stump's side
        claim(event);
        if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity stump)) return;
        // the bench's slate: an empty hand opens its machine panel (#2556), when it stands on a ladder
        if (held.isEmpty() && com.cybersicilian.exile_core.part.Part.is(CraftingStumpBlock.PLATE, state, pos, hit.getLocation())
                && com.cybersicilian.exile_core.multiblock.panel.MachinePanels.open(sp, pos)) return;
        // under a bench's top: what you hold goes on the shelf, an empty hand takes the stack nearest where you point
        if (com.cybersicilian.exile_core.storage.TableShelf.use(sp, state, pos, hit.getLocation(), stump.shelf())) return;
        if (StumpWork.gather(sp, stump)) return;   // a worker's finished craft, waiting for its out crate
        stump.refreshTier();
        if (!stump.result().isEmpty()) stump.craft(sp, sneak);
        else if (sneak && stump.gridEmpty() && stump.last() != null) stump.craft(sp, true); // another batch of the last recipe
        else RecipeRack.open(sp, stump);
    }

    private static void claim(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Every player (both sides, every time one is made) has vanilla's hand grid shut. */
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Player player) lockHandGrid(player.inventoryMenu);
    }

    /**
     * Other menus that carry their own copy of the hand grid (Curios' inventory-with-accessories, which the pack opens
     * in place of the vanilla inventory) are shut the same way, checked every tick on both sides because such a menu
     * can rebuild its slots (a Curios page turn).
     */
    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.containerMenu != player.inventoryMenu) lockHandGrid(player.containerMenu);
    }

    /**
     * Locks every cell of each 2x2 crafting grid in {@code menu}: the hand grid, wherever a menu shows it. Your own
     * grid is {@link com.cybersicilian.exile_core.inventory.HandGrid}, which handles station assignments and work time.
     * Leave that grid and any station grids alone.
     */
    static void lockHandGrid(AbstractContainerMenu menu) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot old = menu.slots.get(i);
            if (old instanceof LockedSlot || old instanceof ResultSlot) continue;
            if (!(old.container instanceof CraftingContainer grid) || grid.getWidth() != 2 || grid.getHeight() != 2) continue;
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

        @Override
        public boolean mayPickup(Player player) { return false; }
    }
}
