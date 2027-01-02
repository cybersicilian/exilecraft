import com.cybersicilian.exile_core.client.perf.FurnitureLeaves;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.DataOutputStream;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Random;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.client.renderer.block.model.BlockModelDefinition;
import net.minecraft.client.renderer.block.model.MultiVariant;
import net.minecraft.client.renderer.block.model.Variant;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.util.RandomSource;

/** Replay every selector through the game parser. No registry, pack order or player frequency assumptions. */
public final class CheckVariantData {
    private static final boolean ON = FurnitureLeaves.ENABLED;
    private static final List<BlockModelDefinition> hold = new ArrayList<>();
    private static final com.sun.management.ThreadMXBean threads =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final long thread = Thread.currentThread().threadId();
    private static final String A = "{\"model\":\"everycomp:block/hc/test/bench\"}";
    private static final String B = "{\"model\":\"mod:other\",\"x\":90,\"y\":270,\"weight\":3,\"uvlock\":true}";
    private static Field backing;
    private static int picked;

    private static BlockModelDefinition parse(String json) {
        return BlockModelDefinition.fromJsonElement(new BlockModelDefinition.Context(), JsonParser.parseString(json));
    }

    private static MultiVariant one(String json) {
        return parse("{\"variants\":{\" \":" + json + "}}").getVariant(" ");
    }

    private static BakedModel child(int id) {
        return (BakedModel) Proxy.newProxyInstance(CheckVariantData.class.getClassLoader(),
                new Class<?>[]{BakedModel.class}, (p, m, a) -> {
                    assert m.getName().equals("getQuads") : m;
                    picked = id;
                    return List.of();
                });
    }

    private static void fixtures() throws Exception {
        var test = "{\"variants\":{\"open=true\":[" + A + "," + B + "],\"open=false\":[" + A + "," + B + "]}}";
        var object = parse(test);
        var first = object.getVariant("open=true");
        var second = object.getVariant("open=false");
        var left = first.getVariants();
        var right = second.getVariants();
        assert first != second && left != right && first.equals(second);
        assert (left.getFirst() == right.getFirst()) == ON;
        assert (left.getLast() == right.getLast()) == ON;
        assert left.getFirst() != parse(test).getVariant("open=true").getVariants().getFirst();
        assert parse(test.replace("bench", "stool")).getVariant("open=true").getVariants()
                .getFirst().getModelLocation().getPath().endsWith("stool");
        left.add(left.removeFirst());
        left.set(0, left.getLast());
        left.clear();
        object.getVariants().remove("open=true");
        assert right.size() == 2 && right.getFirst().getWeight() == 1 && right.getLast().getWeight() == 3;
        for (String change : List.of(",\"x\":180", ",\"y\":90", ",\"weight\":2", ",\"uvlock\":true")) {
            var changed = parse(test.replaceFirst("bench\"", "bench\"" + change));
            var value = changed.getVariant("open=true").getVariants().getFirst();
            assert !value.equals(changed.getVariant("open=false").getVariants().getFirst());
        }
        for (String bad : List.of("[]", "{}", "{\"model\":\"m:a\",\"weight\":0}",
                "{\"model\":\"m:a\",\"y\":45}", "{\"model\":\"BAD:NAME\"}")) {
            try {
                one(bad);
                throw new AssertionError("invalid variant accepted " + bad);
            } catch (RuntimeException expected) {
                System.out.println("rejection " + expected.getClass().getName());
            }
        }
        for (int n : new int[]{1, 2, 9, 10, 11, 256, 257}) {
            String list = "[" + (A + ",").repeat(n - 1) + B + "]";
            var entries = one(list).getVariants();
            assert entries.size() == n;
            int capacity = ON && n < 10 ? n : 10;
            while (capacity < n) capacity += capacity / 2;
            assert ((Object[]) backing.get(entries)).length == capacity;
            entries.add(entries.getFirst());
            assert entries.removeLast().equals(entries.getFirst());
        }
        var multipart = parse("{\"multipart\":[{\"apply\":" + A + "},{\"when\":{\"east\":\"true\"},\"apply\":" + A + "}]}");
        var parts = multipart.getMultiPart().getSelectors();
        var firstPart = parts.getFirst().getVariant().getVariants();
        var secondPart = parts.getLast().getVariant().getVariants();
        assert firstPart != secondPart && (firstPart.getFirst() == secondPart.getFirst()) == ON;
        firstPart.clear();
        assert secondPart.size() == 1;

        var children = new BakedModel[]{child(0), child(1)};
        List<Variant> calls = new ArrayList<>();
        ModelBaker baker = (ModelBaker) Proxy.newProxyInstance(CheckVariantData.class.getClassLoader(),
                new Class<?>[]{ModelBaker.class}, (p, m, a) -> {
                    assert m.getName().equals("bake") && a.length == 3;
                    Variant variant = (Variant) a[1];
                    assert a[0] == variant.getModelLocation();
                    calls.add(variant);
                    return children[variant.getWeight() == 3 ? 1 : 0];
                });
        var result = second.bake(baker, null, null);
        assert calls.equals(right);
        var rng = RandomSource.create(3865);
        var reference = RandomSource.create(3865);
        int count = 0;
        for (int i = 0; i < 4096; i++) {
            picked = -1;
            result.getQuads(null, null, rng, null, null);
            int expected = Math.abs((int) reference.nextLong()) % 4 == 0 ? 0 : 1;
            assert picked == expected : i;
            count += picked;
        }
        assert count > 2900 && count < 3200;
        System.out.println("weighted " + count);
    }

