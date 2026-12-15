package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.implant.CelestechImplants;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The implant frame opens one more socket in every CelesTech zone (#3389): {@code ReglasImplantes.puedeInstalar} asks
 * {@code ReglasZona.abiertos(chairLevel)} how many sockets a zone has, and the answer passes through
 * {@link CelestechImplants#sockets(int)}, which adds the frame's for the patient being checked (set by
 * {@code ImplantSurgeryPatientMixin} on the server and {@code client.SurgeryChairSocketsMixin} in the chair screen).
 * Only the socket count moves: the chair's level still gates each implant's tier, and the energy core, the one implant
 * per family and the neural load are CelesTech's checks, untouched. Named by string, applied only with CelesTech
 * loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.crist.celestech.implantes.ReglasImplantes", remap = false)
abstract class ImplantFrameSocketsMixin {
    @WrapOperation(method = "puedeInstalar", at = @At(value = "INVOKE",
            target = "Lcom/crist/celestech/silla/ReglasZona;abiertos(I)I"), require = 0)
    private static int exile$frameSockets(int chairLevel, Operation<Integer> original) {
        return CelestechImplants.sockets(original.call(chairLevel));
    }
}
