package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.compat.CelestechFluids;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * CelesTech makes no gas of its own (#940): every machine, recipe table and tank of CelesTech's reaches a fluid through
 * {@code ModFluidos.Fluido.fuente()}, so for its hydrogen, oxygen, helium, argon and nitrogen that holder answers with
 * ChemLib's fluid ({@link CelestechFluids#chemLib}). The gas centrifuge, cryogenizer, thermoelectric generator and arc
 * furnace then make and take ChemLib's. Its own fluids stay registered, unmade. Named by string, applied only with
 * CelesTech loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.crist.celestech.registro.ModFluidos$Fluido", remap = false)
abstract class ChemLibGasesMixin {
    @Shadow
    @Final
    private String id;

    @Inject(method = "fuente", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$chemLib(CallbackInfoReturnable<DeferredHolder<Fluid, ?>> cir) {
        DeferredHolder<Fluid, Fluid> gas = CelestechFluids.chemLib(id);
        if (gas != null) cir.setReturnValue(gas);
    }
}
