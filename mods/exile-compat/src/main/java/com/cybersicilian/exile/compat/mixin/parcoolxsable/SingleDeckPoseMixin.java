package com.cybersicilian.exile.compat.mixin.parcoolxsable;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.mixinhelpers.camera.camera_rotation.EntitySubLevelRotationHelper;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Keep wall alignment when hanging free. A deck rider already turned by Sable needs only one turn. */
@Pseudo
@Mixin(targets = "dev.parcoolxsable.client.ShipPlayerPose", remap = false)
public abstract class SingleDeckPoseMixin {
    @ModifyExpressionValue(method = "beforePlayer", at = @At(value = "INVOKE",
            target = "Ldev/parcoolxsable/client/ShipPlayerPose;uprightWith(Lnet/minecraft/world/entity/player/Player;)Lorg/joml/Quaternionf;"),
            require = 1)
    private static Quaternionf exile$oneDeck(Quaternionf alignment, RenderPlayerEvent.Pre event) {
        if (alignment == null) return null;
        Player player = event.getEntity();
        if (!EntitySubLevelUtil.shouldKick(player)) return alignment;

        // Match Sable's dispatcher query, including Player Tilt and this render's interpolation.
        Quaterniond applied = EntitySubLevelRotationHelper.getEntityOrientation(player,
                level -> ((ClientSubLevel) level).renderPose(), event.getPartialTick(),
                EntitySubLevelRotationHelper.Type.ENTITY);
        // Both signs of the identity quaternion leave the player upright.
        if (applied == null || applied.x * applied.x + applied.y * applied.y + applied.z * applied.z <= 1.0e-10)
            return alignment;
        return null;
    }
}
