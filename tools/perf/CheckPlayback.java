import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys;
import com.cybersicilian.exile_core.client.optional.PackedKeyframes;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.sun.management.ThreadMXBean;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipFile;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.keyframe.AnimationPoint;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeLocation;
import software.bernie.geckolib.loading.FileLoader;
import software.bernie.geckolib.loading.json.typeadapter.BakedAnimationsAdapter;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Replay the pinned controller with the installed animation files in fresh Java 21 processes. */
public final class CheckPlayback {
    private static final List<BakedAnimations> files = new ArrayList<>();
    private static final ThreadMXBean stats = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);

    private static void weave() throws Exception {
        var transformer = OfflineMixin.start("play.json");
        var name = "software.bernie.geckolib.animation.AnimationController";
        var file = name.replace('.', '/') + ".class";
        try (var in = CheckPlayback.class.getClassLoader().getResourceAsStream(file)) {
            byte[] bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
            var node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            assert node.methods.stream().anyMatch(m -> m.name.contains("exile$locate"));
            var path = Path.of("woven", file);
            Files.createDirectories(path.getParent());
            Files.write(path, bytes);
        }
    }

    private static long used() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static void load(Path path, boolean useHook) throws Exception {
        BakedAnimationsAdapter.COMPRESSION_CACHE = new ConcurrentHashMap<>();
        try {
            if (Files.isDirectory(path)) {
                try (var paths = Files.list(path.resolve("mods"))) {
                    for (var jar : paths.filter(p -> p.toString().endsWith(".jar")).sorted().toList())
                        loadJar(jar, useHook, false);
                }
            } else loadJar(path, useHook, true);
        } finally {
            BakedAnimationsAdapter.COMPRESSION_CACHE = null;
        }
    }

    private static void loadJar(Path path, boolean useHook, boolean frontier) throws Exception {
        try (var zip = new ZipFile(path.toFile())) {
            String ns = InstalledAssets.namespace(zip);
            if (frontier ? !ns.equals("exile_frontier")
                    : !CheckAnimationLoad.MODS.contains(ns) && !ns.equals("exile_core")) return;
            var manager = CheckAnimationLoad.manager("mod/" + ns, zip);
            String root = "assets/" + ns + "/";
            var hook = Class.forName("com.cybersicilian.exile_core.mixin.compat.geckolib.CompactAnimationMixin")
                    .getDeclaredMethod("exile$shareAnimationKeys", BakedAnimations.class, ResourceManager.class, ResourceLocation.class);
            hook.setAccessible(true);
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (!name.startsWith(root + "animations/") || !name.endsWith(".json")) continue;
                var id = ResourceLocation.fromNamespaceAndPath(ns, name.substring(root.length()));
                var file = FileLoader.loadAnimationsFile(id, manager);
                if (useHook) {
                    var result = hook.invoke(null, file, manager, id);
                    assert result == file;
                } else {
                    CompactAnimationKeys.compact(file);
                }
                files.add(file);
            }
        }
    }

    private static final class Sampler {
        static final MethodHandle sample, original;
        static {
            try {
                var c = AnimationController.class;
                var handle = MethodHandles.privateLookupIn(c, MethodHandles.lookup()).findVirtual(c, "getAnimationPointAtTick",
                        MethodType.methodType(AnimationPoint.class, List.class, double.class, boolean.class, Direction.Axis.class));
                var controller = new AnimationController<>(null, null);
                sample = handle.bindTo(controller);
                // The injection wraps the call site. The original scanner remains available as the oracle.
                original = MethodHandles.privateLookupIn(c, MethodHandles.lookup()).findVirtual(c,
                        "getCurrentKeyFrameLocation", MethodType.methodType(KeyframeLocation.class,
                                List.class, double.class)).bindTo(controller);
            } catch (Exception e) { throw new AssertionError(e); }
        }
        static AnimationPoint point(List<Keyframe<MathValue>> list, double tick) throws Throwable {
            return (AnimationPoint) sample.invokeExact(list, tick, false, Direction.Axis.X);
        }
    }

    private record Axis(List<Keyframe<MathValue>> list, double length) {}
    private static List<Axis> axes(boolean indexed, boolean frontier) {
        var axes = new ArrayList<Axis>();
        long count = 0, total = 0, packed = 0, empty = 0;
        for (var file : files) for (var clip : file.animations().values()) for (var b : clip.boneAnimations())
            for (var s : List.of(b.rotationKeyFrames(), b.positionKeyFrames(), b.scaleKeyFrames()))
                for (var list : List.of(s.xKeyframes(), s.yKeyframes(), s.zKeyframes())) {
                    if (list.isEmpty()) {
                        empty++;
                        continue;
                    }
                    if (frontier || !indexed) assert (list instanceof PackedKeyframes) == indexed;
                    total += list.size();
                    if (list instanceof PackedKeyframes) packed += list.size();
                    double length = 0;
                    boolean constant = true;
                    for (var key : list) {
                        length += key.length();
                        if (!(key.startValue() instanceof Constant) || !(key.endValue() instanceof Constant))
                            constant = false;
                    }
                    if (!constant) {
                        assert !(list instanceof PackedKeyframes);
                        continue;
                    }
                    count += list.size();
                    axes.add(new Axis(list, length));
                }
        System.out.printf("files=%d total=%d packed=%d sampled=%d axes=%d empty=%d%n",
                files.size(), total, packed, count, axes.size(), empty);
        if (frontier) {
            assert files.size() == 124 && count == 1057314 && axes.size() == 58017 && empty == 102183;
        } else {
            assert files.size() == 270 && total == 372819 && count == 368586 && axes.size() == 64591 && empty == 65871;
            assert packed == (indexed ? 364674 : 0);
        }
        return axes;
    }

    private static void compare(List<Keyframe<MathValue>> list, double tick) throws Throwable {
        var expected = (KeyframeLocation<?>) Sampler.original.invokeExact(list, tick);
        var point = Sampler.point(list, tick);
        assert point.keyFrame() == expected.keyframe();
        if (list instanceof PackedKeyframes packed) {
            var direct = packed.locate(tick);
            if (direct != null) {
                assert direct.keyframe() == expected.keyframe();
                assert Double.doubleToRawLongBits(direct.startTick()) == Double.doubleToRawLongBits(expected.startTick());
            }
        }
        assert Double.doubleToRawLongBits(point.currentTick()) == Double.doubleToRawLongBits(expected.startTick());
    }

    private static void verify(List<Axis> axes) throws Throwable {
        long checks = 0;
        for (var axis : axes) {
            double time = 0;
            for (var key : axis.list) {
                time += key.length();
                compare(axis.list, Math.nextDown(time));
                compare(axis.list, time);
                compare(axis.list, Math.nextUp(time));
                checks += 3;
            }
        }
        var axis = axes.stream().filter(a -> a.list instanceof PackedKeyframes && a.list.size() >= 80).findFirst().orElseThrow().list;
        for (var tick : new double[]{-1, -0d, 0, Double.POSITIVE_INFINITY, Double.NaN}) compare(axis, tick);
        var copy = new ArrayList<>(axis);
        var packed = (PackedKeyframes) axis;
        assert packed.locate(1) != null;
        axis.listIterator().add(axis.getLast());
        assert packed.locate(1) == null;
        axis.subList(0, 1).clear();
        axis.set(0, copy.getLast());
        compare(axis, 2.5);
        axis.clear();
        axis.addAll(copy);
        for (int i = 0; i < copy.size(); i++) assert axis.get(i) == copy.get(i);
        System.out.printf("PASS %d boundary comparisons and mutable fallback%n", checks);
    }

    private static long replay(List<Axis> axes, int batch) throws Throwable {
        long sum = 0;
        for (int start = 0; start < axes.size(); start += batch) {
            int stop = Math.min(axes.size(), start + batch);
            for (int i = 0; i < 12; i++) for (int j = start; j < stop; j++) {
                var a = axes.get(j);
                var p = Sampler.point(a.list, a.length * (i / 11d));
                sum = 31 * sum + Double.doubleToRawLongBits(p.currentTick());
                sum = 31 * sum + Double.doubleToRawLongBits(p.animationStartValue());
                sum = 31 * sum + Double.doubleToRawLongBits(p.animationEndValue());
            }
        }
        return sum;
    }

    // Include first use separately. Walking the lists for the checksum warms every axis.
    private static void touch(int phase) {
        long at = stats.getCurrentThreadAllocatedBytes(), ct = stats.getCurrentThreadCpuTime();
        int touched = 0, ordinal = 0;
        for (var file : files) for (var clip : file.animations().values()) for (var b : clip.boneAnimations())
            for (var s : List.of(b.rotationKeyFrames(), b.positionKeyFrames(), b.scaleKeyFrames()))
                for (var list : List.of(s.xKeyframes(), s.yKeyframes(), s.zKeyframes()))
                    if (list instanceof PackedKeyframes axis && (ordinal++ % 4 == 0) == (phase == 1)
                            && axis.locate(0) != null) touched++;
        System.out.printf("phase=%d axes=%d cpu=%.2f ms allocated=%.2f MiB%n", phase, touched,
                (stats.getCurrentThreadCpuTime() - ct) / 1e6, (stats.getCurrentThreadAllocatedBytes() - at) / 1048576.);
    }

    public static void main(String[] args) throws Throwable {
        if (args[0].equals("weave")) { weave(); return; }
        if (!CheckPlayback.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        boolean indexed = args[0].equals("warm") || args[0].equals("index") || args[0].equals("verify");
        long start = used();
        var path = Path.of(args[1]);
        boolean frontier = !Files.isDirectory(path);
        boolean previous = args[0].equals("previous");
        long bytes = stats.getCurrentThreadAllocatedBytes(), cpu = stats.getCurrentThreadCpuTime();
        load(path, indexed || previous);
        long allocated = stats.getCurrentThreadAllocatedBytes() - bytes, elapsed = stats.getCurrentThreadCpuTime() - cpu;
        long loaded = used();
        System.out.printf("%s retained=%.3f MiB%n",args[0],(loaded-start)/1048576.);
        if (args[0].equals("verify")) { verify(axes(true, frontier)); return; }
        System.out.printf("load cpu=%.2f ms allocated=%.2f MiB%n", elapsed / 1e6, allocated / 1048576.);
        boolean measureUse = args.length > 2 && args[2].equals("--linear");
        if (measureUse) {
            touch(1);
            System.out.printf("quarter=%.3f MiB%n", (used() - start) / 1048576.);
            touch(2);
        }
        benchmark(axes(indexed || previous && frontier, frontier), frontier, measureUse);
        System.out.printf("post-playback=%.3f MiB%n", (used() - start) / 1048576.);
    }

    private static void benchmark(List<Axis> axes, boolean frontier, boolean measureUse) throws Throwable {
        time(axes, frontier, axes.size());
        // Compare all axes with smaller working sets over the same twelve ticks.
        if (measureUse) time(axes, frontier, 128);
    }

    private static void time(List<Axis> axes, boolean frontier, int batch) throws Throwable {
        long expected = batch == 128 ? (frontier ? 0x9d3f77e91ad9cf56L : 0x2307ae05cc0e2208L)
                : (frontier ? 0x0440d0c8d178f60eL : 0xaf921a0bf5d89b40L);
        String format = (batch == 128 ? "batch " : "") + "sum=%016x cpu=%.2f ms allocated=%.2f MiB%n";
        for (int i = 0; i < 7; i++) {
            long at = stats.getCurrentThreadAllocatedBytes(), ct = stats.getCurrentThreadCpuTime();
            long sum = replay(axes, batch);
            assert sum == expected : Long.toHexString(sum);
            System.out.printf(format, sum, (stats.getCurrentThreadCpuTime()-ct)/1e6,
                    (stats.getCurrentThreadAllocatedBytes()-at)/1048576.);
        }
    }
}
