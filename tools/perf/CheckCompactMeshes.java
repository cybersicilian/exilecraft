import com.cybersicilian.exile_core.client.perf.ExactFloats;
import com.cybersicilian.exile_core.client.perf.PackedMeshes;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

/** Exercises the vertex storage and parse contracts without loading a game or a third-party mod. */
public final class CheckCompactMeshes {
    private static void checkNumber(ExactFloats cache, String text) {
        assert Float.floatToRawIntBits(Float.parseFloat(text)) == Float.floatToRawIntBits(cache.parse(text));
    }

    private static void numbers() {
        var cache = new ExactFloats();
        var edge = List.of("NaN", "0", "-0", "+0.0", "2e3000", "-Infinity", "1.4e-45", "3.4028235E38",
                "0x1.ffffffffp1", " 1.50F ");
        var random = new Random(3709);
        var previous = new HashMap<Integer, String>();
        int collisions = 0;
        for (int i = 0; i < 10000; i++) {
            var key = i % 7 == 0 ? edge.get(i / 7 % edge.size()) : Float.toString(Float.intBitsToFloat(random.nextInt()));
            int hash = key.hashCode();
            String other = previous.put((hash ^ (hash >>> 16)) & 255, key);
            checkNumber(cache, key);
            checkNumber(cache, key);
            if (other != null && !other.equals(key)) {
                collisions++;
                checkNumber(cache, other);
                checkNumber(cache, key);
            }
        }
        assert collisions > 7000;
        for (int i = 0; i < 2; i++) {
            try {
                cache.parse("invalid");
                throw new AssertionError("Invalid numbers must still fail to parse");
            } catch (NumberFormatException expected) {
                // A failed conversion cannot populate a cache entry.
            }
        }
    }

    private static void bits(float[] before, float[] after) {
        assert before.length == after.length;
        for (int i = 0; i < before.length; i++)
            assert Float.floatToRawIntBits(before[i]) == Float.floatToRawIntBits(after[i]);
    }

