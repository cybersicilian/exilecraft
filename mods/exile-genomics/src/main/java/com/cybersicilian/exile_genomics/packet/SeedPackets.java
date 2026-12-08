package com.cybersicilian.exile_genomics.packet;

import com.cybersicilian.exile_genomics.ExileGenomics;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Seed packets form by themselves. Bred seeds rarely stack (each carries its own genome), so a few harvests used to
 * fill an inventory with one kind of seed. Now:
 * <ul>
 *   <li>When a kind in {@code #exile_genomics:packetable} (seeds, saplings, Dynamic Trees seeds) stands in two or more
 *   stacks in your inventory, they fold into one packet, made in the first stack's slot. Every stack after that
 *   joins the packet. A full packet leaves the next stacks loose until there are two of them again.</li>
 *   <li>A seed you pick up goes straight into a packet of its kind with room.</li>
 * </ul>
 * One stack of a kind stays loose: it already takes one slot. The check runs every {@link #PERIOD} ticks on the
 * server and leaves the inventory alone while something is on the cursor.
 */
public final class SeedPackets {
    public static final TagKey<Item> PACKETABLE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileGenomics.MODID, "packetable"));
    static final int PERIOD = 10;

    private SeedPackets() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(SeedPackets::onTick);
        NeoForge.EVENT_BUS.addListener(SeedPackets::onPickup);
    }

    public static boolean packetable(ItemStack stack) {
        return !stack.isEmpty() && stack.is(PACKETABLE) && !SeedPacketItem.is(stack);
    }

    static void onTick(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        if (p.level().isClientSide || p.isSpectator() || p.tickCount % PERIOD != 0) return;
        if (!p.containerMenu.getCarried().isEmpty()) return;
        if (consolidate(p.getInventory().items)) p.getInventory().setChanged();
    }

    /** Folds the loose seed stacks of {@code items} into packets as the class comment says; returns whether anything moved. */
    public static boolean consolidate(NonNullList<ItemStack> items) {
        Map<Item, List<Integer>> loose = new LinkedHashMap<>();
        Map<Item, List<Integer>> packets = new LinkedHashMap<>();
        for (int i = 0; i < items.size(); i++) {
            ItemStack s = items.get(i);
            if (SeedPacketItem.is(s)) {
                int slot = i;
                SeedPacketItem.contents(s).kind().ifPresent(k -> packets.computeIfAbsent(k, x -> new ArrayList<>()).add(slot));
            } else if (packetable(s)) {
                loose.computeIfAbsent(s.getItem(), x -> new ArrayList<>()).add(i);
            }
        }
        boolean moved = false;
        for (Map.Entry<Item, List<Integer>> kind : loose.entrySet()) {
            List<Integer> ps = new ArrayList<>(packets.getOrDefault(kind.getKey(), List.of()));
            List<Integer> ls = kind.getValue();
            if (ps.isEmpty() && ls.size() < 2) continue;
            for (int i = 0; i < ls.size(); i++) {
                int slot = ls.get(i);
                ItemStack s = items.get(slot);
                for (int p : ps) {
                    if (s.isEmpty()) break;
                    moved |= SeedPacketItem.fill(items.get(p), s) > 0;
                }
                if (s.isEmpty()) {
                    items.set(slot, ItemStack.EMPTY);
                } else if (i < ls.size() - 1) {   // packets full (or none yet) and more stacks behind: this one becomes a packet
                    items.set(slot, SeedPacketItem.of(s));
                    ps.add(slot);
                    moved = true;
                }
            }
        }
        return moved;
    }

    /** A seed picked up goes into a packet of its kind with room; what doesn't fit is picked up as usual. */
    static void onPickup(ItemEntityPickupEvent.Pre e) {
        Player p = e.getPlayer();
        ItemEntity entity = e.getItemEntity();
        if (p.level().isClientSide || e.canPickup().isFalse() || entity.hasPickUpDelay()) return;
        UUID target = entity.getTarget();
        if (target != null && !target.equals(p.getUUID())) return;
        ItemStack seeds = entity.getItem().copy();
        if (!packetable(seeds)) return;
        Inventory inv = p.getInventory();
        int took = 0;
        for (List<ItemStack> part : List.of(inv.items, inv.offhand)) {
            for (ItemStack packet : part) {
                if (seeds.isEmpty()) break;
                if (SeedPacketItem.is(packet)) took += SeedPacketItem.fill(packet, seeds);
            }
        }
        if (took == 0) return;
        inv.setChanged();
        p.take(entity, took);
        if (seeds.isEmpty()) {
            entity.discard();
            e.setCanPickup(TriState.FALSE);
        } else {
            entity.setItem(seeds);
        }
    }
}
