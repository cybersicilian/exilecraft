import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys;
import com.cybersicilian.exile_core.client.optional.PackedKeyframes;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.sun.management.ThreadMXBean;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipFile;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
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
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Replay the pinned controller with the same installed Frontier files in fresh Java 21 processes. */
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

    private static void load(String path, boolean indexed) throws Exception {
        var hook = Class.forName("com.cybersicilian.exile_core.mixin.compat.geckolib.CompactAnimationMixin")
                .getDeclaredMethod("exile$shareAnimationKeys", BakedAnimations.class, ResourceManager.class, ResourceLocation.class);
        hook.setAccessible(true);
        BakedAnimationsAdapter.COMPRESSION_CACHE = new ConcurrentHashMap<>();
        try (var zip = new ZipFile(path)) {
            var source = InstalledAssets.pack("mod/exile_frontier");
            var manager = (ResourceManager) Proxy.newProxyInstance(CheckPlayback.class.getClassLoader(),
                    new Class<?>[]{ResourceManager.class}, (proxy, method, args) -> {
                        var id = (ResourceLocation) args[0];
                        var entry = zip.getEntry("assets/exile_frontier/" + id.getPath());
                        var r = new Resource(source, () -> zip.getInputStream(entry));
                        return method.getName().equals("getResource") ? Optional.of(r) : r;
                    });
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (!name.startsWith("assets/exile_frontier/animations/") || !name.endsWith(".json")) continue;
                var id = ResourceLocation.fromNamespaceAndPath("exile_frontier", name.substring("assets/exile_frontier/".length()));
                var file = FileLoader.loadAnimationsFile(id, manager);
                if (indexed) {
                    var result = hook.invoke(null, file, manager, id);
                    assert result == file;
                } else {
                    CompactAnimationKeys.compact(file);
                }
                files.add(file);
            }
        } finally {
            BakedAnimationsAdapter.COMPRESSION_CACHE = null;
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
    private static List<Axis> axes(boolean indexed) {
        var axes = new ArrayList<Axis>();
        long count = 0;
        for (var file : files) for (var clip : file.animations().values()) for (var b : clip.boneAnimations())
            for (var s : List.of(b.rotationKeyFrames(), b.positionKeyFrames(), b.scaleKeyFrames()))
                for (var list : List.of(s.xKeyframes(), s.yKeyframes(), s.zKeyframes())) {
                    assert (list instanceof PackedKeyframes) == indexed;
                    if (list.isEmpty()) continue;
                    count += list.size();
                    double length = 0;
                    for (var key : list) length += key.length();
                    axes.add(new Axis(list, length));
                }
        assert files.size() == 124 && count == 1057314 && axes.size() == 58017;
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
        var axis = axes.stream().filter(a -> a.list.size() >= 80).findFirst().orElseThrow().list;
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

    private static long replay(List<Axis> axes) throws Throwable {
        long sum = 0;
        for (int i = 0; i < 12; i++) for (var a : axes) {
            var p = Sampler.point(a.list, a.length * (i / 11d));
            sum = 31 * sum + Double.doubleToRawLongBits(p.currentTick());
            sum = 31 * sum + Double.doubleToRawLongBits(p.animationStartValue());
            sum = 31 * sum + Double.doubleToRawLongBits(p.animationEndValue());
        }
        return sum;
    }

    public static void main(String[] args) throws Throwable {
        if (args[0].equals("weave")) { weave(); return; }
        if (!CheckPlayback.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        boolean indexed = args[0].equals("index") || args[0].equals("verify");
        long start = used();
        load(args[1], indexed);
        long loaded = used();
        System.out.printf("%s retained=%.3f MiB%n",args[0],(loaded-start)/1048576.);
        if (args[0].equals("verify")) { verify(axes(true)); return; }
        time(axes(indexed));
        System.out.printf("post-playback=%.3f MiB%n", (used() - start) / 1048576.);
    }

    private static void time(List<Axis> axes) throws Throwable {
        for (int i = 0; i < 7; i++) {
            long at = stats.getCurrentThreadAllocatedBytes(), ct = stats.getCurrentThreadCpuTime();
            long sum = replay(axes);
            assert sum == 0x0440d0c8d178f60eL : Long.toHexString(sum);
            System.out.printf("sum=%016x cpu=%.2f ms allocated=%.2f MiB%n", sum, (stats.getCurrentThreadCpuTime()-ct)/1e6,
                    (stats.getCurrentThreadAllocatedBytes()-at)/1048576.);
        }
    }
}
