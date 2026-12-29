import com.mojang.datafixers.util.Unit;
import com.cybersicilian.exile_core.client.perf.MultipartIndex;
import java.lang.management.ManagementFactory;
import java.lang.ref.Reference;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import java.util.function.Predicate;
import malte0811.ferritecore.impl.Deduplicator;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.commons.lang3.tuple.Pair;

/** Retention and identity replay only. Do not initialize a renderer or game registry. */
public final class CheckMultipart {
    private static final Predicate<BlockState> YES = state -> true;
    private static final Predicate<BlockState> NO = state -> false;
    // Vertex retention is a separate FerriteCore pool. Charge neither arm for reclaiming it.
    private static final int[][] VERTICES = new int[6][32];
    private static final class Child implements BakedModel {
        final List<BakedQuad> faces = new ArrayList<>();
        // Force collisions in the two-child guard cases without changing identity equality.
        final int hash;
        @Override public int hashCode() { return hash; }
        Child(int id) {
            hash = id < 0 ? 11 : System.identityHashCode(this);
            for (var side : Direction.values())
                faces.add(new BakedQuad(VERTICES[side.ordinal()], id, side, null, true));
        }
        @Override public List<BakedQuad> getQuads(BlockState s, Direction side, RandomSource rand) { return faces; }
        @Override public boolean useAmbientOcclusion() { return true; }
        @Override public boolean isGui3d() { return false; }
        @Override public boolean usesBlockLight() { return true; }
        @Override public boolean isCustomRenderer() { return false; }
        @Override public TextureAtlasSprite getParticleIcon() { return null; }
        @Override public ItemOverrides getOverrides() { return null; }
        @Override public ItemTransforms getTransforms() { return null; }
    }

    static BakedModel build(Child left, Child right) {
        var b = new MultiPartBakedModel.Builder();
        b.add(YES, left);
        b.add(NO, right);
        return b.build();
    }

    static void reload() throws Exception {
        Class<?> type = Class.forName("malte0811.ferritecore.impl.Deduplicator$1");
        var constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        for (var method : type.getDeclaredMethods()) {
            if (method.getName().equals("apply") && method.getParameterTypes()[0] == Unit.class) {
                method.setAccessible(true);
                method.invoke(constructor.newInstance(), Unit.INSTANCE, null, null);
                return;
            }
        }
        throw new AssertionError("missing reload");
    }

    static void identities() throws Exception {
        var a = new Child(-1);
        var b = new Child(-2);
        var built = build(a, b);
        assert built instanceof MultiPartBakedModel;
        var reversed = build(b, a);
        assert built == build(a, b) && built != reversed && built != build(a, new Child(-2));
        assert reversed == build(b, a);
        var changed = new MultiPartBakedModel.Builder();
        changed.add(NO, a);
        changed.add(NO, b);
        assert built != changed.build();
        System.gc();
        assert built == build(a, b);
        assert built.useAmbientOcclusion() && !built.isGui3d() && built.usesBlockLight();
        reload();
        var after = build(a, b);
        assert after != built && after == build(a, b);
        var start = new CyclicBarrier(4);
        var c = new Child(3);
        try (var pool = Executors.newFixedThreadPool(4)) {
            var results = new ArrayList<java.util.concurrent.Future<BakedModel>>();
            for (int i = 0; i < 4; i++) results.add(pool.submit(() -> {
                start.await();
                return build(c, a);
            }));
            var first = results.getFirst().get();
            for (var result : results) assert first == result.get();
        }
        String variant = "test=1";
        assert Deduplicator.deduplicateVariant(variant) == Deduplicator.deduplicateVariant(new String(variant));
        reload();
    }

    static void reloadWhileBuilding() throws Exception {
        var entered = new CountDownLatch(1);
        var finish = new CountDownLatch(1);
        var list = selectors(new Child(20));
        try (var worker = Executors.newSingleThreadExecutor()) {
            var first = worker.submit(() -> MultipartIndex.model(list, ignored -> {
                entered.countDown();
                try {
                    if (!finish.await(5, TimeUnit.SECONDS)) throw new AssertionError("blocked reload");
                } catch (InterruptedException interrupted) {
                    throw new AssertionError(interrupted);
                }
                return new Object();
            }));
            assert entered.await(5, TimeUnit.SECONDS);
            reload();
            var fresh = MultipartIndex.model(list, ignored -> new Object());
            finish.countDown();
            assert fresh != first.get();
            assert fresh == MultipartIndex.model(list, ignored -> { throw new AssertionError(); });
        }
        reload();
    }

