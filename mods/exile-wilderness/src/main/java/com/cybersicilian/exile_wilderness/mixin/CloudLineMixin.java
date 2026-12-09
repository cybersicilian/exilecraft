package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.sky.CloudLine;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The overworld's ground in the cloud band is the Welkin's (see {@link CloudLine}, #1888). */
@Mixin(SurfaceSystem.class)
public abstract class CloudLineMixin {
    @ModifyVariable(method = "buildSurface", at = @At("HEAD"), argsOnly = true)
    private SurfaceRules.RuleSource exileWilderness$cloudLine(SurfaceRules.RuleSource rule) {
        return CloudLine.rule((SurfaceSystem) (Object) this, rule);
    }
}
