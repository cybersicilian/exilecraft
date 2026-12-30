package com.cybersicilian.exile_commons.resident;

import com.cybersicilian.exile_core.progress.CutItems;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The first act in which this stock can be offered. tools/progression/trade_stock.py projects the Ledger into
 * optional tags. Untagged wares retain the importing pack's own rules. A stricter date wins across added tags.
 */
public final class StockActs {
    private static final List<TagKey<Item>> BY_ACT = IntStream.rangeClosed(1, 10)
            .mapToObj(i -> TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(
                    "exile_commons", "stock/act_" + i))).toList();

    private StockActs() {}

    public static boolean open(ItemStack stack, int act) {
        return !stack.isEmpty() && open(stack.getItem(), act);
    }

    public static boolean open(ResourceLocation id, int act) {
        return BuiltInRegistries.ITEM.getOptional(id).filter(i -> open(i, act)).isPresent();
    }

    public static boolean open(Item item, int act) {
        if (act < 0 || item == Items.AIR || item.builtInRegistryHolder().is(CutItems.TAG)) return false;
        for (int i = BY_ACT.size(); i > act; i--) {
            if (item.builtInRegistryHolder().is(BY_ACT.get(i - 1))) return false;
        }
        return true;
    }
}
