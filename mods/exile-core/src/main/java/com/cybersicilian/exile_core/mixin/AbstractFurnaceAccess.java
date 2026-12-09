package com.cybersicilian.exile_core.mixin;

import javax.annotation.Nullable;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Vanilla's private furnace step, for ContaminationGameTest (#2797): the vanilla furnace is retired and never ticks
 * ({@link RetiredFurnaceMixin}), so the test runs one smelt through {@code burn} directly.
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public interface AbstractFurnaceAccess {
    @Accessor("items")
    NonNullList<ItemStack> exile$items();

    @Invoker("burn")
    static boolean exile$burn(RegistryAccess access, @Nullable RecipeHolder<?> recipe, NonNullList<ItemStack> inv, int max,
                              AbstractFurnaceBlockEntity furnace) {
        throw new AssertionError();
    }
}
