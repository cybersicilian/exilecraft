package com.cybersicilian.exile_core.mixin.compat.propulsion;

import com.cybersicilian.exile_core.ui.client.JoinedReadout;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The fuel comparison appends a styled unit to the energy per millibucket. */
@Pseudo
@Mixin(targets = "dev.propulsionteam.propulsionsimulated.client.tooltip.CoralFuelTooltipProvider", remap = false)
abstract class FuelYieldMixin {
    @WrapOperation(method = "lambda$addText$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/MutableComponent;append(Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/MutableComponent;"))
    private static MutableComponent exile$yield(MutableComponent line, Component suffix, Operation<MutableComponent> original) {
        var display = JoinedReadout.append(line, suffix);
        return display == null ? original.call(line, suffix) : display;
    }
}
