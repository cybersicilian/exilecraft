package com.cybersicilian.exile.compat.filters;

import com.hollingsworth.arsnouveau.common.items.data.ItemScrollData;
import com.hollingsworth.arsnouveau.common.items.itemscrolls.AllowItemScroll;
import com.hollingsworth.arsnouveau.common.items.itemscrolls.DenyItemScroll;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Optional Ars bridge. Mimic depends on an actual destination and stays with Ars. */
public final class ScrollRules extends FilterItemStack {
    private final ItemScrollData data;
    private final boolean deny;

    public ScrollRules(ItemStack scroll) {
        super(scroll);
        data = scroll.get(DataComponentRegistry.ITEM_SCROLL_DATA.get());
        deny = scroll.getItem() instanceof DenyItemScroll;
    }

    public static boolean configured(ItemStack sample) {
        return (sample.getItem() instanceof AllowItemScroll || sample.getItem() instanceof DenyItemScroll)
                && sample.has(DataComponentRegistry.ITEM_SCROLL_DATA.get());
    }

    /** Adapt a filter at Ars' scroll boundary without replacing the item in the player's hand or frame. */
    public static ItemStack asScroll(ItemStack sample) {
        if (!(sample.getItem() instanceof FilterItem) || !ItemRules.configured(sample)) return sample;
        if (FilterMode.of(sample) == FilterMode.MIMIC)
            return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:mimic_scroll")));
        return entry(sample, "ars_nouveau:allow_scroll");
    }

    /** A Whirlisprig records exclusions. Its own list applies the inversion once. */
    public static ItemStack asExclusion(ItemStack sample) {
        return sample.getItem() instanceof FilterItem && ItemRules.configured(sample)
                ? entry(sample, "ars_nouveau:deny_scroll") : sample;
    }

    private static ItemStack entry(ItemStack sample, String id) {
        ItemStack scroll = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
        scroll.set(DataComponentRegistry.ITEM_SCROLL_DATA.get(), new ItemScrollData(List.of(sample.copyWithCount(1))));
        return scroll;
    }

    public static boolean contains(ItemScrollData data, ItemStack candidate, Level level) {
        for (ItemStack entry : data.getItems()) {
            if (entry.isEmpty()) continue;
            if (entry.getItem() instanceof FilterItem && ItemRules.configured(entry)) {
                if (ItemRules.compile(entry).test(level, candidate)) return true;
            } else if (ItemStack.isSameItem(entry, candidate)) return true;
        }
        return false;
    }

    // Inherit isFilterItem(). Create copies scrolls as ghost samples and must never drop them on break.

    @Override
    public boolean test(Level level, ItemStack candidate, boolean respectComponents) {
        return !candidate.isEmpty() && (contains(data, candidate, level) != deny);
    }
}
