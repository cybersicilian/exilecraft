package com.cybersicilian.exile_core.look.client;

import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.look.client.WornMesh.Bone;
import com.cybersicilian.exile_core.look.client.WornMesh.Cube;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.joml.Vector3f;

/**
 * Reads every {@code assets/<ns>/exile_shapes/*.json}: boxes worn on the player model, by shape
 * ({@code "<path>": {"wide": [boxes], "slim": [boxes, when its arms differ]}}, a box's {@code sway} and {@code stride} as
 * {@link Cube}'s; written by tools/skins/build.py), and
 * keeps the meshes built from them. F3+T reloads it.
 */
public final class Shapes extends SimplePreparableReloadListener<Map<ResourceLocation, Shapes.Shape>> {
    public static final Shapes INSTANCE = new Shapes();
    private static volatile Map<ResourceLocation, Shape> shapes = Map.of();
    private static final Map<MeshKey, WornMesh> MESHES = new HashMap<>();

    /** A shape's boxes on the wide-armed body, and on the slim. */
    public record Shape(List<Cube> wide, List<Cube> slim) {
        List<Cube> on(boolean slimArms) { return slimArms ? slim : wide; }
    }

    private record MeshKey(ResourceLocation shape, WornMesh.Fit fit, boolean slim, List<String> around, Layers look) {}

    private Shapes() {}

    /** A shape's boxes as a mesh; empty when no table has it. */
    public static Optional<WornMesh> mesh(String shape, boolean slim) { return mesh(shape, slim, List.of()); }

    /** The same, cut round the boxes of the shapes {@code around} it (firmer parts worn with it: LookKit.around). */
    public static Optional<WornMesh> mesh(String shape, boolean slim, List<String> around) {
        ResourceLocation id = LookBaker.id(shape);
        Shape s = shapes.get(id);
        return s == null ? Optional.empty() : Optional.of(MESHES.computeIfAbsent(new MeshKey(id, null, slim, around, null),
                k -> WornMesh.cubes(s.on(slim), cubes(around, slim))));
    }

    /** Every box of these shapes. */
    private static List<WornMesh.Cube> cubes(List<String> of, boolean slim) {
        return of.stream().map(a -> shapes.get(LookBaker.id(a))).filter(Objects::nonNull).flatMap(a -> a.on(slim).stream()).toList();
    }

    /** A garment as a mesh: its boxes, and the shell and overlay its texture paints; empty when it can't be read. */
    public static Optional<WornMesh> garment(String shape, WornMesh.Fit fit, Layers look, boolean slim) {
        return garment(shape, fit, look, slim, List.of());
    }

    /** The same, its boxes cut round the shapes {@code around} it (the wearer's firmer parts: LookKit.around). */
    public static Optional<WornMesh> garment(String shape, WornMesh.Fit fit, Layers look, boolean slim, List<String> around) {
        ResourceLocation id = LookBaker.id(shape);
        MeshKey key = new MeshKey(id, fit, slim, around, look);
        WornMesh known = MESHES.get(key);
        if (known != null) return Optional.of(known);
        Optional<NativeImage> image = LookBaker.image(look, null);
        Shape s = shapes.get(id);
        return image.map(i -> {
            WornMesh made = WornMesh.garment(fit, i, slim, s == null ? List.of() : s.on(slim), cubes(around, slim));
            MESHES.put(key, made);
            return made;
        });
    }

    @Override
    protected Map<ResourceLocation, Shape> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, Shape> out = new HashMap<>();
        for (var file : manager.listResources("exile_shapes", rl -> rl.getPath().endsWith(".json")).entrySet()) {
            try (Reader reader = file.getValue().openAsReader()) {
                JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(e -> {
                    JsonObject o = e.getValue().getAsJsonObject();
                    List<Cube> wide = cubes(o.getAsJsonArray("wide"));
                    out.put(file.getKey().withPath(e.getKey()), new Shape(wide, o.has("slim") ? cubes(o.getAsJsonArray("slim")) : wide));
                });
            } catch (Exception e) {
                ExileCore.LOGGER.error("Shapes {} are invalid: {}", file.getKey(), e.toString());
            }
        }
        return out;
    }

    @Override
    protected void apply(Map<ResourceLocation, Shape> loaded, ResourceManager manager, ProfilerFiller profiler) {
        shapes = Map.copyOf(loaded);
        MESHES.clear();
    }

    private static List<Cube> cubes(JsonArray in) {
        List<Cube> out = new ArrayList<>();
        for (JsonElement el : in) {
            JsonObject o = el.getAsJsonObject();
            Vector3f size = vec(o, "size");
            JsonArray uv = o.getAsJsonArray("uv");
            out.add(new Cube(Bone.valueOf(o.get("bone").getAsString().toUpperCase(Locale.ROOT)), vec(o, "at"), (int) size.x,
                    (int) size.y, (int) size.z, uv.get(0).getAsInt(), uv.get(1).getAsInt(), vec(o, "grow"), vec(o, "pivot"),
                    vec(o, "turn"), o.has("sway") ? o.get("sway").getAsFloat() : 0,
                    o.has("stride") ? o.get("stride").getAsFloat() : WornMesh.STILL));
        }
        return out;
    }

    private static Vector3f vec(JsonObject o, String key) {
        if (!o.has(key)) return new Vector3f();
        JsonArray a = o.getAsJsonArray(key);
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }
}
