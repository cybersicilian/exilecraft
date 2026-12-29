package com.cybersicilian.exile_core.client.optional;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.google.common.collect.ForwardingList;
import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.RandomAccess;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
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

/** Lossless storage for constant animation keys and model meshes in bundled GeckoLib resources. */
public final class CompactAnimationKeys {
    private CompactAnimationKeys() {}

    @Nullable
    public static Resource bundled(ResourceManager manager, ResourceLocation id) {
        String namespace = id.getNamespace();
        // The pinned clients only read baked easing arguments. Audit easing argument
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
            hash = 31 * hash + System.identityHashCode(frame.endValue());
            hash = 31 * hash + System.identityHashCode(frame.easingType());
            var args = frame.easingArgs();
            for (int i = 0; i < args.size(); i++) hash = 31 * hash + System.identityHashCode(args.get(i));
            return hash;
        }

        public boolean equals(Keyframe<MathValue> a, Keyframe<MathValue> b) {
            return a == b || a != null && b != null && a.startValue() == b.startValue()
                    && a.endValue() == b.endValue() && a.easingType() == b.easingType()
                    && sameArgs(a.easingArgs(), b.easingArgs())
                    && Double.doubleToRawLongBits(a.length()) == Double.doubleToRawLongBits(b.length());
        }