    static long heap() {
        System.gc();
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    static List<Pair<Predicate<BlockState>, BakedModel>> selectors(Child a) { return List.of(Pair.of(YES, a)); }

    static WeakReference<?> first(List<Pair<Predicate<BlockState>, BakedModel>> list) {
        return new WeakReference<>(Deduplicator.makeMultipartModel(list));
    }

    static BakedModel replace(Child a, boolean trial) {
        var prior = selectors(a);
        var ref = first(prior);
        heap();
        assert (ref.get() == null) == trial;
        var replacement = Deduplicator.makeMultipartModel(selectors(a));
        Reference.reachabilityFence(prior);
        return replacement;
    }

    static BakedModel[] roots;
    static final List<WeakReference<?>> parents = new ArrayList<>(), children = new ArrayList<>();
    static int live(List<WeakReference<?>> refs) {
        int n = 0;
        for (var ref : refs) if (!ref.refersTo(null)) n++;
        return n;
    }

    static void populate(List<int[]> layout, int total) {
        var pieces = new Child[total];
        roots = new BakedModel[layout.size()];
        for (int row = 0; row < roots.length; row++) {
            var builder = new MultiPartBakedModel.Builder();
            for (int index : layout.get(row)) {
                if (pieces[index] == null) {
                    var child = new Child(index);
                    pieces[index] = child;
                    children.add(new WeakReference<>(child));
                }
                builder.add(YES, pieces[index]);
            }
            roots[row] = builder.build();
            parents.add(new WeakReference<>(roots[row]));
        }
    }

    static void timings(String mode) throws Exception {
        var clock = ManagementFactory.getThreadMXBean();
        var left = new Child(98);
        var right = new Child(99);
        var first = build(left, right);
        var hits = new long[7];
        var mixed = new long[7];
        var misses = new long[7];
        for (int pass = -3; pass < hits.length; pass++) {
            long start = clock.getCurrentThreadCpuTime();
            for (int i = 0; i < 8192; i++) assert first == build(left, right);
            long duration = clock.getCurrentThreadCpuTime() - start;
            if (pass >= 0) hits[pass] = duration;
        }
        var options = new Child[512];
        var retained = new BakedModel[options.length];
        for (int i = 0; i < options.length; i++) {
            options[i] = new Child(i);
            retained[i] = build(options[i], right);
        }
        for (int pass = -3; pass < mixed.length; pass++) {
            long start = clock.getCurrentThreadCpuTime();
            for (int i = 0; i < 8192; i++) assert retained[i % 512] == build(options[i % 512], right);
            long duration = clock.getCurrentThreadCpuTime() - start;
            if (pass >= 0) mixed[pass] = duration;
        }
        Arrays.sort(mixed);
        for (int pass = -3; pass < misses.length; pass++) {
            reload();
            var inputs = new Child[2048];
            for (int i = 0; i < inputs.length; i++) inputs[i] = new Child(i);
            var models = new BakedModel[inputs.length];
            long start = clock.getCurrentThreadCpuTime();
            for (int i = 0; i < models.length; i++) models[i] = build(inputs[i], right);
            long duration = clock.getCurrentThreadCpuTime() - start;
            if (pass >= 0) misses[pass] = duration;
            Reference.reachabilityFence(models);
        }
        Arrays.sort(hits);
        Arrays.sort(misses);
        System.out.printf(Locale.ROOT, "%s hit8192Ms=%.3f mixed8192Ms=%.3f miss2048Ms=%.3f%n", mode, hits[3]/1e6, mixed[3]/1e6, misses[3]/1e6);
        reload();
    }

    static void churn(String mode, List<int[]> layout, int n) throws Exception {
        // Fixed catalog, new submodel instances each pass. Only the most recent pass remains in use.
        children.clear();
        parents.clear();
        heap();
        long base = heap();
        for (int pass = 1; pass <= 8; pass++) {
            populate(layout, n);
            heap();
            int generations = mode.equals("trial") ? 1 : pass;
            assert live(parents) == generations * layout.size();
            assert live(children) == generations * n;
        }
        long end = heap();
        System.out.printf("%s rebuilds=8 retained=%d children=%d bytes=%d%n",
                mode, live(parents), live(children), end - base);
        roots = null;
        reload();
        heap();
        assert live(children) == 0 && live(parents) == 0;
    }

    public static void main(String[] args) throws Exception {
        boolean trial = args[0].equals("trial");
        identities();
        if (trial) reloadWhileBuilding();
        var collision = Deduplicator.makeMultipartModel(selectors(new Child(-1)));
        var a = new Child(-2);
        var rebuilt = replace(a, trial);
        heap();
        assert rebuilt == Deduplicator.makeMultipartModel(selectors(a));
        assert collision != rebuilt;
        Reference.reachabilityFence(collision);
        timings(args[0]);
        var layout = Files.readAllLines(Path.of("models")).stream()
                .map(line -> Arrays.stream(line.split(" ")).mapToInt(Integer::parseInt).toArray()).toList();
        int n = layout.stream().flatMapToInt(Arrays::stream).max().orElseThrow() + 1;
        assert n == 3305 && layout.size() == 407;
        var expectedParents = new java.util.HashSet<List<Integer>>();
        var expectedChildren = new java.util.HashSet<Integer>();
        for (int i = 0; i < layout.size(); i += 4) {
            var ids = Arrays.stream(layout.get(i)).boxed().toList();
            expectedParents.add(ids);
            expectedChildren.addAll(ids);
        }
        long expected = layout.stream().filter(row -> expectedParents.contains(Arrays.stream(row).boxed().toList())).count();
        heap();
        long base = heap();
        populate(layout, n);
        long all = heap() - base;
        assert live(parents) == layout.size() && live(children) == n;
        for (int i = 0; i < roots.length; i++) if (i % 4 != 0) roots[i] = null;
        long quarter = heap() - base;
        int held = live(parents), parts = live(children);
        assert trial ? held == expected && parts == expectedChildren.size() : held == layout.size() && parts == n;
        roots = null;
        heap();
        assert live(parents) == (trial ? 0 : layout.size());
        assert live(children) == (trial ? 0 : n);
        System.out.printf("%s bytes all=%d quarter=%d retained parent/child quarter=%d/%d none=%d/%d%n",
                args[0], all, quarter, held, parts, live(parents), live(children));
        reload();
        heap();
        assert live(parents) == 0 && live(children) == 0;
        churn(args[0], layout, n);
        System.out.println("PASS identity, reload, concurrent construction, replacement, parent and child lifetime");
    }
}
