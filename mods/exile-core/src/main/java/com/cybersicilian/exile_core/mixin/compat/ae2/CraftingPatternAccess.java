package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.crafting.pattern.AECraftingPattern;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The crafting recipe (with its id) an encoded AE2 crafting pattern names; private in AE2 19.2.20 (#2575). */
@Mixin(value = AECraftingPattern.class, remap = false)
public interface CraftingPatternAccess {
    @Accessor("recipeHolder")
    RecipeHolder<?> exile$recipeHolder();
}
