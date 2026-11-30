package io.github.stainlessstasis.manifold.port.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Function;

/**
 * 1.21.1 port (FORK.md): 26.1's generic {@code Model<S>} (a root part posed from a render state). 1.21.1's
 * {@link Model} has neither, so this keeps upstream's model classes unchanged apart from the superclass.
 */
public abstract class StatefulModel<S> extends Model {
    protected final ModelPart root;
    private final List<ModelPart> allParts;

    protected StatefulModel(ModelPart root, Function<ResourceLocation, RenderType> renderType) {
        super(renderType);
        this.root = root;
        this.allParts = root.getAllParts().toList();
    }

    public final ModelPart root() {
        return root;
    }

    public final List<ModelPart> allParts() {
        return allParts;
    }

    /** As in 26.1: reset every part to its initial pose; subclasses then pose from the state. */
    public void setupAnim(S state) {
        for (ModelPart part : allParts) part.resetPose();
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
