package com.cybersicilian.exile_core.inventory;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.storage.InventoryLock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Sorting your own rows (the inventory's sort control): stacks of the same thing merge, then everything lines up by
 * item id, largest stacks first, from the top open row. Only open rows take part, so nothing lands in a row
 * {@link InventoryLock} keeps shut (unlike Quark's sort, which writes every row), and the hotbar stays as you set it.
 * A sort that changes anything trains Tidying.
 */
public final class InventorySort {
    private static final Comparator<ItemStack> ORDER = Comparator
            .comparing((ItemStack s) -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString())
            .thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed());

    private InventorySort() {}

    public static void ownRows(ServerPlayer player) {
        Inventory inv = player.getInventory();
        List<Integer> open = new ArrayList<>();
        for (int i = 9; i < 36; i++) if (!InventoryLock.isLocked(player, i)) open.add(i);
        List<ItemStack> stacks = new ArrayList<>();
        for (int i : open) merge(stacks, inv.getItem(i).copy());
        stacks.sort(ORDER);
        boolean changed = false;
        for (int k = 0; k < open.size(); k++) {
            ItemStack now = k < stacks.size() ? stacks.get(k) : ItemStack.EMPTY;
            changed |= !ItemStack.matches(inv.getItem(open.get(k)), now);
            inv.setItem(open.get(k), now);
        }
        player.containerMenu.broadcastChanges();
        // Tidying (#3017): a sort that put anything in order, rationed with Quick Stack's (NearbyStorage)
        if (changed && NicheActs.rationed(player, "tidy", NicheActs.TIDY_GAP)) NicheActs.credit(player, NicheActs.TIDY, null, 0);
    }

    /** Tops up matching stacks first; what's left starts a stack of its own. */
    private static void merge(List<ItemStack> stacks, ItemStack stack) {
        for (ItemStack s : stacks) {
            if (stack.isEmpty()) return;
            if (!ItemStack.isSameItemSameComponents(s, stack)) continue;
            int move = Math.min(stack.getCount(), s.getMaxStackSize() - s.getCount());
            s.grow(move);
            stack.shrink(move);
        }
        if (!stack.isEmpty()) stacks.add(stack);
    }
}
