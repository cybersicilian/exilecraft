package com.cybersicilian.exile_core.inventory;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile.rules.SingleKind;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Single-kind slots (exile-rules {@link SingleKind}, #265): worn slots outside the bag that take one kind of thing, an
 * ore bag or a hod, opened by perk grants {@code kind_slot.<slot id>} in the skill tables. They show in the
 * inventory's accessory column ({@link AccessorySlots}) with the slot type's own icon; what each takes is its item tag.
 * Picked-up items top up a slot already holding the same item ({@code mixin/AmmoPickupMixin}).
 *
 * <p>Where the slots live is a {@link Store}: the pack's is Curios' slot types ({@code compat/curios/CuriosKindSlots}).
 * With no store installed, nothing here does anything.
 */
public final class KindSlots {
    /** Where a player's single-kind slots live. */
    public interface Store {
        /** The kinds this player has open slots of, by slot type id, each its stacks in order, live. Either side. */
        Map<String, List<ItemStack>> open(Player player);

        /** Sizes every slot type to what {@code wanted} says for its id. Server only; once a second, cheap unchanged. */
        void resize(ServerPlayer player, ToIntFunction<String> wanted);
    }

    private static Store store;

    private KindSlots() {}

    /** Installs the store (once, from compat) and starts listening. */
    public static void install(Store s) {
        if (store != null) throw new IllegalStateException("single-kind slot store already installed");
        store = s;
        NeoForge.EVENT_BUS.register(new KindSlots.Events());
    }

    public static boolean installed() { return store != null; }

    /** Slots of slot type {@code slot} this player's perks open: the sum of their {@code kind_slot.<slot>} grants. */
    public static int slotsFor(ServerPlayer player, String slot) {
        return SingleKind.slots(ExileSkills.granted(player, SingleKind.grant(slot)));
    }

    /** Sizes this player's slots from their perks now (the tick does it once a second). Server only. */
    public static void resize(ServerPlayer player) {
        if (store != null) store.resize(player, slot -> slotsFor(player, slot));
    }

    /** The open kinds and their stacks, or none without a store. */
    public static Map<String, List<ItemStack>> open(Player player) {
        return store == null ? Map.of() : store.open(player);
    }

    /**
     * Moves as much of {@code incoming} as fits into open kind slots already holding the same item; shrinks it by that
     * much. Returns how many moved. Server only: the slots sync from there.
     */
    public static int topUp(Player player, ItemStack incoming) {
        if (store == null || incoming.isEmpty() || player.level().isClientSide) return 0;
        int moved = 0;
        for (List<ItemStack> stacks : store.open(player).values()) {
            for (ItemStack held : stacks) {
                if (incoming.isEmpty()) return moved;
                if (!ItemStack.isSameItemSameComponents(held, incoming)) continue;
                int n = Ammo.room(held.getCount(), held.getMaxStackSize(), incoming.getCount());
                held.grow(n);
                incoming.shrink(n);
                moved += n;
            }
        }
        return moved;
    }

    static final class Events {
        @SubscribeEvent
        public void onTick(PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) resize(p);
        }
    }
}
