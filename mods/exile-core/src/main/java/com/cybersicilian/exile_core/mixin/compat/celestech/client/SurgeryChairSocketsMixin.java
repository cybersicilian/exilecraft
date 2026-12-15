package com.cybersicilian.exile_core.mixin.compat.celestech.client;

import com.cybersicilian.exile_core.implant.CelestechImplants;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The surgery chair's zone panel shows the implant frame's socket (#3389). {@code ficha} counts the zone's open sockets
 * for drawing; {@code actualizar} rechecks every implant on the shelf with {@code ReglasImplantes.puedeInstalar}, so the
 * player is named for it ({@code ImplantFrameSocketsMixin}) and a shelf implant the frame makes room for is offered.
 * The frame flag comes from the server ({@code ImplantData.Sync}). Client only, applied only with CelesTech loaded.
 */
@Mixin(targets = "com.crist.celestech.cliente.silla.PanelZona", remap = false)
abstract class SurgeryChairSocketsMixin {
    @WrapOperation(method = "ficha", at = @At(value = "INVOKE",
            target = "Lcom/crist/celestech/silla/ReglasZona;abiertos(I)I"), require = 0)
    private int exile$frameSockets(int chairLevel, Operation<Integer> original) {
        int opened = original.call(chairLevel);
        Player self = Minecraft.getInstance().player;
        return self == null ? opened : CelestechImplants.sockets(self, opened);
    }

    @Inject(method = "actualizar", at = @At("HEAD"), require = 0)
    private void exile$patient(Player player, CallbackInfo ci) {
        CelestechImplants.beginSurgery(player);
    }

    @Inject(method = "actualizar", at = @At("RETURN"), require = 0)
    private void exile$done(Player player, CallbackInfo ci) {
        CelestechImplants.endSurgery();
    }
}
