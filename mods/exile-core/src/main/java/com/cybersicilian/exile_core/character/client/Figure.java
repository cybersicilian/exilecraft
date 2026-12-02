package com.cybersicilian.exile_core.character.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * The sleeper as it will wake, standing on the pod's plinth in the middle of the creation sheet: the player model in
 * the built look (or the account's own skin), at its species' height, breathing, its head following the pointer.
 * Dragging turns it. Drawn as the inventory draws the player, but from the model alone, so nothing the awake body
 * wears or holds shows on a new sleeper.
 */
final class Figure {
    /** Blocks from the feet to the top of the head of a Human (the player model at the player renderer's scale). */
    private static final float HEIGHT = 1.8f;
    private static PlayerModel<LivingEntity> wide, slim;
    /** Degrees the figure is turned from facing the viewer; dragging changes it. */
    float yaw = -20;

    /** The texture and arms the figure wears for a draft: its built look, else the account's own skin. */
    record Skin(ResourceLocation texture, boolean slim) {}

    static Skin skin(Draft draft) {
        PlayerSkin own = ownSkin();
        return SleeperSkins.texture(draft.look, own.texture()).map(t -> new Skin(t, draft.look.slender()))
                .orElseGet(() -> new Skin(own.texture(), own.model() == PlayerSkin.Model.SLIM));
    }

    /** The account's own skin, as the tab list has it (never a sleeper's built look). */
    static PlayerSkin ownSkin() {
        Minecraft mc = Minecraft.getInstance();
        var uuid = mc.getUser().getProfileId();
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(uuid);
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(uuid);
    }

    /**
     * Draws the figure with its feet at ({@code cx}, {@code feetY}), a Human standing {@code tall} pixels, scaled by the
     * species' {@code scale}; {@code mx}/{@code my} is the pointer the head follows.
     */
    void render(GuiGraphics g, Skin skin, int cx, int feetY, int tall, float scale, int mx, int my, float age) {
        plinth(g, cx, feetY, tall);
        PlayerModel<LivingEntity> model = model(skin.slim());
        float px = tall / HEIGHT * scale;
        int headY = (int) (feetY - tall * scale * 0.9f);
        pose(model, age, Mth.clamp((mx - cx) / 60f, -0.8f, 0.8f), Mth.clamp((my - headY) / 90f, -0.5f, 0.5f));

        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, feetY, 150);
        pose.scale(px, px, -px);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));   // 0 faces the viewer, as the inventory's player does
        // As the player renderer: model space is upside down, the player model is drawn at 15/16, feet at 1.501.
        pose.scale(-1, -1, 1);
        pose.scale(0.9375f, 0.9375f, 0.9375f);
        pose.translate(0, -1.501f, 0);
        Lighting.setupForEntityInInventory();
        model.renderToBuffer(pose, g.bufferSource().getBuffer(RenderType.entityTranslucent(skin.texture())),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        g.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }

    /** The pod's floor: a dark ellipse of shadow under the feet. */
    private static void plinth(GuiGraphics g, int cx, int feetY, int tall) {
        int r = Math.max(16, tall / 3);
        for (int i = -3; i <= 3; i++) {
            int half = (int) (r * Math.sqrt(1 - (i / 3.5) * (i / 3.5)));
            g.fill(cx - half, feetY + i, cx + half, feetY + i + 1, 0x40000000);
        }
    }

    private static PlayerModel<LivingEntity> model(boolean slimArms) {
        if (wide == null) {
            var models = Minecraft.getInstance().getEntityModels();
            wide = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false);
            slim = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }
        return slimArms ? slim : wide;
    }

    /** Standing at rest: arms breathing as an idle player's do, the head turned toward the pointer. */
    private static void pose(PlayerModel<LivingEntity> m, float age, float headYaw, float headPitch) {
        m.young = false;
        m.crouching = false;
        m.riding = false;
        m.attackTime = 0;
        m.setAllVisible(true);
        for (ModelPart p : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) p.resetPose();
        m.head.yRot = headYaw;
        m.head.xRot = headPitch;
        AnimationUtils.bobArms(m.rightArm, m.leftArm, age);
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    /** Turns the figure by a horizontal drag of {@code dx} pixels. */
    void drag(double dx) { yaw = Mth.wrapDegrees(yaw + (float) dx * 1.5f); }
}
