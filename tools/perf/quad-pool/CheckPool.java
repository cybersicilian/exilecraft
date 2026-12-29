import com.google.gson.*;
import com.mojang.datafixers.util.Unit;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipFile;
import malte0811.ferritecore.impl.Deduplicator;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.SimpleBakedModel.Builder;
import net.minecraft.core.Direction;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

public final class CheckPool {
    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(BlockElement.class, new BlockElement.Deserializer())
            .registerTypeAdapter(BlockElementFace.class, new BlockElementFace.Deserializer())
            .registerTypeAdapter(BlockFaceUV.class, new BlockFaceUV.Deserializer()).create();
    private static final String PREFIX = "assets/handcrafted/models/";
    private static final FaceBakery BAKER = new FaceBakery();
    private static final boolean PLACED = Boolean.getBoolean("test.placed");
    // The generic ModelState permits arbitrary rotation, which skips winding even at identity.
    private static final ModelState IDENTITY = PLACED
            ? net.minecraft.client.resources.model.BlockModelRotation.X0_Y0 : new ModelState() {};
    private static final Map<String, TextureAtlasSprite> TILES = new HashMap<>();
    private static BakedQuad[][] models;

    static void reset() throws Exception {
        var listener = Class.forName(Deduplicator.class.getName() + "$1");
        var constructor = listener.getDeclaredConstructor();
        constructor.setAccessible(true);
        var apply = listener.getDeclaredMethod("apply", Unit.class, ResourceManager.class, ProfilerFiller.class);
        apply.setAccessible(true);
        apply.invoke(constructor.newInstance(), Unit.INSTANCE, null, null);
    }

    private static final java.lang.reflect.Field FACES = field(Builder.class, "unculledFaces");
    private static final java.lang.reflect.Field SIDES = field(Builder.class, "culledFaces");

