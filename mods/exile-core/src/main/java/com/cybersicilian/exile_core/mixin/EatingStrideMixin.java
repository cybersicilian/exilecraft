package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.GritPerks;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.UseAnim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only skip the client's input penalty. Food duration, bow draw, use packets and hunger rules stay unchanged. */
@Mixin(LocalPlayer.class)
abstract class EatingStrideMixin {
    @ModifyExpressionValue(method = {"aiStep","canStartSprinting"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean exile$fullStride(boolean using) {
        if (!using || !FightSync.clientHas(GritPerks.GRIT_TEETH)) return using;
        var player = (LocalPlayer)(Object)this;
        if (player.getHealth()>=player.getMaxHealth()*.5f) return true;
        var animation = player.getUseItem().getUseAnimation();
        return animation!=UseAnim.EAT && animation!=UseAnim.DRINK;
    }
}
