package com.cybersicilian.exile_core.client.terrain;

import com.cybersicilian.exile_core.client.motion.MotionConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/** Natural ground seams (#3815). Higher ranks extend into lower ones, so exactly one side
 * owns the seam. Grass only receives edges. Its biome tint belongs to the grass block. */
public final class TerrainBlending extends BakedModelWrapper<BakedModel> {
    private static final Map<Block, Integer> RANK = Map.ofEntries(
            Map.entry(Blocks.GRASS_BLOCK, 0), Map.entry(Blocks.MOSS_BLOCK, 1),
            Map.entry(Blocks.PODZOL, 2), Map.entry(Blocks.MYCELIUM, 3),
            Map.entry(Blocks.DIRT, 4), Map.entry(Blocks.ROOTED_DIRT, 5),
            Map.entry(Blocks.COARSE_DIRT, 6), Map.entry(Blocks.MUD, 7),
            Map.entry(Blocks.CLAY, 8), Map.entry(Blocks.SAND, 9), Map.entry(Blocks.RED_SAND, 10),
            Map.entry(Blocks.GRAVEL, 11), Map.entry(Blocks.STONE, 12),
            Map.entry(Blocks.GRANITE, 13), Map.entry(Blocks.DIORITE, 14),
            Map.entry(Blocks.ANDESITE, 15), Map.entry(Blocks.TUFF, 16), Map.entry(Blocks.DEEPSLATE, 17));
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private record Edges(TileFace[] faces, List<TileEdges.Patch> shape) {}
    private static final ModelProperty<Edges> EDGES = new ModelProperty<>();
    private final int rank;

    private TerrainBlending(BakedModel model, int rank) {
        super(model);
        this.rank = rank;
    }

    public static void init(IEventBus bus) {
        bus.addListener((ModelEvent.ModifyBakingResult event) -> {
            var models = event.getModels();
            // ModernFix calls wrap as each model is baked. Never force its lazy model map.
            if (models.getClass().getName().startsWith("org.embeddedt.modernfix.")) return;
            for (Block block : RANK.keySet())
                for (var state : block.getStateDefinition().getPossibleStates())
                    models.computeIfPresent(BlockModelShaper.stateToModelLocation(state), TerrainBlending::wrap);
        });
    }

    public static BakedModel wrap(ModelResourceLocation key, BakedModel model) {
        if (model == null || model instanceof TerrainBlending || !key.id().getNamespace().equals("minecraft")
                || ModelResourceLocation.INVENTORY_VARIANT.equals(key.variant())
                || ModelResourceLocation.STANDALONE_VARIANT.equals(key.variant())) return model;
        Integer rank = RANK.get(BuiltInRegistries.BLOCK.get(key.id()));
        return rank == null ? model : new TerrainBlending(model, rank);
    }

    private static boolean snowy(BlockState state) {
        return state.hasProperty(BlockStateProperties.SNOWY) && state.getValue(BlockStateProperties.SNOWY);
    }

    private static boolean exposed(BlockState above) {
        return above.isAir() || (above.getBlock() instanceof BushBlock && above.getFluidState().isEmpty());
    }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        var base = super.getModelData(level, pos, state, data);
        if (!MotionConfig.tileBlending() || snowy(state) || !exposed(level.getBlockState(pos.above()))) return base;
        TileFace[] faces = null;
        int mask = 0;
        var at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < SIDES.length; i++) {
            at.setWithOffset(pos, SIDES[i]);
            var neighbor = level.getBlockState(at);
            if (RANK.getOrDefault(neighbor.getBlock(), -1) <= rank || snowy(neighbor)
                    || !exposed(level.getBlockState(at.above()))) continue;
            TileFace top = source(neighbor, at);
            if (top == null) continue;
            if (faces == null) faces = new TileFace[4];
            faces[i] = top;
            mask |= 1 << i;
        }
        if (faces == null) return base;
        return base.derive().with(EDGES, new Edges(faces, TileEdges.shape(mask, state.getSeed(pos)))).build();
    }

    private static TileFace source(BlockState state, BlockPos pos) {
        var mc = Minecraft.getInstance();
        var model = mc.getBlockRenderer().getBlockModel(state);
        if (model == mc.getModelManager().getMissingModel()) return null;
        // Match the neighbor's variant without consuming the renderer's random stream or following another seam.
        var quads = model.getQuads(state, Direction.UP, RandomSource.create(state.getSeed(pos)), ModelData.EMPTY, null);
        if (quads.size() != 1 || quads.getFirst().isTinted()) return null;
        return TileFace.top(quads);
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
            RandomSource random, ModelData data, @Nullable RenderType layer) {
        var original = super.getQuads(state, side, random, data, layer);
        if (side != Direction.UP || state == null) return original;
        var edges = data.get(EDGES);
        if (edges == null) return original;
        var center = TileFace.top(original);
        if (center == null) return original;
        var result = new ArrayList<BakedQuad>(edges.shape.size());
        for (var patch : edges.shape) {
            TileFace face = patch.side() == TileEdges.CENTER ? center : edges.faces[patch.side()];
            result.add(face.crop(patch));
        }
        return result;
    }
}
