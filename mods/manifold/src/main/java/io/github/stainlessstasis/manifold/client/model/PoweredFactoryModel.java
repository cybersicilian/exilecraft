package io.github.stainlessstasis.manifold.client.model;

import io.github.stainlessstasis.manifold.client.multiblock.MultiblockRenderState;
import io.github.stainlessstasis.manifold.port.client.StatefulModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Function;

public abstract class PoweredFactoryModel<S extends MultiblockRenderState> extends StatefulModel<S> implements HorizontallyCenteredModel {
    protected PoweredFactoryModel(ModelPart root, Function<ResourceLocation, RenderType> renderType) {
        super(root, renderType);
    }

    public abstract ModelPart getPowerIndicatorPart();
    public abstract List<ModelPart> getPowerIndicatorAncestry();
}