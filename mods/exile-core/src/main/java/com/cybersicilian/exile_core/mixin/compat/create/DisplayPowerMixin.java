package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.ui.client.JoinedReadout;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The display link lesson assembles its example without the usual language builder. */
@Pseudo
@Mixin(targets = "com.simibubi.create.infrastructure.ponder.scenes.DisplayScenes", remap = false)
abstract class DisplayPowerMixin {
    @WrapOperation(method = "link", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/MutableComponent;append(Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/MutableComponent;"))
    private static MutableComponent exile$board(MutableComponent line, Component suffix, Operation<MutableComponent> original) {
        var display = JoinedReadout.append(line, suffix);
        return display == null ? original.call(line, suffix) : display;
    }
}
