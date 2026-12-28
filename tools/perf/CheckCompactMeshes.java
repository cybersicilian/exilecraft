import com.cybersicilian.exile_core.client.perf.ExactFloats;
import com.cybersicilian.exile_core.client.perf.PackedMeshes;
import java.lang.invoke.MethodHandles;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import net.minecraft.resources.ResourceLocation;

/** Exercises the record schema, storage and parse contracts without loading a game or a third-party mod. */
public final class CheckCompactMeshes {
    private record Pieza(ResourceLocation textura, float[] datos, int[] inicio, float[] cajas, float[] normales) {}
    private record Other(float[] values) {}
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("test", "block/a");

    private static Map<String, Object[]> pack(Map<String, Object[]> map) {
        return PackedMeshes.pack(MethodHandles.lookup(), map);
    }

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
        var source = new HashMap<String, Object[]>();
        assert pack(null) == null && pack(source) == source;
        source.put("row", new Other[] {new Other(new float[50000])});
        assert pack(source) == source;
        var starts = new int[] {0, 3};
        var boxes = new float[] {1, 2};
        var random = new Random(42);
        for (int size : new int[] {0, 1, 8191, 8192, 8193, 16383, 16384, 16385, 32769, 50000}) {
            var values = new float[size];
            for (int i = 0; i < values.length; i += 7) values[i] = Float.intBitsToFloat(random.nextInt());
            var normals = new float[] {-0.0F, 0, Float.intBitsToFloat(0x7fc10011), Float.MIN_VALUE};
            source.put("row", new Pieza[] {new Pieza(TEXTURE, values, starts, boxes, normals)});
            var packed = pack(source);
            if (size < 8192) assert packed == source;
            if (size > 16383) assert packed != source;
            var subclass = new LinkedHashMap<>(source);
            assert pack(subclass) == subclass;
            var start = new CountDownLatch(1);
            Callable<Object[]> read = () -> {
                if (!start.await(5, TimeUnit.SECONDS)) throw new AssertionError("Timed out");
                return packed.get("row");
            };
            try (var pool = Executors.newFixedThreadPool(4)) {
                var tasks = IntStream.range(0, 8).mapToObj(i -> pool.submit(read)).toList();
                start.countDown();
                var row = (Pieza[]) tasks.getFirst().get(10, TimeUnit.SECONDS);
                for (var task : tasks) assert task.get(10, TimeUnit.SECONDS) == row;
                assert row[0].inicio() == starts && row[0].cajas() == boxes && row[0].textura() == TEXTURE;
                bits(values, row[0].datos());
                bits(normals, row[0].normales());
                if (size > 16383) {
                    assert row != source.get("row") && row[0].datos() != values;
                    assert pack(source).get("row") != row;
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (!CheckCompactMeshes.class.desiredAssertionStatus()) throw new IllegalStateException("Pass -ea");
        numbers();
        rows();
        System.out.println("PASS exact float cache, cold mesh records, fallback, concurrent reads and reloads");
    }
}
