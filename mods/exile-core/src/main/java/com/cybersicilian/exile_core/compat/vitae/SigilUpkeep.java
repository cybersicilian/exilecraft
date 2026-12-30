package com.cybersicilian.exile_core.compat.vitae;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

/**
 * One prepaid interval for the player's current sigil. Neo Vitae checks player age modulo the interval,
 * which lets a short activation avoid every payment. Keep its own price, reductions and payment path.
 * The clock runs while switched off and is never stored on a tradeable stack or written to a save.
 */
public final class SigilUpkeep {
    private SigilUpkeep() {}

    // Server thread only. The value holds no player or stack reference.
    private static final Map<ServerPlayer, Window> WINDOWS = new WeakHashMap<>();

    static final class Window {
        private Item paid;
        private int start;
        private int duration;
        private int lastEffect;
        private boolean used;

        boolean covers(Item item, int now) {
            int elapsed = now - start;
            return item == paid && elapsed >= 0 && elapsed < duration;
        }

        void accept(Item item, int now, int interval) {
            paid = item;
            start = now;
            duration = interval;
        }

        boolean claim(int now) {
            if (used && lastEffect == now) return false;
            lastEffect = now;
            used = true;
            return true;
        }
    }

    public static boolean paid(ServerPlayer player, Item item) {
        Window window = WINDOWS.get(player);
        return window != null && window.covers(item, player.tickCount);
    }

    public static void accept(ServerPlayer player, Item item, int interval) {
        WINDOWS.computeIfAbsent(player, p -> new Window()).accept(item, player.tickCount, interval);
    }

    public static boolean claim(ServerPlayer player) {
        return WINDOWS.computeIfAbsent(player, p -> new Window()).claim(player.tickCount);
    }
}