    private static java.lang.reflect.Field field(Class<?> owner, String name) {
        try {
            var f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private static BakedQuad insert(BakedQuad q, boolean culled) throws Exception {
        var builder = new Builder(true, true, true, null, null);
        if (culled) {
            builder.addCulledFace(Direction.NORTH, q);
            var sides = (Map<?, ?>) SIDES.get(builder);
            return (BakedQuad) ((List<?>) sides.get(Direction.NORTH)).getFirst();
        }
        builder.addUnculledFace(q);
        return (BakedQuad) ((List<?>) FACES.get(builder)).getFirst();
    }

    private static BakedQuad face(TextureAtlasSprite tile, int change) throws Exception {
        var raw = new int[32];
        if (change == 1) raw[3] = 1;
        if (change == 7) return new BakedQuad(raw, -1, Direction.UP, tile, true) {};
        var q = new BakedQuad(raw, change == 2 ? 0 : -1, change == 3 ? Direction.DOWN : Direction.UP,
                change == 4 ? new TextureAtlasSprite(0) : tile, change != 5, change != 6);
        if (change == 8) field(BakedQuad.class, "normal").setInt(q, 22);
        if (change == 9) {
            var f = field(BakedQuad.class, "flags");
            f.setByte(q, (byte)(f.getInt(q)^1));
        }
        if (change == 10) {
            var f = field(BakedQuad.class, "moreculling$hasTranslucency");
            if (f.getType()==byte.class) f.setByte(q, (byte)2);
            else f.set(q, true);
        }
        if (change == 11) {
            var f = field(BakedQuad.class, "normalFace");
            f.set(q, f.getType().getEnumConstants()[0]);
        }
        return q;
    }

    private static WeakReference<BakedQuad> exercise(boolean trial) throws Exception {
        var tile = new TextureAtlasSprite(0);
        for (boolean culled : new boolean[]{true, false}) {
            for (int i = 0; i <= 11; ++i) {
                // A different sprite per pair prevents a valid match from an earlier comparison.
                var pair = new TextureAtlasSprite(0);
                var first = insert(face(pair, 0), culled);
                var current = face(pair, i);
                var result = insert(current, !culled);
                assert (result == first) == (trial && i == 0) : i;
                if (i != 0) assert result == current : i;
            }
        }
        var first = insert(face(tile, 0), true);
        reset();
        assert first != insert(face(tile, 0), false);
        try (var workers = Executors.newFixedThreadPool(4)) {
            var results = new ArrayList<Future<?>>();
            for (int n = 0; n < 4; n++) results.add(workers.submit(() -> {
                for (int i = 0; i < 4096; ++i) {
                    var q = face(tile, 0);
                    q.getVertices()[3] = i;
                    var result = insert(q, (i & 1) == 0);
                    assert result.getVertices() == q.getVertices();
                    assert result.getVertices()[3] == i && result.getSprite() == tile;
                }
                return null;
            }));
            for (var f : results) f.get();
        }
        return new WeakReference<>(insert(face(tile, 0), true));
    }

    private static void verify(boolean trial) throws Exception {
        var dropped = exercise(trial);
        used();
        assert dropped.get() == null;
        reset();
        System.out.println("PASS culled and unculled, 11 changes, concurrency, weak lifetime and reload");
    }

    private static long used() {
        System.gc();
        System.gc();
        return java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    static TextureAtlasSprite resolve(String name, Map<String,String> textures) {
        for (int i = 0; name.startsWith("#") && i <= textures.size(); i++)
            name = textures.getOrDefault(name.substring(1), "missing");
        if (name.startsWith("#")) throw new IllegalStateException("texture cycle");
        return TILES.computeIfAbsent(name, key -> new TextureAtlasSprite(TILES.size(), key));
    }

    private static List<BlockElement> elements(JsonObject obj) {
        var list = new ArrayList<BlockElement>();
        for (var el : obj.getAsJsonArray("elements")) list.add(GSON.fromJson(el, BlockElement.class));
        return list;
    }

    @FunctionalInterface
    interface Visitor {
        void visit(List<BlockElement> parts, Map<String,String> textures) throws Exception;
    }

    static int visitModels(String file, Visitor visitor) throws Exception {
        Map<String, JsonObject> sources = new TreeMap<>();
        try (var zip = new ZipFile(file)) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                var name = entry.getName();
                if (name.startsWith(PREFIX + "block/") && name.endsWith(".json"))
                    try (var reader = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
                        sources.put("handcrafted:" + name.substring(PREFIX.length(), name.length() - 5),
                                JsonParser.parseReader(reader).getAsJsonObject());
                    }
            }
        }
        var parents = new IdentityHashMap<JsonObject, List<BlockElement>>();
        Collection<JsonObject> models = sources.values();
        if (Boolean.getBoolean("test.generated")) {
            try (var rows = java.nio.file.Files.lines(java.nio.file.Path.of("subset"))) {
                models = rows.map(line -> JsonParser.parseString(line).getAsJsonObject()).toList();
            }
        }
        for (var source : models) {
            var textures = new HashMap<String,String>();
            List<BlockElement> parts = List.of();
            for (int level = 0; source != null; level++) {
                if (level > 32) throw new IllegalArgumentException("parent cycle");
                if (source.has("textures")) source.getAsJsonObject("textures").entrySet().forEach(
                        e -> textures.putIfAbsent(e.getKey(), e.getValue().getAsString()));
                if (parts.isEmpty() && source.has("elements"))
                    parts = parents.computeIfAbsent(source, CheckPool::elements);
                source = source.has("parent") ? sources.get(source.get("parent").getAsString()) : null;
            }
            if (!parts.isEmpty()) visitor.visit(parts, textures);
        }
        return models.size();
    }

    private static void bake(String file) throws Exception {
        var result = new ArrayList<BakedQuad[]>();
        class Totals { long digest; int faces; }
        var totals = new Totals();
        int files = visitModels(file, (parts, textures) -> {
            var builder = new Builder(true, true, true, null, null);
            var output = (List<?>) FACES.get(builder);
            for (var part : parts) for (var entry : part.faces.entrySet()) {
                var attr = entry.getValue();
                var sprite = resolve(attr.texture(), textures);
                var q = BAKER.bakeQuad(part.from, part.to, attr, sprite, entry.getKey(), IDENTITY, part.rotation, part.shade);
                int[] original = q.getVertices().clone();
                builder.addUnculledFace(q);
                var stored = (BakedQuad) output.getLast();
                assert Arrays.equals(original, stored.getVertices());
                assert stored.getVertices() == q.getVertices() && stored.getSprite() == sprite;
                assert stored.getDirection() == q.getDirection() && stored.getTintIndex() == q.getTintIndex();
                assert stored.isShade() == q.isShade() && stored.hasAmbientOcclusion() == q.hasAmbientOcclusion();
                totals.digest = 31 * totals.digest + Arrays.hashCode(stored.getVertices());
                totals.faces++;
            }
            result.add(output.toArray(BakedQuad[]::new));
        });
        models = result.toArray(BakedQuad[][]::new);
        System.out.printf("files=%d baked=%d tiles=%d faces=%d digest=%x%n",
                files, models.length, TILES.size(), totals.faces, totals.digest);
        assert files == 12109 && totals.faces == 471450 && models.length == 11903;
        assert totals.digest == (PLACED ? 0x6d60c50b8cd8ca70L : 0x595469788b72abdcL);
    }

    private static int unique() {
        var ids = Collections.newSetFromMap(new IdentityHashMap<int[], Boolean>());
        for (var model : models) if (model != null)
            for (var q : model) ids.add(q.getVertices());
        return ids.size();
    }

    private static int faces() {
        var ids = Collections.newSetFromMap(new IdentityHashMap<BakedQuad, Boolean>());
        for (var model : models) if (model != null) Collections.addAll(ids, model);
        return ids.size();
    }

    // Vary hit rate without timing JSON parsing or GPU work. A fresh builder every 32 faces.
    private static volatile Object sink;

    private static void batch(BakedQuad[] sources) {
        int i = 0;
        while (i < sources.length) {
            var b = new Builder(true, true, true, null, null);
            for (int j = 0; j < 32; j++) {
                var q = sources[i++];
                b.addUnculledFace(new BakedQuad(q.getVertices().clone(), q.getTintIndex(), q.getDirection(),
                        q.getSprite(), q.isShade(), q.hasAmbientOcclusion()));
            }
            sink = b;
        }
    }

    private static void timings(boolean distinct) throws Exception {
        var tile = new TextureAtlasSprite(1);
        var sources = new BakedQuad[32768];
        for (int i = 0; i < sources.length; i++) {
            var data = new int[32];
            data[3] = distinct ? i : i % 256;
            sources[i] = new BakedQuad(data, -1, Direction.NORTH, tile, true);
        }
        reset();
        for (int i = 0; i < 4; i++) batch(sources);
        var clock = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        long[] cpu = new long[7], allocation = new long[7];
        for (int i = 0; i < cpu.length; i++) {
            long startBytes = clock.getCurrentThreadAllocatedBytes();
            long start = clock.getCurrentThreadCpuTime();
            batch(sources);
            cpu[i] = clock.getCurrentThreadCpuTime() - start;
            allocation[i] = clock.getCurrentThreadAllocatedBytes() - startBytes;
        }
        Arrays.sort(cpu);
        Arrays.sort(allocation);
        System.out.printf("distinct=%s inserts=%d medianCpuMs=%.3f medianMiB=%.3f%n",
                distinct, sources.length, cpu[3] / 1e6, allocation[3] / 1048576d);
        sink = null;
        reset();
    }

    public static void main(String[] args) throws Exception {
        boolean trial = args[0].equals("faces") || args[0].equals("both") || args[0].equals("packedShared");
        if (args[0].equals("extra")) {
            var tile = new TextureAtlasSprite(0);
            var first = insert(face(tile, 0), true);
            var second = insert(face(tile, 0), false);
            assert first.getVertices() == second.getVertices() && first != second;
            System.out.println("PASS unknown face field retains separate faces");
            return;
        }
        verify(trial);
        var clock = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        long allocation = clock.getCurrentThreadAllocatedBytes();
        long cpu = clock.getCurrentThreadCpuTime();
        long start = System.nanoTime();
        boolean packed = args[0].startsWith("packed");
        bake(args[1]);
        System.out.printf("bakeMs=%.1f cpuMs=%.1f faceBytes=%d weakBytes=%d%n", (System.nanoTime() - start) / 1e6,
                (clock.getCurrentThreadCpuTime() - cpu) / 1e6, Sizes.size(models[0][0]), Sizes.size(new WeakReference<>(null)));
        assert Sizes.size(models[0][0]) == (packed ? 40 : 48);
        System.out.printf("allocation=%.3f MiB%n",(clock.getCurrentThreadAllocatedBytes()-allocation)/1048576d);
        if (Boolean.getBoolean("test.faceBytes")) CheckFaceBytes.check(models);
        for (int keep : new int[]{models.length, 1000, 0}) {
            Arrays.fill(models, keep, models.length, null);
            int vertices = unique(), faces = faces();
            if (keep == models.length) {
                assert vertices == 26490;
                assert trial ? faces < 120000 : faces == 471450;
            }
            System.out.printf("%s models=%d unique=%d faces=%d heap=%.3f MiB%n",
                    args[0], keep, vertices, faces, used() / 1048576d);
        }
        reset();
        System.out.printf("%s reset=%.3f MiB%n", args[0], used() / 1048576d);
        timings(false);
        timings(true);
    }
}
