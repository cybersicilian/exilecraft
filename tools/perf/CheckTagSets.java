import com.cybersicilian.exile_core.client.perf.TagBindings;
import com.mojang.serialization.Lifecycle;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.*;
import net.minecraft.tags.TagKey;

/** Replay actual NeoForge registration, tag binding and rebind. No game or network startup. */
public final class CheckTagSets {
    private final ResourceKey<Registry<Object>> root;
    private final MappedRegistry<Object> registry;
    private final Map<String, Holder.Reference<Object>> entries = new HashMap<>();
    private final Map<TagKey<Object>, List<Holder<Object>>> tags = new LinkedHashMap<>();
    private final Map<Holder.Reference<Object>, List<TagKey<Object>>> expected = new IdentityHashMap<>();
    private static final ThreadMXBean MEMORY = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final Field TAGS;

    static {
        try {
            TAGS = Holder.Reference.class.getDeclaredField("tags");
            TAGS.setAccessible(true);
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }

    private CheckTagSets(String kind) {
        root = ResourceKey.createRegistryKey(ResourceLocation.parse("fixture:" + kind));
        registry = new MappedRegistry<>(root, Lifecycle.stable());
    }

    private Holder.Reference<Object> register(String id) {
        return entries.computeIfAbsent(id, key -> {
            var ref = registry.register(ResourceKey.create(root, ResourceLocation.parse(key)), new Object(), RegistrationInfo.BUILT_IN);
            expected.put(ref, new ArrayList<>());
            return ref;
        });
    }

    private void read(Path path, String kind) throws Exception {
        try (var lines = Files.newBufferedReader(path)) {
            for (String line; (line = lines.readLine()) != null;) {
                if (!line.startsWith(kind + "\t")) continue;
                String[] fields = line.split("\t");
                var tag = TagKey.create(root, ResourceLocation.parse(fields[1]));
                var members = new ArrayList<Holder<Object>>();
                for (int i = 2; i < fields.length; i++) {
                    var ref = register(fields[i]);
                    members.add(ref);
                    expected.get(ref).add(tag);
                }
                tags.put(tag, members);
            }
        }
        if (tags.isEmpty()) throw new AssertionError("Missing " + kind + " workload");
    }

    private static long heap() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    private void measure(boolean shared, String kind) throws Exception {
        // Warm up the registry and keep named tags allocated on both sides of the measurement.
        registry.bindTags(tags);
        registry.resetTags();
        long before = heap();
        long start = MEMORY.getCurrentThreadAllocatedBytes();
        registry.bindTags(tags);
        long allocated = MEMORY.getCurrentThreadAllocatedBytes() - start;
        long retained = heap() - before;
        var snapshots = Collections.newSetFromMap(new IdentityHashMap<>());
        for (var e : expected.entrySet()) {
            var ref = e.getKey();
            snapshots.add(TAGS.get(ref));
            var actual = ref.tags().iterator();
            for (var tag : Set.copyOf(e.getValue())) {
                assert actual.next() == tag && ref.is(tag);
            }
            assert !actual.hasNext();
        }
        for (var e : tags.entrySet()) assert registry.getTag(e.getKey()).orElseThrow().stream().toList().equals(e.getValue());
        System.out.printf(Locale.ROOT, "%s %s holders=%d tags=%d sets=%d allocated=%.2f MiB retained=%.2f MiB%n",
                shared ? "shared" : "stock", kind, entries.size(), tags.size(), snapshots.size(),
                allocated / 1048576d, retained / 1048576d);
        if (shared) assert snapshots.size() < entries.size() : "no reuse";
        registry.resetTags();
        for (var e : entries.values()) assert e.tags().findAny().isEmpty();
    }

    private void guards(boolean shared) throws Exception {
        var a = register("fixture:a");
        var b = register("fixture:b");
        var c = register("fixture:c");
        var x = TagKey.create(root, ResourceLocation.parse("fixture:x"));
        var y = TagKey.create(root, ResourceLocation.parse("fixture:y"));
        var same = new TagKey<>(root, x.location());
        tags.put(x, List.of(a, a, b, b));
        tags.put(y, List.of(a, b));
        registry.bindTags(tags);
        var old = TAGS.get(a);
        assert (old == TAGS.get(b)) == shared;
        assert a.tags().count() == 2 && b.tags().count() == 2 && c.tags().findAny().isEmpty();
        try {
            ((Set<?>) old).clear();
            throw new AssertionError("mutable snapshot");
        } catch (UnsupportedOperationException expected) {}
        var replacement = new IdentityHashMap<TagKey<Object>, List<Holder<Object>>>();
        replacement.put(x, List.of(a));
        replacement.put(same, List.of(b));
        replacement.put(y, List.of(c));
        registry.bindTags(replacement);
        assert a.tags().findFirst().orElseThrow() == x;
        assert b.tags().findFirst().orElseThrow() == same;
        assert ((Set<?>) old).size() == 2 && c.is(y) && !a.is(y);
        registry.bindTags(tags);
        assert TAGS.get(a) != old && a.is(y) && !c.is(y);
        var foreign = new CheckTagSets("other").register("fixture:other");
        try {
            registry.bindTags(Map.of(x, List.of(foreign)));
            throw new AssertionError("foreign holder was accepted");
        } catch (IllegalStateException expected) {}
        assert a.is(y);
    }

    /** Force a home-slot collision without treating equal but distinct references as identical. */
    private static void collisions() {
        var batch = new TagBindings<Object, Object>(16);
        var first = new Object[16];
        for (int i = 0; i < 17; i++) {
            Object x = new Object();
            int hash = 31 + System.identityHashCode(x);
            int slot = (hash ^ (hash >>> 16)) & 15;
            if (first[slot] == null) {
                first[slot] = x;
                continue;
            }
            Object y = first[slot];
            var xs = TagBindings.row(batch);
            var ys = TagBindings.row(batch);
            var more = TagBindings.row(batch);
            xs.add(x);
            ys.add(y);
            more.add(x);
            var saved = TagBindings.snapshot(xs);
            assert TagBindings.snapshot(ys).contains(y) && !saved.contains(y);
            assert TagBindings.snapshot(more) == saved;
            return;
        }
        throw new AssertionError("missing collision");
    }

    public static void main(String... args) throws Exception {
        boolean shared = !args[0].equals("stock");
        if (args[0].equals("shared")) collisions();
        new CheckTagSets("guards").guards(shared);
        for (String kind : List.of("item", "block")) {
            var fixture = new CheckTagSets(kind);
            fixture.read(Path.of(args[1]), kind);
            fixture.measure(shared, kind);
        }
    }
}
