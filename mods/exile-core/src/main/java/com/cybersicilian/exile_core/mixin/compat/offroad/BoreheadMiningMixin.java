package com.cybersicilian.exile_core.mixin.compat.offroad;

import com.cybersicilian.exile_core.compat.BoreheadMining;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Offroad's borehead breaks a block through its multi-mining manager: each broken block's {@code BlockBreakingData}
 * calls Create's {@code BlockHelper.destroyBlock} once its progress is full. Just before that call the block still
 * stands, so {@link BoreheadMining} reads it and pays its driver Mining (#2608). Checked against
 * offroad-neoforge-1.21.1-1.3.3 (bundled in create-aeronautics-bundled 1.3.3): private final {@code breakingPos},
 * {@code tick(Level)}. Only vanilla types are named; applied with Offroad. {@code require = 0}: a change upstream
 * leaves the borehead as it ships.
 */
@Pseudo
@Mixin(targets = "dev.ryanhcode.offroad.handlers.server.MultiMiningServerManager$BlockBreakingData", remap = false)
public abstract class BoreheadMiningMixin {
    @Shadow @Final private BlockPos breakingPos;

    @Inject(method = "tick(Lnet/minecraft/world/level/Level;)Ldev/ryanhcode/offroad/handlers/MultiminingDataTickResult;",
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/foundation/utility/BlockHelper;destroyBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;FLjava/util/function/Consumer;)V"),
            require = 0)
    private void exile$payDriver(Level level, CallbackInfoReturnable<?> cir) {
        if (level instanceof ServerLevel server) BoreheadMining.broke(server, breakingPos, server.getBlockState(breakingPos));
    }
}
