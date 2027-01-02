package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormLook;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.MachineFrame;
import com.cybersicilian.exile_core.multiblock.form.client.BlockFaceGrid.Vertex;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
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
    private record Entry(BakedModel source, long revision, long housing, FormLook.Body space,
                         BakedModel painted, BakedModel result) {}
    // Values never reference the master or its level. Drop atlas references at renderer reload.
    private static final Map<FormedMasterBlockEntity, Entry> CACHE = new WeakHashMap<>();
    private static Map<String, Map<String, int[][]>> bindings;
    private static Map<String, Map<String, int[][]>> frameSurfaces;
    private static final FormLook.Body UNIT = new FormLook.Body(1, 8, 8, 8);
    private final List<BakedQuad> faces;

    static void reset() {
        CACHE.clear();
        bindings = null;
        frameSurfaces = null;
        ProcessDisplay.reset();
    }

    private static Map<String, Map<String, int[][]>> read(String path) {
        var file = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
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
        boolean same = last != null && last.source == source && last.revision == master.materialRevision()
                && last.space.equals(space);
        if (same && last.housing == master.housingRevision()) return last.result;
        // Static material projection can be expensive on a large machine. Moving a fitting
        // only changes the second pass. Never project an already cut housing again.
        BakedModel painted = same ? last.painted : source;
        if (!same) {
            if (bindings == null) bindings = read("formed_materials.json");
            if (frameSurfaces == null) frameSurfaces = read("formed_frame_surfaces.json");
            var slots = bindings.getOrDefault(master.model(), Map.of());
            if (!slots.isEmpty() || (!master.frameOffsets().isEmpty() && frameSurfaces.containsKey(master.model()))) {
                var skin = new FrameMaterials(source, master, space, slots, null);
                if (!skin.faces.isEmpty()) painted = skin;
            }
        }
        var openings = FaceOpenings.of(master);
        BakedModel result = openings.empty() ? painted
                : new FrameMaterials(painted, master, space, Map.of(), openings);
        CACHE.put(master, new Entry(source, master.materialRevision(), master.housingRevision(), space, painted, result));
        return result;
    }

    private FrameMaterials(BakedModel source, FormedMasterBlockEntity master, FormLook.Body space,
                           Map<String, int[][]> slots, @Nullable FaceOpenings openings) {
        super(source);
        var surfaces = new HashMap<String, Surface>();
        slots.forEach((name, cells) -> surfaces.put(name, new Surface(master, cells, false)));
        // The client may not have the server's patterns. The resource carries the
        // original drawing order, excluding foundations and free-standing posts.
        // Never let a trim entry override existing stock, or repaint an opening.
        if (openings == null && !master.frameOffsets().isEmpty())
            frameSurfaces.getOrDefault(master.model(), Map.of()).forEach((name, cells) ->
                    surfaces.computeIfAbsent(name, key -> new Surface(master, cells, true)));
        var sprites = new IdentityHashMap<BlockState, EnumMap<Direction, Tile>>();
        var quads = source.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null);
        var output = new ArrayList<BakedQuad>(quads.size());
        var route=ProcessRoutes.get(master.model());
        var prop=route==null || openings!=null?null:route.prop();
        for (var quad : quads) {
            String path = quad.getSprite().contents().name().getPath();
            String name = path.substring(path.lastIndexOf('/') + 1);
            if (name.startsWith("stock_") && name.length() > 7 && name.charAt(7) == '_')
                name = String.valueOf(Character.toUpperCase(name.charAt(6)));
            if (prop!=null && prop.material().equals(name)) {
                boolean enclosed=true;
                for (int i=0;i<4;i++) if (!prop.includes(read(quad.getVertices(),i,space))) {
                    enclosed=false;
                    break;
                }
                if (enclosed) continue;
            }
            var surface = surfaces.get(name);
            boolean painted=surface!=null && surface.first!=null;
            if (!painted && openings == null) {
                output.add(quad);
                continue;
            }
            int turns = master.rotation();
            Direction normal = quad.getDirection();
            if (normal.getAxis().isHorizontal())
                for (int i = 0; i < turns; i++) normal = normal.getClockWise();
            final Direction face = normal;
            var points = new ArrayList<Vertex>(4);
            for (int i = 0; i < 4; i++) points.add(read(quad.getVertices(), i, space).turn(turns));
            if (openings != null && !openings.touches(points)) {
                output.add(quad);
                continue;
            }
            BlockFaceGrid.cut(points, face.getStepX(), face.getStepY(), face.getStepZ(), (x,y,z,a,b,c,d) -> {
                var cell = new BlockPos(x, y, z);
                if (openings != null) {
                    openings.fit(cell, a, b, c, d, (i,j,k,v0,v1,v2,v3) ->
                            output.add(piece(quad, face, space, turns, cell, null, v0, v1, v2, v3)));
                    return;
                }
                Tile tile=null;
                if (painted) {
                    var state = surface.at(cell);
                    var byFace = sprites.computeIfAbsent(state, s -> new EnumMap<>(Direction.class));
                    tile = byFace.computeIfAbsent(face, side -> Tile.from(state, side));
                }
                output.add(piece(quad, face, space, turns, cell, tile, a, b, c, d));
            });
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

    private static Vertex read(int[] data, int i, FormLook.Body b) {
        int base = i * IQuadTransformer.STRIDE;
        int pos = base + IQuadTransformer.POSITION;
        return new Vertex(coord(data[pos], b.px(), b.scale()), coord(data[pos+1], b.py(), b.scale()),
                coord(data[pos+2], b.pz(), b.scale()), Float.intBitsToFloat(data[base + IQuadTransformer.UV0]),
                Float.intBitsToFloat(data[base + IQuadTransformer.UV0 + 1]));
    }

    private static double coord(int bits, float pivot, float scale) {
        return BlockFaceGrid.snap((Float.intBitsToFloat(bits) - .5) * scale + pivot / 16.0);
    }

    private static int model(double x, float pivot, float scale) {
        return Float.floatToRawIntBits((float)((x - pivot / 16.0) / scale + .5));
    }

    /** Use the source face's UV orientation, including horizontal logs. For partial models
     * with no full face, use the ordinary block projection on the particle/face sprite. */
    private record Tile(TextureAtlasSprite sprite, Vertex origin, Vertex right, Vertex bottom) {
        static Tile from(BlockState state, Direction side) {
            var mc = Minecraft.getInstance();
            var model = mc.getBlockRenderer().getBlockModel(state);
            if (model == mc.getModelManager().getMissingModel()) return null;
            var quads = model.getQuads(state, side, RandomSource.create(42), ModelData.EMPTY, null);
            var sprite = quads.isEmpty() ? model.getParticleIcon(ModelData.EMPTY) : quads.getFirst().getSprite();
            if (sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) return null;
            if (!quads.isEmpty()) {
                Vertex origin = null, right = null, bottom = null;
                for (int i = 0; i < 4; i++) {
                    Vertex p = read(quads.getFirst().getVertices(), i, UNIT);
                    double a = horizontal(side, p.x(), p.z()), b = vertical(side, p.y(), p.z());
                    if (a == 0 && b == 0) origin = p;
                    if (a == 1 && b == 0) right = p;
                    if (a == 0 && b == 1) bottom = p;
                }
                if (origin != null && right != null && bottom != null)
                    return new Tile(sprite, origin, right, bottom);
            }
            return new Tile(sprite, null, null, null);
        }

        private static double horizontal(Direction face, double x, double z) {
            return switch (face) {
                case WEST -> z;
                case EAST -> 1-z;
                case NORTH -> 1-x;
                default -> x;
            };
        }

        private static double vertical(Direction face, double y, double z) {
            return switch (face) {
                case UP -> z;
                case DOWN -> 1-z;
                default -> 1-y;
            };
        }

        void write(int[] data, int uv, Direction face, Vertex p, BlockPos cell) {
            double z = p.z() - cell.getZ();
            float a = (float) Math.clamp(horizontal(face, p.x() - cell.getX(), z), 0, 1);
            float b = (float) Math.clamp(vertical(face, p.y() - cell.getY(), z), 0, 1);
            float u = origin == null ? sprite.getU(a)
                    : origin.u() + (right.u()-origin.u())*a + (bottom.u()-origin.u())*b;
            float v = origin == null ? sprite.getV(b)
                    : origin.v() + (right.v()-origin.v())*a + (bottom.v()-origin.v())*b;
            data[uv] = Float.floatToRawIntBits(u);
            data[uv+1] = Float.floatToRawIntBits(v);
        }
    }

    private static BakedQuad piece(BakedQuad quad, Direction face, FormLook.Body space, int turns,
                                    BlockPos cell, @Nullable Tile tile, Vertex... corners) {
        int[] data = quad.getVertices().clone();
        int base = 0;
        for (Vertex corner : corners) {
            Vertex p = corner.turn(-turns);
            int pos = base + IQuadTransformer.POSITION;
            data[pos] = model(p.x(), space.px(), space.scale());
            data[pos+1] = model(p.y(), space.py(), space.scale());
            data[pos+2] = model(p.z(), space.pz(), space.scale());
            int uv = base + IQuadTransformer.UV0;
            if (tile != null) tile.write(data, uv, face, corner, cell);
            else {
                data[uv] = Float.floatToRawIntBits(p.u());
                data[uv+1] = Float.floatToRawIntBits(p.v());
            }
            base += IQuadTransformer.STRIDE;
        }
        return new BakedQuad(data, quad.getTintIndex(), quad.getDirection(),
                tile == null ? quad.getSprite() : tile.sprite(), quad.isShade(), quad.hasAmbientOcclusion());
    }

    private static final class Surface {
        private final Map<BlockPos, BlockState> sources = new LinkedHashMap<>();
        private final Map<BlockPos, BlockState> projected = new HashMap<>();
        private boolean uniform = true;
        private BlockState first;

        Surface(FormedMasterBlockEntity master, int[][] cells, boolean framesOnly) {
            if (cells == null) return;
            for (int[] cell : cells) {
                if (cell == null || cell.length != 3) continue;
                int x = cell[0], z = cell[2];
                for (int i = 0; i < master.rotation(); i++) {
                    int old = x;
                    x = -z;
                    z = old;
                }
                var pos = new BlockPos(x, cell[1], z);
                var state = master.originalAt(pos);
                if (framesOnly && !(state.getBlock() instanceof MachineFrame)) continue;
                if (state.getRenderShape() != RenderShape.MODEL) continue;
                if (first == null) first = state;
                if (first != state) uniform = false;
                sources.put(pos, state);
            }
        }

        BlockState at(BlockPos pos) {
            if (uniform) return first;
            BlockState exact = sources.get(pos);
            if (exact != null) return exact;
            // A sculpted overhang can lie outside the pattern. Resolve only such cells
            // by distance, once per cell, independent of the number of model fragments.
            return projected.computeIfAbsent(pos, key -> {
                double best = Double.POSITIVE_INFINITY;
                BlockState result = first;
                for (var entry : sources.entrySet()) {
                    double d = key.distSqr(entry.getKey());
                    if (d < best) {
                        best = d;
                        result = entry.getValue();
                    }
                }
                return result;
            });
        }
    }
}
