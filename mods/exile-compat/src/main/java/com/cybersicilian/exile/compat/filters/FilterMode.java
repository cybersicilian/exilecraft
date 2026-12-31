package com.cybersicilian.exile.compat.filters;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.filter.ListFilterItem;
import com.simibubi.create.content.logistics.filter.PackageFilterItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/** The held tier owns the item. Each editor owns only its native component group. */
public enum FilterMode {
    ITEMS("items", "filter", 60, false),
    TRAITS("traits", "attribute_filter", 61, false),
    ADDRESS("address", "package_filter", 62, true),
    MIMIC("mimic", "filter", 63, true);

    private static final String KEY = "exile_filter_mode";
    private final String key;
    private final ResourceLocation editor;
    public final int button;
    private final boolean routing;

    FilterMode(String key, String item, int button, boolean routing) {
        this.key = key;
        this.editor = ResourceLocation.fromNamespaceAndPath("create", item);
        this.button = button;
        this.routing = routing;
    }

    public static boolean supported(ItemStack stack) {
        return stack.getItem() instanceof ListFilterItem || stack.getItem() instanceof PackageFilterItem;
    }

    public boolean available(ItemStack stack) {
        return supported(stack) && (!routing || stack.getItem() instanceof PackageFilterItem);
    }

    public static FilterMode original(ItemStack stack) {
        return stack.getItem() instanceof PackageFilterItem ? ADDRESS : ITEMS;
    }

    /** Untouched stacks open in the exact mode they had before tiers. Ignore forged or obsolete tier choices. */
    public static FilterMode of(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null && data.contains(KEY)) {
            String selected = data.copyTag().getString(KEY);
            for (FilterMode mode : values()) if (mode.key.equals(selected) && mode.available(stack)) return mode;
        }
        return original(stack);
    }

    public static FilterMode forButton(ItemStack stack, int button) {
        for (FilterMode mode : values()) if (mode.button == button && mode.available(stack)) return mode;
        return null;
    }

    public boolean select(ItemStack stack) {
        if (!available(stack)) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (this == original(stack)) tag.remove(KEY);
            else tag.putString(KEY, key);
        });
        return true;
    }

    public Component label() { return Component.translatable("exile_compat.filter." + key); }
    public Component help() { return Component.translatable("exile_compat.filter." + key + ".help"); }

    public boolean configured(ItemStack stack) {
        return switch (this) {
            case ITEMS -> stack.has(AllDataComponents.FILTER_ITEMS);
            case TRAITS -> stack.has(AllDataComponents.ATTRIBUTE_FILTER_MATCHED_ATTRIBUTES);
            case ADDRESS -> stack.has(AllDataComponents.PACKAGE_ADDRESS);
            case MIMIC -> true;
        };
    }

    /** Temporary evaluator only. The physical stack and serialized ghost samples retain the original tier. */
    public ItemStack view(ItemStack stack) {
        ItemStack view = stack.transmuteCopy(BuiltInRegistries.ITEM.get(editor), 1);
        if (view.has(DataComponents.CUSTOM_DATA))
            CustomData.update(DataComponents.CUSTOM_DATA, view, tag -> tag.remove(KEY));
        return view;
    }

    public FilterItemStack wrap(ItemStack stack) {
        ItemStack view = view(stack);
        FilterItemStack matcher = ((FilterItem) view.getItem()).makeStackWrapper(view);
        return new FilterItemStack(stack) {
            @Override public boolean test(Level world, ItemStack candidate, boolean exact) {
                return !candidate.isEmpty() && matcher.test(world, candidate, exact);
            }

            @Override public boolean test(Level world, FluidStack candidate, boolean exact) {
                return !candidate.isEmpty() && matcher.test(world, candidate, exact);
            }
        };
    }
}
