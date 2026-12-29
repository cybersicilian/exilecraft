package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Inventory;
import com.cybersicilian.exile_core.character.BoonVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Locked inventory rows (design bible: Inventory). The server reads the open row count from the player's perks and
 * {@code PlayerData}; the client reads the copy {@link InventoryRowsSync} sends. Creative and spectator players and
 * fake players are never locked. The slot rule itself is exile-rules {@link Inventory#isOpen}.
 */
public final class InventoryLock {
    /** The local player's open rows, as last sent by the server (client side only). */
    static volatile int clientRows = Inventory.START_ROWS;
    /** The perk grant that opens rows (skills table, Tailoring's pockets). */
    public static final String ROWS_GRANT = "inventory.rows";
    private static final Map<UUID, Integer> SENT = new ConcurrentHashMap<>();

    private InventoryLock() {}

    public static boolean active(Player player) {
        return player != null && StorageConfig.inventoryLock() && !player.isCreative() && !player.isSpectator()
                && !(player instanceof FakePlayer);
    }

    /** Open main rows: the start row plus Tailoring's pockets and a packrat's, or more if an operator set more. */
    public static int rows(Player player) {
        if (player instanceof ServerPlayer sp) {
            return Math.max(ExileXp.of(sp).inventoryRows(), Inventory.openRows(ExileSkills.granted(sp, ROWS_GRANT)
                    + (Characters.has(sp, BoonVerbs.PACKRAT) ? 1 : 0)));
        }
        return clientRows;
    }

    /** The main rows this player's inventory shows: the open ones, or all of them when nothing is locked. */
    public static int shownRows(Player player) {
        return active(player) ? Inventory.clampRows(rows(player)) : Inventory.MAIN_ROWS;
    }

    /** Sends the open rows again when they changed since the last send (a pockets perk taken). */
    public static void syncIfChanged(ServerPlayer player) {
        Integer last = SENT.get(player.getUUID());
        if (last == null || last != rows(player)) sync(player);
    }

    /** Whether inventory slot {@code slot} (Inventory index, not menu index) is locked for this player. */
    public static boolean isLocked(Player player, int slot) {
        // Hotbar and equipment are open even with zero main rows. Skip the perk lookup for those slots.
        return !Inventory.isOpen(slot, 0) && active(player) && !Inventory.isOpen(slot, rows(player));
    }

    public static void sync(ServerPlayer player) {
        if (player instanceof FakePlayer) return;
        int rows = rows(player);
        SENT.put(player.getUUID(), rows);
        ToClient.send(player, new InventoryRowsSync(rows));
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
