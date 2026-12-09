package com.cybersicilian.exile_core.mixin.reading;

import com.cybersicilian.exile_core.reading.client.LegibleText;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.Function;
import net.minecraft.client.renderer.blockentity.SignRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A sign's face (hanging signs too) is written as the local player reads it, by Reading (docs/reading.md). */
@Mixin(SignRenderer.class)
public abstract class SignLegibleMixin {
    @WrapOperation(method = "renderSignText", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/SignText;getRenderMessages(ZLjava/util/function/Function;)[Lnet/minecraft/util/FormattedCharSequence;"))
    private FormattedCharSequence[] exile$legible(SignText text, boolean filtered, Function<Component, FormattedCharSequence> split,
                                                  Operation<FormattedCharSequence[]> original,
                                                  @Local(argsOnly = true) BlockPos pos,
                                                  @Local(argsOnly = true, ordinal = 0) int packedLight) {
        return LegibleText.sign(text, filtered, split, pos, packedLight, () -> original.call(text, filtered, split));
    }
}
