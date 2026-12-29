import com.cybersicilian.exile_core.budget.RecipeText;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.google.gson.*;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.GsonHelper;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

public final class CheckDataText {
    static final Gson GSON = new Gson();
    static final String CLASS = "net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener";
    static final com.sun.management.ThreadMXBean CPU = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    static void transform(String mode, boolean save, boolean shared) throws Exception {
        String file = CLASS.replace('.', '/') + ".class";
        var sources = ClassLoader.getSystemResources(file);
        if (!save) sources.nextElement(); // Skip saved transformation when generating MixinExtras helpers.
        try (var raw = sources.nextElement().openStream()) {
            var configs = shared ? new String[]{"reader.json", "text.json"} : new String[]{"reader.json"};
            var bytes = OfflineMixin.start(configs).transformClassBytes(CLASS, CLASS, raw.readAllBytes());
            var node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            int opened = 0, cleared = 0, pooled = 0;
            for (var m : node.methods) for (var i : m.instructions) if (i instanceof MethodInsnNode c) {
                if (c.owner.endsWith("/RetainedResourceReaders") && c.name.equals("open")) opened++;
                if (c.owner.endsWith("/RetainedResourceReaders") && c.name.equals("clearRetained")) cleared++;
                if (c.owner.endsWith("/RecipeText") && c.name.equals("read")) pooled++;
            }
            assert opened == 1 && cleared >= 1 && pooled == (shared ? 1 : 0) : List.of(opened, cleared, pooled);
            if (save) {
                var path = Path.of(mode, file);
                Files.createDirectories(path.getParent());
                Files.write(path, bytes);
            }
        }
    }

    static long live() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    // Previous hook used a second tree on recipe map insertion. Do not retain the pool after the scan.
    static class Control extends HashMap<ResourceLocation, JsonElement> {
        RecipeText pool = new RecipeText();
        @Override public JsonElement put(ResourceLocation id, JsonElement value) {
            return super.put(id, pool.compact(value));
        }
    }

