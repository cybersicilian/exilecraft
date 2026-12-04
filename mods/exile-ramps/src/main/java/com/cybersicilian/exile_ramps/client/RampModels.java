package com.cybersicilian.exile_ramps.client;

import com.cybersicilian.exile_ramps.ExileRamps;
import com.cybersicilian.exile_ramps.RampBlockEntity;
import com.cybersicilian.exile_ramps.RampItem;
import com.cybersicilian.exile_ramps.RampMaterial;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Ramps wear their material's textures. The baked wedge (oak placeholder) is re-skinned per material: faces turned
 * up take the base block's top texture, the rest its side texture, with each quad's UVs moved from the placeholder
 * sprite to the target one, so pixel alignment is kept. Quads are cached per state, face and material, and the caches
 * live in the wrappers, which are rebuilt on every resource reload.
 */
public final class RampModels {
    private RampModels() {}

    private static final ResourceLocation RAMP = ResourceLocation.fromNamespaceAndPath(ExileRamps.MODID, "ramp");
    /** Floats per vertex in the block format, and where the texture coordinates sit. */
    private static final int STRIDE = 8, UV = 4;

    public static void init(IEventBus modBus) {
        modBus.addListener((ModelEvent.ModifyBakingResult e) -> {
            Skins skins = new Skins();
            for (Map.Entry<ModelResourceLocation, BakedModel> entry : e.getModels().entrySet()) {
                if (!entry.getKey().id().equals(RAMP)) continue;
                boolean item = ModelResourceLocation.INVENTORY_VARIANT.equals(entry.getKey().variant());
                entry.setValue(item ? new ItemModel(entry.getValue(), skins) : new BlockModel(entry.getValue(), skins));
            }
        });
    }

    /** A material's look: its base block's top and side sprites and the layers it renders in. */
    record Skin(TextureAtlasSprite top, TextureAtlasSprite side, ChunkRenderTypeSet layers) {}

    /** Skins by material, for one bake. */
    static final class Skins {
        private final Map<Block, Skin> byMaterial = new ConcurrentHashMap<>();

        Skin of(Block material) {
            return byMaterial.computeIfAbsent(material, Skins::read);
        }

        private static Skin read(Block material) {
            BlockState base = RampMaterial.base(material);
            BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(base);
            RandomSource rand = RandomSource.create(42);
            TextureAtlasSprite fallback = model.getParticleIcon(ModelData.EMPTY);
            return new Skin(sprite(model, base, Direction.UP, rand, fallback), sprite(model, base, Direction.NORTH, rand, fallback),
                    model.getRenderTypes(base, rand, ModelData.EMPTY));
        }

        private static TextureAtlasSprite sprite(BakedModel model, BlockState base, Direction face, RandomSource rand,
                TextureAtlasSprite fallback) {
            List<BakedQuad> quads = model.getQuads(base, face, rand, ModelData.EMPTY, null);
            return quads.isEmpty() ? fallback : quads.get(0).getSprite();
        }

        List<BakedQuad> reskin(List<BakedQuad> quads, Block material) {
            Skin skin = of(material);
            List<BakedQuad> out = new ArrayList<>(quads.size());
            for (BakedQuad q : quads) {
                TextureAtlasSprite to = q.getDirection() == Direction.UP ? skin.top() : skin.side();
                out.add(new BakedQuad(moveUvs(q.getVertices(), q.getSprite(), to), -1, q.getDirection(), to, q.isShade(),
                        q.hasAmbientOcclusion()));
            }
            return List.copyOf(out);
        }

        private static int[] moveUvs(int[] vertices, TextureAtlasSprite from, TextureAtlasSprite to) {
            int[] v = vertices.clone();
            for (int i = 0; i + STRIDE <= v.length; i += STRIDE) {
                float u = (Float.intBitsToFloat(v[i + UV]) - from.getU0()) / (from.getU1() - from.getU0());
                float w = (Float.intBitsToFloat(v[i + UV + 1]) - from.getV0()) / (from.getV1() - from.getV0());
                v[i + UV] = Float.floatToRawIntBits(to.getU0() + u * (to.getU1() - to.getU0()));
                v[i + UV + 1] = Float.floatToRawIntBits(to.getV0() + w * (to.getV1() - to.getV0()));
            }
            return v;
        }
    }

    private static Block materialOf(ModelData data) {
        Block material = data.get(RampBlockEntity.MODEL_MATERIAL);
        return material != null ? material : RampMaterial.DEFAULT;
    }

    /** A placed piece: reads the material from the block entity's model data. */
    static final class BlockModel extends BakedModelWrapper<BakedModel> {
        private record Key(@Nullable BlockState state, @Nullable Direction side, Block material) {}

        private final Skins skins;
        private final Map<Key, List<BakedQuad>> cache = new ConcurrentHashMap<>();

        BlockModel(BakedModel original, Skins skins) {
            super(original);
            this.skins = skins;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
                @Nullable RenderType layer) {
            Block material = materialOf(data);
            if (layer != null && !skins.of(material).layers().contains(layer)) return List.of();
            return cache.computeIfAbsent(new Key(state, side, material),
                    k -> skins.reskin(originalModel.getQuads(state, side, rand, ModelData.EMPTY, null), material));
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
            return skins.of(materialOf(data)).layers();
        }

        @Override
        public TextureAtlasSprite getParticleIcon(ModelData data) {
            return skins.of(materialOf(data)).side();
        }
    }

    /** The item: picks a re-skinned copy of the icon wedge for the stack's material. */
    static final class ItemModel extends BakedModelWrapper<BakedModel> {
        private final Map<Block, BakedModel> byMaterial = new ConcurrentHashMap<>();
        private final ItemOverrides overrides;

        ItemModel(BakedModel original, Skins skins) {
            super(original);
            this.overrides = new ItemOverrides() {
                @Override
                public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                        @Nullable LivingEntity entity, int seed) {
                    return byMaterial.computeIfAbsent(RampItem.materialOf(stack), m -> new Reskinned(original, skins, m));
                }
            };
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }

    /** The icon wedge in one material. */
    static final class Reskinned extends BakedModelWrapper<BakedModel> {
        private final Skins skins;
        private final Block material;
        private final Map<Direction, List<BakedQuad>> faces = new ConcurrentHashMap<>();
        private volatile List<BakedQuad> general;

        Reskinned(BakedModel original, Skins skins, Block material) {
            super(original);
            this.skins = skins;
            this.material = material;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
            if (side != null) return faces.computeIfAbsent(side, s -> skins.reskin(originalModel.getQuads(state, s, rand), material));
            List<BakedQuad> g = general;
            if (g == null) general = g = skins.reskin(originalModel.getQuads(state, null, rand), material);
            return g;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
                @Nullable RenderType layer) {
            return getQuads(state, side, rand);
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return skins.of(material).side();
        }

        // The wrapper's defaults hand back the original model, which would draw the oak placeholder.

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            super.applyTransform(context, pose, leftHand);
            return this;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }
    }
}
