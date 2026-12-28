package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.PerfProfiles;
import com.cybersicilian.exile_core.client.perf.PerfClient;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Limit the requested and rendered radius from the first packet without rewriting options.txt. */
@Mixin(Options.class)
abstract class CompactDistanceMixin {
    @ModifyReturnValue(method = "getEffectiveRenderDistance", at = @At("RETURN"), require = 1)
    private int exile$renderRadius(int chunks) {
        return PerfClient.pressureDistance(PerfProfiles.capDistance(chunks));
    }

    @ModifyArg(method = "buildPlayerInformation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ClientInformation;<init>(Ljava/lang/String;I"
                    + "Lnet/minecraft/world/entity/player/ChatVisiblity;ZILnet/minecraft/world/entity/HumanoidArm;ZZ)V"),
            index = 1, require = 1)
    private int exile$requestRadius(int chunks) {
        return PerfClient.pressureDistance(PerfProfiles.capDistance(chunks));
    }
}
