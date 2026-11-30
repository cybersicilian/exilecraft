package com.matthewperiut.clay.client;

import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

/** Draws a soldier in its colour, with its stick in hand, its chestplate, and full brightness with glowstone. */
public class SoldierDollRenderer extends GeoEntityRenderer<SoldierDollEntity> {
    private static final String LEFT_HAND = "lhand";
    private static final String RIGHT_HAND = "rhand";
    private static final ItemStack STICK = new ItemStack(Items.STICK);

    public SoldierDollRenderer(EntityRendererProvider.Context context) {
        super(context, new DollGeoModel<>("clay_soldier", soldier -> soldier.colour().texture()));
        shadowRadius = 0.1F;
        addRenderLayer(new HeldItemLayer(this));
        addRenderLayer(new SoldierDollLeatherArmorLayer(this));
    }

    @Override
    protected int getBlockLightLevel(SoldierDollEntity soldier, BlockPos pos) {
        return soldier.isLightBlockUnaffected() ? 15 : super.getBlockLightLevel(soldier, pos);
    }

    private static final class HeldItemLayer extends BlockAndItemGeoLayer<SoldierDollEntity> {
        HeldItemLayer(SoldierDollRenderer renderer) {
            super(renderer);
        }

        @Override
        protected ItemStack getStackForBone(GeoBone bone, SoldierDollEntity soldier) {
            return switch (bone.getName()) {
                case LEFT_HAND -> soldier.hasStick() ? STICK : soldier.getMainHandItem();
                case RIGHT_HAND -> soldier.getOffhandItem();
                default -> super.getStackForBone(bone, soldier);
            };
        }

        @Override
        protected void renderStackForBone(PoseStack poseStack, GeoBone bone, ItemStack stack, SoldierDollEntity soldier,
                                          MultiBufferSource buffers, float partialTick, int packedLight, int packedOverlay) {
            if (stack.is(Items.STICK)) {
                // Upstream's numbers (the angles are in radians).
                poseStack.mulPose(Axis.XN.rotation(105));
                poseStack.scale(0.2F, 0.2F, 0.2F);
                poseStack.translate(0.06F, -0.5F, 0F);
                poseStack.mulPose(Axis.ZN.rotation(2.4F));
            }
            super.renderStackForBone(poseStack, bone, stack, soldier, buffers, partialTick, packedLight, packedOverlay);
        }
    }
}
