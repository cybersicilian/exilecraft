package com.cybersicilian.exile_core.mixin.compat.monsterexpansion.client;

import com.cybersicilian.exile_core.skills.Bravery;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A great beast's roar shakes a brave player's view less. Its strength for everyone else is Monster Expansion's own. */
@Mixin(targets = "net.saksolm.monsterexpansion.client.RoarShakeHandler")
abstract class RoarShakeMixin {
    @ModifyVariable(method = "startShake(IFLnet/saksolm/monsterexpansion/client/ShakeEasing;)V", require = 0,
            at = @At("HEAD"), argsOnly = true)
    private static float exile$nerve(float intensity) {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        return p != null && com.cybersicilian.exile_core.character.Characters.has(p, "veteran_s_calm")
                ? 0 : intensity * Bravery.ClientState.left();
    }
}
