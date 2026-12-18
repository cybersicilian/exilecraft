package com.li64.tide.compat;

import com.li64.tide.data.TideTags;
import com.li64.tide.data.minigame.FishCatchMinigame;
import com.li64.tide.data.rods.CustomRodManager;
import com.li64.tide.registries.TideItems;
import com.li64.tide.registries.items.FishingBobberItem;
import com.li64.tide.registries.items.FishingHookItem;
import com.li64.tide.registries.items.FishingLineItem;
import com.li64.tide.registries.items.TideFishingRodItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Exilecraft fork (FORK.md, change 5): another mod's rod in {@code #tide:casts_tide_hook} (the pack's Tinkers rod)
 * casts Tide's hook, so it gets Tide's fish tables, minigame and catch gates. Tide's rod logic is borrowed from one of
 * Tide's own rod items; the hook keeps the foreign stack, so its accessories, bait and durability are that stack's
 * (Tide reads them from item data on any stack). A foreign rod casts at once: its own item owns the use duration, so
 * Tide's hold-to-cast charge does not apply.
 *
 * <p>Tackle goes on by hand (FORK.md, change 7, #349): right-clicking a hook, line or bobber onto a foreign rod in an
 * inventory clips it on (the one it had comes back), and bait goes in and out as it does on Tide's own rods. So the
 * angling table is not needed for a foreign rod.
 *
 * <p>Loader-neutral. On NeoForge, {@code NeoforgeEventHandler} calls {@link #use} from the right-click-item event,
 * before the foreign item's own {@code use}, and {@link #stackOn} from the item-stacked-on-other event.
 */
public final class ForeignRods {
    private ForeignRods() {}

    /** Whether {@code rod} is another mod's rod that casts Tide's hook. */
    public static boolean isForeign(ItemStack rod) {
        return !(rod.getItem() instanceof TideFishingRodItem) && rod.is(TideTags.Items.CASTS_TIDE_HOOK);
    }

    /** The Tide rod item whose logic {@code rod} runs: its own, the borrowed one for a foreign rod, or null. */
    public static @Nullable TideFishingRodItem rodItem(ItemStack rod) {
        if (rod.getItem() instanceof TideFishingRodItem item) return item;
        return isForeign(rod) ? (TideFishingRodItem) TideItems.STONE_FISHING_ROD : null;
    }

    /** A right click with the item in {@code hand}; true when it was a foreign rod and Tide handled it. */
    public static boolean use(Level level, Player player, InteractionHand hand) {
        ItemStack rod = player.getItemInHand(hand);
        if (!isForeign(rod)) return false;
        TideFishingRodItem tide = rodItem(rod);
        if (tide.isHookActive(player)) tide.use(level, player, hand);
        else if (level.isClientSide() || !FishCatchMinigame.delayActive((ServerPlayer) player))
            tide.castHook(rod, player, level, CatchGates.castPower(player));   // change 22: a rod kind's reach
        return true;
    }

    /**
     * {@code carried} right-clicked onto a foreign {@code rod} in a slot: a hook, line or bobber clips on and the old
     * one comes back to the cursor (or the inventory); anything else goes to Tide's bait handling. True when handled.
     */
    public static boolean stackOn(ItemStack rod, ItemStack carried, Slot slot, ClickAction action, Player player,
                                  SlotAccess cursor) {
        if (!isForeign(rod) || action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        Item item = carried.getItem();
        ItemStack old;
        if (item instanceof FishingHookItem) {
            old = CustomRodManager.hasHook(rod) ? CustomRodManager.getHook(rod) : ItemStack.EMPTY;
            CustomRodManager.setHook(rod, carried.split(1));
        } else if (item instanceof FishingLineItem) {
            old = CustomRodManager.hasLine(rod) ? CustomRodManager.getLine(rod) : ItemStack.EMPTY;
            CustomRodManager.setLine(rod, carried.split(1));
        } else if (item instanceof FishingBobberItem) {
            old = CustomRodManager.hasBobber(rod) ? CustomRodManager.getBobber(rod) : ItemStack.EMPTY;
            CustomRodManager.setBobber(rod, carried.split(1));
        } else {
            return rodItem(rod).overrideOtherStackedOnMe(rod, carried, slot, action, player, cursor);
        }
        if (!old.isEmpty()) {
            if (carried.isEmpty()) cursor.set(old);
            else if (!player.getInventory().add(old)) player.drop(old, false);
        }
        return true;
    }
}
