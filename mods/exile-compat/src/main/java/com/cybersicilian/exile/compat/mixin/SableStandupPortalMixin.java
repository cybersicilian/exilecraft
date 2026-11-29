package com.cybersicilian.exile.compat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.mixinhelpers.CanFallAtleastHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sable's stand-up rule (a crouching player may not stand up into a ship or contraption), applied to Immersive Portals'
 * {@code @Overwrite} of {@code canPlayerFitWithinBlocksAndEntitiesWhen}, which still ends in {@code Level.noCollision}
 * on its portal-clipped box. Same body as Sable's {@code player_standup.PlayerMixin} (cancelled by
 * {@code CompatCanceller}); priority above Immersive Portals' 1000 so Mixin lets us into its merged method. Client only,
 * as Sable registers its own.
 */
@Mixin(value = Player.class, priority = 1500)
abstract class SableStandupPortalMixin {
    @WrapOperation(
            method = "canPlayerFitWithinBlocksAndEntitiesWhen",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean exile_compat$noCollisionWithSubLevels(Level level, Entity entity, AABB box, Operation<Boolean> original) {
        return original.call(level, entity, box) && CanFallAtleastHelper.canFallAtleastWithSubLevels(level, box) == null;
    }
}
