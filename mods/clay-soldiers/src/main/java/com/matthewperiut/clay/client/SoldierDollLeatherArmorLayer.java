package com.matthewperiut.clay.client;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.upgrade.Upgrades;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** The tiny chestplate over a soldier with the leather upgrade, padded when it also has wool. */
public class SoldierDollLeatherArmorLayer extends GeoRenderLayer<SoldierDollEntity> {
    private static final RenderType BASE = RenderType.armorCutoutNoCull(ClayMod.id("textures/entity/upgrade/tiny_chestplate.png"));
    private static final RenderType PADDED = RenderType.armorCutoutNoCull(ClayMod.id("textures/entity/upgrade/tiny_chestplate_with_wool.png"));
    private static final int WHITE = 0xFFFFFFFF;

    public SoldierDollLeatherArmorLayer(GeoRenderer<SoldierDollEntity> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack poseStack, SoldierDollEntity soldier, BakedGeoModel bakedModel, RenderType renderType,
                       MultiBufferSource buffers, VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        if (!soldier.upgrades().contains(Upgrades.LEATHER)) {
            return;
        }
        RenderType armour = soldier.upgrades().contains(Upgrades.WOOL) ? PADDED : BASE;
        getRenderer().reRender(getDefaultBakedModel(soldier), poseStack, buffers, soldier, armour, buffers.getBuffer(armour),
                partialTick, packedLight, OverlayTexture.NO_OVERLAY, WHITE);
    }
}
