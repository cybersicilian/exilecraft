package com.cybersicilian.exile.compat.mixin;

import com.cybersicilian.exile.compat.IdlePhysics;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.Collection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sable steps its Rapier physics world every tick in every loaded dimension, even one with nothing in it to simulate:
 * in the first-look client that idle step was 7 of 10 Server-thread samples (#203). Skip the step while a dimension
 * has no sub-level and no physics object; the tick after a ship is assembled it has one again and physics resumes.
 * The rest of Sable's tick (block-entity actors, chunk tickets, punch cooldowns) still runs.
 */
@Mixin(value = SubLevelPhysicsSystem.class, remap = false)
abstract class SableIdlePhysicsMixin {
    @Shadow @Final private Collection<?> arbitraryObjects;
    @Shadow @Final private Collection<?> queuedWakeUps;

    @Inject(method = "tickPipelinePhysics", at = @At("HEAD"), cancellable = true)
    private void exile_compat$skipIdleStep(ServerSubLevelContainer container, CallbackInfo ci) {
        if (IdlePhysics.idle(container.getAllSubLevels().size(), arbitraryObjects.size() + queuedWakeUps.size())) {
            ci.cancel();
        }
    }
}
