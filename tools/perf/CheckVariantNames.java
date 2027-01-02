package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.mixin.compat.modernfix.ResourceAccess;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.Resource;

/** Check the exact names and the real frozen-listing API, including collisions and fresh reloads. */
public final class CheckVariantNames {
    private static final String MODELS = "models/", STATES = "blockstates/", JSON = ".json";
    private static final Method SIZE;
    private static final com.sun.management.ThreadMXBean THREADS =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    static {
        try {
            SIZE = Class.forName("Sizes").getMethod("size", Object.class);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private static long bytes(Object value) throws ReflectiveOperationException {
        return (Long) SIZE.invoke(null, value);
    }

    private static long retained(VariantNames names) throws ReflectiveOperationException {
        var backing = String.class.getDeclaredField("value");
        backing.setAccessible(true);
        long bytes = bytes(names);
        for (String field : List.of("stems", "tails", "data")) {
            var f = VariantNames.class.getDeclaredField(field);
            f.setAccessible(true);
            var value = f.get(names);
            if (value instanceof String[] words) {
                if (words.length == 0) continue;
                for (var word : words) bytes += bytes(word) + bytes(backing.get(word));
            }
            bytes += bytes(value);
        }
        return bytes;
    }

    private static long check(String prefix, List<ResourceLocation> paths, boolean enabled) throws Exception {
        System.setProperty("exilecraft.optimize.variantPaths", Boolean.toString(enabled));
        var plan = new VariantNames.Builder(paths.size(), prefix.length(), JSON.length(), prefix.equals(MODELS));
        long start = THREADS.getCurrentThreadCpuTime();
        long allocated = THREADS.getThreadAllocatedBytes(Thread.currentThread().threadId());
        for (var id : paths) plan.count(id.getPath());
        var names = plan.allocate();
        var offsets = new int[paths.size() + 1];
        for (int i = 0; i < paths.size(); i++) offsets[i + 1] = plan.write(names, offsets[i], paths.get(i).getPath());
        long build = THREADS.getCurrentThreadCpuTime() - start;
        allocated = THREADS.getThreadAllocatedBytes(Thread.currentThread().threadId()) - allocated;
        var data = VariantNames.class.getDeclaredField("data");
        data.setAccessible(true);
        assert offsets[paths.size()] == ((byte[]) data.get(names)).length;
        for (int i = 0; i < paths.size(); i++) {
            String path = paths.get(i).getPath();
            assert path.equals(names.path(prefix, JSON, offsets[i], offsets[i + 1])) : path;
            // Include same-length wrong tails, swapped material prefixes and truncated keys.
            int end = path.length() - JSON.length();
            String wrong = path.substring(0, end) + "a.json";
            assert !names.matches(offsets[i], offsets[i + 1], wrong, prefix.length(), end + 1);
            if (end > prefix.length()) {
                String other = path.substring(0, end - 1) + (path.charAt(end - 1) == 'z' ? 'x' : 'z') + JSON;
                assert !names.matches(offsets[i], offsets[i + 1], other, prefix.length(), end);
            }
        }
        long[] times = new long[7];
        for (int trial = 0; trial < times.length; trial++) {
            start = THREADS.getCurrentThreadCpuTime();
            for (int i = 0; i < paths.size(); i++) {
                String path = paths.get(i).getPath();
                if (!names.matches(offsets[i], offsets[i + 1], path, prefix.length(), path.length() - JSON.length()))
                    throw new AssertionError(path);
            }
            times[trial] = THREADS.getCurrentThreadCpuTime() - start;
        }
        Arrays.sort(times);
        long result = retained(names);
        System.out.printf("%s enabled=%s ids=%d bytes=%d buildUs=%d allocated=%d lookupUs=%d%n",
                prefix, enabled, paths.size(), result, build / 1000, allocated, times[3] / 1000);
        return result;
    }

    private static void listing(String prefix, List<ResourceLocation> paths, String label) throws Exception {
        Collections.shuffle(paths, new Random(3865));
        System.out.println("listing " + label);
        long before = check(prefix, paths, false);
        long after = check(prefix, paths, true);
        if (label.equals("release")) assert after < before : prefix;
        if (paths.size() < 4096) return;
        if (prefix.equals(STATES)) {
            var frozen = Collections.unmodifiableSet(new LinkedHashSet<>(paths));
            var indexed = ModelFiles.compactStates(frozen);
            assert indexed != frozen && indexed.size() == frozen.size();
            assert Arrays.equals(frozen.toArray(), indexed.toArray());
            for (var key : frozen) assert indexed.contains(key);
        } else {
            var root = Path.of("sample");
            var pack = new PathPackResources(new PackLocationInfo(label, null, null, Optional.empty()), root);
            var frozen = new LinkedHashMap<ResourceLocation, Resource>();
            for (var key : paths) frozen.put(key, new Resource(pack, new ModelFile(root, key.getPath())));
            var indexed = ModelFiles.compact(Collections.unmodifiableMap(frozen));
            assert indexed.size() == frozen.size() && Arrays.equals(frozen.keySet().toArray(), indexed.keySet().toArray());
            for (var key : frozen.keySet()) {
                var value = indexed.get(key);
                assert value.source() == pack && value != frozen.get(key);
                var file = (ModelFile) ((ResourceAccess) value).exile$modelStream();
                assert file.root() == root && file.path().equals(key.getPath());
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (!CheckVariantNames.class.desiredAssertionStatus()) throw new AssertionError("require -ea");
        var edge = new ArrayList<ResourceLocation>();
        for (String name : List.of("", "block/", "item/", "block//", "ac0", "aan", "___", "a./", "a".repeat(512)))
            edge.add(ResourceLocation.parse("sample:models/" + name + JSON));
        for (int i = 0; i < 5000; i++) {
            // Same String hash. A colliding token must remain exact even when both words repeat.
            String wood = (i % 2 == 0 ? "aan" : "ac0") + "identical";
            String side = i % 3 == 0 ? "red" : "blue";
            edge.add(ResourceLocation.parse("test" + i + ":models/block/" + wood + "_furniture_" + side + JSON));
            edge.add(ResourceLocation.parse("test" + i + ":models/thing_" + "a".repeat(129) + JSON));
        }
        listing(MODELS, edge, "edges");
        for (String arg : args) {
            Path root = Path.of(arg);
            var models = new ArrayList<ResourceLocation>();
            var states = new ArrayList<ResourceLocation>();
            for (String line : Files.readAllLines(root.resolve("paths"))) {
                var id = ResourceLocation.parse(line);
                if (id.getPath().startsWith(STATES)) states.add(id);
                else if (id.getPath().startsWith(MODELS)) models.add(id);
                else throw new AssertionError(id);
            }
            listing(MODELS, models, root.getFileName().toString());
            listing(STATES, states, root.getFileName().toString());
        }
        System.out.println("PASS model and state variant tags");
    }
}
