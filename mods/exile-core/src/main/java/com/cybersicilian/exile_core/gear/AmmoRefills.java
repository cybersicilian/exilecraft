package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile.rules.AmmoRefill;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Refilling the worn ammo slots from an ammo store (exile-rules {@link AmmoRefill}): opening an arrow rack or an ammo
 * crate calls {@link #fromStore} before its screen opens. Slots holding ammo take more of the same; empty ones take
 * what the store holds most of.
 */
public final class AmmoRefills {
    private AmmoRefills() {}

    /** An item with its components, as a map key (two tipped arrows of different potions are different ammo). */
    record Key(ItemStack proto) {
        static Key of(ItemStack s) { return new Key(s.copyWithCount(1)); }

        @Override
        public boolean equals(Object o) { return o instanceof Key k && ItemStack.isSameItemSameComponents(proto, k.proto); }

        @Override
        public int hashCode() { return ItemStack.hashItemAndComponents(proto); }
    }

    /** Tops up {@code player}'s slots of {@code kind} from {@code store}; returns the rounds moved. Server only. */
    public static int fromStore(Player player, Ammo.Kind kind, Container store) {
        if (player.level().isClientSide() || !AmmoSlots.installed()) return 0;
        List<ItemStack> live = AmmoSlots.stacks(player, kind);
        if (live.isEmpty()) return 0;
        List<AmmoRefill.Slot<Key>> slots = new ArrayList<>(live.size());
        for (int i = 0; i < live.size(); i++) {
            ItemStack s = live.get(i);
            slots.add(s.isEmpty() ? new AmmoRefill.Slot<>(null, 0, 0) : new AmmoRefill.Slot<>(Key.of(s), s.getCount(), AmmoSlots.limit(player, kind, i, s)));
        }
        Map<Key, Integer> stock = new LinkedHashMap<>();
        for (int i = 0; i < store.getContainerSize(); i++) {
            ItemStack s = store.getItem(i);
            if (!s.isEmpty()) stock.merge(Key.of(s), s.getCount(), Integer::sum);
        }
        int moved = 0;
        for (AmmoRefill.Move<Key> m : AmmoRefill.plan(slots, stock, k -> k.proto().getMaxStackSize())) {
            ItemStack target = live.get(m.slot());
            int want = m.count();
            if (target.isEmpty()) {
                ItemStack taken = take(store, m.item(), want);
                if (taken.isEmpty()) continue;
                int accepted = AmmoSlots.put(player, kind, m.slot(), taken);
                taken.shrink(accepted);
                giveBack(store, taken);
                moved += accepted;
            } else {
                int got = take(store, m.item(), want).getCount();
                target.grow(got);
                moved += got;
            }
        }
        if (moved > 0) {
            store.setChanged();
            player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.6f, 1.2f);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.done(sp.serverLevel(), sp.blockPosition());
        }
        return moved;
    }

    /** Takes up to {@code n} of {@code key}'s item from the store, from its first slots on. */
    private static ItemStack take(Container store, Key key, int n) {
        int got = 0;
        for (int i = 0; i < store.getContainerSize() && got < n; i++) {
            ItemStack s = store.getItem(i);
            if (s.isEmpty() || !ItemStack.isSameItemSameComponents(s, key.proto())) continue;
            int t = Math.min(n - got, s.getCount());
            s.shrink(t);
            got += t;
        }
        return got == 0 ? ItemStack.EMPTY : key.proto().copyWithCount(got);
    }

    private static void giveBack(Container store, ItemStack stack) {
        for (int i = 0; i < store.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack s = store.getItem(i);
            if (s.isEmpty()) {
                store.setItem(i, stack.copy());
                stack.setCount(0);
            } else if (ItemStack.isSameItemSameComponents(s, stack)) {
                int n = Math.min(s.getMaxStackSize() - s.getCount(), stack.getCount());
                s.grow(n);
                stack.shrink(n);
            }
        }
    }
}
