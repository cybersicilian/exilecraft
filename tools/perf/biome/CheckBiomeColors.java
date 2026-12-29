import com.github.alexmodguy.alexscaves.client.event.ClientEvents;
import com.github.alexmodguy.alexscaves.server.level.biome.BiomeSampler;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.Holder;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.phys.Vec3;

/** Replay the mod's sampler, three actual RGB getters and supplied light functions. */
public final class CheckBiomeColors {
    private static final com.sun.management.ThreadMXBean CPU =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final List<Holder<Biome>> palette = new ArrayList<>();
    private static final Vec3[] points = new Vec3[1024];
    private static final BiomeSampler.Vec3Fetcher[] colors = {
            ClientEvents::lambda$tickClient$8,
            ClientEvents::lambda$calculateBiomeFogColor$6,
            ClientEvents::lambda$calculateBiomeWaterFogColor$7,
            b -> b.value().light
    };
    private static long hash, calls, managers;
    private static int mask;
    private static final BiomeManager manager = new BiomeManager((x, y, z) -> {
        calls++;
        hash = 31 * hash + x;
        hash = 31 * hash + y;
        hash = 31 * hash + z;
        return palette.get(((x * 31 + y) * 31 + z) & mask);
    }, 0);
    private static final LevelReader level = () -> {
        managers++;
        return manager;
    };

    private static ByteBuffer results;

    private static void record(Vec3 result) {
        if (results != null) results.putDouble(result.x).putDouble(result.y).putDouble(result.z);
        hash = 31 * hash + Double.doubleToRawLongBits(result.x);
        hash = 31 * hash + Double.doubleToRawLongBits(result.y);
        hash = 31 * hash + Double.doubleToRawLongBits(result.z);
    }

    private static void compare(Path output) throws Exception {
        results = ByteBuffer.allocate(points.length * 10 * 24);
        mask = 255;
        var custom = new Vec3(1, 2, -3) {
            @Override public Vec3 scale(double factor) {
                return super.scale(-factor);
            }
        };
        for (Vec3 p : points) {
            for (var color : colors) {
                record(BiomeSampler.sampleBiomesVec3Quart(level, p, color));
                record(BiomeSampler.sampleBiomesVec3(level, p, color));
            }
            record(BiomeSampler.sampleBiomesVec3Quart(level, p, b -> custom));
            record(BiomeSampler.sampleBiomesVec3Quart(level, custom, colors[0]));
            palette.get(0).value().fog++;
        }
        assert managers == points.length * 10L && calls == managers * 216;
        assert !results.hasRemaining();
        Files.write(output, results.array());
        results = null;
        System.out.println("parity " + managers + " " + calls + " " + hash);
    }

    private static void batch(int types, int passes) {
        mask = types - 1;
        calls = hash = managers = 0;
        long start = CPU.getCurrentThreadCpuTime(), before = CPU.getCurrentThreadAllocatedBytes();
        for (int repeat = 0; repeat < passes; repeat++) {
            for (var p : points) {
                for (var color : colors) record(BiomeSampler.sampleBiomesVec3(level, p, color));
            }
        }
        long bytes = CPU.getCurrentThreadAllocatedBytes() - before;
        long nanos = CPU.getCurrentThreadCpuTime() - start;
        assert managers == (long) points.length * passes * colors.length && calls == 216 * managers;
        System.out.println("sample " + types + " " + managers + " " + calls + " " + hash + " " + bytes + " " + nanos);
    }

    public static void main(String[] args) throws Exception {
        var random = new Random(3709);
        for (int i = 0; i < 256; i++) {
            int rgb = random.nextInt(1 << 24);
            palette.add(Holder.direct(new Biome(rgb, rgb ^ 0x153ff0, rgb ^ 0xe300a8)));
        }
        points[0] = Vec3.ZERO;
        points[1] = new Vec3(-0.0, -1.5, 1);
        for (int i = 2; i < points.length; i++)
            points[i] = new Vec3(random.nextDouble(-3e7, 3e7), random.nextDouble(-64, 320), random.nextDouble(-3e7, 3e7));
        compare(Path.of(args[0]));
        batch(8, 2);
        int i = 0;
        for (String row : Files.readAllLines(Path.of("colors.txt"))) {
            String[] rgb = row.split(" ");
            palette.set(i++, Holder.direct(new Biome(Integer.parseInt(rgb[0]), Integer.parseInt(rgb[1]),
                    Integer.parseInt(rgb[2]))));
        }
        assert i == 8;
        batch(1, 4);
        batch(8, 4);
        batch(256, 4);
    }
}
