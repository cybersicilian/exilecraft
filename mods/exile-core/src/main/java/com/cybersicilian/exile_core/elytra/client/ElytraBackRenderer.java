package com.cybersicilian.exile_core.elytra.client;

import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.client.DyedBuffers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/**
 * Draws the back accessory with vanilla's elytra animation, placement and enchanted armour buffer, in the wearer's
 * chest row dye when they have one ({@link DyedBuffers}, #1567).
 */
public final class ElytraBackRenderer implements ICurioRenderer {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/elytra.png");
    private final ElytraModel<LivingEntity> model =
            new ElytraModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.ELYTRA));

    /** Called only during client setup with Curios present; the supplier bakes the model when renderers load. */
    public static void register() {
        CuriosRendererRegistry.register(Items.ELYTRA, ElytraBackRenderer::new);
    }

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext context,
            PoseStack poses, RenderLayerParent<T, M> renderer, MultiBufferSource buffers, int light,
            float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float headYaw, float headPitch) {
        if (!context.identifier().equals("back")) return;
        LivingEntity wearer = context.entity();
        MultiBufferSource dyed = DyedBuffers.begin(buffers, poses, wearer, Place.CHEST);
        try {
            draw(poses, renderer, dyed, wearer, stack, light, limbSwing, limbSwingAmount, ageInTicks, headYaw, headPitch);
        } finally {
            DyedBuffers.end();
        }
    }

    private <T extends LivingEntity, M extends EntityModel<T>> void draw(PoseStack poses, RenderLayerParent<T, M> renderer,
            MultiBufferSource buffers, LivingEntity wearer, ItemStack stack, int light, float limbSwing, float limbSwingAmount,
            float ageInTicks, float headYaw, float headPitch) {
        poses.pushPose();
        poses.translate(0.0F, 0.0F, 0.125F);
        // EntityModel.copyPropertiesTo copies these three fields; keep the model typed for any Curios wearer.
        EntityModel<T> parent = renderer.getModel();
        model.attackTime = parent.attackTime;
        model.riding = parent.riding;
        model.young = parent.young;
        // Vanilla's wing animation includes the crouching offset and flying pose; no extra body tilt is needed.
        model.setupAnim(wearer, limbSwing, limbSwingAmount, ageInTicks, headYaw, headPitch);
        VertexConsumer vertices = ItemRenderer.getArmorFoilBuffer(buffers, RenderType.armorCutoutNoCull(TEXTURE), stack.hasFoil());
        model.renderToBuffer(poses, vertices, light, OverlayTexture.NO_OVERLAY);
        poses.popPose();
    }
}
