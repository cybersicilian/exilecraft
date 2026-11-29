package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Inventory;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Locked inventory rows (design bible: Inventory). The server reads the open row count from the player's
 * {@code PlayerData}; the client reads the copy {@link InventoryRowsSync} sends. Creative and spectator players and
 * fake players are never locked. The slot rule itself is exile-rules {@link Inventory#isOpen}.
 */
public final class InventoryLock {
    /** The local player's open rows, as last sent by the server (client side only). */
    static volatile int clientRows = Inventory.START_ROWS;

    private InventoryLock() {}

    public static boolean active(Player player) {
        return player != null && StorageConfig.inventoryLock() && !player.isCreative() && !player.isSpectator()
                && !(player instanceof FakePlayer);
    }

    public static int rows(Player player) {
        if (player instanceof ServerPlayer sp) return ExileXp.of(sp).inventoryRows();
        return clientRows;
    }

    /** Whether inventory slot {@code slot} (Inventory index, not menu index) is locked for this player. */
    public static boolean isLocked(Player player, int slot) {
        return active(player) && !Inventory.isOpen(slot, rows(player));
    }

    public static void sync(ServerPlayer player) {
        if (player instanceof FakePlayer) return;
        PacketDistributor.sendToPlayer(player, new InventoryRowsSync(rows(player)));
    }

    /** Moves anything sitting in a locked slot into an open one, or drops it at the player's feet. */
    public static void evict(ServerPlayer player) {
        if (!active(player)) return;
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        for (int slot : Inventory.lockedSlots(rows(player))) {
            ItemStack stack = inv.items.get(slot);
            if (stack.isEmpty()) continue;
            inv.items.set(slot, ItemStack.EMPTY);
            if (!inv.add(stack) && !stack.isEmpty()) player.drop(stack, false);
        }
    }
}
