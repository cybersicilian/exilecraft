package io.github.stainlessstasis.manifold.port.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * 1.21.1 port (FORK.md): the slice of 26.1's {@code SubmitNodeCollector} Manifold uses. 26.1 queues geometry and
 * draws it later; 1.21.1 draws at once into a {@link MultiBufferSource}, so a submit here writes straight through.
 */
public record GeometryCollector(MultiBufferSource buffers) {
    @FunctionalInterface
    public interface CustomGeometryRenderer {
        void render(PoseStack.Pose pose, VertexConsumer buffer);
    }

    /** 26.1's submitModel with a texture: the model's own render type, untinted. */
    public <S> void submitModel(StatefulModel<S> model, S state, PoseStack poseStack, ResourceLocation texture,
                                int lightCoords, int overlayCoords) {
        submitModel(model, state, poseStack, model.renderType(texture), lightCoords, overlayCoords, -1);
    }

    /** 26.1's submitModel with a render type and tint (ARGB). */
    public <S> void submitModel(StatefulModel<S> model, S state, PoseStack poseStack, RenderType renderType,
                                int lightCoords, int overlayCoords, int tintColor) {
        model.setupAnim(state);
        model.renderToBuffer(poseStack, buffers.getBuffer(renderType), lightCoords, overlayCoords, tintColor);
    }

    public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, CustomGeometryRenderer renderer) {
        renderer.render(poseStack.last(), buffers.getBuffer(renderType));
    }
}
