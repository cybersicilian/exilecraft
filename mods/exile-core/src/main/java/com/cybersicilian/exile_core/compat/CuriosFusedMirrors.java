package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.accessory.Mirrors;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.accessory.AccessoryRegistry;
import com.cybersicilian.exile_core.accessory.Fused;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * A combined accessory's parts, worn (design: Accessories, Combining). Each tick on the server, every part of every
 * combined accessory in the pool is worn as a mirror in the hidden {@code fused} slot (Exile Core's
 * {@code data/exile_core/curios/slots/fused.json}: no screen shows it, only mirrors fit it, and its contents are
 * destroyed, never dropped, on death). Every mod that looks among the worn accessories for its own finds the mirror
 * and runs it: Artifacts, Botania, Ars, Iron's Spells, Apotheosis' affixes. The combined accessory is the truth; what
 * happens to a mirror (wear, a part used up) is written back to it first ({@link Mirrors}). Slot size is a permanent
 * modifier, so mirrors are saved with the player and still fit on the next login.
 *
 * <p>Mirrors never leave that slot by any path we know of; as a backstop, one found loose (in the inventory, on the
 * cursor or as a dropped item) is deleted.
 *
 * <p>The check runs every tick, but the plan only when something moved: a cheap hash of the hosts' parts and the worn
 * mirrors (item, count, components, link) is compared with the one left by the last pass, so a part used up or a host
 * swapped is synced the same tick, and an unchanged loadout costs a hash, not a plan and a copy per mirror. A full
 * plan still runs every {@link #SWEEP_TICKS} as a backstop against a hash collision (#2261 item 1).
 */
final class CuriosFusedMirrors {
    private static final ResourceLocation SIZE = ResourceLocation.fromNamespaceAndPath("exile_core", "fused_parts");
    private static final int SWEEP_TICKS = 20;
    private static final Mirrors<ItemStack> MIRRORS = new Mirrors<>(CuriosFusedMirrors::hash, ItemStack::isEmpty);
    /** Each player's loadout hash after their last pass; weak, so a respawned or departed player's entry goes. */
    private static final Map<ServerPlayer, Long> LAST = new WeakHashMap<>();

    private CuriosFusedMirrors() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(CuriosFusedMirrors::tick);
        NeoForge.EVENT_BUS.addListener(CuriosFusedMirrors::strayDrop);
    }

    /** Item, count and components; 0 for empty. */
    static long hash(ItemStack stack) {
        return stack.isEmpty() ? 0L : 31L * ItemStack.hashItemAndComponents(stack) + stack.getCount();
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        boolean sweepTick = player.tickCount % SWEEP_TICKS == 0;
        if (sweepTick) sweep(player);
        ICuriosItemHandler curios = CuriosApi.getCuriosInventory(player).orElse(null);
        if (curios == null) return;
        ICurioStacksHandler pool = curios.getStacksHandler(AccessoryPool.POOL).orElse(null);
        ICurioStacksHandler fused = curios.getStacksHandler(AccessoryPool.FUSED).orElse(null);
        if (pool == null || fused == null) return;
        IDynamicStackHandler hosts = pool.getStacks();
        Long last = LAST.get(player);
        if (!sweepTick && last != null && last == loadout(hosts, fused.getStacks())) return;
        sync(hosts, fused);
        LAST.put(player, loadout(hosts, fused.getStacks()));   // after the pass: its own writes are not a change
    }

    /** Hosts' parts by slot and the worn mirrors, folded into one hash; no copies, no maps. */
    private static long loadout(IDynamicStackHandler hosts, IDynamicStackHandler worn) {
        long h = hosts.getSlots();
        for (int i = 0; i < hosts.getSlots(); i++) {
            Fused f = hosts.getStackInSlot(i).get(AccessoryRegistry.FUSED.get());
            if (f == null) continue;
            h = h * 31 + i;
            for (ItemStack part : f.parts()) h = h * 31 + hash(part);
        }
        h = h * 31 + worn.getSlots();
        for (int j = 0; j < worn.getSlots(); j++) h = h * 31 + hash(worn.getStackInSlot(j));
        return h;
    }

    /** One pass for the player, outside the tick (GameTests). */
    static void sync(Player player) {
        CuriosApi.getCuriosInventory(player).ifPresent(curios -> curios.getStacksHandler(AccessoryPool.POOL)
                .ifPresent(pool -> curios.getStacksHandler(AccessoryPool.FUSED).ifPresent(f -> sync(pool.getStacks(), f))));
    }

    private static void sync(IDynamicStackHandler hosts, ICurioStacksHandler fused) {
        Map<Integer, List<ItemStack>> held = new TreeMap<>();
        for (int i = 0; i < hosts.getSlots(); i++) {
            Fused f = hosts.getStackInSlot(i).get(AccessoryRegistry.FUSED.get());
            if (f != null) held.put(i, f.parts());
        }
        IDynamicStackHandler worn = fused.getStacks();
        if (held.isEmpty() && worn.getSlots() == 0) return;
        List<Mirrors.Mirror<ItemStack>> current = new ArrayList<>(worn.getSlots());
        for (int j = 0; j < worn.getSlots(); j++) {
            ItemStack m = worn.getStackInSlot(j);
            Mirrors.Link link = m.get(AccessoryRegistry.MIRROR.get());
            ItemStack bare = m.copy();
            bare.remove(AccessoryRegistry.MIRROR.get());
            current.add(new Mirrors.Mirror<>(bare, link));
        }
        Mirrors.Plan<ItemStack> plan = MIRRORS.plan(held, current);
        plan.hostUpdates().forEach((slot, parts) -> {
            ItemStack host = hosts.getStackInSlot(slot);
            Fused f = host.get(AccessoryRegistry.FUSED.get());
            if (f != null) host.set(AccessoryRegistry.FUSED.get(), f.withParts(parts));
        });
        if (plan.rebuild()) wear(fused, plan.wear());
    }

    /** Clears the slot, sizes it to the parts, then puts each part in with its link. */
    private static void wear(ICurioStacksHandler fused, List<Mirrors.Mirror<ItemStack>> parts) {
        IDynamicStackHandler old = fused.getStacks();
        for (int j = 0; j < old.getSlots(); j++) old.setStackInSlot(j, ItemStack.EMPTY);
        if (fused.getSlots() != parts.size()) {
            fused.removeModifier(SIZE);
            if (!parts.isEmpty()) {
                fused.addPermanentModifier(new AttributeModifier(SIZE, parts.size(), AttributeModifier.Operation.ADD_VALUE));
            }
            fused.update();
        }
        IDynamicStackHandler slots = fused.getStacks();
        for (int j = 0; j < parts.size() && j < slots.getSlots(); j++) {
            ItemStack m = parts.get(j).stack().copy();
            m.set(AccessoryRegistry.MIRROR.get(), parts.get(j).link());
            slots.setStackInSlot(j, m);
        }
    }

    private static void sweep(ServerPlayer player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).has(AccessoryRegistry.MIRROR.get())) inv.setItem(i, ItemStack.EMPTY);
        }
        if (player.containerMenu.getCarried().has(AccessoryRegistry.MIRROR.get())) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
    }

    private static void strayDrop(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity item && item.getItem().has(AccessoryRegistry.MIRROR.get())) {
            event.setCanceled(true);
        }
    }
}
