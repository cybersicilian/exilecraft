package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.implant.CelestechImplants;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Names the patient for CelesTech's install check (#3389): {@code OperacionesImplantes.instalar} is where the surgery
 * chair fits an implant, and the only caller of {@code ReglasImplantes.puedeInstalar} that knows the player, so the
 * frame's socket ({@code ImplantFrameSocketsMixin}) counts for whoever is in the chair. Named by string, applied only
 * with CelesTech loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.crist.celestech.implantes.OperacionesImplantes", remap = false)
abstract class ImplantSurgeryPatientMixin {
    private static final String INSTALL = "instalar(Lnet/minecraft/world/entity/player/Player;ILnet/minecraft/world/item/"
            + "ItemStack;Ljava/lang/String;I)Lcom/crist/celestech/implantes/ReglasImplantes$Resultado;";

    @Inject(method = INSTALL, at = @At("HEAD"), require = 0)
    private static void exile$patient(Player player, int chairLevel, ItemStack implant, String family, int tier,
                                      CallbackInfoReturnable<Object> cir) {
        CelestechImplants.beginSurgery(player);
    }

    @Inject(method = INSTALL, at = @At("RETURN"), require = 0)
    private static void exile$done(Player player, int chairLevel, ItemStack implant, String family, int tier,
                                   CallbackInfoReturnable<Object> cir) {
        CelestechImplants.endSurgery();
    }
}
