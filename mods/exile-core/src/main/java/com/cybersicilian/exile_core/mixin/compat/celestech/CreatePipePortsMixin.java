package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.compat.CelestechFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * CelesTech's machines open their fluid ports to Create's pipes (#940): a block in
 * {@code #exile_core:celestech_fluid_conduits} beside a machine face is a conduit ({@code conductoEn}), and it serves
 * every liquid and gas port there ({@code motivoNo}), so a Create pump draws its gases out and pushes its inputs in.
 * The machine's screen picks the face's port as it does for CelesTech's own pipes, which are cut. Named by string,
 * applied only with CelesTech loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.crist.celestech.automatizacion.Automatizacion", remap = false)
abstract class CreatePipePortsMixin {
    @Inject(method = "conductoEn", at = @At("RETURN"), cancellable = true, require = 0)
    private static void exile$createPipe(Level level, BlockPos pos, Direction side, CallbackInfoReturnable<Object> cir) {
        if (cir.getReturnValue() != null) return;
        Object conduit = CelestechFluids.conduitAt(level, pos);
        if (conduit != null) cir.setReturnValue(conduit);
    }

    @Inject(method = "motivoNo(Lcom/crist/celestech/automatizacion/Automatizable;Lcom/crist/celestech/automatizacion/Puerto;"
            + "Lcom/crist/celestech/automatizacion/Automatizacion$Conducto;Z)Ljava/lang/String;", at = @At("HEAD"), cancellable = true,
            require = 0)
    private static void exile$anyFluidPort(@Coerce Object machine, @Coerce Object port, @Coerce Object conduit, boolean strict,
                                          CallbackInfoReturnable<String> cir) {
        if (CelestechFluids.isCreate(conduit)) cir.setReturnValue(CelestechFluids.fluidPort(port) ? null : "tipo");
    }
}
