package com.cybersicilian.exile_core.mixin.compat.vampirism;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.stream.Stream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Both offer pools roll from the registry. Leave it intact for loading existing task IDs.
 * Setting the task cap to zero instead would call nextInt(0) (#3751). */
@Pseudo
@Mixin(targets = "de.teamlapen.vampirism.entity.player.TaskManager", remap = false)
abstract class OldTasksMixin {
    @ModifyExpressionValue(method = {"getTasks", "getUniqueTasks"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/Registry;holders()Ljava/util/stream/Stream;"), require = 2)
    private Stream<?> exile_core$noNewOffers(Stream<?> candidates) {
        return candidates.limit(0);
    }
}
