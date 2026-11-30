package com.li64.tide.compat;

import com.li64.tide.data.TideTags;
import com.li64.tide.data.minigame.FishCatchMinigame;
import com.li64.tide.registries.TideItems;
import com.li64.tide.registries.items.TideFishingRodItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Friendsgiving fork (FORK.md, change 5): another mod's rod in {@code #tide:casts_tide_hook} (the pack's Tinkers rod)
 * casts Tide's hook, so it gets Tide's fish tables, minigame and catch gates. Tide's rod logic is borrowed from one of
 * Tide's own rod items; the hook keeps the foreign stack, so its accessories, bait and durability are that stack's
 * (Tide reads them from item data on any stack). A foreign rod casts at once: its own item owns the use duration, so
 * Tide's hold-to-cast charge does not apply.
 *
 * <p>Loader-neutral. On NeoForge, {@code NeoforgeEventHandler} calls {@link #use} from the right-click-item event,
 * before the foreign item's own {@code use}.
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
            tide.castHook(rod, player, level, 1f);
        return true;
    }
}