        private boolean sameArgs(List<MathValue> a, List<MathValue> b) {
            if (a.size() != b.size()) return false;
            for (int i = 0; i < a.size(); i++) if (a.get(i) != b.get(i)) return false;
            return true;
        }
    };

    // Only the built-in curves with the shapes emitted by the pinned loader. Never
    // evaluate an expression or share an extension's potentially stateful easing.
    static boolean supported(Keyframe<MathValue> frame) {
        var type = frame.easingType();
        var args = frame.easingArgs();
        if (type == EasingType.CATMULLROM)
            return args.size() == 2 && args.get(0) instanceof Constant && args.get(1) instanceof Constant;
        return args.isEmpty() && (type == EasingType.LINEAR
                || type != null && type != EasingType.STEP && type.getClass().getNestHost() == EasingType.class);
    }

    public static void compact(BakedAnimations file) {
        compact(file, null);
    }

    static void compact(BakedAnimations file, @Nullable ReferenceOpenHashSet<Keyframe<MathValue>> repeated) {
        // One local table per resource. Reloads and concurrent file loads cannot hold on to each other.
        var keys = new ObjectOpenCustomHashSet<>(EXACT);
        for (var animation : file.animations().values()) {
            for (var bone : animation.boneAnimations()) {
                share(bone.rotationKeyFrames(), keys, repeated);
                share(bone.positionKeyFrames(), keys, repeated);
                share(bone.scaleKeyFrames(), keys, repeated);
            }
        }
    }

    private static void share(KeyframeStack<Keyframe<MathValue>> stack, ObjectOpenCustomHashSet<Keyframe<MathValue>> keys,
                              @Nullable ReferenceOpenHashSet<Keyframe<MathValue>> repeated) {
        share(stack.xKeyframes(), keys, repeated);
        share(stack.yKeyframes(), keys, repeated);
        share(stack.zKeyframes(), keys, repeated);
    }

    private static void share(List<Keyframe<MathValue>> axis, ObjectOpenCustomHashSet<Keyframe<MathValue>> keys,
                              @Nullable ReferenceOpenHashSet<Keyframe<MathValue>> repeated) {
        if (!(axis instanceof ObjectArrayList<?> frames) || frames.isEmpty()) return;
        for (int i = 0; i < axis.size(); i++) {
            var frame = axis.get(i);
            if (!(frame.startValue() instanceof Constant) || !(frame.endValue() instanceof Constant)
                    || !supported(frame)) continue;
            var shared = keys.get(frame);
            if (shared == null) {
                // Do not share a mutable backing list between otherwise independent keyframes.
                shared = new Keyframe<>(frame.length(), frame.startValue(), frame.endValue(),
                        frame.easingType(), frame.easingArgs().isEmpty() ? List.of() : List.copyOf(frame.easingArgs()));
                keys.add(shared);
            } else if (repeated != null) {
                repeated.add(shared);
            }
            axis.set(i, shared);
        }
        frames.trim();
    }

    // Superb Warfare 0.8.9.2 ItemModelHelper. This is a storage hint only.
    // The mod still selects the visible variant, including numbered defaults.
    public static boolean attachmentBranch(String name) {
        return name != null && !name.isEmpty() && Character.isDigit(name.charAt(name.length() - 1))
                && (name.startsWith("Scope") || name.startsWith("Magazine") || name.startsWith("Barrel")
                || name.startsWith("Stock") || name.startsWith("Grip") || name.startsWith("AmmoType"));
    }

    /**
     * Cold storage for a single validated GeckoLib 4.9.5 mesh. No disk IO, resource manager,
     * second bake or shared cache. Keep the actual bones, including mod-added locator data.
     */
    public static final class PackedGeometry extends ForwardingList<GeoBone> implements RandomAccess {
        private static final Direction[] DIRECTIONS = Direction.values();
        // Worst case with all components explicit. No compressed form needs extra flag bytes.
        // 10 doubles + mirror + three short vector IDs, six faces (direction, normal, four corner IDs and UVs),
        // and up to eight distinct mutable position vectors per cube.
        private static final int MAX_BYTES = 87 + 6 * (13 + 4 * 9) + 8 * 12;
        private static final int MAX_CUBES = 2048;
        // Only temporary codec bytes. Packed data and reconstructed objects
        // are separately owned. Concurrent bakes and reads never share an array.
        private static final AtomicReference<WeakReference<byte[]>> SCRATCH = new AtomicReference<>();
        private final Supplier<Boolean> expandOnTraversal;
        private final List<GeoBone> skeleton;

        private static byte[] take(int size) {
            var ref = SCRATCH.getAndSet(null);
            var bytes = ref == null ? null : ref.get();
            return bytes != null && bytes.length >= size ? bytes : new byte[size];
        }

        private static void release(byte[] bytes) {
            SCRATCH.compareAndSet(null, new WeakReference<>(bytes));
        }

        private PackedGeometry(List<GeoBone> bones, @Nullable Supplier<Boolean> expandOnTraversal) {
            skeleton = bones;
            this.expandOnTraversal = expandOnTraversal;
        }

        // Capture just this section's lists and bytes, never owners or sibling sections.
        private static Supplier<Boolean> expansion(List<List<GeoCube>> parts, int size, int vectorCount, byte[] packed) {
            // Guava's non-serializable memoizer releases its supplier and compressed bytes
            // after first access. Concurrent readers see one complete, editable section.
            return Suppliers.memoize(() -> {
                byte[] raw = take(size);
                try {
                    var codec = LZ4Factory.safeInstance().safeDecompressor();
                    if (codec.decompress(packed, 0, packed.length, raw, 0, size) != size)
                        throw new IllegalStateException("Truncated GeckoLib mesh");
                    var in = ByteBuffer.wrap(raw, 0, size);
                    var corners = new Corners();
                    // Mutable normals and corners stay private.
                    var vectors = new Vec3[vectorCount];
                    for (var cubes : parts) {
                        int count = in.getInt();
                        for (int i = 0; i < count; i++) cubes.add(readCube(in, corners, vectors));
                    }
                } finally {
                    release(raw);
                }
                return Boolean.TRUE;
            });
        }

        // Counting roots or checking for an empty model never needs faces or vertex buffers.
        // Use the actual mutable list so edits after materialization stay visible.
        @Override public int size() { return skeleton.size(); }
        @Override public boolean isEmpty() { return skeleton.isEmpty(); }
        @Override protected List<GeoBone> delegate() {
            if (expandOnTraversal != null) expandOnTraversal.get();
            return skeleton;
        }

        public static BakedGeoModel pack(BakedGeoModel model) {
            return pack(model, null);
        }

        private static final class Section {
            final List<List<GeoCube>> parts = new ArrayList<>();
            final List<DeferredBone> owners = new ArrayList<>();
            int count;
            Supplier<Boolean> expand;
        }

        public static BakedGeoModel pack(BakedGeoModel model, @Nullable Predicate<String> separate) {
            var sections = new ArrayList<Section>();
            var base = new Section();
            sections.add(base);
            int count = collect(model.topLevelBones(), base, sections, separate);
            if (count < 16 || count > MAX_CUBES) return model;
            if (sections.size() > MAX_SECTIONS) return pack(model);
            sections.removeIf(section -> section.parts.isEmpty());
            // A custom bone may bypass getCubes. Keep the single traversal trigger in that case.
            boolean traversal = false;
            for (var section : sections)
                if (section.owners.size() != section.parts.size()) traversal = true;
            if (traversal && sections.size() > 1) return pack(model);

            // Validate every section before installing even one trigger or emptying any list.
            for (var section : sections) {
                section.expand = encode(section);
                if (section.expand == null) return model;
            }
            var roots = new PackedGeometry(model.topLevelBones(), traversal ? sections.getFirst().expand : null);
            var result = new BakedGeoModel(roots, model.properties());
            for (var section : sections) {
                if (!traversal) {
                    for (var owner : section.owners) owner.exile$deferCubes(section.expand);
                }
                for (var cubes : section.parts) {
                    ((ObjectArrayList<?>) cubes).trim();
                    cubes.clear();
                }
            }
            compactBones(model.topLevelBones());
            return result;
        }

        @Nullable
        private static Supplier<Boolean> encode(Section section) {
            var parts = section.parts;
            int capacity = section.count * MAX_BYTES + parts.size() * Integer.BYTES;
            byte[] raw = take(capacity);
            byte[] packed;
            int size, vectorCount;
            try {
                var data = ByteBuffer.wrap(raw, 0, capacity);
                var corners = new Vector3f[8];
                // Index immutable values at bake time. First draw only reads a small dense array.
                var vectors = new Object2IntOpenHashMap<Vec3>();
                vectors.defaultReturnValue(-1);
                for (var cubes : parts) {
                    data.putInt(cubes.size());
                    for (var cube : cubes) if (!writeCube(data, cube, corners, vectors)) return null;
                }
                size = data.position();
                vectorCount = vectors.size();
                packed = LZ4Factory.safeInstance().fastCompressor().compress(raw, 0, size);
            } finally {
                release(raw);
            }
            return expansion(parts, size, vectorCount, packed);
        }

        public interface DeferredBone {
            void exile$deferMatrices();
            void exile$deferCubes(java.util.function.Supplier<?> expand);
        }

        private static void compactBones(List<GeoBone> bones) {
            if (bones instanceof ObjectArrayList<?> list) list.trim();
            for (var bone : bones) {
                if (bone.getClass() == GeoBone.class && !bone.isTrackingMatrices() && bone instanceof DeferredBone target)
                    target.exile$deferMatrices();
                compactBones(bone.getChildBones());
            }
        }

        private static final int MAX_SECTIONS = 64;

        private static int collect(List<GeoBone> bones, Section parent, List<Section> sections,
                @Nullable Predicate<String> separate) {
            int count = 0;
            for (var bone : bones) {
                var section = parent;
                if (separate != null && sections.size() <= MAX_SECTIONS && separate.test(bone.getName())) {
                    section = new Section();
                    sections.add(section);
                }
                var cubes = bone.getCubes();
                if (!cubes.isEmpty()) {
                    if (cubes.getClass() != ObjectArrayList.class || cubes.size() > MAX_CUBES) return MAX_CUBES + 1;
                    section.parts.add(cubes);
                    if (bone.getClass() == GeoBone.class && bone instanceof DeferredBone owner) section.owners.add(owner);
                    section.count += cubes.size();
                    count += cubes.size();
                }
                count += collect(bone.getChildBones(), section, sections, separate);
                if (count > MAX_CUBES) break;
            }
            return count;
        }

        private static boolean writeCube(ByteBuffer out, GeoCube cube, Vector3f[] corners,
                Object2IntOpenHashMap<Vec3> vectors) {
            if (cube.quads().length != 6) return false;
            if (!put(out, cube.pivot(), vectors) || !put(out, cube.rotation(), vectors)
                    || !put(out, cube.size(), vectors)) return false;
            out.putDouble(cube.inflate()).put((byte) (cube.mirror() ? 1 : 0));
            int used = 0;
            for (var face : cube.quads()) {
                if (face == null) {
                    out.put((byte) -1);
                    continue;
                }
                var vertices = face.vertices();
                if (vertices.length != 4) return false;
                int type = layout(face);
                out.put((byte) (type | face.direction().ordinal()));
                if (type == 0) put(out, face.normal());
                else {
                    uv(out, vertices[0], type);
                    uv(out, vertices[2], type);
                }
                for (var vertex : vertices) {
                    // Preserve aliases from GeoVertex.withUVs. Coincident corners can be distinct.
                    int slot = 0;
                    while (slot < used && corners[slot] != vertex.position()) slot++;
                    if (slot == corners.length) return false;
                    if (slot < used) out.put((byte) slot);
                    else {
                        putCorner(out, vertex.position(), corners, used);
                        corners[used++] = vertex.position();
                    }
                    if (type == 0) out.putFloat(vertex.texU()).putFloat(vertex.texV());
                }
            }
            return true;
        }

        // 0..7 refer to a previously seen mutable corner. A new corner has a
        // marker and two bits per axis. Copy only equal component bits, never
        // the vector object, from the first or most recent distinct corner.
        private static final int NEW_CORNER = 64;

        private static int source(float value, float first, float last) {
            return same(value, first) ? 1 : same(value, last) ? 2 : 0;
        }

        private static void putCorner(ByteBuffer out, Vector3f v, Vector3f[] corners, int n) {
            if (n == 0) {
                out.put((byte) NEW_CORNER);
                put(out, v);
                return;
            }
            var a = corners[0];
            var b = corners[n - 1];
            int x = source(v.x, a.x, b.x), y = source(v.y, a.y, b.y), z = source(v.z, a.z, b.z);
            out.put((byte) (NEW_CORNER | x | y << 2 | z << 4));
            if (x == 0) out.putFloat(v.x);
            if (y == 0) out.putFloat(v.y);
            if (z == 0) out.putFloat(v.z);
        }

        private static final class Corners {
            final Vector3f[] values = new Vector3f[8];
            int count;

            Vector3f read(ByteBuffer in) {
                int code = in.get();
                if (code < NEW_CORNER) return values[code];
                if (code == NEW_CORNER) return values[count++] = position(in);
                var a = values[0];
                var b = values[count - 1];
                return values[count++] = new Vector3f(component(in, code, a.x, b.x),
                        component(in, code >> 2, a.y, b.y), component(in, code >> 4, a.z, b.z));
            }

            private static float component(ByteBuffer in, int code, float a, float b) {
                return switch (code & 3) {
                    case 1 -> a;
                    case 2 -> b;
                    default -> in.getFloat();
                };
            }
        }

        // Negative marks a missing face. Bits 0..2 hold the direction. With
        // RECT, UVs precede the corners and SWAP selects the other winding.
        private static final int RECT = 8, SWAP = 16, MIRROR = 32, HALF = 64;

        private static boolean same(float a, float b) {
            return Float.floatToRawIntBits(a) == Float.floatToRawIntBits(b);
        }

        // Check the actual axis normal and opposite UV corners, including
        // negative zero. Keep the full record for any other layout.
        private static int layout(GeoQuad face) {
            var d = face.direction();
            var n = face.normal();
            if (!same(n.y, d.getStepY()) || !same(n.z, d.getStepZ())) return 0;
            int flags = RECT;
            if (!same(n.x, d.getStepX())) {
                if (!same(n.x, -(float) d.getStepX())) return 0;
                flags |= MIRROR;
            }
            var v = face.vertices();
            var a = v[0];
            var c = v[2];
            if (!matches(v[1], a, c) || !matches(v[3], c, a)) {
                if (!matches(v[3], a, c) || !matches(v[1], c, a)) return 0;
                flags |= SWAP;
            }
            if (fits(a.texU()) && fits(a.texV()) && fits(c.texU()) && fits(c.texV())) flags |= HALF;
            return flags;
        }

        private static boolean matches(GeoVertex point, GeoVertex u, GeoVertex v) {
            return same(point.texU(), u.texU()) && same(point.texV(), v.texV());
        }

        private static boolean fits(float f) {
            return Float.isFinite(f) && same(f, Float.float16ToFloat(Float.floatToFloat16(f)));
        }

        private static void uv(ByteBuffer out, GeoVertex v, int type) {
            if ((type & HALF) != 0) {
                out.putShort(Float.floatToFloat16(v.texU())).putShort(Float.floatToFloat16(v.texV()));
            } else {
                out.putFloat(v.texU()).putFloat(v.texV());
            }
        }

        private static float uv(ByteBuffer in, int type) {
            return (type & HALF) != 0 ? Float.float16ToFloat(in.getShort()) : in.getFloat();
        }

        private static GeoCube readCube(ByteBuffer in, Corners corners, Vec3[] vectors) {
            Vec3 pivot = vector(in, vectors), rotation = vector(in, vectors), size = vector(in, vectors);
            double inflate = in.getDouble();
            boolean mirror = in.get() != 0;
            var faces = new GeoQuad[6];
            corners.count = 0;
            for (int i = 0; i < faces.length; i++) {
                int type = in.get();
                if (type < 0) continue;
                var direction = DIRECTIONS[type & 7];
                var vertices = new GeoVertex[4];
                Vector3f normal;
                if ((type & RECT) == 0) {
                    normal = position(in);
                    for (int j = 0; j < 4; j++)
                        vertices[j] = new GeoVertex(corners.read(in), in.getFloat(), in.getFloat());
                } else {
                    float x = direction.getStepX();
                    normal = new Vector3f((type & MIRROR) == 0 ? x : -x, direction.getStepY(), direction.getStepZ());
                    float u = uv(in, type), v = uv(in, type), s = uv(in, type), t = uv(in, type);
                    boolean swap = (type & SWAP) != 0;
                    vertices[0] = new GeoVertex(corners.read(in), u, v);
                    vertices[1] = new GeoVertex(corners.read(in), swap ? s : u, swap ? v : t);
                    vertices[2] = new GeoVertex(corners.read(in), s, t);
                    vertices[3] = new GeoVertex(corners.read(in), swap ? u : s, swap ? t : v);
                }
                faces[i] = new GeoQuad(vertices, normal, direction);
            }
            return new GeoCube(faces, pivot, rotation, size, inflate, mirror);
        }

        private static boolean put(ByteBuffer out, Vec3 v, Object2IntOpenHashMap<Vec3> vectors) {
            // Vec3 distinguishes signed zeros. Leave nonfinite models on the original path.
            if (!Double.isFinite(v.x) || !Double.isFinite(v.y) || !Double.isFinite(v.z)) return false;
            int next = vectors.size(); // At most 3 * MAX_CUBES entries.
            int id = vectors.putIfAbsent(v, next);
            out.putShort((short) (id < 0 ? next : id));
            if (id < 0) out.putDouble(v.x).putDouble(v.y).putDouble(v.z);
            return true;
        }

        private static void put(ByteBuffer out, Vector3f v) {
            out.putFloat(v.x).putFloat(v.y).putFloat(v.z);
        }

        private static Vec3 vector(ByteBuffer in, Vec3[] vectors) {
            int id = in.getShort();
            if (vectors[id] == null) vectors[id] = new Vec3(in.getDouble(), in.getDouble(), in.getDouble());
            return vectors[id];
        }

        private static Vector3f position(ByteBuffer in) {
            return new Vector3f(in.getFloat(), in.getFloat(), in.getFloat());
        }
    }
}
