package com.cybersicilian.exile_core.mixin.sky;

import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.sky.SkyContext;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.util.Either;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/**
 * A player's own tick (the connection's, where sleep is kept up) runs under the sun over them, and getting into bed
 * under the sun over the bed ({@link SkyContext}): you sleep by your own night.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerSkyMixin {
    @WrapMethod(method = "doTick")
    private void exile$localSky(Operation<Void> tick) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (!LocalSky.local(self.level())) {
            tick.call();
            return;
        }
        SkyContext.push(self.level(), self.getBlockX(), self.getBlockZ());
        try {
            tick.call();
        } finally {
            SkyContext.pop();
        }
    }

    @WrapMethod(method = "startSleepInBed")
    private Either<Player.BedSleepingProblem, Unit> exile$localNight(BlockPos bed,
                                                                    Operation<Either<Player.BedSleepingProblem, Unit>> sleep) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (!LocalSky.local(self.level())) return sleep.call(bed);
        SkyContext.push(self.level(), bed.getX(), bed.getZ());
        try {
            return sleep.call(bed);
        } finally {
            SkyContext.pop();
        }
    }
}
