package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile.rules.look.Build;
import com.cybersicilian.exile_core.implant.Implants;
import com.cybersicilian.exile_core.implant.client.ProsthesisModel;
import com.cybersicilian.exile_core.character.client.Legless;
import com.cybersicilian.exile_core.character.client.SpeciesBody;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A character's body has its species' build (docs/characters.md). One model draws every player, so a human undoes it. */
@Mixin(PlayerModel.class)
public abstract class SpeciesBodyMixin {
    @Unique private boolean exile$built;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void exile$limbs(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch,
                             CallbackInfo ci) {
        if (entity instanceof net.minecraft.world.entity.player.Player p) {
            var limbs = Implants.limbs(p);
            if (limbs.bits()!=0) ProsthesisModel.hideMissing((PlayerModel<?>) (Object) this,limbs);
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/HumanoidModel;setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            shift = At.Shift.AFTER))
    private void exile$speciesBuild(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch,
                                    CallbackInfo ci) {
        Build build = SpeciesBody.of(entity);
        boolean human = build.equals(Build.HUMAN), legless = Legless.of(entity);
        if (human && !exile$built && !legless) return;
        SpeciesBody.apply((PlayerModel<?>) (Object) this, build);
        if (legless) Legless.hide((PlayerModel<?>) (Object) this);
        exile$built = !human;
    }
}
