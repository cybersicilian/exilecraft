package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/**
 * Worn gear that is not armour: an item in {@code #exile_core:no_armor} keeps its slot and its job but loses every
 * armour stat (armour, toughness, knockback resistance) its mod gave it. The jetpack is the first (#958, vehicles'
 * hook 10): Create Jetpack builds it on Create's copper diving armour, so worn in the chest slot it would be armour
 * too, and the pack's armour comes from Tinkers (no vanilla gear). Other modifiers (speed, reach) stay.
 */
public final class NoArmor {
    public static final TagKey<Item> TAG =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "no_armor"));
    static final List<Holder<Attribute>> STATS =
            List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE);

    @SubscribeEvent
    public void onModifiers(ItemAttributeModifierEvent event) {
        if (event.getItemStack().is(TAG)) strip(event);
    }

    static void strip(ItemAttributeModifierEvent event) {
        STATS.forEach(event::removeAllModifiersFor);
    }

    /** The armour a stack adds in all, after every hook (a GameTest reads it). */
    static double armor(ItemStack stack) {
        ItemAttributeModifiers mods = stack.getAttributeModifiers();
        return mods.modifiers().stream().filter(e -> STATS.contains(e.attribute()))
                .mapToDouble(e -> Math.abs(e.modifier().amount())).sum();
    }
}
