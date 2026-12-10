package com.cybersicilian.exile.compat.shapehammer;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * One shape hammer for every block that cycles its shape (rule 1, #1365). Handcrafted's hammer is the one kept; the
 * Macaw's roofing and window hammers are cut. Each Macaw block compares the held item with its own mod's hammer
 * ({@code item == ItemInit.HAMMER.get()}); the mixins in {@code mixin.macaw} pass that compare through
 * {@link #standIn}, so any item in {@code #exile_core:shape_hammers} counts as the hammer the block asks for.
 */
public final class ShapeHammers {
    public static final TagKey<Item> TAG =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "shape_hammers"));

    private ShapeHammers() {}

    /**
     * The item a block's hammer compare should see: the held item when both it and the hammer the block expects are
     * shape hammers, else the expected value unchanged (the block's other item checks, shears and the like, untouched).
     */
    @SuppressWarnings("deprecation") // builtInRegistryHolder: a tag test on the item without a stack
    public static Object standIn(Object expected, ItemStack held) {
        if (expected instanceof Item hammer && !held.isEmpty() && held.is(TAG)
                && hammer.builtInRegistryHolder().is(TAG)) {
            return held.getItem();
        }
        return expected;
    }
}
