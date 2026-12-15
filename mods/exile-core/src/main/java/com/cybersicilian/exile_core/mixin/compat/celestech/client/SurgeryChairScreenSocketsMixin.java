package com.cybersicilian.exile_core.mixin.compat.celestech.client;

import com.cybersicilian.exile_core.implant.CelestechImplants;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The surgery chair screen animates a zone's open sockets when it is chosen ({@code elegir}); with the implant frame
 * fitted that count includes the frame's socket (#3389), as the zone panel draws it ({@code SurgeryChairSocketsMixin}).
 * Client only, applied only with CelesTech loaded.
 */
@Mixin(targets = "com.crist.celestech.cliente.silla.SillaCirugiaScreen", remap = false)
abstract class SurgeryChairScreenSocketsMixin {
    @WrapOperation(method = "elegir", at = @At(value = "INVOKE",
            target = "Lcom/crist/celestech/silla/ReglasZona;abiertos(I)I"), require = 0)
    private int exile$frameSockets(int chairLevel, Operation<Integer> original) {
        int opened = original.call(chairLevel);
        Player self = Minecraft.getInstance().player;
        return self == null ? opened : CelestechImplants.sockets(self, opened);
    }
}
