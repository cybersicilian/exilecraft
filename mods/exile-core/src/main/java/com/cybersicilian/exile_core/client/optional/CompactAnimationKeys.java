package com.cybersicilian.exile_core.client.optional;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.google.common.collect.ForwardingList;
import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.RandomAccess;
import javax.annotation.Nullable;
import net.jpountz.lz4.LZ4Factory;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Lossless storage for linear animation keys and cold meshes in bundled GeckoLib resources. */
public final class CompactAnimationKeys {
    private CompactAnimationKeys() {}

    @Nullable
    public static Resource bundled(ResourceManager manager, ResourceLocation id) {
        String namespace = id.getNamespace();
        // The pinned clients only read linear keys after baking. Audit easing argument
        // consumers before expanding this list. Preserve custom packs even in these namespaces.
        switch (namespace) {
            case "exile_frontier", "exile_core", "celestech", "superbwarfare", "neovitae", "ntgl",
                 "oritech", "irons_spellbooks", "mowziesmobs", "cgs", "terramity" -> {}
            default -> { return null; }
        }
        var origin = manager.getResource(id).orElse(null);
        return origin != null && origin.source() != null && ("mod/" + namespace).equals(origin.sourcePackId())
                ? origin : null;
    }

    // GeckoLib 4.9.5 Keyframe.equals compares hashes. Compare the duration bits and the loader's
    // canonical Constant objects directly so a collision can never change a pose or its timing.
    private static final Hash.Strategy<Keyframe<MathValue>> EXACT = new Hash.Strategy<>() {
        public int hashCode(Keyframe<MathValue> frame) {
            int hash = Double.hashCode(frame.length());
            hash = 31 * hash + System.identityHashCode(frame.startValue());
            return 31 * hash + System.identityHashCode(frame.endValue());
        }

        public boolean equals(Keyframe<MathValue> a, Keyframe<MathValue> b) {
            return a == b || a != null && b != null && a.startValue() == b.startValue()
                    && a.endValue() == b.endValue()
                    && Double.doubleToRawLongBits(a.length()) == Double.doubleToRawLongBits(b.length());
        }
    };

    public static void compact(BakedAnimations file) {
        // One local table per resource. Reloads and concurrent file loads cannot hold on to each other.
        var keys = new ObjectOpenCustomHashSet<>(EXACT);
        for (var animation : file.animations().values()) {
            for (var bone : animation.boneAnimations()) {
                share(bone.rotationKeyFrames(), keys);
                share(bone.positionKeyFrames(), keys);
                share(bone.scaleKeyFrames(), keys);
            }
        }
    }

    private static void share(KeyframeStack<Keyframe<MathValue>> stack, ObjectOpenCustomHashSet<Keyframe<MathValue>> keys) {
        share(stack.xKeyframes(), keys);
        share(stack.yKeyframes(), keys);
        share(stack.zKeyframes(), keys);
    }

    private static void share(List<Keyframe<MathValue>> axis, ObjectOpenCustomHashSet<Keyframe<MathValue>> keys) {
        if (!(axis instanceof ObjectArrayList<?> frames) || frames.isEmpty()) return;
        for (int i = 0; i < axis.size(); i++) {
            var frame = axis.get(i);
            if (frame.easingType() != EasingType.LINEAR || !frame.easingArgs().isEmpty()
                    || !(frame.startValue() instanceof Constant) || !(frame.endValue() instanceof Constant)) continue;
            var shared = keys.get(frame);
            if (shared == null) {
                // Do not share a mutable backing list between otherwise independent keyframes.
                shared = new Keyframe<>(frame.length(), frame.startValue(), frame.endValue(), EasingType.LINEAR, List.of());
                keys.add(shared);
            }
            axis.set(i, shared);
        }
        frames.trim();
    }

    /**
     * Cold storage for a single validated GeckoLib 4.9.5 mesh. No disk IO, resource manager,
     * second bake or shared cache. Keep the actual bones, including mod-added locator data.
     */
    public static final class PackedGeometry extends ForwardingList<GeoBone> implements RandomAccess {
        private static final Direction[] DIRECTIONS = Direction.values();
        // 10 doubles + mirror, six faces (direction, normal, four corner IDs and UVs),
        // and up to eight distinct mutable position vectors per cube.
        private static final int MAX_BYTES = 81 + 6 * (13 + 4 * 9) + 8 * 12;
        private static final int MAX_CUBES = 2048;
        private final Supplier<List<GeoBone>> roots;
        private final List<GeoBone> skeleton;

