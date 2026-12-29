package com.cybersicilian.exile_core.mixin.compat.burnt;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Burnt rolls charcoal and ash after the loot table. Only a log still burning can crumble. */
@Mixin(targets = "net.pixelbank.burnt.util.BurntAshDrops", remap = false)
abstract class TimberDropsMixin {
    @Inject(method = "applyBurntDrops(Ljava/util/List;Lnet/minecraft/world/level/storage/loot/LootParams$Builder;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void exile$keepColdTimber(List<ItemStack> drops, LootParams.Builder context, CallbackInfo ci) {
        var state = context.getOptionalParameter(LootContextParams.BLOCK_STATE);
        if (state == null || !state.is(TagKey.create(Registries.BLOCK, ResourceLocation.parse("burnt:burning_logs")))) ci.cancel();
    }
}
