package com.cybersicilian.exile.compat.mixin.gravestone;

import com.cybersicilian.exile.compat.gravestone.DeathLikeness;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.maxhenkel.gravestone.corelib.death.Death;
import de.maxhenkel.gravestone.tileentity.GraveStoneTileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A grave carries the name of the character in it. */
@Mixin(value = GraveStoneTileEntity.class, remap = false)
public abstract class GraveNameMixin {
    @Shadow(remap = false)
    protected Death death;

    @ModifyExpressionValue(method = {"getGraveName", "getDefaultName"}, remap = false, at = @At(value = "INVOKE",
            target = "Lde/maxhenkel/gravestone/corelib/death/Death;getPlayerName()Ljava/lang/String;"))
    private String exile_compat$name(String account) { return DeathLikeness.name(death, account); }
}