    private static void rows() throws Exception {
        assert PackedMeshes.pack(null, 1) == null;
        assert PackedMeshes.pack(new float[255], 1) == null;
        assert PackedMeshes.pack(new float[8192], 3) == null;
        assert PackedMeshes.pack(new float[300001], 1) == null;
        var random = new Random(42);
        var noise = new float[8192];
        for (int i = 0; i < noise.length; i++) noise[i] = Float.intBitsToFloat(random.nextInt());
        assert PackedMeshes.pack(noise, 1) == null;
        for (int distinct : new int[]{4, 255, 256, 257, 1000}) {
            float[] data = new float[36000];
            var values = new float[distinct];
            for (int i = 0; i < values.length; i++) values[i] = Float.intBitsToFloat(random.nextInt());
            values[0] = -0f;
            values[1] = 0f;
            values[2] = Float.intBitsToFloat(0x7fc10011);
            values[3] = Float.MIN_VALUE;
            for (int i = 0; i < data.length; i++) data[i] = values[i % distinct];
            var packed = PackedMeshes.pack(data, 9);
            assert packed != null;
            var start = new CountDownLatch(1);
            Callable<float[]> read = () -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new AssertionError("Timed out");
                return packed.read();
            };
            try (var pool = Executors.newFixedThreadPool(4)) {
                var tasks = IntStream.range(0, 8).mapToObj(i -> pool.submit(read)).toList();
                start.countDown();
                var first = tasks.getFirst().get(10, TimeUnit.SECONDS);
                for (var task : tasks) assert task.get(10, TimeUnit.SECONDS) == first;
                bits(data, first);
                assert first != data;
            }
            var jobs = new ArrayDeque<Runnable>();
            for (int i = 0; i < 300; i++) PackedMeshes.tick(job -> { throw new RejectedExecutionException(); });
            for (int i = 0; i < 500; i++) PackedMeshes.tick(jobs::add);
            assert jobs.size() == 1;
            var current = packed.read();
            jobs.remove().run(); // Reopened before queued work started.
            assert packed.read() == current;
            for (int i = 0; i < 400; i++) PackedMeshes.tick(Runnable::run);
            assert packed.read() == current; // A caller still holds the old array.
            bits(data, packed.read());
        }
    }

    private static void uploads() throws Exception {
        var live = PackedMeshes.class.getDeclaredField("live");
        live.setAccessible(true);
        var packed = PackedMeshes.pack(new float[3600], 9);
        var held = packed.upload();
        assert live.get(packed) == null && held == packed.upload();
        assert held == packed.read() && held == packed.upload();
        var jobs = new ArrayDeque<Runnable>();
        for (int i = 0; i < 39; i++) PackedMeshes.tick(jobs::add);
        assert jobs.isEmpty();
        PackedMeshes.tick(jobs::add);
        assert held == packed.read();
        jobs.remove().run();
        assert live.get(packed) == held;
        assert held == packed.upload() && held == packed.read(); // same tick CPU use wins
        for (int i = 0; i < 299; i++) PackedMeshes.tick(Runnable::run);
        assert live.get(packed) == held;
        assert held == packed.upload();
        for (int i = 0; i < 40; i++) PackedMeshes.tick(Runnable::run);
        assert live.get(packed) == null && held == packed.upload() && held == packed.read();

        // Model collection between uploads without relying on GC timing.
        var previous = PackedMeshes.class.getDeclaredField("previous");
        previous.setAccessible(true);
        var repeat = PackedMeshes.pack(new float[3600], 9);
        repeat.upload();
        ((java.lang.ref.Reference<?>) previous.get(repeat)).clear();
        for (int i = 0; i < 40; i++) PackedMeshes.tick(Runnable::run);
        repeat.upload();
        assert live.get(repeat) == null;
        ((java.lang.ref.Reference<?>) previous.get(repeat)).clear();
        var hot = repeat.upload();
        assert live.get(repeat) == hot;
        for (int i = 0; i < 40; i++) PackedMeshes.tick(Runnable::run);
        assert live.get(repeat) == null && repeat.read() == hot;
    }

    private static void workspaces() throws Exception {
        // Fill every unsigned 16-bit slot, reject one more, then reuse the same
        // workspace for narrow and wide streams with different limits and strides.
        var max = new float[4 * 65536];
        for (int i = 0; i < max.length; i++) max[i] = i & 65535;
        var wide = PackedMeshes.pack(max, 16);
        assert wide != null;
        bits(max, wide.upload());
        max[max.length - 1] = -1;
        assert PackedMeshes.pack(max, 16) == null;
        max[max.length - 1] = 65535;
        assert PackedMeshes.pack(Arrays.copyOf(max, 256), 1) == null;
        try (var pool = Executors.newFixedThreadPool(4)) {
            var tasks = IntStream.range(0, 4).mapToObj(worker -> pool.submit(() -> {
                var random = new Random(3709 + worker);
                for (int pass = 0; pass < 64; pass++) {
                    int stride = 1 + random.nextInt(16);
                    var data = new float[stride * (1024 + random.nextInt(128))];
                    int colors = pass % 2 == 0 ? 256 : 257;
                    for (int i = 0; i < data.length; i++) data[i] = i % colors + worker * 300;
                    var packed = PackedMeshes.pack(data, stride);
                    assert packed != null;
                    bits(data, packed.upload());
                }
            })).toList();
            for (var task : tasks) task.get(30, TimeUnit.SECONDS);
        }
        bits(max, wide.read());
    }

    public static void main(String[] args) throws Exception {
        if (!CheckCompactMeshes.class.desiredAssertionStatus()) throw new IllegalStateException("Pass -ea");
        numbers();
        uploads();
        rows();
        workspaces();
        System.out.println("PASS exact float cache, palette widths, rejection, upload reuse, idle eviction, concurrent reads and scratch isolation");
    }
}
