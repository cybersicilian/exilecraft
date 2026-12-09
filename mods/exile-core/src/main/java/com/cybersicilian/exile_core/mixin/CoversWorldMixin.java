package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.client.perf.CoversWorld;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Skips rendering the level while a {@link CoversWorld} screen hides all of it; the screen itself still draws. */
@Mixin(GameRenderer.class)
public abstract class CoversWorldMixin {
    @ModifyVariable(method = "render(Lnet/minecraft/client/DeltaTracker;Z)V", at = @At("HEAD"), argsOnly = true)
    private boolean exile$skipCoveredLevel(boolean renderLevel, DeltaTracker deltaTracker) {
        return renderLevel && !(Minecraft.getInstance().screen instanceof CoversWorld);
    }
}
