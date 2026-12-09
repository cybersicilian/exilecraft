package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.DryTrialSpawners;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A spent trial spawner stays in cooldown ({@link DryTrialSpawners}, #2504): its server tick stops there, so the
 * cooldown never ends and a Bad Omen never turns it ominous again.
 */
@Mixin(TrialSpawner.class)
abstract class TrialSpawnerSpentMixin {
    @Shadow @Final private TrialSpawner.StateAccessor stateAccessor;

    @Inject(method = "tickServer", at = @At("HEAD"), cancellable = true)
    private void exile$holdSpent(ServerLevel level, BlockPos pos, boolean isOminous, CallbackInfo ci) {
        if (stateAccessor instanceof TrialSpawnerBlockEntity be && DryTrialSpawners.holds(be)) ci.cancel();
    }
}
