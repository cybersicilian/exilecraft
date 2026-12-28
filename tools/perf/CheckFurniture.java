import com.cybersicilian.exile_core.client.optional.DecoFaces;
import com.cybersicilian.exile_core.client.perf.PackedQuads;
import com.google.gson.*;
import com.razz.decocraft.models.bbmodel.BBModel;
import com.razz.decocraft.models.bbmodel.BBModelLoader;
import com.razz.decocraft.models.bbmodel.BBModelParts.*;
import com.razz.decocraft.models.bbmodel.BlockbenchLoader.BlockbenchSetting;
import com.razz.decocraft.models.bbmodel.BlockbenchModel;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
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

    private static void weave() throws Exception {
        var transformer = OfflineMixin.start("decocraft.json");
        for (String target : List.of("BBModelLoader", "BlockbenchModel")) {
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
                assert hooks >= (target.equals("BBModelLoader") ? 2 : 1) : name;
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
        System.out.printf("variants=%d quads=%d packed=%d%n", entries.size(), total, packed);

    }

    private static long used() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    private static void warm(List<BlockbenchModel> order, DataOutputStream out) throws IOException {
        var nanos = new ArrayList<Long>();
        var cpu = new ArrayList<Long>();
        var bean = java.lang.management.ManagementFactory.getThreadMXBean();
        if (!bean.isCurrentThreadCpuTimeSupported() || !bean.isThreadCpuTimeEnabled())
            throw new IllegalStateException("Use a JDK with thread CPU timing enabled");
        long max = 0, atMax = 0;
        int largestWait = 0;
        for (var model : order) {
            for (var dir : Direction.values()) assert model.getQuads(null, dir, null).isEmpty();
            var list = model.getQuads(null, null, null);
            out.writeInt(list.size());
            if (list.isEmpty()) continue;
            long cpuStart = bean.getCurrentThreadCpuTime();
            long start = System.nanoTime();
            var first = list.getFirst();
            long wall = System.nanoTime() - start;
            long work = bean.getCurrentThreadCpuTime() - cpuStart;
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
        Collections.sort(nanos);
        Collections.sort(cpu);
        int p = nanos.size() * 95 / 100;
        System.out.printf("accessed=%d wall p95=%.3f ms max=%.3f ms (%d quads, %.3f ms CPU) CPU p95=%.3f ms max=%.3f ms%n",
                order.size(), nanos.get(p) / 1e6, max / 1e6, largestWait, atMax / 1e6,
                cpu.get(p) / 1e6, cpu.getLast() / 1e6);
    }

    private static void controls(ZipFile z, boolean enabled) throws Exception {
        var loader = new BBModelLoader();
        String path = ROOT + "models/bbmodel/stuffed_creeper.bbmodel";
        BBModel custom;
        try (var in = new InputStreamReader(z.getInputStream(z.getEntry(path)), java.nio.charset.StandardCharsets.UTF_8)) {
            custom = loader.loadModel(in);
        }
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
        var packed = PackedQuads.pack(list);
        assert packed instanceof PackedQuads && !packed.isEmpty() && packed.size() == list.size();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var gate = new java.util.concurrent.CyclicBarrier(2);
            var one = pool.submit(() -> { gate.await(); return packed.get(0); });
            var two = pool.submit(() -> { gate.await(); return packed.get(0); });
            assert one.get() == two.get();
        }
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
            if (n < 24 || n > 1536) {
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
        var large = new ArrayList<>(Collections.nCopies(1537, list.get(1)));
        assert PackedQuads.pack(large) == large;
        assert PackedQuads.pack(List.of()).isEmpty();
    }

    // Keep one model and two bakes at a time. Exercise the installed class with its hook off and on.
    private static void streamQuads(ZipFile z) throws Exception {
        controls(z, true);
        var field = PackedQuads.class.getDeclaredField("packed");
        field.setAccessible(true);
        var entries = catalog(z);
        assert entries.size() == 3527 && models.size() == 635;
        entries.sort(Comparator.comparing(Variant::model));
        var loader = new BBModelLoader();
        String previous = null;
        BBModel model = null;
        int total = 0, groups = 0, eligible = 0;
        long bytes = 0;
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
            var bakedModel = new BlockbenchModel(settings, model, k -> sprite);
            for (var side : Direction.values()) assert bakedModel.getQuads(null, side, null).isEmpty();
            var actual = bakedModel.getQuads(null, null, null);
            int count = original.size();
            total += count;
            assert count == actual.size() && original.isEmpty() == actual.isEmpty();
            assert (actual instanceof PackedQuads) == (count >= 24 && count <= 1536) : entry;
            if (actual instanceof PackedQuads) {
                groups++;
                eligible += count;
                bytes += ((byte[]) field.get(actual)).length;
                var first = actual.getFirst();
                assert field.get(actual) == null && first == actual.getFirst();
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
        assert total == 964046 && groups == 3293 && eligible == 749818;
        System.out.printf("variants=%d quads=%d groups=%d eligible=%d coldBytes=%d%n",
                entries.size(), total, groups, eligible, bytes);
    }

    public static void main(String[] args) throws Exception {
        if (!CheckFurniture.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        if (args[0].equals("quads")) {
            try (var z = new ZipFile(args[1])) {
                streamQuads(z);
            }
            return;
        }
        if (args[0].equals("weave")) {
            weave();
            return;
        }
        var digest = MessageDigest.getInstance("SHA-256");
        var enabled = Boolean.parseBoolean(args[1]);
        try (var z = new ZipFile(args[0]);
             var out = new DataOutputStream(new BufferedOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest)))) {
            var entries = catalog(z);
            assert entries.size() == 3527 && models.size() == 635;
            controls(z, enabled);
            long base = used();
            long start = System.nanoTime();
            load(z);
            long parse = System.nanoTime() - start;
            faces(out, enabled);
            long loaded = used();
            start = System.nanoTime();
            bake(entries, enabled);
            System.out.printf("parse=%.1f ms bake=%.1f ms%n", parse / 1e6, (System.nanoTime() - start) / 1e6);
            var order = new ArrayList<>(baked);
            Collections.shuffle(order, new Random(3709));
            long cold = used();
            warm(order.subList(0, order.size() / 4), out);
            long quarter = used();
            warm(order.subList(order.size() / 4, order.size()), out);
            long all = used();
            System.out.printf("compact=%s enabled=%s model=%.2f cold=%.2f quarter=%.2f all=%.2f MiB%n",
                    Boolean.getBoolean("exilecraft.compact"), enabled, (loaded - base) / 1048576.,
                    (cold - base) / 1048576., (quarter - base) / 1048576., (all - base) / 1048576.);
        }
        System.out.println("sha256=" + HexFormat.of().formatHex(digest.digest()));
    }
}
