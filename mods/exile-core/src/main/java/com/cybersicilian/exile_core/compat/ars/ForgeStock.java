package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.Weave;
import com.cybersicilian.exile.rules.spellcraft.Weave.Supply;
import com.cybersicilian.exile.rules.station.Bill;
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

    /** Main inventory and hotbar only. Never touch worn, offhand, nested or annotated stock. */
    public static int[] plan(Player player, List<Supply> bill) {
        if (bill.isEmpty()) return new int[0];
        var items = player.getInventory().items;
        var tags = bill.stream().map(ForgeStock::role).toList();
        int[] counts = new int[items.size()];
        for (int i = 0; i < items.size(); i++) {
            var stack = items.get(i);
            if (i != player.getInventory().selected && plain(stack)) counts[i] = stack.getCount();
        }
        return Bill.pick(bill.size(), counts, (u, slot) -> items.get(slot).is(tags.get(u)));
    }

    /** Identify each unit shown, in bill order. A reshuffled stack of the same plain item still works. */
    public static List<ResourceLocation> identities(Player player, int[] slots) {
        return Arrays.stream(slots).mapToObj(slot -> BuiltInRegistries.ITEM.getKey(
                player.getInventory().items.get(slot).getItem())).toList();
    }

    static boolean pay(ServerPlayer player, Weave draft, ItemStack book, List<ResourceLocation> shown) {
        var bill = due(player, draft, Spellforge.data(book).getString("pattern"));
        int[] slots = plan(player, bill);
        if (slots == null || !identities(player, slots).equals(shown)) return false;
        // Selection and debit run together on the server thread, after the quote and glyph checks.
        for (int slot : slots) player.getInventory().items.get(slot).shrink(1);
        if (slots.length != 0) player.getInventory().setChanged();
        return true;
    }
}
