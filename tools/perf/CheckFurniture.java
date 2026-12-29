import com.cybersicilian.exile_core.client.optional.DecoFaces;
import com.cybersicilian.exile_core.client.perf.PackedQuads;
import com.google.gson.*;
import com.razz.decocraft.models.bbmodel.BBModel;
import com.razz.decocraft.models.bbmodel.BBModelLoader;
import com.razz.decocraft.models.bbmodel.BBModelParts.*;
import com.razz.decocraft.models.bbmodel.BlockbenchLoader.BlockbenchSetting;
import com.razz.decocraft.models.bbmodel.BlockbenchModel;
import com.razz.decocraft.models.bbmodel.BlockbenchBakery;
import com.razz.decocraft.models.libgdx.Vector3;
import org.joml.Matrix4f;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Offline only. Use fresh JVMs and the same installed model set on both sides. */
public final class CheckFurniture {
    private static final List<BlockbenchModel> baked = new ArrayList<>();
    private static final Map<String, BBModel> models = new TreeMap<>();
    private static final String ROOT = "assets/decocraft/";

    private static void weave(boolean rotations) throws Exception {
        var transformer = OfflineMixin.start(rotations ? "decocraft.json" : "default-furniture.json");
        for (String target : List.of("BBModelLoader", "BlockbenchModel", "BlockbenchBakery")) {
            if (!rotations && target.equals("BlockbenchBakery")) continue;
            String name = "com.razz.decocraft.models.bbmodel." + target;
            var file = name.replace('.', '/') + ".class";
            try (var in = CheckFurniture.class.getClassLoader().getResourceAsStream(file)) {
                byte[] bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
                var node = new ClassNode();
                new ClassReader(bytes).accept(node, 0);
                int hooks = 0;
                for (var method : node.methods) for (var insn : method.instructions) {
                    if (insn instanceof MethodInsnNode call && call.name.contains("exile$")) hooks++;
                }
                int expected = target.equals("BBModelLoader") ? 2 : 1;
                if (rotations && target.equals("BlockbenchModel")) expected += 2;
                assert hooks >= expected : name + " hooks=" + hooks;
                var path = Path.of("woven", file);
                Files.createDirectories(path.getParent());
                Files.write(path, bytes);
            }
        }
    }

    private static JsonElement read(ZipFile z, String path) throws IOException {
        try (var in = new InputStreamReader(z.getInputStream(z.getEntry(ROOT + path)), java.nio.charset.StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in);
        }
    }

    private record Variant(String model, String material, float scale) {}

    private static List<Variant> catalog(ZipFile z) throws IOException {
        var result = new ArrayList<Variant>();
        for (var file : read(z, "decocraft.json").getAsJsonArray()) {
            var json = read(z, file.getAsString());
            if (!json.isJsonObject() || !json.getAsJsonObject().has("models")) continue;
            for (var e : json.getAsJsonObject().getAsJsonArray("models")) {
                var v = e.getAsJsonObject();
                var model = v.get("model").getAsString();
                result.add(new Variant(model, v.get("material").getAsString(), v.get("scale").getAsFloat()));
                models.put(model, null);
            }
        }
        return result;
    }

    private static int links(BBModel m, List<OutlinerNode> nodes, DataOutputStream out, boolean enabled) throws IOException {
        if (nodes == null) return 0;
        int shared = 0;
        for (var node : nodes) {
            if (node instanceof OutlinerGroup g) {
                out.writeUTF("group " + g.uuid);
                shared += links(m, g.children, out, enabled);
                out.writeUTF("end");
            } else if (node instanceof OutlinerCube c) {
                var part = m.uuidMap.get(c.uuid);
                out.writeUTF("cube " + c.uuid + " " + (part == null ? null : part.uuid));
                if (part == null || !Objects.equals(c.uuid, part.uuid)) continue;
                if (enabled) assert c.uuid == part.uuid;
                if (c.uuid == part.uuid) shared++;
            }
        }
        return shared;
    }

