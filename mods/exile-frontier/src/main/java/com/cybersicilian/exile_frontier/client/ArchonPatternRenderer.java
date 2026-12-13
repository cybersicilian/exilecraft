package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_frontier.boss.archon.ArchonPattern;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * A pattern the Archon's Count took, drawn as a frost cast of its player (docs/bosses/22-archon.md § The Count;
 * #3112): their own model and skin, standing as they stood and facing as they faced, in see-through blue-white. Each
 * limb is as dark as it was hurt at the Take ({@link ArchonPattern#injury}), so the group reads what a put-back will
 * give back. His own pattern has no cast yet (a frost cast of his model is art to come): it stays the rime particles
 * the server throws over its box.
 */
public class ArchonPatternRenderer extends EntityRenderer<ArchonPattern> {
    /** Frost at its palest (a whole limb) and darkest (a broken one): #CFE3FF down to a deep ice blue. */
    private static final int WHOLE = 0xCFE3FF, BROKEN = 0x3A4E78;
    private static final int ALPHA = 150;

    private final PlayerModel<AbstractClientPlayer> wide, slim;

    public ArchonPatternRenderer(EntityRendererProvider.Context context) {
        super(context);
        wide = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false);
        slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(ArchonPattern pattern, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        UUID owner = pattern.cast();
        if (owner == null) return;
        PlayerSkin skin = skin(owner);
        PlayerModel<AbstractClientPlayer> model = skin.model() == PlayerSkin.Model.SLIM ? slim : wide;
        model.young = false;
        model.setAllVisible(true);
        // The rest pose, head turned as its owner looked.
        for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg}) {
            part.resetPose();
        }
        model.head.xRot = pattern.getXRot() * Mth.DEG_TO_RAD;
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - pattern.getYRot()));
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.scale(0.9375F, 0.9375F, 0.9375F);
        pose.translate(0.0F, -1.501F, 0.0F);
        VertexConsumer frost = buffers.getBuffer(RenderType.entityTranslucent(skin.texture()));
        int lit = LightTexture.FULL_BRIGHT, none = OverlayTexture.NO_OVERLAY;
        draw(pose, frost, lit, none, tint(pattern, BodyPart.HEAD), model.head, model.hat);
        draw(pose, frost, lit, none, tint(pattern, BodyPart.TORSO), model.body, model.jacket);
        draw(pose, frost, lit, none, tint(pattern, BodyPart.LEFT_ARM), model.leftArm, model.leftSleeve);
        draw(pose, frost, lit, none, tint(pattern, BodyPart.RIGHT_ARM), model.rightArm, model.rightSleeve);
        draw(pose, frost, lit, none, tint(pattern, BodyPart.LEFT_LEG), model.leftLeg, model.leftPants);
        draw(pose, frost, lit, none, tint(pattern, BodyPart.RIGHT_LEG), model.rightLeg, model.rightPants);
        pose.popPose();
        super.render(pattern, yaw, partialTick, pose, buffers, light);
    }

    private static void draw(PoseStack pose, VertexConsumer to, int light, int overlay, int color, ModelPart... parts) {
        for (ModelPart part : parts) part.render(pose, to, light, overlay, color);
    }

    /** A limb's frost: pale where it was whole at the Take, darker the more it was hurt. */
    private static int tint(ArchonPattern pattern, BodyPart part) {
        float hurt = pattern.injury(part);
        int r = Mth.lerpInt(hurt, WHOLE >> 16 & 255, BROKEN >> 16 & 255);
        int g = Mth.lerpInt(hurt, WHOLE >> 8 & 255, BROKEN >> 8 & 255);
        int b = Mth.lerpInt(hurt, WHOLE & 255, BROKEN & 255);
        return FastColor.ARGB32.color(ALPHA, r, g, b);
    }

    private static PlayerSkin skin(UUID owner) {
        var connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(owner);
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(owner);
    }

    @Override
    public ResourceLocation getTextureLocation(ArchonPattern pattern) {
        UUID owner = pattern.cast();
        return owner == null ? DefaultPlayerSkin.getDefaultTexture() : skin(owner).texture();
    }
}
