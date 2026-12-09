package com.cybersicilian.exile.compat.benches.client;

import com.cybersicilian.exile.compat.benches.BenchCushion;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import earth.terrarium.handcrafted.common.blocks.base.properties.OptionalColorProperty;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.MultiVariant;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

public final class CushionVariant extends MultiVariant {
    private static final String CUSHIONS = "block/bench/cushion/";
    private static final ResourceLocation BARE = texture(OptionalColorProperty.NONE);

    public CushionVariant(MultiVariant source) {
        super(source.getVariants());
    }

    @Override
    public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state) {
        BakedModel base = super.bake(baker, sprites, state);
        if (base == null) return null;
        var palette = new EnumMap<OptionalColorProperty, TextureAtlasSprite>(OptionalColorProperty.class);
        for (OptionalColorProperty color : OptionalColorProperty.values()) {
            if (color != OptionalColorProperty.NONE) {
                palette.put(color, sprites.apply(new Material(TextureAtlas.LOCATION_BLOCKS, texture(color))));
            }
        }
        return new CushionedModel(base, palette);
    }

    private static ResourceLocation texture(OptionalColorProperty color) {
        return ResourceLocation.fromNamespaceAndPath("handcrafted", CUSHIONS + color.getSerializedName() + "_cushion");
    }

    private static final class CushionedModel extends BakedModelWrapper<BakedModel> {
        private static final int STRIDE = DefaultVertexFormat.BLOCK.getVertexSize() / Integer.BYTES;
        private static final int UV = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.UV0) / Integer.BYTES;

        private final EnumMap<OptionalColorProperty, TextureAtlasSprite> palette;

        CushionedModel(BakedModel base, EnumMap<OptionalColorProperty, TextureAtlasSprite> palette) {
            super(base);
            this.palette = palette;
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data,
                RenderType type) {
            List<BakedQuad> quads = super.getQuads(state, side, random, data, type);
            TextureAtlasSprite target = palette.get(data.get(BenchCushion.COLOR));
            if (target == null) return quads;
            List<BakedQuad> result = new ArrayList<>(quads.size());
            for (BakedQuad quad : quads) {
                var source = quad.getSprite();
                result.add(source.contents().name().equals(BARE) ? retexture(quad, source, target) : quad);
            }
            return result;
        }

        private static BakedQuad retexture(BakedQuad quad, TextureAtlasSprite from, TextureAtlasSprite to) {
            int[] vertices = quad.getVertices().clone();
            for (int index = UV; index < vertices.length; index += STRIDE) {
                float u = (Float.intBitsToFloat(vertices[index]) - from.getU0()) / (from.getU1() - from.getU0());
                float v = (Float.intBitsToFloat(vertices[index + 1]) - from.getV0()) / (from.getV1() - from.getV0());
                vertices[index] = Float.floatToRawIntBits(to.getU(u));
                vertices[index + 1] = Float.floatToRawIntBits(to.getV(v));
            }
            return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), to, quad.isShade(),
                    quad.hasAmbientOcclusion());
        }
    }
}
