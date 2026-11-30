package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.compat.twilight.TwilightPools;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hands a freshly lit Twilight Forest pool to {@link TwilightPools}, which makes it a see-through portal when a portal
 * mod is installed. Pseudo: skipped when Twilight Forest is absent, and {@code require = 0} so a renamed method in a
 * later Twilight Forest only leaves its own portal in place.
 */
@Pseudo
@Mixin(targets = "twilightforest.block.TFPortalBlock", remap = false)
abstract class TwilightPortalLitMixin {
    @Inject(method = "tryToCreatePortal", at = @At("RETURN"), require = 0, remap = false)
    private void exile$seeThrough(Level level, BlockPos pos, ItemEntity catalyst, Player player,
            CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && level instanceof ServerLevel server) {
            TwilightPools.onLit(server, pos, catalyst, player);
        }
    }
}
