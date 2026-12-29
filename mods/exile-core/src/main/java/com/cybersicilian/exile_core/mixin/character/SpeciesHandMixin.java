package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile.rules.look.Build;
import com.cybersicilian.exile_core.implant.Implants;
import com.cybersicilian.exile_core.implant.client.ProsthesisModel;
import com.cybersicilian.exile_core.character.client.SpeciesBody;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The first-person hand keeps its species' thickness but hangs where a human's does, whatever the body's shoulders. */
@Mixin(PlayerRenderer.class)
public abstract class SpeciesHandMixin {
    @Inject(method = "renderHand", at = @At("RETURN"))
    private void exile$metal(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                             ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        var model = ((PlayerRenderer) (Object) this).getModel();
        var part = arm==model.leftArm ? com.cybersicilian.exile.rules.body.BodyPart.LEFT_ARM
                : com.cybersicilian.exile.rules.body.BodyPart.RIGHT_ARM;
        ProsthesisModel.draw(pose,buffer,light,arm,part,Implants.limbs(player).at(part),
                player.getSkin().model()==net.minecraft.client.resources.PlayerSkin.Model.SLIM);
    }

    @Inject(method = "renderHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/PlayerModel;setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            shift = At.Shift.AFTER))
    private void exile$speciesHand(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                                   ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        if (SpeciesBody.of(player).equals(Build.HUMAN)) return;
        for (ModelPart p : new ModelPart[] {arm, sleeve}) {
            p.x = Math.copySign(5, p.x);
            p.y = 2;
            p.z = 0;
            p.yScale = 1;
        }
    }
}
