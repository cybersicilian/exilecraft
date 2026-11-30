package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.accessory.Mirrors;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.accessory.AccessoryRegistry;
import com.cybersicilian.exile_core.accessory.Fused;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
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
 */
final class CuriosFusedMirrors {
    private static final ResourceLocation SIZE = ResourceLocation.fromNamespaceAndPath("exile_core", "fused_parts");
    private static final int SWEEP_TICKS = 20;
    private static final Mirrors<ItemStack> MIRRORS = new Mirrors<>(CuriosFusedMirrors::hash, ItemStack::isEmpty);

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
        if (player.tickCount % SWEEP_TICKS == 0) sweep(player);
        ICuriosItemHandler curios = CuriosApi.getCuriosInventory(player).orElse(null);
        if (curios == null) return;
        ICurioStacksHandler pool = curios.getStacksHandler(AccessoryPool.POOL).orElse(null);
        ICurioStacksHandler fused = curios.getStacksHandler(AccessoryPool.FUSED).orElse(null);
        if (pool == null || fused == null) return;
        sync(pool.getStacks(), fused);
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
