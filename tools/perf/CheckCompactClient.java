import com.cybersicilian.exile_core.client.perf.DeferredHashMap;
import com.cybersicilian.exile_core.client.perf.PackedLocations;
import com.cybersicilian.exile_core.client.perf.SkySample;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Spliterator;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.CubicSampler;
import net.minecraft.world.phys.Vec3;

/** Offline regression checks. Run with Java 21, assertions and the NeoForge development classpath. */
public final class CheckCompactClient {
    private static void readOnly(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Index must be immutable");
        } catch (UnsupportedOperationException expected) {
            // The original index is unmodifiable, including its iterator.
        }
    }

    private static void locations() throws Exception {
        var paths = new LinkedHashSet<ResourceLocation>();
        for (int i = 0; i < 4095; i++)
            paths.add(ResourceLocation.fromNamespaceAndPath("ns" + (i / 3 % 2), "a/" + i + ".png"));
        assert PackedLocations.snapshot(paths) == null;
        paths.add(ResourceLocation.fromNamespaceAndPath("a", "x".repeat(65535)));
        assert PackedLocations.snapshot(new LinkedHashSet<>(paths) {}) == null;
        var invalid = new LinkedHashSet<>(paths);
        invalid.add(null);
        assert PackedLocations.snapshot(invalid) == null;
        invalid.remove(null);
        invalid.add(ResourceLocation.fromNamespaceAndPath("a", "x".repeat(65536)));
        assert PackedLocations.snapshot(invalid) == null;
        var expected = List.copyOf(paths);
        var snapshot = PackedLocations.snapshot(paths);
        paths.clear(); // No source or mutable pack dependency may survive the reload.
        assert snapshot != null && snapshot.size() == expected.size();
        readOnly(snapshot::clear);
        var start = new CountDownLatch(1);
        Callable<ResourceLocation> query = () -> {
            if (!start.await(5, TimeUnit.SECONDS)) throw new AssertionError("Timed out");
            assert snapshot.stream().toList().equals(expected);
            return snapshot.iterator().next();
        };
        try (var pool = Executors.newFixedThreadPool(4)) {
            var readers = IntStream.range(0, 12).mapToObj(i -> pool.submit(query)).toList();
            start.countDown();
            for (var reader : readers)
                assert reader.get(10, TimeUnit.SECONDS) == snapshot.iterator().next();
        }
        assert snapshot.spliterator().hasCharacteristics(Spliterator.ORDERED | Spliterator.DISTINCT);
        assert snapshot.contains(expected.getLast());
        assert snapshot.equals(new LinkedHashSet<>(expected));
        var iterator = snapshot.iterator();
        iterator.next();
        readOnly(iterator::remove);
        readOnly(() -> snapshot.remove(expected.getFirst()));
        readOnly(() -> snapshot.add(expected.getFirst()));
    }

    private static void attributes() {
        var a = new DeferredHashMap<String, Integer>();
        var b = new DeferredHashMap<String, Integer>();
        assert a.size() == 0 && a.isEmpty() && !a.containsKey("a") && !a.containsValue(42);
        assert a.get("a") == null && a.getOrDefault("a", 42) == 42;
        var keys = a.keySet();
        var entries = a.entrySet();
        var values = a.values();
        a.put("a", 40);
        a.merge("a", 2, Integer::sum);
        assert keys.contains("a") && values.contains(42);
        entries.iterator().next().setValue(19);
        assert a.equals(Map.of("a", 19)) && b.isEmpty();
        a.clear();
        a.put(null, null);
        assert keys.contains(null) && values.contains(null) && a.getOrDefault(null, 3) == null;
        keys.remove(null);
        assert a.isEmpty() && entries.isEmpty();
        a.computeIfAbsent("b", key -> 7);
        assert entries.contains(Map.entry("b", 7));
    }

    private static void patches() {
        var empty = Reference2ObjectMaps.<String, Integer>emptyMap();
        var a = new Reference2ObjectArrayMap<>(empty);
        var b = new Reference2ObjectArrayMap<String, Integer>();
        var key = new String("same");
        var other = new String("same");
        assert key != other && a.defaultReturnValue() == b.defaultReturnValue();
        for (var map : List.of(a, b)) {
            assert map.isEmpty();
            map.put(key, 1);
            assert map.get(other) == null;
            map.put(other, 2);
            assert map.size() == 2 && map.get(key) == 1 && map.get(other) == 2;
        }
        a.clear();
        assert b.size() == 2 && empty.isEmpty();
    }

    private static final class Trace implements CubicSampler.Vec3Fetcher {
        final int[] coordinates = new int[216 * 3];
        int count;

        @Override public Vec3 fetch(int x, int y, int z) {
            coordinates[count++] = x;
            coordinates[count++] = y;
            coordinates[count++] = z;
            if (count % 33 == 0) return new Vec3(x, y, z) {
                @Override public Vec3 scale(double k) { return new Vec3(z * k + 1, x * k, y * k - 2); }
            };
            return Vec3.fromRGB24((x * 31013 + y) * 31 + z);
        }
    }

    private static void sky(Vec3 point) {
        var before = new Trace();
        var after = new Trace();
        var want = CubicSampler.gaussianSampleVec3(point, before);
        var got = SkySample.blend(point, after);
        assert before.count == 648 && after.count == 648 && Arrays.equals(before.coordinates, after.coordinates);
        assert Double.doubleToRawLongBits(want.x) == Double.doubleToRawLongBits(got.x);
        assert Double.doubleToRawLongBits(want.y) == Double.doubleToRawLongBits(got.y);
        assert Double.doubleToRawLongBits(want.z) == Double.doubleToRawLongBits(got.z);
    }

    public static void main(String[] args) throws Exception {
        if (!CheckCompactClient.class.desiredAssertionStatus()) throw new IllegalStateException("Pass -ea");
        locations();
        attributes();
        patches();
        sky(Vec3.ZERO);
        sky(new Vec3(-0.0, 1, -1));
        var random = new Random(3709);
        for (int i = 0; i < 512; i++)
            sky(new Vec3(random.nextDouble(-3e7, 3e7), random.nextDouble(-256, 384), random.nextDouble(-3e7, 3e7)));
        System.out.println("PASS ordered immutable snapshot, live map views, patch ownership and 514 exact sky paths");
    }
}
