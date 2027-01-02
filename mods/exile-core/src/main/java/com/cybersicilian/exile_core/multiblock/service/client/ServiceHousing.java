package com.cybersicilian.exile_core.multiblock.service.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.MachineFrame;
import com.cybersicilian.exile_core.multiblock.form.PanelGrade;
import com.cybersicilian.exile_core.multiblock.service.ServiceCore;
import com.cybersicilian.exile_core.multiblock.service.ServiceEye;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A tool guard on a wired service core. The real cap, block entity and moving parts remain
 * the provider's. A frame under or beside the core determines its jacket. The instrument
 * below it retains the actual core rating. Neither indicates that a job is running.
 */
public final class ServiceHousing extends BakedModelWrapper<BakedModel> {
    private record Part(ModelResourceLocation id, Direction outward) {}
    private record Baked(List<BakedQuad> input, List<BakedQuad> output) {}
    private static final ModelProperty<List<Part>> PARTS = new ModelProperty<>();
    private static final Map<ResourceLocation, String> STOCK = stock();
    private static final Direction[] FOOT = {Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private final ConcurrentHashMap<Part, Baked> rotated = new ConcurrentHashMap<>();

    private ServiceHousing(BakedModel model) { super(model); }

    private static Map<ResourceLocation, String> stock() {
        var ids = new HashMap<ResourceLocation, String>();
        for (var grade : PanelGrade.values()) {
            String metal = grade.name().toLowerCase(Locale.ROOT);
            for (var suffix : List.of("_machine_frame", "_machine_core"))
                ids.put(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, metal + suffix), metal);
        }
        return Map.copyOf(ids);
    }

    private static ResourceLocation key(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock());
    }

    private static String finish(BlockAndTintGetter view, BlockPos core, BlockState state) {
        for (var dir : FOOT) {
            var support = view.getBlockState(core.relative(dir));
            if (support.getBlock() instanceof MachineFrame && !MachineFrame.staged(support))
                return STOCK.getOrDefault(key(support), STOCK.get(key(state)));
        }
        return STOCK.get(key(state));
    }

    private static ModelResourceLocation model(String age, String shape) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                ExileCore.MODID, "block/service/casting/" + age + "_" + shape));
    }

    public static void init(IEventBus bus) {
        bus.addListener((ModelEvent.RegisterAdditional event) -> {
            for (var age : java.util.Set.copyOf(STOCK.values())) {
                event.register(model(age, "flank"));
                var shapes = new java.util.HashSet<String>();
                for (var cap : ServiceCastings.CAPS.values()) {
                    shapes.add(cap.face());
                    shapes.add(cap.deck());
                }
                for (var shape : shapes) event.register(model(age, shape));
            }
        });
        bus.addListener((ModelEvent.ModifyBakingResult event) -> {
            var models = event.getModels();
            if (models.getClass().getName().startsWith("org.embeddedt.modernfix.")) return;
            for (var block : BuiltInRegistries.BLOCK) if (block instanceof ServiceCore)
                for (var state : block.getStateDefinition().getPossibleStates())
                    models.computeIfPresent(BlockModelShaper.stateToModelLocation(state), ServiceHousing::wrap);
        });
    }

    public static BakedModel wrap(ModelResourceLocation key, BakedModel model) {
        if (model == null || model instanceof ServiceHousing || !STOCK.containsKey(key.id())
                || !key.id().getPath().endsWith("_machine_core")
                || ModelResourceLocation.INVENTORY_VARIANT.equals(key.variant())
                || ModelResourceLocation.STANDALONE_VARIANT.equals(key.variant())) return model;
        return new ServiceHousing(model);
    }

    @Override public ModelData getModelData(BlockAndTintGetter view, BlockPos core, BlockState state, ModelData data) {
        var base = super.getModelData(view, core, state, data);
        var cap = ServiceCastings.CAPS.get(key(view.getBlockState(core.above())));
        if (cap == null) return base;
        int eyes = 0;
        for (var side : Direction.Plane.HORIZONTAL)
            if (ServiceEye.target(view.getBlockState(core.relative(side))) == side)
                eyes |= 1 << side.get2DDataValue();
        if (eyes == 0) return base;
        var age = finish(view, core, state);
        if (age == null) return base;
        var result = new ArrayList<Part>(4);
        for (var side : Direction.Plane.HORIZONTAL) {
            var adjacent = core.relative(side);
            // Independent clearance for the bridge, the exposed dial and the two cheeks.
            // All reads stay within the one-block mesh halo, including section corners.
            if (!view.getBlockState(adjacent.above()).isAir()
                    || view.getBlockState(adjacent.relative(side.getClockWise())).getBlock() instanceof ServiceCore
                    || view.getBlockState(adjacent.relative(side.getCounterClockWise())).getBlock() instanceof ServiceCore)
                continue;
            var opposite = side.getOpposite();
            if ((eyes & 1 << side.get2DDataValue()) != 0)
                result.add(new Part(model(age, cap.deck()), opposite));
            else if ((eyes & 1 << opposite.get2DDataValue()) != 0 || Integer.bitCount(eyes) > 1)
                result.add(new Part(model(age, cap.face()), side));
            else result.add(new Part(model(age, "flank"), side));
        }
        return result.isEmpty() ? base : base.derive().with(PARTS, List.copyOf(result)).build();
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
            RandomSource random, ModelData data, @Nullable RenderType type) {
        var original = super.getQuads(state, side, random, data, type);
        var parts = data.get(PARTS);
        if (side != null || parts == null || (type != null && type != RenderType.solid())) return original;
        var manager = Minecraft.getInstance().getModelManager();
        var quads = new ArrayList<>(original);
        for (var part : parts) {
            var layer = manager.getModel(part.id());
            if (layer == manager.getMissingModel()) continue;
            var input = layer.getQuads(null, null, random, ModelData.EMPTY, type);
            if (part.outward() == Direction.SOUTH) {
                quads.addAll(input);
                continue;
            }
            var match = rotated.get(part);
            if (match == null || match.input() != input) {
                match = new Baked(input, input.stream().map(q -> turn(q, part.outward())).toList());
                rotated.put(part, match);
            }
            quads.addAll(match.output());
        }
        return quads;
    }

    // Rotate a copy through quarter turns about the block centre. Keep AO, UV, light and tint.
    static BakedQuad turn(BakedQuad source, Direction outward) {
        int[] vertices = source.getVertices().clone();
        var normal = source.getDirection();
        for (int n = 0; n < outward.get2DDataValue(); n++) {
            if (normal.getAxis().isHorizontal()) normal = normal.getClockWise();
            for (int i = 0; i < vertices.length; i += IQuadTransformer.STRIDE) {
                int x = i + IQuadTransformer.POSITION, z = x + 2;
                int oldX = vertices[x];
                vertices[x] = Float.floatToRawIntBits(1 - Float.intBitsToFloat(vertices[z]));
                vertices[z] = oldX;
                int index = i + IQuadTransformer.NORMAL, packed = vertices[index];
                vertices[index] = (packed & 0xff00ff00) | ((packed & 255) << 16) | (-(packed >>> 16) & 255);
            }
        }
        return new BakedQuad(vertices, source.getTintIndex(), normal, source.getSprite(), source.isShade(),
                source.hasAmbientOcclusion());
    }
}
