package com.cybersicilian.exile.compat.mixin.cosycritters;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.multiplayer.ClientLevel;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Avoid Cosy Critters' per-candidate biome lookup while its existing day rule disallows moths. */
@Pseudo
@Mixin(targets = "pigcart.cosycritters.CosyCritters", remap = false)
public abstract class DaytimeMothGateMixin {
    @ModifyExpressionValue(
            method = "trySpawnMoth(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/core/BlockPos;)V",
            remap = false, require = 0, expect = 0,
            at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, remap = false,
                    target = "Lpigcart/cosycritters/config/ConfigData;maxMoths:I"))
    private static int exile_compat$daytimeCap(int cap, ClientLevel level) {
        // Match Util.isDay in the pinned Cosy Critters 0.3.3. The existing signed count >= cap
        // branch then takes its early exit regardless of count, without allocating a callback.
        return level.dayTime() % 24000L < 13000L ? Integer.MIN_VALUE : cap;
    }
}
