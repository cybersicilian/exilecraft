package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.event.NicheMods;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A Create train reaching a stop on its schedule trains its builder's Logistics ({@link NicheMods#trainStopped}, #1000).
 * Create keeps no schedule author, so the character who assembled it stands in (#1676); its {@code train.id} and
 * {@code train.owner} are read by name. Pseudo and {@code require = 0}: skipped without Create.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.trains.schedule.ScheduleRuntime")
abstract class CreateTrainStopMixin {
    @Inject(method = "destinationReached", at = @At("HEAD"), require = 0)
    private void exile$stopped(CallbackInfo ci) {
        NicheMods.trainStopped(this);
    }
}