    static ResourceManager resources(Map<ResourceLocation, Resource> files) {
        return (ResourceManager) Proxy.newProxyInstance(CheckDataText.class.getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("listResources")) throw new AssertionError(method);
                    return files;
                });
    }

    static void scan(List<ZipFile> jars, String directory, boolean shared) throws Exception {
        var pack = InstalledAssets.pack("test");
        var files = new LinkedHashMap<ResourceLocation, Resource>();
        var prefix = directory + "/";
        for (var jar : jars) {
            for (var e : Collections.list(jar.entries())) {
                String path = e.getName();
                if (!path.startsWith("data/") || !path.endsWith(".json")) continue;
                int split = path.indexOf('/', 5);
                if (split < 0 || !path.startsWith(prefix, split + 1)) continue;
                var key = ResourceLocation.fromNamespaceAndPath(path.substring(5, split), path.substring(split + 1));
                files.put(key, new Resource(pack, () -> jar.getInputStream(e)));
            }
        }
        var manager = resources(files);
        long before = live();
        long start = CPU.getCurrentThreadAllocatedBytes();
        Map<ResourceLocation, JsonElement> result = !shared && directory.equals("recipe") ? new Control() : new HashMap<>();
        SimpleJsonResourceReloadListener.scanDirectory(manager, directory, GSON, result);
        if (result instanceof Control control) control.pool = null;
        long allocated = CPU.getCurrentThreadAllocatedBytes() - start;
        long retained = live() - before;
        assert !files.isEmpty() && result.size() == files.size() : result.size() + " / " + files.size();
        for (var e : files.entrySet()) {
            var key = e.getKey();
            var id = key.withPath(key.getPath().substring(prefix.length(), key.getPath().length() - 5));
            try (var reader = e.getValue().openAsReader()) {
                var expected = GsonHelper.fromJson(GSON, reader, JsonElement.class);
                assert expected.toString().equals(result.get(id).toString()) : id;
            }
        }
        System.out.printf("compact=%s shared=%s directory=%s files=%d allocated=%d retained=%d%n",
                Boolean.getBoolean("exilecraft.compact"), shared, directory, files.size(), allocated, retained);
    }

    static String parse(String text, RecipeText pool) {
        try {
            var source = new StringReader(text);
            var result = pool == null ? GsonHelper.fromJson(GSON, source, JsonElement.class) : pool.read(GSON, source);
            return "ok " + result;
        } catch (RuntimeException e) {
            return e.getClass().getName() + " " + e.getMessage();
        }
    }

    static void checks(boolean shared) {
        var pool = new RecipeText();
        var samples = List.of("null", "3", "[]", "{}", "true false",
                "[true,false,0,-0,1.00,1e+3,0.000001,9007199254740993,123456789012345678901234567890123456789]",
                "{\"Aa\":\"a\",\"BB\":\"b\",\"Aa\":\"last\",\"emoji\":\"💎\",\"escape\":\"a\\nb\"}",
                "{\"" + "k".repeat(150) + "\":\"" + "v".repeat(320) + "\"}",
                "[".repeat(128) + "false" + "]".repeat(128), "\ufeff{\"type\":\"test\"}",
                "", " ", "[1,]", "{bad:1}", "[null", "{\"x\":}", "/*comment*/true", "NaN", "01",
                "\"unterminated", "{\"a\":1,\"b\":[1,2,3}", "[\"\\q\"]");
        for (var sample : samples) {
            var expected = parse(sample, null);
            var actual = parse(sample, pool);
            assert expected.equals(actual) : sample + " -> " + actual + " vs " + expected;
        }
        var text = "{\"key\":[\"test\",true,1.00]}";
        var pack = InstalledAssets.pack("checks");
        for (var dir : List.of("recipe", "loot_table", "advancement", "other")) {
            var files = new LinkedHashMap<ResourceLocation, Resource>();
            for (int i = 0; i < 2; i++) files.put(ResourceLocation.parse("test:" + dir + "/" + i + ".json"),
                    new Resource(pack, () -> new ByteArrayInputStream(text.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
            JsonElement prior = null;
            for (int reload = 0; reload < 2; reload++) {
                var result = new HashMap<ResourceLocation, JsonElement>();
                SimpleJsonResourceReloadListener.scanDirectory(resources(files), dir, GSON, result);
                var one = result.get(ResourceLocation.parse("test:0")).getAsJsonObject();
                var two = result.get(ResourceLocation.parse("test:1")).getAsJsonObject();
                boolean active = shared && !dir.equals("other");
                assert (one.keySet().iterator().next() == two.keySet().iterator().next()) == active;
                var array = one.getAsJsonArray("key");
                var other = two.getAsJsonArray("key");
                assert prior != array.get(0) && (array.get(0) == other.get(0)) == active;
                boolean scalars = active && dir.equals("recipe") && Boolean.getBoolean("exilecraft.experiment.recipeScalars");
                assert (array.get(1) == other.get(1)) == scalars;
                assert (array.get(2) == other.get(2)) == scalars;
                prior = array.remove(0);
                one.remove("key");
                assert two.toString().equals(text);
            }
        }
        System.out.println("Checked " + samples.size() + " parser cases, independent edits, reload, pooled keys and fallback");
    }

    // Direct parser parity across every matching entry, including lower priority packs and broken input.
    static void all(Path mods) throws Exception {
        var pools = new HashMap<String, RecipeText>();
        var files = new TreeMap<String, Integer>();
        int failures = 0;
        try (var listing = Files.list(mods)) {
            for (var path : listing.sorted().toList()) {
                if (!path.toString().endsWith(".jar")) continue;
                try (var jar = new ZipFile(path.toFile())) {
                    var entries = jar.entries();
                    while (entries.hasMoreElements()) {
                        var entry = entries.nextElement();
                        String name = entry.getName();
                        if (!name.startsWith("data/") || !name.endsWith(".json")) continue;
                        String[] parts = name.split("/", 4);
                        if (parts.length != 4 || !RecipeText.supports(parts[2])) continue;
                        try (var input = jar.getInputStream(entry)) {
                            var source = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                            var expected = parse(source, null);
                            var actual = parse(source, pools.computeIfAbsent(parts[2], RecipeText::new));
                            assert expected.equals(actual) : path.getFileName() + " " + name;
                            if (!expected.startsWith("ok ")) failures++;
                            files.merge(parts[2], 1, Integer::sum);
                        }
                    }
                }
            }
        }
        assert files.keySet().equals(Set.of("recipe", "advancement", "loot_table"));
        System.out.println("Matched " + files + " including " + failures + " matching parser errors");
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("all")) { all(Path.of(args[1])); return; }
        boolean shared = args[0].equals("shared");
        boolean save = args[1].equals("weave");
        transform(args[0], save, shared);
        if (save) return;
        checks(shared);
        if (args[1].equals("checks")) return;
        var jars = new ArrayList<ZipFile>();
        try (var listing = Files.list(Path.of(args[1]))) {
            for (var path : listing.sorted().toList()) {
                if (path.getFileName().toString().matches("(createdeco-|create-1\\.|Design-n-Decor-|Quark-|botania-|"
                        + "exile_core|decocraft-|goety-|garnished-|NeoTinkers-|ImmersiveEngineering-).*\\.jar"))
                    jars.add(new ZipFile(path.toFile()));
            }
            for (String directory : List.of("recipe", "advancement", "loot_table")) scan(jars, directory, shared);
        } finally {
            for (var jar : jars) jar.close();
        }
    }
}
