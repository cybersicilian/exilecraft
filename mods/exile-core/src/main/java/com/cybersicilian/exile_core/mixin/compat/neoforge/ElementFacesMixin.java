package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.ElementFaces;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.ElementsModel;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.BlockGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Only the stock builder for the pinned furniture models. Keep collectors and custom loaders independent. */
@Mixin(value = ElementsModel.class, remap = false)
abstract class ElementFacesMixin {
    @Unique private static final ElementFaces exile$elements = ElementFaces.bind();

    @Redirect(method = "addQuads", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/model/BlockModel;bakeFace("
                    + "Lnet/minecraft/client/renderer/block/model/BlockElement;"
                    + "Lnet/minecraft/client/renderer/block/model/BlockElementFace;"
                    + "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/core/Direction;"
                    + "Lnet/minecraft/client/resources/model/ModelState;)Lnet/minecraft/client/renderer/block/model/BakedQuad;"),
            require = 0, allow = 1)
    private BakedQuad exile$elementFace(BlockElement part, BlockElementFace face, TextureAtlasSprite sprite,
            Direction side, ModelState state, IGeometryBakingContext context, IModelBuilder<?> builder,
            ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState outer) {
        if (exile$elements != null && builder.getClass() == IModelBuilder.Simple.class
                && context.getClass() == BlockGeometryBakingContext.class
                && ElementFaces.accepts(context.getModelName(), sprite))
            return exile$elements.bake(part, face, sprite, side, state, BlockModel::bakeFace);
        return BlockModel.bakeFace(part, face, sprite, side, state);
    }
}
