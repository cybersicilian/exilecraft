package com.cybersicilian.exile_core.compat;

import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

/** Share the alloyer's physical catalyst without loading Tinkers classes on a Create-only install. */
public final class BasinAlloys {
    private static final TagKey<Block> CRUCIBLES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_tinkers", "alloy_crucibles"));
    private static final TagKey<Fluid> KEEPER_ALLOYS = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("exile_core", "keeper_alloys"));
    private static final Direction[] SIDES = Direction.values();

    private BasinAlloys() {}

    public static boolean allowed(BasinBlockEntity basin, MixingRecipe mix) {
        // Remelting stock needs heat alone. Most recipes never need to inspect a neighbouring block.
        if (mix.getFluidIngredients().isEmpty()) return true;
        for (var result : mix.getFluidResults()) {
            if (!result.getFluid().defaultFluidState().is(KEEPER_ALLOYS)) continue;
            var level = basin.getLevel();
            if (level == null) return false;
            for (var side : SIDES) {
                var pos = basin.getBlockPos().relative(side);
                if (level.isLoaded(pos) && level.getBlockState(pos).is(CRUCIBLES)) return true;
            }
            return false;
        }
        return true;
    }
}
