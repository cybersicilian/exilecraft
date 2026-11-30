package com.cybersicilian.exile_core.mixin.compat.computercraft;

import com.cybersicilian.exile_core.event.NicheMods;
import com.mojang.authlib.GameProfile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A turtle running a command trains its owner's Programming ({@link NicheMods#turtleWorked}, #1000). CC: Tweaked
 * keeps no author on a program, so the turtle's owner (who placed it) stands in. Applied only with CC: Tweaked loaded
 * (CompatMixinPlugin); {@code require = 0} so a renamed method only loses the XP.
 */
@Pseudo
@Mixin(targets = "dan200.computercraft.shared.turtle.core.TurtleBrain")
abstract class TurtleCommandMixin {
    @Shadow
    public abstract GameProfile getOwningPlayer();

    @Shadow
    public abstract Level getLevel();

    @Inject(method = "executeCommand", at = @At("HEAD"), require = 0)
    private void exile$worked(CallbackInfoReturnable<Object> cir) {
        Level level = getLevel();
        if (level != null && !level.isClientSide()) NicheMods.turtleWorked(getOwningPlayer(), level);
    }
}
