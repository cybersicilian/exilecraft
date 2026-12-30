package com.cybersicilian.exile_core.mixin.compat.vampirism;

import com.cybersicilian.exile_core.forms.Vampire;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replace only Vampirism's sunlight penalty. Ordinary burns and attacks still apply. */
@Pseudo
@Mixin(targets = "de.teamlapen.vampirism.entity.player.vampire.VampirePlayer", remap = false)
abstract class ShroudMixin {
    @Inject(method = "handleSunDamage(Z)V", at = @At("HEAD"), cancellable = true)
    private void exile$shroud(boolean exposed, CallbackInfo ci) {
        if (((IVampirePlayer) (Object) this).asEntity() instanceof ServerPlayer p && Vampire.shrouded(p))
            ci.cancel();
    }
}
