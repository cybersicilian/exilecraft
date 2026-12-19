package com.cybersicilian.exile_core.gadget.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gadget.Gadgets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/**
 * Wings and jetpacks drawn on their wearer (#3597), the way the back slot's elytra is
 * ({@link com.cybersicilian.exile_core.elytra.client.ElytraBackRenderer}). Wings take vanilla's elytra model and its
 * motion with their own skin, {@code textures/entity/wings/<id>.png} on the elytra's sheet
 * (tools/accessories/wing_skins.py). A jetpack is its own item, strapped flat to the back and riding the body.
 */
public final class WornGadgets {
    private WornGadgets() {}

    /** Called only during client setup with Curios present; the suppliers bake their models when renderers load. */
    public static void register() {
        Gadgets.WINGS.forEach((id, item) -> {
            ResourceLocation skin = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/entity/wings/" + id + ".png");
            CuriosRendererRegistry.register(item.get(), () -> new OnWings(skin));
        });
        Gadgets.PACKS.forEach((id, item) -> CuriosRendererRegistry.register(item.get(), OnBack::new));
    }

    /** A pair of wings: the elytra's model, folded, spread and swept as vanilla moves it, in the pair's own skin. */
    private static final class OnWings implements ICurioRenderer {
        private final ResourceLocation skin;
        private final ElytraModel<LivingEntity> model =
                new ElytraModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.ELYTRA));

        OnWings(ResourceLocation skin) { this.skin = skin; }

        @Override
        public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext context,
                PoseStack poses, RenderLayerParent<T, M> renderer, MultiBufferSource buffers, int light,
                float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float headYaw, float headPitch) {
            if (!context.identifier().equals("back")) return;
            LivingEntity wearer = context.entity();
            poses.pushPose();
            poses.translate(0.0F, 0.0F, 0.125F);
            EntityModel<T> parent = renderer.getModel();
            model.attackTime = parent.attackTime;
            model.riding = parent.riding;
            model.young = parent.young;
            model.setupAnim(wearer, limbSwing, limbSwingAmount, ageInTicks, headYaw, headPitch);
            VertexConsumer vertices = ItemRenderer.getArmorFoilBuffer(buffers, RenderType.armorCutoutNoCull(skin), stack.hasFoil());
            model.renderToBuffer(poses, vertices, light, OverlayTexture.NO_OVERLAY);
            poses.popPose();
        }
    }

    /** A jetpack: the item itself, flat against the back between the shoulders, following the body's lean. */
    private static final class OnBack implements ICurioRenderer {
        private static final float SIZE = 0.6F;

        @Override
        public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext context,
                PoseStack poses, RenderLayerParent<T, M> renderer, MultiBufferSource buffers, int light,
                float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float headYaw, float headPitch) {
            if (!context.identifier().equals("back")) return;
            LivingEntity wearer = context.entity();
            poses.pushPose();
            if (renderer.getModel() instanceof HumanoidModel<?> body) body.body.translateAndRotate(poses);
            poses.translate(0.0F, 0.34F, 0.125F + SIZE / 32F); // model units: down the spine, just clear of the back
            poses.mulPose(Axis.ZP.rotationDegrees(180)); // model space is upside down
            poses.scale(SIZE, SIZE, SIZE);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light,
                    OverlayTexture.NO_OVERLAY, poses, buffers, wearer.level(), wearer.getId());
            poses.popPose();
        }
    }
}
