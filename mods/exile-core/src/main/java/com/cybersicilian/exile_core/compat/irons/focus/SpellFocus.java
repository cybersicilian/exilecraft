package com.cybersicilian.exile_core.compat.irons.focus;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.Optional;

/**
 * A spell focus (Ian's pick for #3565, 2026-12-17: "spell foci" so the reference spell keeps 0.7 of each act's damage
 * road): held in the off hand it raises Iron's spell power by its tier's share, every school alike. One focus a tier,
 * Acts 1 to 7, each made from its act's magic material round the focus before it ({@link SpellFoci}). Magic opens at
 * Act 1, so there is none for Act 0. The attribute is looked up by name, so without Iron's Spells loaded the focus is
 * a plain item.
 */
public class SpellFocus extends Item {
    static final ResourceKey<Attribute> SPELL_POWER =
            ResourceKey.create(Registries.ATTRIBUTE, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "spell_power"));

    private final double power;
    private final ResourceLocation id;
    private ItemAttributeModifiers modifiers;

    public SpellFocus(ResourceLocation id, double power, Properties props) {
        super(props);
        this.id = id;
        this.power = power;
    }

    /** The spell power the focus adds in the off hand (Iron's base is 1). */
    public double power() { return power; }

    @Override
    @SuppressWarnings("deprecation")
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        if (modifiers == null) {
            Optional<Holder.Reference<Attribute>> attr = BuiltInRegistries.ATTRIBUTE.getHolder(SPELL_POWER);
            modifiers = attr.map(a -> ItemAttributeModifiers.builder()
                    .add(a, new AttributeModifier(id, power, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.OFFHAND)
                    .build()).orElse(ItemAttributeModifiers.EMPTY);
        }
        return modifiers;
    }
}
