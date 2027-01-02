package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.Weave;
import com.cybersicilian.exile.rules.spellcraft.Weave.Supply;
import com.cybersicilian.exile.rules.station.Bill;
import com.cybersicilian.exile_core.storage.nearby.NearbySupplies;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The held weave supplies its existing settings. Recompute against live inventory at acceptance. */
public final class ForgeStock {
    private ForgeStock() {}

    public static TagKey<Item> role(Supply supply) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(
                "exile_core", "spellforge/" + supply.name().toLowerCase(Locale.ROOT)));
    }

    public static List<ItemStack> choices(Supply supply) {
        return BuiltInRegistries.ITEM.getTag(role(supply)).stream().flatMap(tag -> tag.stream())
                .map(holder -> holder.value().getDefaultInstance()).filter(ForgeStock::plain).toList();
    }

    private static boolean plain(ItemStack stack) {
        return !stack.isEmpty() && stack.getComponentsPatch().isEmpty() && !stack.hasCraftingRemainingItem();
    }

    public static List<Supply> due(Player player, Weave draft, String original) {
        return player.isCreative() ? List.of() : draft.needed(Weave.decode(original));
    }

    /** One selected plain item per unit, in the order the player reviews. */
    public record Pick(ItemStack item, int slot) {
        public ResourceLocation id() { return BuiltInRegistries.ITEM.getKey(item.getItem()); }
    }

    public static List<Pick> plan(Player player, List<Supply> bill, Map<ResourceLocation, Long> nearby) {
        if (bill.isEmpty()) return List.of();
        var items = player.getInventory().items;
        var tags = bill.stream().map(ForgeStock::role).toList();
        var pool = new ArrayList<Pick>();
        for (int i = 0; i < items.size(); i++) {
            var stack = items.get(i);
            if (i != player.getInventory().selected && plain(stack)) pool.add(new Pick(stack, i));
        }
        var seen = new HashSet<Item>();
        for (var supply : new LinkedHashSet<>(bill)) {
            for (var stack : choices(supply)) {
                var pick = new Pick(stack, -1);
                if (seen.add(stack.getItem()) && nearby.getOrDefault(pick.id(), 0L) > 0) pool.add(pick);
            }
        }
        int[] counts = pool.stream().mapToInt(pick -> pick.slot >= 0 ? pick.item.getCount()
                : (int) Math.min(bill.size(), nearby.get(pick.id()))).toArray();
        int[] slots = Bill.pick(bill.size(), counts, (u, slot) -> pool.get(slot).item.is(tags.get(u)));
        return slots == null ? null : Arrays.stream(slots).mapToObj(pool::get).toList();
    }

    static boolean pay(ServerPlayer player, Weave draft, ItemStack book, List<ResourceLocation> shown) {
        var bill = due(player, draft, Spellforge.data(book).getString("pattern"));
        if (bill.size() != shown.size()) return false;
        if (bill.isEmpty()) return true;
        var picks = plan(player, bill, NearbySupplies.contents(player));
        if (picks == null || !picks.stream().map(Pick::id).toList().equals(shown)) return false;
        try (var nearby = new NearbySupplies(player)) {
            for (var pick : picks) {
                if (pick.slot < 0 && !nearby.reserve(s -> plain(s) && s.is(pick.item.getItem()), 1)) return false;
            }
            for (var pick : picks) if (pick.slot >= 0) pick.item.shrink(1);
            nearby.commit();
            player.getInventory().setChanged();
            return true;
        }
    }
}
