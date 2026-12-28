package com.cybersicilian.exile_core.mixin.compat.chiselsandbits.samples;

import com.cybersicilian.exile_core.client.perf.ChiselSamples;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Only the original memoized default item's factory. No changes to Guava memoization. */
@Pseudo
@Mixin(targets = "mod.chiselsandbits.item.ChiseledBlockItem", remap = false)
abstract class DefaultItemMixin {
    @WrapMethod(method = "lambda$static$1()Lnet/minecraft/world/item/ItemStack;", require = 0, allow = 1)
    private static ItemStack exile$defaultSamples(Operation<ItemStack> factory) {
        return ChiselSamples.duringDefault(() -> factory.call());
    }
}
