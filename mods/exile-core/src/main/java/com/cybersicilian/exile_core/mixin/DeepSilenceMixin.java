package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.infinity.InfinityField;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Silence machinery at the vibration listener. Other consumers still receive the game event. */
@Mixin(VibrationSystem.Listener.class)
abstract class DeepSilenceMixin {
    @Inject(method = "handleGameEvent", at = @At("HEAD"), cancellable = true)
    private void exile$quietMachinery(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context,
                                      Vec3 origin, CallbackInfoReturnable<Boolean> result) {
        if (context.sourceEntity() == null && context.affectedState() != null
                && InfinityField.contains(level, BlockPos.containing(origin), "deep_silence")) {
            result.setReturnValue(false);
        }
    }
}