    private static void verifyIndex() throws Exception {
        boolean enabled = Boolean.getBoolean("exilecraft.optimize.furnitureIndex");
        var digest = MessageDigest.getInstance("SHA-256");
        int bindings = 0, shared = 0, channels = 0;
        try (var out = new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest))) {
            for (var entry : models.entrySet()) {
                var m = entry.getValue();
                assert (m.uuidMap.getClass() == HashMap.class) != enabled;
                out.writeUTF(entry.getKey());
                var labels = new HashMap<String, String>();
                for (var part : m.elements) {
                    out.writeUTF(String.valueOf(part.uuid));
                    for (String label : new String[]{part.name, part.type}) {
                        out.writeBoolean(label != null);
                        if (label == null) continue;
                        out.writeUTF(label);
                        var prev = labels.putIfAbsent(label, label);
                        if (enabled) assert prev == null || prev == label;
                    }
                }
                for (var id : new TreeSet<>(m.uuidMap.keySet())) {
                    var p = m.uuidMap.get(new UUID(id.getMostSignificantBits(), id.getLeastSignificantBits()));
                    out.writeUTF(id + " " + p.uuid + " " + p.getClass().getName());
                    out.writeUTF(String.valueOf(p.parent == null ? null : p.parent.uuid));
                    bindings++;
                }
                shared += links(m, m.outliner, out, enabled);
                if (m.animations != null) for (var a : m.animations) {
                    if (a.animators == null) continue;
                    for (var id : new TreeSet<>(a.animators.keySet())) {
                        var p = m.uuidMap.get(id);
                        out.writeUTF(a.name + " " + id + " " + (p == null ? null : p.uuid));
                        channels++;
                    }
                }
            }
        }
        System.out.printf("index=%s bindings=%d sharedIds=%d animators=%d metadata=%s%n",
                enabled, bindings, shared, channels, HexFormat.of().formatHex(digest.digest()));
    }

    private static void load(ZipFile z) throws IOException {
        var loader = new BBModelLoader();
        for (var id : models.keySet()) {
            try (var in = z.getInputStream(z.getEntry(ROOT + "models/bbmodel/" + id + ".bbmodel"))) {
                var model = loader.loadModel(in);
                for (var texture : model.textures) assert texture.source == null;
                models.put(id, model);
            }
        }
    }

    private static void faces(DataOutputStream out, boolean enabled) throws IOException {
        int cubes = 0, count = 0;
        var seen = Collections.newSetFromMap(new IdentityHashMap<Face, Boolean>());
        for (var m : models.values()) for (var part : m.elements) {
            if (!(part instanceof Element cube) || cube.faces == null) continue;
            assert (cube.faces instanceof Object2ObjectArrayMap<?, ?>) == enabled;
            cubes++;
            for (var dir : cube.faces.keySet()) {
                Face face = cube.faces.get(dir);
                seen.add(face);
                out.writeInt(dir.ordinal());
                out.writeInt(face.texture);
                out.writeInt(Float.floatToRawIntBits(face.uv.u0));
                out.writeInt(Float.floatToRawIntBits(face.uv.v0));
                out.writeInt(Float.floatToRawIntBits(face.uv.u1));
                out.writeInt(Float.floatToRawIntBits(face.uv.v1));
                count++;
            }
        }
        assert count == 256812 && cubes == 42802;
        assert seen.size() == (enabled ? 50141 : count);
        System.out.printf("models=%d cubes=%d faces=%d distinct=%d%n", models.size(), cubes, count, seen.size());
    }

    private static boolean pagesEnabled() {
        return Boolean.parseBoolean(System.getProperty("exilecraft.optimize.furniturePages", "true"));
    }

    private static void bake(List<Variant> entries, boolean enabled) {
        long packed = 0, total = 0;
        for (var entry : entries) {
            var settings = new BlockbenchSetting(ResourceLocation.fromNamespaceAndPath("decocraft", entry.model),
                    entry.scale, false, "decocraft:block/" + entry.material);
            var sprite = new TextureAtlasSprite(entry.material.hashCode());
            var m = new BlockbenchModel(settings, models.get(entry.model), key -> sprite);
            baked.add(m);
            var list = m.getQuads(null, null, null);
            total += list.size();
            if (list instanceof PackedQuads) packed += list.size();
        }
        assert total == 964046 && (packed != 0) == enabled;
        if (enabled) assert packed == (pagesEnabled() ? 962858 : 749818) : packed;
        System.out.printf("variants=%d quads=%d packed=%d%n", entries.size(), total, packed);

    }

    private static long used() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    private static void warm(List<BlockbenchModel> order, DataOutputStream out, boolean release) throws IOException {
        var nanos = new ArrayList<Long>();
        var cpu = new ArrayList<Long>();
        var bean = java.lang.management.ManagementFactory.getThreadMXBean();
        if (!bean.isCurrentThreadCpuTimeSupported() || !bean.isThreadCpuTimeEnabled())
            throw new IllegalStateException("Use a JDK with thread CPU timing enabled");
        long openCpu = 0, max = 0, atMax = 0;
        int largestWait = 0;
        var full = new ArrayList<Long>();
        for (int r = 0; r < order.size(); r++) {
            var model = order.get(r);
            if (release) order.set(r, null);
            for (var dir : Direction.values()) assert model.getQuads(null, dir, null).isEmpty();
            var list = model.getQuads(null, null, null);
            out.writeInt(list.size());
            if (list.isEmpty()) continue;
            long cpuStart = bean.getCurrentThreadCpuTime();
            long start = System.nanoTime();
            var first = list.getFirst();
            long wall = System.nanoTime() - start;
            long work = bean.getCurrentThreadCpuTime() - cpuStart;
            // An iterator may need the other pages too. Account for this cost separately.
            assert list.iterator().next() == first;
            long fullTime = bean.getCurrentThreadCpuTime() - cpuStart;
            if (list.size() > 1536) full.add(fullTime);
            openCpu += fullTime;
            if (wall > max) {
                max = wall;
                atMax = work;
                largestWait = list.size();
            }
            nanos.add(wall);
            cpu.add(work);
            assert first == list.getFirst();
            for (var q : list) {
                assert q.getSprite() == model.getParticleIcon();
                out.writeInt(q.getDirection().ordinal());
                out.writeInt(q.getTintIndex());
                out.writeBoolean(q.isShade());
                out.writeBoolean(q.hasAmbientOcclusion());
                for (int word : q.getVertices()) out.writeInt(word);
            }
        }
        System.out.printf("open CPU=%.3f ms%n", openCpu / 1e6);
        Collections.sort(full);
        if (!full.isEmpty()) System.out.printf("large=%d complete CPU p95=%.3f ms max=%.3f ms%n",
                full.size(), full.get(full.size() * 95 / 100) / 1e6, full.getLast() / 1e6);
        Collections.sort(nanos);
        Collections.sort(cpu);
        int p = nanos.size() * 95 / 100;
        System.out.printf("accessed=%d wall p95=%.3f ms max=%.3f ms (%d quads, %.3f ms CPU) CPU p95=%.3f ms max=%.3f ms%n",
                order.size(), nanos.get(p) / 1e6, max / 1e6, largestWait, atMax / 1e6,
                cpu.get(p) / 1e6, cpu.getLast() / 1e6);
    }

    private static final class Observer extends Matrix4f {
        final List<Object> arguments = new ArrayList<>();
        @Override public boolean equals(Object other) {
            arguments.add(other);
            ((Matrix4f)other).zero();
            return true;
        }
    }

    private static void transforms() throws Exception {
        var bakery = new BlockbenchBakery();
        var apply = BlockbenchBakery.class.getDeclaredMethod("applyModelRotation", Vector3.class, Vector3.class, Matrix4f.class);
        apply.setAccessible(true);
        var v = new Vector3(1, 2, 3);
        var center = new Vector3(0, 0, 0);
        var observer = new Observer();
        for (int i = 0; i < 2; i++) apply.invoke(bakery, v, center, observer);
        assert observer.arguments.size() == 2 && observer.arguments.getFirst() != observer.arguments.getLast();
        apply.invoke(bakery, v, center, new Matrix4f());
        assert v.x == 1 && v.y == 2 && v.z == 3;
        var turn = new Matrix4f().scaling(-1, 1, -1);
        apply.invoke(bakery, v, center, turn);
        assert v.x == -1 && v.y == 2 && v.z == -3;
        assert turn.equals(new Matrix4f().scaling(-1, 1, -1));
        System.out.println("PASS identity, nonidentity and custom comparison");
    }

    // Interleave both formats on the same thread. Open after the option changes,
    // so a retained page must own its bytes and remember its original layout.
    private static void mixedPages(ArrayList<BakedQuad> source) {
        String key = "exilecraft.optimize.furnitureColumns";
        String saved = System.getProperty(key);
        try {
            var small = new ArrayList<>(source.subList(0, 24));
            var pending = new ArrayList<List<BakedQuad>>();
            for (boolean split : new boolean[]{true, false, true}) {
                System.setProperty(key, Boolean.toString(split));
                pending.add(PackedQuads.pack(source));
                if (!split) pending.add(PackedQuads.pack(small));
            }
            System.setProperty(key, "false");
            for (var page : pending) {
                assert page instanceof PackedQuads;
                for (int i = 0; i < page.size(); i++) {
                    var expected = source.get(i);
                    var restored = page.get(i);
                    assert restored.getSprite() == expected.getSprite();
                    assert restored.isShade() == expected.isShade();
                    assert Arrays.equals(restored.getVertices(), expected.getVertices());
                }
            }
        } finally {
            if (saved == null) System.clearProperty(key);
            else System.setProperty(key, saved);
        }
    }

    private static void variants(List<BakedQuad> source, PackedQuads first) throws Exception {
        var sprite = new TextureAtlasSprite(774);
        var other = new ArrayList<BakedQuad>();
        for (var q : source) {
            var words = q.getVertices().clone();
            for (int i = 0; i < 32; i += 8) {
                words[i + 4] = 0x7fc01357;
                words[i + 5] = 0x80000000;
            }
            other.add(new BakedQuad(words, -1, q.getDirection(), sprite, q.isShade()));
        }
        var second = (PackedQuads) PackedQuads.pack(other);
        var rectangle = PackedQuads.class.getDeclaredField("rectangular");
        rectangle.setAccessible(true);
        assert rectangle.getBoolean(second);
        // A one-bit change in any repeated corner on the final face must preserve all eight UVs.
        var last = other.getLast().getVertices();
        for (int word : new int[]{12, 28, 29, 13}) {
            last[word] ^= 1;
            var skewed = (PackedQuads) PackedQuads.pack(other);
            assert !rectangle.getBoolean(skewed);
            assert Arrays.equals(skewed.getLast().getVertices(), last);
            last[word] ^= 1;
        }
        var geometry = PackedQuads.class.getDeclaredField("geometry");
        geometry.setAccessible(true);
        assert geometry.get(first) != null && geometry.get(first) == geometry.get(second);
        var words = other.getFirst().getVertices();
        words[0] = 1;
        var changed = PackedQuads.pack(other);
        assert geometry.get(first) != geometry.get(changed);
        words[0] = 0;
        assert changed.getFirst().getVertices()[0] == 1;
        assert second.getFirst().getSprite() == sprite && Arrays.equals(second.getFirst().getVertices(), words);
        assert geometry.get(second) == null && geometry.get(first) != null;
        second.getFirst().getVertices()[0] = -99;
    }

    // Check the resource loader's four-argument path, including a state whose rotation
    // changes on each read. Include every restored word, direction and face attribute.
    private static void placed(BBModel model) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        var settings = new BlockbenchSetting(ResourceLocation.fromNamespaceAndPath("decocraft", "placed"),
                1f, false, "decocraft:block/placed");
        var sprite = new TextureAtlasSprite(712);
        int[] calls = {0};
        ModelState moving = new ModelState() {
            @Override public com.mojang.math.Transformation getRotation() {
                return (calls[0]++ % 2 == 0 ? BlockModelRotation.X0_Y90 : BlockModelRotation.X180_Y0).getRotation();
            }
        };
        var states = new ArrayList<ModelState>(Arrays.asList(BlockModelRotation.values()));
        states.add(moving);
        Set<String> shapes = new HashSet<>();
        for (var state : states) {
            var baked = new BlockbenchModel(settings, model, key -> sprite, state);
            var list = baked.getQuads(null, null, null);
            assert !list.isEmpty();
            var hash = MessageDigest.getInstance("SHA-256");
            try (var out = new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), hash))) {
                for (var q : list) {
                    assert q.getSprite() == sprite;
                    out.writeInt(q.getDirection().ordinal());
                    out.writeInt(q.getTintIndex());
                    out.writeBoolean(q.isShade());
                    out.writeBoolean(q.hasAmbientOcclusion());
                    for (int word : q.getVertices()) out.writeInt(word);
                }
            }
            var bytes = hash.digest();
            shapes.add(HexFormat.of().formatHex(bytes));
            digest.update(bytes);
        }
        assert calls[0] > 1 && shapes.size() == states.size();
        System.out.printf("rotations=%d movingCalls=%d placed=%s%n", shapes.size(), calls[0],
                HexFormat.of().formatHex(digest.digest()));
    }

    private static void controls(ZipFile z, boolean enabled) throws Exception {
        var loader = new BBModelLoader();
        String path = ROOT + "models/bbmodel/stuffed_creeper.bbmodel";
        BBModel custom;
        try (var in = new InputStreamReader(z.getInputStream(z.getEntry(path)), java.nio.charset.StandardCharsets.UTF_8)) {
            custom = loader.loadModel(in);
        }
        placed(custom);
        assert custom.uuidMap.getClass() == HashMap.class;
        var element = custom.elements.stream().filter(Element.class::isInstance).map(Element.class::cast)
                .filter(e -> e.faces != null).findFirst().orElseThrow();
        assert element.faces instanceof LinkedHashMap<?, ?>;
        var partial = element.faces;
        partial.remove(Direction.NORTH);
        DecoFaces.compact(custom);
        assert element.faces == partial;
        var fresh = new ArrayList<BBModel>();
        for (int i = 0; i < 2; i++) try (var in = z.getInputStream(z.getEntry(path))) {
            fresh.add(loader.loadModel(in));
        }
        var a = (Element) fresh.getFirst().elements.get(custom.elements.indexOf(element));
        var b = (Element) fresh.getLast().elements.get(custom.elements.indexOf(element));
        assert a.faces != b.faces && a.faces.get(Direction.NORTH) != b.faces.get(Direction.NORTH);
        assert (a.faces instanceof Object2ObjectArrayMap<?, ?>) == enabled;

        var sprite = new TextureAtlasSprite(12);
        var list = new ArrayList<BakedQuad>();
        for (int i = 0; i < 64; i++) {
            int[] words = new int[32];
            words[0] = i;
            for (int j = 3; j < 32; j += 8) words[j] = -1;
            list.add(new BakedQuad(words, -1, Direction.NORTH, sprite, i % 2 == 0));
        }
        mixedPages(list);
        var packed = PackedQuads.pack(list);
        assert packed instanceof PackedQuads && !packed.isEmpty() && packed.size() == list.size();
        if (Boolean.parseBoolean(System.getProperty("exilecraft.optimize.furnitureColumns", "true")))
            variants(list, (PackedQuads)packed);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var gate = new java.util.concurrent.CyclicBarrier(2);
            var one = pool.submit(() -> { gate.await(); return packed.get(0); });
            var two = pool.submit(() -> { gate.await(); return packed.get(0); });
            assert one.get() == two.get();
            var separate = new ArrayList<>(list.reversed());
            var left = pool.submit(() -> { gate.await(); return PackedQuads.pack(list); });
            var right = pool.submit(() -> { gate.await(); return PackedQuads.pack(separate); });
            var forward = left.get();
            var reverse = right.get();
            assert forward instanceof PackedQuads && reverse instanceof PackedQuads;
            for (int i = 0; i < list.size(); i++) {
                assert forward.get(i).getVertices()[0] == i;
                assert reverse.get(i).getVertices()[0] == list.size() - i - 1;
            }
        }
        assert packed.getFirst().getVertices()[0] == 0;
        packed.get(0).getVertices()[0] = -42;
        assert packed.getFirst().getVertices()[0] == -42 && list.getFirst().getVertices()[0] == 0;
        packed.clear();
        assert packed.isEmpty() && packed.size() == 0;
        for (int n : new int[]{23, 24, 25, 255, 256, 1536, 1537}) {
            var faces = new ArrayList<BakedQuad>();
            for (int i = 0; i < n; i++) {
                var words = new int[32];
                for (int j = 0; j < 32; j += 8) {
                    words[j] = 0x7fc00001 + j;
                    words[j + 1] = Integer.MIN_VALUE;
                    words[j + 2] = i;
                    words[j + 3] = -1;
                    words[j + 4] = ~j;
                    words[j + 5] = i ^ j;
                    words[j + 7] = ~i;
                }
                faces.add(new BakedQuad(words, -1, Direction.values()[i % 6], sprite, i % 3 == 0));
            }
            var result = PackedQuads.pack(faces);
            if (n < 24 || n > (pagesEnabled() ? 4608 : 1536)) {
                assert result == faces;
                continue;
            }
            assert result instanceof PackedQuads;
            for (int i = 0; i < n; i++) {
                assert Arrays.equals(faces.get(i).getVertices(), result.get(i).getVertices());
                assert faces.get(i).getDirection() == result.get(i).getDirection();
                assert faces.get(i).isShade() == result.get(i).isShade();
            }
            // One nonstandard word at the very end must preserve the entire original list.
            int[] last = faces.getLast().getVertices();
            for (int lane : new int[]{27, 30, 31}) {
                last[lane] ^= 1;
                assert PackedQuads.pack(faces) == faces;
                last[lane] ^= 1;
            }
        }
        for (var bad : List.of(new BakedQuad(new int[32], 0, Direction.UP, sprite, false),
                new BakedQuad(new int[32], -1, Direction.UP, new TextureAtlasSprite(2), true),
                new BakedQuad(new int[32], -1, Direction.UP, sprite, false, false),
                new BakedQuad(new int[36], -1, Direction.UP, sprite, false),
                new BakedQuad(new int[32], -1, Direction.UP, sprite, false) {})) {
            list.set(0, bad);
            assert PackedQuads.pack(list) == list;
        }
        String option = "exilecraft.optimize.furniturePages";
        String saved = System.getProperty(option);
        try {
            var large = new ArrayList<>(Collections.nCopies(1537, list.get(1)));
            System.clearProperty(option);
            var pending = PackedQuads.pack(large);
            assert pending instanceof PackedQuads;
            System.setProperty(option, "false");
            assert PackedQuads.pack(large) == large;
            assert Arrays.equals(pending.getLast().getVertices(), large.getLast().getVertices());
        } finally {
            if (saved == null) System.clearProperty(option);
            else System.setProperty(option, saved);
        }
        var tooBig = new ArrayList<>(Collections.nCopies(pagesEnabled() ? 4609 : 1537, list.get(1)));
        assert PackedQuads.pack(tooBig) == tooBig;
        if (pagesEnabled()) for (int size : new int[]{1536, 1537, 3072, 3073, 4608}) {
            var medium = new ArrayList<BakedQuad>();
            for (int i = 0; i < size; i++) {
                var words = new int[32];
                for (int j = 0; j < 32; j++) words[j] = j % 2 == 0 ? 0x7fc00000 + i : 0x80000000 | j;
                for (int j = 0; j < 32; j += 8) {
                    words[j + 3] = -1;
                    words[j + 6] = 0;
                    words[j + 7] = ~i;
                }
                medium.add(new BakedQuad(words, -1, Direction.values()[i % 6], sprite, i % 2 == 0));
            }
            var result = PackedQuads.pack(medium);
            assert result instanceof PackedQuads && result.size() == size;
            // Iteration before any indexed read decodes every page directly.
            var iterated = PackedQuads.pack(medium);
            int seen = 0;
            for (var quad : iterated) {
                assert quad == iterated.get(seen);
                assert Arrays.equals(quad.getVertices(), medium.get(seen++).getVertices());
            }
            assert seen == size;
            var last = result.getLast();
            if (size > 1536) {
                var field = PackedQuads.class.getDeclaredField("pages");
                field.setAccessible(true);
                var pages = (PackedQuads[])field.get(result);
                assert pages.length == Math.ceilDiv(size, 1536);
                var live = PackedQuads.class.getDeclaredField("live");
                live.setAccessible(true);
                assert live.get(pages[0]) == null && live.get(pages[pages.length - 1]) != null;
            }
            var head = result.getFirst();
            if (size > 1536) {
                var indexed = PackedQuads.pack(medium);
                var tailQuad = indexed.getLast();
                tailQuad.getVertices()[0] = 17;
                for (int i = 0; i < size; i++) assert indexed.get(i) != null;
                var pages = PackedQuads.class.getDeclaredField("pages");
                pages.setAccessible(true);
                assert pages.get(indexed) == null;
                assert indexed.getLast() == tailQuad && tailQuad.getVertices()[0] == 17;
                assert indexed.iterator().next() == indexed.getFirst();
            }
            try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                var gate = new java.util.concurrent.CyclicBarrier(2);
                var one = pool.submit(() -> { gate.await(); return result.get(size / 2); });
                var two = pool.submit(() -> { gate.await(); return result.listIterator(size / 2).next(); });
                assert one.get() == two.get();
            }
            for (int i = 0; i < size; i++) {
                var q = result.get(i);
                assert q.getDirection() == medium.get(i).getDirection() && q.isShade() == medium.get(i).isShade();
                assert Arrays.equals(q.getVertices(), medium.get(i).getVertices()) && q.getSprite() == sprite;
            }
            last.getVertices()[1] = 42;
            result.removeFirst();
            assert result.size() == size - 1 && last == result.getLast() && last.getVertices()[1] == 42;
            assert head != result.getFirst() && medium.getLast().getVertices()[1] != 42;
            if (size == 3073) {
                try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                    var gate = new java.util.concurrent.CyclicBarrier(2);
                    var reverse = new ArrayList<>(medium.reversed());
                    for (int pass = 0; pass < 4; pass++) {
                        var one = pool.submit(() -> { gate.await(); return PackedQuads.pack(medium); });
                        var two = pool.submit(() -> { gate.await(); return PackedQuads.pack(reverse); });
                        var forward = one.get();
                        var backward = two.get();
                        assert forward instanceof PackedQuads && backward instanceof PackedQuads;
                        for (int i = 0; i < size; i++) {
                            assert Arrays.equals(medium.get(i).getVertices(), forward.get(i).getVertices());
                            assert Arrays.equals(reverse.get(i).getVertices(), backward.get(i).getVertices());
                        }
                    }
                }
            }
            int[] tail = medium.getLast().getVertices();
            for (int lane : new int[]{27, 30, 31}) {
                tail[lane] ^= 1;
                assert PackedQuads.pack(medium) == medium;
                tail[lane] ^= 1;
            }
            medium.set(size - 1, new BakedQuad(new int[32], 1, Direction.NORTH, sprite, true));
            assert PackedQuads.pack(medium) == medium;
        }
        assert PackedQuads.pack(List.of()).isEmpty();
    }

    // Keep one model and two bakes at a time. Exercise the installed class with its hook off and on.
    private static void streamQuads(ZipFile z) throws Exception {
        controls(z, true);
        var field = PackedQuads.class.getDeclaredField("packed");
        field.setAccessible(true);
        var pages = PackedQuads.class.getDeclaredField("pages");
        pages.setAccessible(true);
        var geometry = PackedQuads.class.getDeclaredField("geometry");
        geometry.setAccessible(true);
        var body = geometry.getType().getDeclaredField("bytes");
        body.setAccessible(true);
        var rectangle = PackedQuads.class.getDeclaredField("rectangular");
        rectangle.setAccessible(true);
        int rectangles = 0;
        var entries = catalog(z);
        assert entries.size() == 3527 && models.size() == 635;
        entries.sort(Comparator.comparing(Variant::model));
        var loader = new BBModelLoader();
        String previous = null;
        BBModel model = null;
        int total = 0, groups = 0, eligible = 0;
        var counter = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        var digest = MessageDigest.getInstance("SHA-256");
        long bytes = 0, bakeBytes = 0, openBytes = 0;
        for (var entry : entries) {
            if (!entry.model.equals(previous)) {
                try (var in = z.getInputStream(z.getEntry(ROOT + "models/bbmodel/" + entry.model + ".bbmodel"))) {
                    model = loader.loadModel(in);
                }
                previous = entry.model;
            }
            var settings = new BlockbenchSetting(ResourceLocation.fromNamespaceAndPath("decocraft", entry.model),
                    entry.scale, false, "decocraft:block/" + entry.material);
            var sprite = new TextureAtlasSprite(entry.material.hashCode());
            System.setProperty("exilecraft.optimize.decocraftQuads", "false");
            var original = new BlockbenchModel(settings, model, k -> sprite).getQuads(null, null, null);
            assert !(original instanceof PackedQuads);
            System.setProperty("exilecraft.optimize.decocraftQuads", "true");
            long before = counter.getCurrentThreadAllocatedBytes();
            var bakedModel = new BlockbenchModel(settings, model, k -> sprite);
            bakeBytes += counter.getCurrentThreadAllocatedBytes() - before;
            for (var side : Direction.values()) assert bakedModel.getQuads(null, side, null).isEmpty();
            var actual = bakedModel.getQuads(null, null, null);
            int count = original.size();
            total += count;
            assert count == actual.size() && original.isEmpty() == actual.isEmpty();
            assert (actual instanceof PackedQuads) == (count >= 24 && count <= (pagesEnabled() ? 4608 : 1536)) : entry;
            if (actual instanceof PackedQuads) {
                groups++;
                eligible += count;
                var parts = (PackedQuads[]) pages.get(actual);
                if (parts == null) parts = new PackedQuads[]{(PackedQuads) actual};
                for (var part : parts) {
                    if (rectangle.getBoolean(part)) rectangles += part.size();
                    if (geometry.get(part) != null) {
                        byte[] positions = (byte[]) body.get(geometry.get(part));
                        // Streaming counts the body once per occurrence, including repeated finishes.
                        bytes += positions.length;
                        digest.update(positions);
                    }
                    byte[] page = (byte[]) field.get(part);
                    bytes += page.length;
                    digest.update(page);
                }
                before = counter.getCurrentThreadAllocatedBytes();
                var first = actual.getFirst();
                if (parts.length > 1) assert actual.iterator().next() == first;
                openBytes += counter.getCurrentThreadAllocatedBytes() - before;
                assert pages.get(actual) == null && first == actual.getFirst();
                // Opened root releases its bytes and detaches all private pages.
                assert field.get(actual) == null;
            }
            for (int i = 0; i < count; i++) {
                var a = original.get(i);
                var b = actual.get(i);
                assert Arrays.equals(a.getVertices(), b.getVertices()) : entry;
                assert a.getSprite() == b.getSprite() && a.getDirection() == b.getDirection();
                assert a.isShade() == b.isShade() && a.hasAmbientOcclusion() == b.hasAmbientOcclusion();
                assert a.getTintIndex() == b.getTintIndex();
            }
        }
        assert total == 964046 && groups == (pagesEnabled() ? 3392 : 3293) && eligible == (pagesEnabled() ? 962858 : 749818);
        assert rectangles == (Boolean.parseBoolean(System.getProperty(
                "exilecraft.optimize.furnitureColumns", "true")) ? eligible : 0);
        System.out.printf("rectangularQuads=%d%n", rectangles);
        System.out.printf("variants=%d quads=%d groups=%d eligible=%d encodedBytes=%d%n",
                entries.size(), total, groups, eligible, bytes);
        System.out.printf("pageDigest=%s bakeBytes=%d openBytes=%d%n",
                HexFormat.of().formatHex(digest.digest()), bakeBytes, openBytes);
    }

    public static void main(String[] args) throws Exception {
        if (!CheckFurniture.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        if (args[0].equals("weave")) {
            weave(args.length == 2 && args[1].equals("rotations"));
            return;
        }
        // The offline weaver and each replay use separate JVMs. MixinExtras
        // defines its shared local class in memory, so regenerate it in each replay.
        OfflineMixin.start();
        com.llamalad7.mixinextras.service.MixinExtrasService.getFrom(
                com.llamalad7.mixinextras.utils.Blackboard.get("MixinExtrasServiceInstance")).initialize();
        com.llamalad7.mixinextras.sugar.impl.ref.LocalRefClassGenerator.getForType(
                org.objectweb.asm.Type.getType(Matrix4f.class));
        if (args[0].equals("quads")) {
            try (var z = new ZipFile(args[1])) {
                streamQuads(z);
            }
            return;
        }
        var digest = MessageDigest.getInstance("SHA-256");
        var enabled = Boolean.parseBoolean(args[1]);
        try (var z = new ZipFile(args[0]);
             var out = new DataOutputStream(new BufferedOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest)))) {
            var entries = catalog(z);
            assert entries.size() == 3527 && models.size() == 635;
            transforms();
            controls(z, enabled);
            boolean bounded = args.length > 2 && args[2].equals("bounded");
            long base = used();
            var counter = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
            long start = System.nanoTime();
            load(z);
            long parse = System.nanoTime() - start;
            verifyIndex();
            faces(out, enabled);
            long loaded = used();
            start = System.nanoTime();
            long alloc = counter.getCurrentThreadAllocatedBytes(), cpu = counter.getCurrentThreadCpuTime();
            bake(entries, enabled);
            System.out.printf("bake CPU=%.2f ms allocated=%.2f MiB%n", (counter.getCurrentThreadCpuTime()-cpu)/1e6,
                    (counter.getCurrentThreadAllocatedBytes()-alloc)/1048576.);
            System.out.printf("parse=%.1f ms bake=%.1f ms%n", parse / 1e6, (System.nanoTime() - start) / 1e6);
            var order = new ArrayList<>(baked);
            Collections.shuffle(order, new Random(3709));
            long cold = used();
            alloc = counter.getCurrentThreadAllocatedBytes();
            warm(order.subList(0, order.size() / 4), out, false);
            long quarter = used();
            System.out.printf("open allocation=%.2f MiB%n",(counter.getCurrentThreadAllocatedBytes()-alloc)/1048576.);
            alloc = counter.getCurrentThreadAllocatedBytes();
            if (bounded) {
                baked.clear();
                Collections.fill(order.subList(0, order.size() / 4), null);
            }
            warm(order.subList(order.size() / 4, order.size()), out, bounded);
            long all = used();
            System.out.printf("rest allocation=%.2f MiB%n",(counter.getCurrentThreadAllocatedBytes()-alloc)/1048576.);
            System.out.printf("compact=%s enabled=%s model=%.2f cold=%.2f quarter=%.2f %s=%.2f MiB%n",
                    Boolean.getBoolean("exilecraft.compact"), enabled, (loaded - base) / 1048576.,
                    (cold - base) / 1048576., (quarter - base) / 1048576., bounded ? "released" : "all", (all - base) / 1048576.);
        }
        System.out.println("sha256=" + HexFormat.of().formatHex(digest.digest()));
    }
}
