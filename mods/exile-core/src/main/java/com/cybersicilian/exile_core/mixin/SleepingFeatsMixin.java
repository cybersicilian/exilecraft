package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatRest;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SleepStatus.class)
abstract class SleepingFeatsMixin {
    @Shadow public abstract int sleepersNeeded(int percent);

    @Redirect(method = "update",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isSleeping()Z"))
    private boolean
    exile$rest(ServerPlayer p) {
        return p.isSleeping() || FeatRest.virtual(p);
    }

    @Inject(method = "areEnoughDeepSleeping", at = @At("RETURN"), cancellable = true)
    private void exile$deep(int percent, List<ServerPlayer> players, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue()
                && players.stream().filter(p -> p.isSleepingLongEnough() || FeatRest.deep(p)).count()
                        >= sleepersNeeded(percent))
            result.setReturnValue(true);
    }
}
