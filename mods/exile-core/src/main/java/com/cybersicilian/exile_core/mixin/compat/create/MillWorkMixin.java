package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe only accepted recipe output. Returning a bucket or rolling an empty result earns nothing. */
@Mixin(value = MillstoneBlockEntity.class, remap = false)
abstract class MillWorkMixin {
    @WrapOperation(method = "lambda$process$1", at = @At(value = "INVOKE", target =
            "Lnet/neoforged/neoforge/items/ItemHandlerHelper;insertItemStacked(Lnet/neoforged/neoforge/items/IItemHandler;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$milled(IItemHandler dest, ItemStack result, boolean simulate, Operation<ItemStack> insert) {
        int offered = result.getCount();
        var item = result.getItem();
        ItemStack rest = insert.call(dest, result, simulate);
        MillstoneBlockEntity mill = (MillstoneBlockEntity) (Object) this;
        if (simulate || rest.getCount() >= offered || !(mill.getLevel() instanceof ServerLevel level)
                || mill.getSpeed() == 0 || !mill.hasNetwork()) return rest;

        if (BuiltInRegistries.ITEM.getKey(item).toString().equals("create:wheat_flour"))
            WorkEvidence.nearby(level, mill.getBlockPos(), "flour");
        for (var source : mill.getOrCreateNetwork().sources.keySet()) {
            if (source.getGeneratedSpeed() == 0 || source.getSpeed() != source.getGeneratedSpeed()) continue;
            switch (BuiltInRegistries.BLOCK.getKey(source.getBlockState().getBlock()).toString()) {
                case "create:water_wheel", "create:large_water_wheel", "create:windmill_bearing" -> {
                    WorkEvidence.nearby(level, mill.getBlockPos(), "mill");
                    return rest;
                }
                case "createhorsepower:horse_crank" -> {
                    WorkEvidence.nearby(level, mill.getBlockPos(), "horse_mill");
                    return rest;
                }
            }
        }
        return rest;
    }
}
