package com.cybersicilian.exile_core.mixin.anim;

import com.cybersicilian.exile_core.anim.client.ReloadPose;
import com.cybersicilian.exile_core.anim.client.WorkPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every body drawn on {@link PlayerModel} plays its last work beat (docs/animation.md § Who sees what, #2893): another
 * player at the anvil strikes on your screen as a townsperson does ({@code WorkingModel} is a PlayerModel too, so this
 * one hook serves both). After the model's own pose and the sleeves' copy, so the clip adds to walking and looking.
 * The first-person hand passes age 0, before any beat landed, so it is left alone (Punchy! draws that).
 */
@Mixin(PlayerModel.class)
public abstract class WorkPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void exile$workPose(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch,
                                CallbackInfo ci) {
        PlayerModel<?> model = (PlayerModel<?>) (Object) this;
        if (!ReloadPose.apply(model, entity, age)) WorkPose.apply(model, entity, age);
    }
}
