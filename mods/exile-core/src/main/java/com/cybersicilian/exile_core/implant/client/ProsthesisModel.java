package com.cybersicilian.exile_core.implant.client;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Two jointed sleeves, each anchored to the posed bone in both the hand and player renderers. */
public final class ProsthesisModel {
    private static final ResourceLocation METAL =
            ResourceLocation.fromNamespaceAndPath("exile_core","textures/entity/prosthesis.png");
    private static final ModelPart PISTON = build(0);
    private static final ModelPart CLOCKWORK = build(32);

    private ProsthesisModel() {}

    private static ModelPart build(int u) {
        var mesh = new MeshDefinition();
        var shell = new CubeDeformation(.29F);
        var cuff = new CubeDeformation(.54F);
        mesh.getRoot().addOrReplaceChild("shell",CubeListBuilder.create()
                .texOffs(u,0).addBox(-2,0,-2,4,12,4,shell)
                .texOffs(u,17).addBox(-2,0,-2,4,2,4,cuff)
                .texOffs(u,24).addBox(-2,5,-2,4,2,4,cuff)
                .texOffs(u,32).addBox(-2,9,-2,4,1,4,cuff)
                .texOffs(u+16,0).addBox(-1,2,-3,2,3,1)
                .texOffs(u+16,6).addBox(-1,7,-3,2,2,1),PartPose.ZERO);
        return LayerDefinition.create(mesh,64,64).bakeRoot().getChild("shell");
    }

    /** Called after the base pose is restored. Never change visibility for an unmodified player. */
    public static void hideMissing(PlayerModel<?> m, LimbState state) {
        if (state.at(BodyPart.LEFT_ARM)==LimbState.Kind.MISSING) m.leftArm.visible = m.leftSleeve.visible = false;
        if (state.at(BodyPart.RIGHT_ARM)==LimbState.Kind.MISSING) m.rightArm.visible = m.rightSleeve.visible = false;
        if (state.at(BodyPart.LEFT_LEG)==LimbState.Kind.MISSING) m.leftLeg.visible = m.leftPants.visible = false;
        if (state.at(BodyPart.RIGHT_LEG)==LimbState.Kind.MISSING) m.rightLeg.visible = m.rightPants.visible = false;
    }

    public static void draw(PoseStack pose, MultiBufferSource buffer, int light, ModelPart bone,
                            BodyPart part, LimbState.Kind kind, boolean slim) {
        if (!(kind.powered() || kind.graft()) || !bone.visible) return;
        pose.pushPose();
        bone.translateAndRotate(pose);
        if (part.isArm()) {
            float side = part == BodyPart.LEFT_ARM ? 1F : -1F;
            pose.translate(side * (slim ? .5F : 1F) / 16F, -2F/16F, 0);
            if (slim) pose.scale(.8F,1,1);
        }
        if (kind.graft()) {
            GraftModel.draw(pose,buffer,light,part,kind);
            pose.popPose();
            return;
        }
        ModelPart shell = kind == LimbState.Kind.POWER ? PISTON : CLOCKWORK;
        shell.render(pose,buffer.getBuffer(RenderType.entityCutoutNoCull(METAL)),light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