    private static long heap() {
        System.gc();
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static void replay(Path path) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        var output = new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest));
        var keys = new IdentityHashMap<Variant, Boolean>();
        float[] matrix = new float[16];
        long count = 0, lists = 0, entries = 0, unique = 0, bytes = 0, bad = 0, cpu = 0, allocated = 0;
        long base = heap(), window = 0;
        try (var in = Files.newBufferedReader(path)) {
            for (String line; (line = in.readLine()) != null;) {
                int split = line.indexOf('\t');
                String name = line.substring(0, split);
                String json = line.substring(split + 1);
                output.writeUTF(name);
                long start = threads.getCurrentThreadCpuTime(), before = threads.getThreadAllocatedBytes(thread);
                BlockModelDefinition block;
                try {
                    block = parse(json);
                } catch (JsonParseException | IllegalArgumentException | IllegalStateException
                         | net.minecraft.ResourceLocationException ex) {
                    output.writeUTF(ex.getClass().getName());
                    if (++bad <= 5) System.out.println("invalid " + name + " " + ex.getMessage());
                    continue;
                }
                allocated += threads.getThreadAllocatedBytes(thread) - before;
                cpu += threads.getCurrentThreadCpuTime() - start;
                hold.add(block);
                if (++count == 100) window = heap() - base;
                var map = block.getVariants();
                if (block.isMultiPart()) {
                    // The census writes multipart sections independently, in predicate order.
                    assert map.isEmpty();
                    map = new java.util.LinkedHashMap<>();
                    for (var selector : block.getMultiPart().getSelectors())
                        map.put(Integer.toString(map.size()), selector.getVariant());
                }
                output.writeInt(map.size());
                keys.clear();
                for (var e : map.entrySet()) {
                    output.writeUTF(e.getKey());
                    var values = e.getValue().getVariants();
                    output.writeInt(values.size());
                    assert values.getClass() == ArrayList.class;
                    lists++;
                    bytes += Sizes.size(backing.get(values));
                    for (var variant : values) {
                        entries++;
                        if (keys.put(variant, Boolean.TRUE) == null) {
                            unique++;
                            bytes += Sizes.size(variant) + Sizes.size(variant.getModelLocation());
                        }
                        output.writeUTF(variant.getModelLocation().toString());
                        output.writeInt(variant.getWeight());
                        output.writeBoolean(variant.isUvLocked());
                        variant.getRotation().getMatrix().get(matrix);
                        for (float v : matrix) output.writeFloat(v);
                    }
                }
            }
        }
        keys.clear();
        long all = heap() - base;
        // Count the String shells after sampling. G1 can also deduplicate their arrays.
        var labels = new IdentityHashMap<String, Boolean>();
        for (var definition : hold) {
            for (String label : definition.getVariants().keySet()) labels.put(label, Boolean.TRUE);
        }
        System.out.printf("selectorObjects %s %d%n", path, labels.size());
        if (path.endsWith("release/furniture.tsv") && ON
                && Boolean.parseBoolean(System.getProperty("exilecraft.optimize.variantSelectors", "true"))) {
            assert labels.size() < lists : "selector hook missed";
        }
        System.out.printf("result %s %d %d %d %d %s%n", path, count, lists, entries, bad,
                HexFormat.of().formatHex(digest.digest()));
        System.out.printf("metrics %s unique=%d objects=%d heap=%d first100=%d allocated=%d cpuMs=%d%n",
                path, unique, bytes, all, window, allocated, cpu / 1_000_000);
        hold.clear();
    }

    private static void collect(IdentityHashMap<Object, Boolean> objects, MultiVariant value) throws Exception {
        var list = value.getVariants();
        objects.put(backing.get(list), Boolean.TRUE);
        for (var leaf : list) {
            objects.put(leaf, Boolean.TRUE);
            objects.put(leaf.getModelLocation(), Boolean.TRUE);
        }
    }

    /**
     * Uniform file sample, not a claim about player traffic. Keep at most 100 definitions
     * live in this pass. Measure only the reference arrays, variant and location objects
     * and selector String shells. G1 may independently share their character data.
     */
    private static void windows(String[] args) throws Exception {
        int seen = 0, target = 3200;
        var sample = new ArrayList<String>(target);
        var rng = new Random(3865);
        for (var file : args) {
            Path path = Path.of(file);
            if (!path.getParent().endsWith("release")) continue;
            try (var in = Files.newBufferedReader(path)) {
                for (String line; (line = in.readLine()) != null;) {
                    seen++;
                    if (seen <= target) sample.add(line);
                    else {
                        int index = rng.nextInt(seen);
                        if (index < target) sample.set(index, line);
                    }
                }
            }
        }
        if (sample.size() < target) return;
        Collections.shuffle(sample, rng);
        var bytes = new long[target / 100];
        int parsed = 0;
        for (int i = 0; i < bytes.length; i++) {
            var objects = new IdentityHashMap<Object, Boolean>();
            for (String line : sample.subList(i * 100, (i + 1) * 100)) {
                BlockModelDefinition block;
                try {
                    block = parse(line.substring(line.indexOf('\t') + 1));
                } catch (JsonParseException | IllegalArgumentException | IllegalStateException
                         | net.minecraft.ResourceLocationException rejected) {
                    continue;
                }
                parsed++;
                for (var entry : block.getVariants().entrySet()) {
                    objects.put(entry.getKey(), Boolean.TRUE);
                    collect(objects, entry.getValue());
                }
                if (block.isMultiPart()) {
                    for (var selector : block.getMultiPart().getSelectors()) collect(objects, selector.getVariant());
                }
            }
            for (var object : objects.keySet()) bytes[i] += Sizes.size(object);
            System.out.printf("window %d parsed=%d bytes=%d%n", i, parsed, bytes[i]);
        }
        Arrays.sort(bytes);
        System.out.printf("sample files=%d windows=%d medianBytes=%d totalBytes=%d%n",
                parsed, bytes.length, (bytes[15] + bytes[16]) / 2, Arrays.stream(bytes).sum());
    }

    public static void main(String[] args) throws Exception {
        if (!CheckVariantData.class.desiredAssertionStatus()) throw new AssertionError("require -ea");
        backing = ArrayList.class.getDeclaredField("elementData");
        backing.setAccessible(true);
        fixtures();
        try (var in = Files.newBufferedReader(Path.of(args[0]))) {
            in.lines().limit(20).forEach(line -> parse(line.substring(line.indexOf('\t') + 1)));
        }
        for (var arg : args) replay(Path.of(arg));
        windows(args);
    }
}
