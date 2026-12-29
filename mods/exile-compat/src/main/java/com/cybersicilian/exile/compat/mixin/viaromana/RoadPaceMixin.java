package com.cybersicilian.exile.compat.mixin.viaromana;

import com.cybersicilian.exile.compat.roads.RoadPace;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Via checks the player once per server tick, after the ground-change handlers. */
@Pseudo
@Mixin(targets = "net.rasanovum.viaromana.speed.SpeedHandler", remap = false)
public abstract class RoadPaceMixin {
    @Shadow @Final public static ResourceLocation PROXIMITY_SPEED_ID;

    @Inject(method = "onPlayerTick", at = @At("RETURN"), remap = false)
    private static void exile_compat$roadPace(ServerPlayer player, CallbackInfo ci) {
        RoadPace.settle(player.getAttribute(Attributes.MOVEMENT_SPEED), PROXIMITY_SPEED_ID);
        if (player.getVehicle() instanceof LivingEntity mount && mount.getControllingPassenger() == player)
            RoadPace.settle(mount.getAttribute(Attributes.MOVEMENT_SPEED), PROXIMITY_SPEED_ID);
    }
}
