package com.cybersicilian.exile_core.mixin.compat.ae2;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.cybersicilian.exile_core.world.CleanRooms;
import net.minecraft.server.level.ServerLevel;
import appeng.blockentity.misc.InscriberBlockEntity;
import com.cybersicilian.exile_core.compat.MachineRuns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AE2's inscriber pays its owner's first run of each recipe (#81): the press's last smash, once the result went into the
 * output slot and before the inputs are taken, is the one place a recipe finishes ({@link MachineRuns}). AE2 19.2;
 * applied only with AE2 ({@code CompatMixinPlugin}); {@code require = 0} so an AE2 update loses the pay, not the game.
 */
@Mixin(value = InscriberBlockEntity.class, remap = false)
abstract class InscriberFirstRunMixin {
    @Inject(method = "tickingRequest", require = 0, at = @At(value = "INVOKE",
            target = "Lappeng/recipes/handlers/InscriberRecipe;getProcessType()Lappeng/recipes/handlers/InscriberProcessType;",
            ordinal = 0))
    private void exile$firstRun(CallbackInfoReturnable<?> cir) {
        InscriberBlockEntity self = (InscriberBlockEntity) (Object) this;
        var task = self.getTask();
        MachineRuns.ran(self, task);
        if (task != null && self.getLevel() instanceof ServerLevel level
                && CleanRooms.needs(task.getResultItem(level.registryAccess())))
            WorkEvidence.nearby(level, self.getBlockPos(), "clean_press");
    }
}
