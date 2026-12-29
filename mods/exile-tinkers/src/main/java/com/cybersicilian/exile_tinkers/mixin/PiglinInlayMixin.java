package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.assembly.TrimPlans;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.TrimMaterial;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import slimeknights.tconstruct.library.tools.item.armor.ModifiableArmorItem;

/** Distracting Trims checks vanilla components. The assembly bench stores the same material in a modifier. */
@Mixin(value = ModifiableArmorItem.class, remap = false)
abstract class PiglinInlayMixin {
    @Unique
    private static final TagKey<TrimMaterial> exile_tinkers$distraction = TagKey.create(
            Registries.TRIM_MATERIAL, ResourceLocation.parse("distractingtrims:distracts_piglins"));

    @ModifyReturnValue(method = "makesPiglinsNeutral", at = @At("RETURN"), require = 1)
    private boolean exile_tinkers$inlay(boolean original, ItemStack armor, LivingEntity wearer) {
        return original || TrimPlans.hasMaterial(armor, wearer.registryAccess(), exile_tinkers$distraction);
    }
}
