package com.cybersicilian.exile_core.mixin.compat.celestech.client;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * CelesTech's "view in the tablet" keys open the Holotablet's Wiki on the item under the cursor or in view; the Wiki is
 * cut ({@code HolotabletGuideAppsMixin}, #707), so no item has a tablet page: no hold ring, no "Hold V: view in the
 * tablet" tooltip line, and the two keys stay out of the Controls list. Client only.
 */
@Mixin(targets = "com.crist.celestech.cliente.guia.TeclaVer", remap = false)
abstract class TeclaVerOffMixin {
    @Inject(method = "pagina", at = @At("HEAD"), cancellable = true)
    private static void exile$noTabletPage(ItemStack stack, CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(null);
    }

    @Inject(method = "registrar", at = @At("HEAD"), cancellable = true)
    private static void exile$noViewKeys(RegisterKeyMappingsEvent event, CallbackInfo ci) {
        ci.cancel();
    }
}
