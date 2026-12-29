import com.sun.management.ThreadMXBean;
import dev.ryanhcode.sable.neoforge.compatibility.flywheel.SableFlywheelLightStorage;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Random;
import net.minecraft.core.SectionPos;

public final class CheckLightSections {
    private static final ThreadMXBean BEAN = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final MethodHandle CHECK;
    static {
        try {
            CHECK = MethodHandles.publicLookup().findStatic(SableFlywheelLightStorage.class, "check",
                    MethodType.methodType(boolean.class, Int2ObjectMap.class, long.class));
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private static boolean has(Int2ObjectMap<Long2IntMap> scenes, long section) throws Throwable {
        return (boolean) CHECK.invokeExact(scenes, section);
    }

    private static void edits() throws Throwable {
        Int2ObjectMap<Long2IntMap> scenes = new Int2ObjectOpenHashMap<>();
        for (int id : new int[]{0, 7, -1, Integer.MAX_VALUE}) {
            var map = new Long2IntOpenHashMap();
            map.defaultReturnValue(-1);
            scenes.put(id, map);
            for (long key : new long[]{0, -1, Long.MAX_VALUE, Long.MIN_VALUE, 7}) {
                assert !has(scenes, key);
                map.put(key, -1);
                assert has(scenes, key);
                map.remove(key);
                assert !has(scenes, key);
            }
            scenes.clear();
        }
        Random random = new Random(3709);
        for (int i = 0; i < 20_000; i++) {
            int id = random.nextInt(12);
            long section = random.nextInt(256) - 128;
            if (i % 11 == 0) scenes.remove(id);
            if (i % 127 == 0) scenes.clear();
            if (i % 3 != 0) scenes.computeIfAbsent(id, key -> new Long2IntOpenHashMap()).put(section, i);
            boolean expected = scenes.values().stream().anyMatch(map -> map.containsKey(section));
            assert has(scenes, section) == expected;
        }
    }

    private static long[] neighbours() {
        long[] positions = new long[1536 * 27];
        var random = new Random(42);
        int count = 0;
        while (count < positions.length) {
            long centre = SectionPos.asLong(random.nextInt(32) - 16, random.nextInt(12) - 4, random.nextInt(32) - 16);
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                positions[count++] = SectionPos.offset(centre, x, y, z);
            }
        }
        return positions;
    }

    private static long replay(Int2ObjectMap<Long2IntMap> scenes, long[] positions) throws Throwable {
        long hash = 0;
        for (long section : positions) hash = hash * 31 + (has(scenes, section) ? 1 : 0);
        return hash;
    }

    private static void measure(String mode, int count, long[] positions) throws Throwable {
        Int2ObjectMap<Long2IntMap> scenes = new Int2ObjectOpenHashMap<>();
        for (int i = 0; i < Math.abs(count); i++) scenes.put(count < 0 ? 7 : i, new Long2IntOpenHashMap());
        if (count != 0) for (int i = 0; i < positions.length; i += 19) {
            scenes.get(count < 0 ? 7 : i % count).put(positions[i], i);
        }
        long expected = 0;
        for (long section : positions) {
            boolean wanted = scenes.values().stream().anyMatch(map -> map.containsKey(section));
            assert has(scenes, section) == wanted;
            expected = expected * 31 + (wanted ? 1 : 0);
        }
        long[] times = new long[5], bytes = new long[5];
        for (int pass = -2; pass < times.length; pass++) {
            long start = BEAN.getCurrentThreadCpuTime();
            long before = BEAN.getCurrentThreadAllocatedBytes();
            long hash = replay(scenes, positions);
            long used = BEAN.getCurrentThreadAllocatedBytes() - before;
            long time = BEAN.getCurrentThreadCpuTime() - start;
            assert hash == expected;
            if (pass < 0) continue;
            times[pass] = time;
            bytes[pass] = used;
        }
        Arrays.sort(bytes);
        Arrays.sort(times);
        System.out.printf("%s scenes=%d checks=%d hash=%016x bytes/check=%.2f cpuMs=%.3f%n",
                mode, count, positions.length, expected, (double) bytes[2] / positions.length, times[2] / 1e6);
        if (!mode.equals("original")) {
            long limit = (count == 0 || count == 1) ? 1 : 64;
            assert bytes[2] < limit * positions.length;
        }
    }

    public static void main(String[] args) throws Throwable {
        edits();
        var positions = neighbours();
        for (int count : new int[]{0, 1, -1, 2, 8}) measure(args[0], count, positions);
        System.out.println("PASS edits, default values, extreme keys and all neighbouring sections");
    }
}
