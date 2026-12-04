package com.cybersicilian.exile_core.shop;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;

/**
 * The shop counter: nine slots every trade menu gains ({@code mixin/MerchantCounterMixin}), after vanilla's 39, where
 * the player sets out goods to sell. Their value is credit: Sell cashes it into the purse, and clicking something
 * for sale sells the counter and buys in one deal, the purse covering the gap ({@link Shop#trade}). Whatever is on
 * the counter when the window closes goes back to the inventory.
 */
public interface ShopCounter {
    int SIZE = 9;
    /** Menu index of the first counter slot. */
    int FIRST = 39;

    Container exile$counter();

    static Container of(MerchantMenu m) {
        return ((ShopCounter) m).exile$counter();
    }

    static boolean isCounter(int menuIndex) {
        return menuIndex >= FIRST && menuIndex < FIRST + SIZE;
    }

    /** Everything on the counter back to the player (dropped when they're dead or gone). */
    static void giveBack(Player player, Container counter) {
        boolean alive = player.isAlive() && !(player instanceof ServerPlayer sp && sp.hasDisconnected());
        for (int i = 0; i < counter.getContainerSize(); i++) {
            ItemStack s = counter.removeItemNoUpdate(i);
            if (s.isEmpty()) continue;
            if (alive) player.getInventory().placeItemBackInInventory(s);
            else player.drop(s, false);
        }
    }
}
