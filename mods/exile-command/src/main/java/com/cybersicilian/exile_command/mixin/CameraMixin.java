package com.cybersicilian.exile_command.mixin;

import com.cybersicilian.exile_command.client.TacticalView;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While a command post's view is open, the camera hangs over the town instead of sitting at the player's eyes:
 * detached (so the player is drawn standing at the post) and placed by {@link TacticalView}. A no-op otherwise.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void exileCommand$birdsEye(BlockGetter level, Entity entity, boolean detachedIn, boolean mirrored, float partialTick,
                                       CallbackInfo ci) {
        if (!TacticalView.open()) return;
        detached = true;
        setRotation(TacticalView.yaw(), TacticalView.pitch());
        setPosition(TacticalView.position());
    }
}
