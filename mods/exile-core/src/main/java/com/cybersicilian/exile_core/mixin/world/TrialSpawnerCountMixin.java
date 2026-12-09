package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.DryTrialSpawners;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts a trial spawner's cleared waves ({@link DryTrialSpawners}, #2504). */
@Mixin(TrialSpawnerBlockEntity.class)
abstract class TrialSpawnerCountMixin {
    @Inject(method = "setState", at = @At("HEAD"))
    private void exile$countTrial(Level level, TrialSpawnerState state, CallbackInfo ci) {
        DryTrialSpawners.onState((TrialSpawnerBlockEntity) (Object) this, level, state);
    }
}
