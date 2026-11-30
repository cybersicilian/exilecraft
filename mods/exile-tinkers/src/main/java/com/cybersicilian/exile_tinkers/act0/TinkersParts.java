package com.cybersicilian.exile_tinkers.act0;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * Builds a Tinkers part of a given material: what knapping pops out, and what a clay mould gives when it is broken
 * off a copper pour (Exile Core's pottery). One call, no Tinkers types needed by the caller:
 * {@code TinkersParts.part(ResourceLocation.parse("tconstruct:pick_head"), "tconstruct:copper")}.
 *
 * <p>A mod that must not depend on Exile Tinkers can make the same stack itself: a Tinkers part keeps its material in
 * {@code minecraft:custom_data} as {@code {"Material": "tconstruct:copper"}} (a material variant, such as
 * {@code tconstruct:rock#granite}, is written the same way). In data, a recipe result does it with
 * {@code "components": {"minecraft:custom_data": {"Material": "tconstruct:copper"}}}.
 */
public final class TinkersParts {
    private TinkersParts() {
    }

    /**
     * A part of the given material, or {@link ItemStack#EMPTY} when the item is not a Tinkers part, the material id
     * does not parse, or the part can't be made of that material (a copper arrow shaft, say).
     *
     * @param part     the part item, e.g. {@code tconstruct:pick_head}
     * @param material a Tinkers material or material variant, e.g. {@code tconstruct:copper} or {@code tconstruct:rock#granite}
     */
    public static ItemStack part(ResourceLocation part, String material) {
        Item item = BuiltInRegistries.ITEM.get(part);
        return part(item, material);
    }

    /** As {@link #part(ResourceLocation, String)}, for an item already in hand. */
    public static ItemStack part(Item item, String material) {
        if (!(item instanceof IMaterialItem materialItem)) {
            return ItemStack.EMPTY;
        }
        MaterialVariantId id = MaterialVariantId.tryParse(material);
        if (id == null || !materialItem.canUseMaterial(id.getId())) {
            return ItemStack.EMPTY;
        }
        return materialItem.withMaterial(id);
    }

    /** Whether the item is a Tinkers part that can be made of the material. */
    public static boolean canMake(Item item, String material) {
        if (!(item instanceof IMaterialItem materialItem)) {
            return false;
        }
        MaterialVariantId id = MaterialVariantId.tryParse(material);
        return id != null && materialItem.canUseMaterial(id.getId());
    }
}
