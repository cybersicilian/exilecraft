package com.cybersicilian.exile_tinkers.fishing;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.hook.behavior.AttributesModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Angling, the fishing rod's born trait (Ian, 2026-12-18: "I only want one generic type of Rod, but Tinkers based";
 * docs/progression/families/fishing.md § The rod): the rod's first part, its limb, sets Fishing power by its material's
 * tier, {@value #POWER_PER_TIER} for each tier past the first, while the rod is in a hand. It is Exile Core's
 * {@code exile_core:skill_stat.fishing.power} attribute, so it adds to the skill's own power and to gear affixes, and
 * Core turns the sum into the hook's luck (one level per 10). A tier 1 rod (wood, bamboo, bone) adds none; a tier 4 limb
 * adds 12.
 */
public final class AnglingModifier extends NoLevelsModifier implements AttributesModifierHook {
    public static final ModifierId ID = new ModifierId(ExileTinkers.id("angling"));
    public static final double POWER_PER_TIER = 4.0;
    private static final ResourceLocation POWER = ResourceLocation.fromNamespaceAndPath("exile_core", "skill_stat.fishing.power");

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.ATTRIBUTES);
    }

    /** Fishing power a rod whose first part is of {@code tier} adds. */
    public static double power(int tier) {
        return POWER_PER_TIER * Math.max(0, tier - 1);
    }

    /** Fishing power this rod adds in a hand. */
    public static double power(IToolStackView tool) {
        if (tool.getMaterials().size()==0) return 0;
        double nativePower=power(tool.getMaterial(0).get().getTier());
        return com.cybersicilian.exile_tinkers.forge.ComponentMaterials.at(tool,0)
                .map(limb->nativePower*(.9+.2*limb.flex())).orElse(nativePower);
    }

    @Override
    public void addAttributes(IToolStackView tool, ModifierEntry modifier, EquipmentSlot slot,
            BiConsumer<Attribute, AttributeModifier> consumer) {
        if (slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND) return;
        double power = power(tool);
        Attribute stat = BuiltInRegistries.ATTRIBUTE.get(POWER);
        if (power > 0 && stat != null) {
            consumer.accept(stat, new AttributeModifier(ExileTinkers.id("angling_" + slot.getName()), power,
                    AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
