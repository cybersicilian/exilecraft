package com.cybersicilian.exile_core.multiblock.service.client;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.EnumMap;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/** A fitted cover on a wired observer. Only read the immediate neighbourhood during
 * mesh construction. No extra block states, entities, network data or per-frame scans.
 * A cover indicates hardware, not that the host accepted an upgrade. */
public final class ServiceHousing extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<List<ModelResourceLocation>> COVERS = new ModelProperty<>();
    private static final Map<ResourceLocation, Map<Direction, ModelResourceLocation>> PARTS = Map.of(
            ResourceLocation.parse("create:chute"), parts("chute"),
            ResourceLocation.parse("create:encased_fan"), parts("fan"),
            ResourceLocation.parse("create:fluid_tank"), parts("tank"),
            ResourceLocation.parse("create:brass_casing"), parts("chamber"));

    private ServiceHousing(BakedModel model) { super(model); }

    private static Map<Direction, ModelResourceLocation> parts(String name) {
        var ids = new EnumMap<Direction, ModelResourceLocation>(Direction.class);
        for (var side : Direction.Plane.HORIZONTAL) {
            var id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "block/service/" + name + "_" + side.getName());
            ids.put(side, ModelResourceLocation.standalone(id));
        }
        return Map.copyOf(ids);
    }

    public static void init(IEventBus bus) {
        bus.addListener((ModelEvent.RegisterAdditional e) ->
                PARTS.values().forEach(row -> row.values().forEach(e::register)));
        bus.addListener((ModelEvent.ModifyBakingResult e) -> {
            var models = e.getModels();
            if (models.getClass().getName().startsWith("org.embeddedt.modernfix.")) return;
            for (var block : BuiltInRegistries.BLOCK) {
                if (!(block instanceof com.cybersicilian.exile_core.multiblock.service.ServiceCore)) continue;
                for (var state : block.getStateDefinition().getPossibleStates())
                    models.computeIfPresent(BlockModelShaper.stateToModelLocation(state), ServiceHousing::wrap);
            }
        });
    }

    public static BakedModel wrap(ModelResourceLocation key, BakedModel model) {
        if (model == null || model instanceof ServiceHousing || !key.id().getNamespace().equals(ExileCore.MODID)
                || !key.id().getPath().endsWith("_machine_core")
                || ModelResourceLocation.INVENTORY_VARIANT.equals(key.variant())
                || ModelResourceLocation.STANDALONE_VARIANT.equals(key.variant())) return model;
        return new ServiceHousing(model);
    }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        var base = super.getModelData(level, pos, state, data);
        var parts = PARTS.get(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.above()).getBlock()));
        if (parts == null) return base;
        var covers = new ArrayList<ModelResourceLocation>(2);
        for (var side : Direction.Plane.HORIZONTAL) {
            var at = pos.relative(side);
            var eye = level.getBlockState(at);
            if (eye.is(Blocks.OBSERVER) && eye.getValue(ObserverBlock.FACING) == side && level.getBlockState(at.above()).isAir())
                covers.add(parts.get(side));
        }
        return covers.isEmpty() ? base : base.derive().with(COVERS, List.copyOf(covers)).build();
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
            RandomSource random, ModelData data, @Nullable RenderType type) {
        var original = super.getQuads(state, side, random, data, type);
        var covers = data.get(COVERS);
        if (side != null || covers == null) return original;
        var manager = Minecraft.getInstance().getModelManager();
        var quads = new ArrayList<>(original);
        for (var id : covers) {
            var cover = manager.getModel(id);
            if (cover != manager.getMissingModel())
                quads.addAll(cover.getQuads(state, null, random, ModelData.EMPTY, type));
        }
        return quads;
    }
}
