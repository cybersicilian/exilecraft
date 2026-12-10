package com.cybersicilian.exile_core.vanity.client;

import com.cybersicilian.exile.rules.look.Build;
import com.cybersicilian.exile_core.character.client.SpeciesBody;
import com.cybersicilian.exile_core.company.client.CompanyClient;
import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.dye.client.DyedBuffers;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Draws a worn cloak: the banner's flag, scaled to the cape's size, swinging with vanilla's cape motion. The banner's
 * colour and patterns are drawn as on a banner, so any banner design is a cloak design. A plain cloak on a house's
 * member shows the house's banner ({@link CompanyClient#cloak}). The cape row's dye colours it ({@link DyedBuffers#cape}).
 */
public final class CloakLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static ModelPart flag;

    public CloakLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityModelSet models) {
        super(parent);
        flag = models.bakeLayer(ModelLayers.BANNER).getChild(BannerRenderer.FLAG);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer p, float limbSwing,
                       float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack cloak = Vanity.cape(p);
        if (cloak.isEmpty() || p.isInvisible()) return;
        cloak = CompanyClient.cloak(p, cloak);   // a plain cloak wears the house's banner (#1848)
        ItemStack chest = Vanity.shown(p, EquipmentSlot.CHEST, p.getItemBySlot(EquipmentSlot.CHEST));
        if (chest.is(Items.ELYTRA)) return;
        MultiBufferSource dyed = DyedBuffers.cape(buffer, pose, p);
        pose.pushPose();
        pose.translate(0.0F, 0.0F, 0.125F);
        Build build = SpeciesBody.of(p);
        SpeciesBody.back(pose, build);
        swing(pose, p, partialTicks);
        // Vanilla's cloak part offsets (PlayerModel#setupAnim), applied here since the flag is not the player's part.
        boolean armoured = !chest.isEmpty(), crouching = p.isCrouching();
        float y = armoured ? (crouching ? 0.8F : -0.85F) : (crouching ? 1.85F : 0.0F);
        float z = armoured ? (crouching ? 0.3F : -1.1F) : (crouching ? 1.4F : 0.0F);
        pose.translate(0.0F, y / 16.0F, z / 16.0F);
        SpeciesBody.hang(pose, build);
        cut(pose, cloak);
        flag(pose, dyed, light, cloak);
        pose.popPose();
    }

    /** The flag scaled to the cloak's cut: a cape is half the banner's width and two fifths of its length. */
    private static void cut(PoseStack pose, ItemStack cloak) {
        CloakItem.Cut cut = CloakItem.cut(cloak);
        pose.scale(cut.width, cut.length, 0.5F);
    }

    /** Draws a cloak's cloth as it lies: 1.25 blocks by 2.5 down from the origin. */
    private static void flag(PoseStack pose, MultiBufferSource buffer, int light, ItemStack cloak) {
        BannerRenderer.renderPatterns(pose, buffer, light, OverlayTexture.NO_OVERLAY, flag, ModelBakery.BANNER_BASE, true,
                CloakItem.color(cloak), CloakItem.patterns(cloak));
    }

    /** Draws a cloak hanging still behind a standing model in its build (the creation sheet's figure). */
    public static void still(PoseStack pose, MultiBufferSource buffer, int light, ItemStack cloak, Build build) {
        pose.pushPose();
        pose.translate(0.0F, 0.0F, 0.125F);
        SpeciesBody.back(pose, build);
        pose.mulPose(Axis.XP.rotationDegrees(6.0F));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        SpeciesBody.hang(pose, build);
        cut(pose, cloak);
        flag(pose, buffer, light, cloak);
        pose.popPose();
    }

    /** Draws a cloak spread flat on a screen, {@code h} pixels long and half as wide, its top middle at (x, y). */
    public static void spread(GuiGraphics g, int x, int y, int h, ItemStack cloak) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 10);
        pose.scale(h / 2.5F, h / 2.5F, -1.0F);
        Lighting.setupForFlatItems();
        flag(pose, g.bufferSource(), LightTexture.FULL_BRIGHT, cloak);
        g.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }

    /** Vanilla's cape motion (CapeLayer#render): lift with speed, sway with turning, bob with walking. */
    private static void swing(PoseStack pose, AbstractClientPlayer p, float pt) {
        double dx = Mth.lerp(pt, p.xCloakO, p.xCloak) - Mth.lerp(pt, p.xo, p.getX());
        double dy = Mth.lerp(pt, p.yCloakO, p.yCloak) - Mth.lerp(pt, p.yo, p.getY());
        double dz = Mth.lerp(pt, p.zCloakO, p.zCloak) - Mth.lerp(pt, p.zo, p.getZ());
        float body = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        double sin = Mth.sin(body), cos = -Mth.cos(body);
        float lift = Mth.clamp((float) dy * 10.0F, -6.0F, 32.0F);
        float back = Mth.clamp((float) (dx * sin + dz * cos) * 100.0F, 0.0F, 150.0F);
        float side = Mth.clamp((float) (dx * cos - dz * sin) * 100.0F, -20.0F, 20.0F);
        float bob = Mth.lerp(pt, p.oBob, p.bob);
        lift += Mth.sin(Mth.lerp(pt, p.walkDistO, p.walkDist) * 6.0F) * 32.0F * bob;
        if (p.isCrouching()) lift += 25.0F;
        pose.mulPose(Axis.XP.rotationDegrees(6.0F + back / 2.0F + lift));
        pose.mulPose(Axis.ZP.rotationDegrees(side / 2.0F));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - side / 2.0F));
    }
}
