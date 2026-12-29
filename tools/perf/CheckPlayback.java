import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys;
import com.cybersicilian.exile_core.client.optional.PackedKeyframes;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.sun.management.ThreadMXBean;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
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
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.animation.keyframe.AnimationPointQueue;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.BoneAnimationQueue;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.animation.keyframe.event.data.CustomInstructionKeyframeData;
import software.bernie.geckolib.animation.keyframe.event.data.ParticleKeyframeData;
import software.bernie.geckolib.animation.keyframe.event.data.SoundKeyframeData;
import software.bernie.geckolib.cache.object.GeoBone;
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

    private static void weave(boolean checkSamples) throws Exception {
        var transformer = OfflineMixin.start("play.json");
        var name = "software.bernie.geckolib.animation.AnimationController";
        var file = name.replace('.', '/') + ".class";
        try (var in = CheckPlayback.class.getClassLoader().getResourceAsStream(file)) {
            byte[] bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
            var node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            assert node.methods.stream().anyMatch(m -> m.name.contains("exile$locate"));
            if (checkSamples) {
                int wrapped = 0;
                for (var method : node.methods) if (method.name.equals("processCurrentAnimation"))
                    for (var insn : method.instructions)
                        if (insn instanceof org.objectweb.asm.tree.MethodInsnNode call
                                && call.name.contains("exile$sample")) wrapped++;
                if (wrapped != 9) throw new AssertionError("Expected nine sample calls, got " + wrapped);
            }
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

    public static MethodHandle prepareQueue(Path path) throws Throwable {
        load(path, true);
        verifyQueueFallback();
        var clips = new ArrayList<Clip>();
        for (var file : files) for (var animation : file.animations().values()) {
            if (animation.length() > 0 && Double.isFinite(animation.length()) && constant(animation))
                clips.add(new Clip(animation));
        }
        // Validate every populated axis against the unwrapped GeckoLib scanner.
        for (var clip : clips) clip.checkRows();
        if (clips.size() != (Files.isDirectory(path) ? 1497 : 1176)) throw new AssertionError(clips.size());
        System.out.println("clips=" + clips.size());
        return MethodHandles.lookup().findStatic(CheckPlayback.class, "queues",
                MethodType.methodType(long.class, List.class, int.class)).bindTo(clips);
    }

    // Same row in all nine queues. Keep different axes editable and recompute even at the
    // same tick after replacing one endpoint with an expression (rotation flips X and Y).
    private static void verifyQueueFallback() throws Throwable {
        var list = new ObjectArrayList<Keyframe<MathValue>>();
        list.add(new Keyframe<>(8, new Constant(-0d), new Constant(7)));
        var stack = new KeyframeStack<>(
                list, list.clone(), list.clone());
        var bone = new BoneAnimation("test", stack, stack, stack);
        var a = new Animation("test", 8, Animation.LoopType.LOOP,
                new BoneAnimation[]{bone}, null);
        var file = new BakedAnimations(java.util.Map.of("test", a));
        PackedKeyframes.compact(file);
        var clip = new Clip(a);
        var tracks = a.boneAnimations()[0].rotationKeyFrames();
        Clip.RUN.invokeExact((AnimationController<?>) clip, 1.5d, 1.5d, true);
        var point = clip.queues[0].getFirst();
        assert point.currentTick() == 1.5 && point.keyFrame() == tracks.xKeyframes().getFirst();
        for (var q : clip.queues) {
            var next = q.removeFirst();
            assert point.keyFrame() == next.keyFrame() && point.currentTick() == next.currentTick();
            assert Double.doubleToRawLongBits(next.animationStartValue()) == Long.MIN_VALUE;
        }
        var changed = new Keyframe<MathValue>(8, () -> 90, new Constant(9));
        tracks.xKeyframes().set(0, changed);
        Clip.RUN.invokeExact((AnimationController<?>) clip, 1.5d, 1.5d, true);
        assert clip.queues[0].getFirst().keyFrame() == changed;
        assert clip.queues[0].getFirst().animationStartValue() == -Math.PI / 2;
        for (int i = 1; i < 9; i++) {
            var other = clip.queues[i].getFirst();
            assert other != point && other.keyFrame() == point.keyFrame();
        }
    }

    private static boolean constant(Animation animation) {
        for (var b : animation.boneAnimations())
            for (var s : List.of(b.rotationKeyFrames(), b.positionKeyFrames(), b.scaleKeyFrames()))
                for (var axis : List.of(s.xKeyframes(), s.yKeyframes(), s.zKeyframes()))
                    for (var k : axis)
                        if (!(k.startValue() instanceof Constant) || !(k.endValue() instanceof Constant)) return false;
        return true;
    }

    private static final class Clip extends AnimationController<GeoAnimatable> {
        private static final MethodHandle RUN;
        static {
            try {
                var c = AnimationController.class;
                RUN = MethodHandles.privateLookupIn(c, MethodHandles.lookup()).findVirtual(c, "processCurrentAnimation",
                        MethodType.methodType(void.class, double.class, double.class, boolean.class));
            } catch (Exception e) { throw new AssertionError(e); }
        }

        final AnimationPointQueue[] queues;
        final double length;
        Clip(Animation a) {
            super(null, null);
            length = a.length();
            var events = new Animation.Keyframes(new SoundKeyframeData[0], new ParticleKeyframeData[0],
                    new CustomInstructionKeyframeData[0]);
            currentAnimation = new AnimationProcessor.QueuedAnimation(
                    new Animation(a.name(), length, a.loopType(), a.boneAnimations(), events), a.loopType());
            var all = new ArrayList<AnimationPointQueue>();
            for (var b : a.boneAnimations()) {
                var q = new BoneAnimationQueue(new GeoBone(null, b.boneName(), false, 0d, false, false));
                if (boneAnimationQueues.put(b.boneName(), q) != null) throw new AssertionError("duplicate bone");
                all.addAll(List.of(q.rotationXQueue(), q.rotationYQueue(), q.rotationZQueue(),
                        q.positionXQueue(), q.positionYQueue(), q.positionZQueue(),
                        q.scaleXQueue(), q.scaleYQueue(), q.scaleZQueue()));
            }
            queues = all.toArray(AnimationPointQueue[]::new);
        }

        // Check selected object identity, not just values. Two curves can share endpoints.
        void checkRows() throws Throwable {
            for (int sample = 0; sample < 8; sample++) {
                double tick = length * (sample / 8d);
                RUN.invokeExact((AnimationController<?>) this, tick, tick, true);
                int index = 0;
                for (var b : currentAnimation.animation().boneAnimations())
                    for (var s : List.of(b.rotationKeyFrames(), b.positionKeyFrames(), b.scaleKeyFrames()))
                        for (var axis : List.of(s.xKeyframes(), s.yKeyframes(), s.zKeyframes())) {
                            var p = queues[index++].poll();
                            if (axis.isEmpty()) {
                                assert p == null;
                            } else {
                                var expected = (KeyframeLocation<?>) Sampler.original.invokeExact(axis, tick);
                                assert p.keyFrame() == expected.keyframe();
                                assert Double.doubleToRawLongBits(p.currentTick()) == Double.doubleToRawLongBits(expected.startTick());
                            }
                        }
            }
        }
    }

    private static long queues(List<Clip> clips, int ignored) throws Throwable {
        long sum = 0;
        for (var clip : clips) for (int i = 0; i < 8; i++) {
            double tick = clip.length * (i / 8d);
            Clip.RUN.invokeExact((AnimationController<?>) clip, tick, tick, true);
            for (var q : clip.queues) {
                var p = q.poll();
                sum *= 31;
                if (p == null) continue;
                if (!q.isEmpty()) throw new AssertionError("extra point");
                sum += Double.doubleToRawLongBits(p.currentTick());
                sum = 31 * sum + Double.doubleToRawLongBits(p.transitionLength());
                sum = 31 * sum + Double.doubleToRawLongBits(p.animationStartValue());
                sum = 31 * sum + Double.doubleToRawLongBits(p.animationEndValue());
            }
        }
        return sum;
    }

    /** Build an independent warmed fixture per version. Use the real LinkedList subclass so
     * animation points escape across the producer/consumer boundary as in tickAnimation. */
    public static MethodHandle prepare(Path path) throws Exception {
        load(path, true);
        var axes = axes(true, !Files.isDirectory(path));
        var handle = MethodHandles.lookup().findStatic(CheckPlayback.class, "paired",
                MethodType.methodType(long.class, List.class, int.class));
        return handle.bindTo(axes);
    }

    private static long paired(List<Axis> axes, int mode) throws Throwable {
        if (mode == 0) return replay(axes, axes.size());
        if (mode == 1) return replay(axes, 128);
        var queue = new AnimationPointQueue();
        long sum = 0;
        for (int start = 0; start < axes.size(); start += 128) {
            int stop = Math.min(axes.size(), start + 128);
            for (int i = 0; i < 12; i++) {
                for (int j = start; j < stop; j++) {
                    var a = axes.get(j);
                    queue.add(Sampler.point(a.list, a.length * (i / 11d)));
                }
                while (!queue.isEmpty()) {
                    var p = queue.poll();
                    sum = 31 * sum + Double.doubleToRawLongBits(p.currentTick());
                    sum = 31 * sum + Double.doubleToRawLongBits(p.animationStartValue());
                    sum = 31 * sum + Double.doubleToRawLongBits(p.animationEndValue());
                }
            }
        }
        return sum;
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
        if (args[0].equals("weave")) { weave(args.length > 1); return; }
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
