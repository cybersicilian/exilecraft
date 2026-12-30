package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntBiFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingGetProjectileEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Dedicated ammo slots (exile-rules {@link Ammo}): worn slots that hold ammunition outside the bag, one row per
 * {@link Ammo.Kind}. Bows and crossbows (vanilla and Tinkers', all through {@code getProjectile}) draw arrows from the
 * {@link Ammo.Kind#ARROWS} row after a hand and before the bag; guns draw from the {@link Ammo.Kind#BULLETS} row through
 * their own adapters ({@code compat/guns}). Picked-up ammo tops up a slot of any kind already holding it
 * ({@code mixin/AmmoPickupMixin}); the slot count follows the growth perks.
 *
 * <p>Where the slots live is a {@link Store}: the pack's is Curios' slot types ({@code compat/curios}). With no store
 * installed, nothing here does anything.
 */
public final class AmmoSlots {
    /** Where a player's ammo slots live. */
    public interface Store {
        /** The kind's slots' stacks in order, live: shrinking or growing one changes the slot. Either side. */
        List<ItemStack> stacks(Player player, Ammo.Kind kind);

        /** Gives the player {@code slots} slots of the kind. Server only; called once a second, so cheap when unchanged. */
        void resize(ServerPlayer player, Ammo.Kind kind, int slots);

        /** Attempts to put a copy in an empty slot; returns the count retained. Does not mutate the input. Server only. */
        default int put(Player player, Ammo.Kind kind, int index, ItemStack stack) { return 0; }

        default int limit(Player player, Ammo.Kind kind, int index, ItemStack stack) { return stack.getMaxStackSize(); }
    }

    private static Store store;

    private AmmoSlots() {}

    /** Installs the store (once, from compat) and starts listening. */
    public static void install(Store s) {
        if (store != null) throw new IllegalStateException("ammo slot store already installed");
        store = s;
        NeoForge.EVENT_BUS.register(new AmmoSlots.Events());
    }

    public static boolean installed() { return store != null; }

    /** The kind's slots' stacks, or none without a store. */
    public static List<ItemStack> stacks(Player player, Ammo.Kind kind) {
        return store == null ? List.of() : store.stacks(player, kind);
    }

    /** Attempts to put a copy in an empty slot; returns the count retained without mutating the input. */
    public static int put(Player player, Ammo.Kind kind, int index, ItemStack stack) {
        return store == null ? 0 : store.put(player, kind, index, stack);
    }

    public static int limit(Player player, Ammo.Kind kind, int index, ItemStack stack) {
        return store == null ? 0 : Math.min(stack.getMaxStackSize(), store.limit(player, kind, index, stack));
    }

    /** Preserve existing row priority before consulting dedicated rocket storage. */
    public static ItemStack projectile(Player player, Ammo.Kind kind, Predicate<ItemStack> accepts) {
        var first=find(player,kind,accepts);
        return first.isEmpty() && kind!=Ammo.Kind.ROCKETS ? find(player,Ammo.Kind.ROCKETS,accepts) : first;
    }

    /** The first slot stack of the kind that {@code accepts} takes, or empty. */
    public static ItemStack find(Player player, Ammo.Kind kind, Predicate<ItemStack> accepts) {
        for (ItemStack s : stacks(player, kind)) if (!s.isEmpty() && accepts.test(s)) return s;
        return ItemStack.EMPTY;
    }

    /** Rounds the kind's slots hold, counting each stack {@code accepts} takes by {@code rounds} (its count, or a box's). */
    public static int count(Player player, Ammo.Kind kind, Predicate<ItemStack> accepts) {
        int n = 0;
        for (ItemStack s : stacks(player, kind)) if (!s.isEmpty() && accepts.test(s)) n += s.getCount();
        return n;
    }

    /**
     * Spends up to {@code wanted} rounds from the kind's slots, in order; {@code drain} takes up to n from one stack and
     * says how many it took. Returns how many were spent; the caller asks the bag for the rest.
     */
    public static int spend(Player player, Ammo.Kind kind, int wanted, ToIntBiFunction<ItemStack, Integer> drain) {
        int spent = 0;
        for (ItemStack s : stacks(player, kind)) {
            if (spent >= wanted) break;
            if (!s.isEmpty()) spent += drain.applyAsInt(s, wanted - spent);
        }
        return spent;
    }

    /**
     * Moves as much of {@code incoming} as fits into slots of any kind already holding the same item; shrinks it by that
     * much. Returns how many moved. Server only: the slots sync from there.
     */
    public static int topUp(Player player, ItemStack incoming) {
        if (incoming.isEmpty() || player.level().isClientSide) return 0;
        int moved = 0;
        for (Ammo.Kind kind : Ammo.Kind.values()) {
            List<ItemStack> row = stacks(player, kind);
            for (int i = 0; i < row.size(); i++) {
                ItemStack held = row.get(i);
                if (incoming.isEmpty()) return moved;
                if (!ItemStack.isSameItemSameComponents(held, incoming)) continue;
                int n = Ammo.room(held.getCount(), limit(player, kind, i, held), incoming.getCount());
                held.grow(n);
                incoming.shrink(n);
                moved += n;
            }
        }
        return moved;
    }

    /** Sizes every kind's row to the player's perks now, not at the next second's check (a trial loadout's perks, #2076). */
    public static void refresh(ServerPlayer player) {
        if (store == null) return;
        int slots = slotsFor(player);
        for (Ammo.Kind kind : Ammo.Kind.values()) store.resize(player, kind, slots);
    }

    /** Slots of each kind this player should have, from their perks. */
    public static int slotsFor(ServerPlayer player) {
        return Ammo.slots(perk -> ExileSkills.has(player, perk));
    }

    static final class Events {
        @SubscribeEvent
        public void onProjectile(LivingGetProjectileEvent event) {
            if (!(event.getEntity() instanceof Player p)) return;
            ItemStack found = event.getProjectileItemStack();
            // Ammo held in a hand is a deliberate pick and wins; the bag (or creative's free arrow) comes after the slots.
            if (!found.isEmpty() && (found == p.getOffhandItem() || found == p.getMainHandItem())) return;
            ItemStack weapon = event.getProjectileWeaponItemStack();
            if (!(weapon.getItem() instanceof ProjectileWeaponItem launcher)) return;
            // The slots are a deliberate pick like a hand, so they take what a hand may hold (a crossbow's rockets too).
            ItemStack ammo = projectile(p, Ammo.Kind.ARROWS,
                    launcher.getSupportedHeldProjectiles(weapon).or(launcher.getAllSupportedProjectiles(weapon)));
            if (!ammo.isEmpty()) event.setProjectileItemStack(ammo);
        }

        @SubscribeEvent
        public void onTick(PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) refresh(p);
        }
    }
}
