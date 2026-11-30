package com.cybersicilian.exile_frontier.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Placeholder look until the boss art lands, built the way the Tolling Ring's first placeholder was (item models in a turning ring): the Gale Orrery is a
 * big clock face inside three tilted rings of copper, each spinning its own way, and each planet is one spinning
 * item (a heart of the sea or a magma cream).
 */
public class OrreryRenderer<T extends Entity> extends EntityRenderer<T> {
    private static final ItemStack CORE = new ItemStack(Items.CLOCK);
    private static final ItemStack RING = new ItemStack(Items.COPPER_INGOT);
    private static final ItemStack[] PLANETS = {new ItemStack(Items.HEART_OF_THE_SEA), new ItemStack(Items.MAGMA_CREAM)};
    private final ItemRenderer items;
    private final boolean orrery;

    private OrreryRenderer(EntityRendererProvider.Context context, boolean orrery) {
        super(context);
        this.items = context.getItemRenderer();
        this.orrery = orrery;
        this.shadowRadius = orrery ? 1.5F : 0.35F;
    }

    public static <T extends Entity> OrreryRenderer<T> orrery(EntityRendererProvider.Context context) {
        return new OrreryRenderer<>(context, true);
    }

    public static <T extends Entity> OrreryRenderer<T> planet(EntityRendererProvider.Context context) {
        return new OrreryRenderer<>(context, false);
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float time = entity.tickCount + partialTick;
        pose.pushPose();
        if (orrery) {
            pose.translate(0.0, 1.5, 0.0);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(time * 1.5F));
            pose.scale(2.5F, 2.5F, 2.5F);
            items.renderStatic(CORE, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
                    entity.level(), entity.getId());
            pose.popPose();
            for (int ring = 0; ring < 3; ring++) {
                pose.pushPose();
                pose.mulPose(Axis.XP.rotationDegrees(25.0F + ring * 50.0F));
                pose.mulPose(Axis.YP.rotationDegrees(time * (ring % 2 == 0 ? 3.0F : -4.0F) * (1 + ring * 0.5F)));
                int count = 6 + ring * 2;
                for (int i = 0; i < count; i++) {
                    pose.pushPose();
                    pose.mulPose(Axis.YP.rotationDegrees(360.0F / count * i));
                    pose.translate(2.0 + ring * 0.6, 0.0, 0.0);
                    pose.scale(0.9F, 0.9F, 0.9F);
                    items.renderStatic(RING, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose,
                            buffers, entity.level(), entity.getId() + ring * 16 + i);
                    pose.popPose();
                }
                pose.popPose();
            }
        } else {
            pose.translate(0.0, 0.45 + Mth.sin(time * 0.2F) * 0.1, 0.0);
            pose.mulPose(Axis.YP.rotationDegrees(time * 8.0F));
            pose.scale(1.4F, 1.4F, 1.4F);
            items.renderStatic(PLANETS[Math.floorMod(entity.getId(), PLANETS.length)], ItemDisplayContext.FIXED, light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, entity.level(), entity.getId());
        }
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
