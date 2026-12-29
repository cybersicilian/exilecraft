package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormLook;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/** Local-space construction surfaces for the still body. The bindings are client resources
 * generated from the patterns. Remote clients need only the existing synced block states. */
final class FrameMaterials extends BakedModelWrapper<BakedModel> {
    private record Entry(BakedModel source, long revision, FormLook.Body space, BakedModel result) {}
    // Values never reference the master or its level. Drop atlas references at renderer reload.
    private static final Map<FormedMasterBlockEntity, Entry> CACHE = new WeakHashMap<>();
    private static Map<String, Map<String, int[][]>> bindings;
    private static final FormLook.Body UNIT = new FormLook.Body(1, 8, 8, 8);
    private final List<BakedQuad> faces;

    static void reset() {
        CACHE.clear();
        bindings = null;
    }

    private static Map<String, Map<String, int[][]>> read() {
        var file = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "formed_materials.json");
        try (var reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            var type = new TypeToken<Map<String, Map<String, int[][]>>>() {};
            var result = new Gson().fromJson(reader, type);
            return result == null ? Map.of() : result;
        } catch (IOException | RuntimeException ex) {
            ExileCore.LOGGER.warn("Cannot load {}. Using the authored materials.", file, ex);
            return Map.of();
        }
    }

    @Nullable
    static BakedModel apply(FormedMasterBlockEntity master, @Nullable BakedModel source) {
        if (source == null) return null;
        var space = master.body().look().body().orElse(UNIT);
        var last = CACHE.get(master);
        if (last != null && last.source == source && last.revision == master.materialRevision()
                && last.space.equals(space)) return last.result;
        if (bindings == null) bindings = read();
        var slots = bindings.get(master.model());
        BakedModel result = source;
        if (slots != null && !slots.isEmpty()) {
            var skin = new FrameMaterials(source, master, space, slots);
            if (!skin.faces.isEmpty()) result = skin;
        }
        CACHE.put(master, new Entry(source, master.materialRevision(), space, result));
        return result;
    }

    private FrameMaterials(BakedModel source, FormedMasterBlockEntity master, FormLook.Body space,
                           Map<String, int[][]> slots) {
        super(source);
        var surfaces = new HashMap<String, Surface>();
        slots.forEach((name, cells) -> surfaces.put(name, new Surface(master, cells)));
        var sprites = new IdentityHashMap<BlockState, EnumMap<Direction, TextureAtlasSprite>>();
        var quads = source.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null);
        var output = new ArrayList<BakedQuad>(quads.size());
        for (var quad : quads) {
            String tile = quad.getSprite().contents().name().getPath();
            String name = tile.substring(tile.lastIndexOf('/') + 1);
            if (name.startsWith("stock_") && name.length() > 7 && name.charAt(7) == '_')
                name = String.valueOf(Character.toUpperCase(name.charAt(6)));
            var surface = surfaces.get(name);
            var state = surface == null ? null : surface.closest(quad, space);
            if (state == null) {
                output.add(quad);
                continue;
            }
            Direction face = quad.getDirection();
            if (face.getAxis().isHorizontal())
                for (int i = 0; i < master.rotation(); i++) face = face.getClockWise();
            var byFace = sprites.computeIfAbsent(state, s -> new EnumMap<>(Direction.class));
            var replacement = byFace.computeIfAbsent(face, f -> sprite(state, f));
            output.add(replacement == null ? quad : replace(quad, replacement));
        }
        faces = List.copyOf(output);
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
            RandomSource random, ModelData data, @Nullable RenderType type) {
        return side == null ? faces : super.getQuads(state, side, random, data, type);
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return side == null ? faces : super.getQuads(state, side, random);
    }

    @Nullable
    private static TextureAtlasSprite sprite(BlockState state, Direction side) {
        var mc = Minecraft.getInstance();
        var model = mc.getBlockRenderer().getBlockModel(state);
        if (model == mc.getModelManager().getMissingModel()) return null;
        // Logs expose different art on the ends. Multipart fences may have no culled face.
        var candidates = model.getQuads(state, side, RandomSource.create(42), ModelData.EMPTY, null);
        var sprite = candidates.isEmpty() ? model.getParticleIcon(ModelData.EMPTY) : candidates.getFirst().getSprite();
        return sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation()) ? null : sprite;
    }

    private static BakedQuad replace(BakedQuad quad, TextureAtlasSprite next) {
        var prev = quad.getSprite();
        if (prev == next) return quad;
        int[] data = quad.getVertices().clone();
        for (int v = IQuadTransformer.UV0; v < data.length; v += IQuadTransformer.STRIDE) {
            float u = prev.getUOffset(Float.intBitsToFloat(data[v]));
            float w = prev.getVOffset(Float.intBitsToFloat(data[v+1]));
            data[v] = Float.floatToRawIntBits(next.getU(u));
            data[v+1] = Float.floatToRawIntBits(next.getV(w));
        }
        return new BakedQuad(data, quad.getTintIndex(), quad.getDirection(), next, quad.isShade(), quad.hasAmbientOcclusion());
    }

    private record Sample(int x, int y, int z, BlockState state) {}
    private static final class Surface {
        private final List<Sample> samples = new ArrayList<>();
        private boolean uniform = true;

        Surface(FormedMasterBlockEntity master, int[][] cells) {
            if (cells == null) return;
            for (int[] cell : cells) {
                if (cell == null || cell.length != 3) continue;
                int x = cell[0], z = cell[2];
                for (int i = 0; i < master.rotation(); i++) {
                    int old = x;
                    x = -z;
                    z = old;
                }
                var state = master.originalAt(new BlockPos(x, cell[1], z));
                if (state.getRenderShape() != RenderShape.MODEL) continue;
                if (!samples.isEmpty() && samples.getFirst().state != state) uniform = false;
                samples.add(new Sample(cell[0], cell[1], cell[2], state));
            }
        }

        @Nullable BlockState closest(BakedQuad quad, FormLook.Body body) {
            if (samples.isEmpty()) return null;
            if (uniform) return samples.getFirst().state;
            int[] vertices = quad.getVertices();
            double x = centre(vertices, 0, body.px(), body.scale());
            double y = centre(vertices, 1, body.py(), body.scale());
            double z = centre(vertices, 2, body.pz(), body.scale());
            double best = Double.POSITIVE_INFINITY;
            BlockState result = null;
            for (var p : samples) {
                double dx = x-p.x, dy = y-p.y, dz = z-p.z;
                double dist = dx*dx + dy*dy + dz*dz;
                if (dist < best) {
                    best = dist;
                    result = p.state;
                }
            }
            return result;
        }

        // Both sample and face positions are relative to the controller's centre.
        private static double centre(int[] vertices, int axis, float pivot, float scale) {
            double sum = 0;
            for (int i = IQuadTransformer.POSITION + axis; i < vertices.length; i += IQuadTransformer.STRIDE)
                sum += Float.intBitsToFloat(vertices[i]);
            return (sum * .25 - .5) * scale + pivot / 16.0 - .5;
        }
    }
}
