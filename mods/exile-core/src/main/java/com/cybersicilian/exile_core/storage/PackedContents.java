package com.cybersicilian.exile_core.storage;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** The sealed cargo Create stores on a parcel, readable on either side without opening it or loading Create. */
public final class PackedContents {
    private static final ResourceLocation CONTENTS = ResourceLocation.fromNamespaceAndPath("create", "package_contents");

    private PackedContents() {}

    public static ItemContainerContents parcel(ItemStack stack) {
        if (stack.isEmpty()) return null;
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(CONTENTS);
        return type != null && stack.get(type) instanceof ItemContainerContents goods ? goods : null;
    }
}