        private PackedGeometry(List<GeoBone> bones, List<List<GeoCube>> parts, int size, byte[] packed) {
            skeleton = bones;
            // Guava's non-serializable memoizer releases its supplier and compressed bytes
            // after first access. Concurrent readers see one complete, editable model.
            roots = Suppliers.memoize(() -> {
                var raw = LZ4Factory.safeInstance().safeDecompressor().decompress(packed, size);
                ByteBuffer in = ByteBuffer.wrap(raw);
                var corners = new Vector3f[8];
                for (var cubes : parts) {
                    int count = in.getInt();
                    for (int i = 0; i < count; i++) cubes.add(readCube(in, corners));
                }
                return bones;
            });
        }

        // Counting roots or checking for an empty model never needs faces or vertex buffers.
        // Use the actual mutable list so edits after materialization stay visible.
        @Override public int size() { return skeleton.size(); }
        @Override public boolean isEmpty() { return skeleton.isEmpty(); }
        @Override protected List<GeoBone> delegate() {
            return roots.get();
        }

        public static BakedGeoModel pack(BakedGeoModel model) {
            var parts = new ArrayList<List<GeoCube>>();
            int count = collect(model.topLevelBones(), parts);
            if (count < 16 || count > MAX_CUBES) return model;
            var data = ByteBuffer.allocate(count * MAX_BYTES + parts.size() * Integer.BYTES);
            var corners = new Vector3f[8];
            for (var cubes : parts) {
                data.putInt(cubes.size());
                for (var cube : cubes) if (!writeCube(data, cube, corners)) return model;
            }
            int size = data.position();
            byte[] packed = LZ4Factory.safeInstance().fastCompressor().compress(data.array(), 0, size);
            var roots = new PackedGeometry(model.topLevelBones(), parts, size, packed);
            var result = new BakedGeoModel(roots, model.properties());
            // Only release validated lists after all encoding succeeds, before cache publication.
            for (var cubes : parts) cubes.clear();
            return result;
        }

        private static int collect(List<GeoBone> bones, List<List<GeoCube>> parts) {
            int count = 0;
            for (var bone : bones) {
                var cubes = bone.getCubes();
                if (!cubes.isEmpty()) {
                    if (cubes.getClass() != ObjectArrayList.class || cubes.size() > MAX_CUBES) return MAX_CUBES + 1;
                    parts.add(cubes);
                    count += cubes.size();
                }
                count += collect(bone.getChildBones(), parts);
                if (count > MAX_CUBES) break;
            }
            return count;
        }

        private static boolean writeCube(ByteBuffer out, GeoCube cube, Vector3f[] corners) {
            if (cube.quads().length != 6) return false;
            put(out, cube.pivot());
            put(out, cube.rotation());
            put(out, cube.size());
            out.putDouble(cube.inflate()).put((byte) (cube.mirror() ? 1 : 0));
            int used = 0;
            for (var face : cube.quads()) {
                if (face == null) {
                    out.put((byte) -1);
                    continue;
                }
                if (face.vertices().length != 4) return false;
                out.put((byte) face.direction().ordinal());
                put(out, face.normal());
                for (var vertex : face.vertices()) {
                    // Preserve aliases from GeoVertex.withUVs. Coincident corners can be distinct.
                    int slot = 0;
                    while (slot < used && corners[slot] != vertex.position()) slot++;
                    if (slot == corners.length) return false;
                    out.put((byte) slot);
                    if (slot == used) {
                        corners[used++] = vertex.position();
                        put(out, vertex.position());
                    }
                    out.putFloat(vertex.texU()).putFloat(vertex.texV());
                }
            }
            return true;
        }

        private static GeoCube readCube(ByteBuffer in, Vector3f[] corners) {
            Vec3 pivot = vector(in), rotation = vector(in), size = vector(in);
            double inflate = in.getDouble();
            boolean mirror = in.get() != 0;
            var faces = new GeoQuad[6];
            int used = 0;
            for (int i = 0; i < faces.length; i++) {
                int direction = in.get();
                if (direction < 0) continue;
                var normal = position(in);
                var vertices = new GeoVertex[4];
                for (int j = 0; j < vertices.length; j++) {
                    int slot = in.get();
                    if (slot == used) corners[used++] = position(in);
                    vertices[j] = new GeoVertex(corners[slot], in.getFloat(), in.getFloat());
                }
                faces[i] = new GeoQuad(vertices, normal, DIRECTIONS[direction]);
            }
            return new GeoCube(faces, pivot, rotation, size, inflate, mirror);
        }

        private static void put(ByteBuffer out, Vec3 v) {
            out.putDouble(v.x).putDouble(v.y).putDouble(v.z);
        }

        private static void put(ByteBuffer out, Vector3f v) {
            out.putFloat(v.x).putFloat(v.y).putFloat(v.z);
        }

        private static Vec3 vector(ByteBuffer in) {
            return new Vec3(in.getDouble(), in.getDouble(), in.getDouble());
        }

        private static Vector3f position(ByteBuffer in) {
            return new Vector3f(in.getFloat(), in.getFloat(), in.getFloat());
        }
    }
}
