package com.cybersicilian.exile_legends.dead.client;

import com.cybersicilian.exile_commons.client.FolkRenderer;
import com.cybersicilian.exile_core.render.client.TintingConsumer;
import com.cybersicilian.exile_legends.dead.DeadInit;
import com.cybersicilian.exile_legends.dead.ShadeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** A shade as the person it is of looked, clothes and all, pale and see-through. */
public class ShadeRenderer extends FolkRenderer<ShadeEntity> {
    /** Multiplied over everything drawn: pale blue, two fifths there. */
    private static final int PALLOR = 0x66C2D4E0;

    public ShadeRenderer(EntityRendererProvider.Context context) {
        super(context, e -> e);
        shadowRadius = 0;
    }

    @Override
    public void render(ShadeEntity entity, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(entity, yaw, partialTicks, pose,
                type -> new TintingConsumer().recolour(buffers.getBuffer(type), (argb, x, y, z) -> pale(argb), TintingConsumer.KEEP_LIGHT), light);
    }

    private static int pale(int argb) {
        return FastColor.ARGB32.multiply(argb, PALLOR);
    }

    @Override
    protected @Nullable RenderType getRenderType(ShadeEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        return RenderType.entityTranslucent(getTextureLocation(entity));
    }

    @Override
    protected RenderType wornType(ShadeEntity entity, ResourceLocation texture) {
        return RenderType.entityTranslucent(texture);
    }

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DeadInit.SHADE.get(), ShadeRenderer::new);
    }
}
