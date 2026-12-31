package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.ui.client.JoinedReadout;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One path for gauges, goggles, boiler output, item statistics and display links. */
@Pseudo
@Mixin(targets = "net.createmod.catnip.lang.LangBuilder", remap = false)
abstract class ShaftReadoutMixin {
    @Shadow private MutableComponent component;

    @Inject(method = "add(Lnet/minecraft/network/chat/MutableComponent;)Lnet/createmod/catnip/lang/LangBuilder;",
            at = @At("HEAD"), cancellable = true)
    private void exile$shaft(MutableComponent suffix, CallbackInfoReturnable<Object> cir) {
        var line = JoinedReadout.append(component, suffix);
        if (line != null) {
            component = line;
            cir.setReturnValue(this);
        }
    }
}
