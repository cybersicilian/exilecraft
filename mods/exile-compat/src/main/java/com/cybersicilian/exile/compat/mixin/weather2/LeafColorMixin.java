package com.cybersicilian.exile.compat.mixin.weather2;

import com.cybersicilian.exile.compat.weather2.LeafPalette;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Weather2 2.8.7's leaf particle asks CoroUtil for a block's colours through {@code CoroUtilColor.getColors(BlockState)},
 * which CoroUtil 1.21.0-1.3.8 doesn't have: the scene-enhancer thread threw {@code NoSuchMethodError} for every leaf
 * particle and none appeared (#1096). The call goes to {@link LeafPalette} instead. Client only; targets named by string:
 * no Weather2 or CoroUtil jar at compile time. Pinned against Weather2 1.21.0-2.8.7 with CoroUtil 1.21.0-1.3.8; when
 * either updates, re-read {@code ParticleTexLeafColor.<init>}.
 */
@Mixin(targets = "extendedrenderer.particle.entity.ParticleTexLeafColor", remap = false)
abstract class LeafColorMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lcom/corosus/coroutil/util/CoroUtilColor;getColors"
                    + "(Lnet/minecraft/world/level/block/state/BlockState;)[I"))
    private static int[] exile_compat$palette(BlockState state) {
        return LeafPalette.of(state);
    }
}
