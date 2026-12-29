import com.cybersicilian.exile_core.client.perf.ElementFaces;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.lang.ref.Reference;
import java.util.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.SimpleBakedModel.Builder;
import net.minecraft.core.Direction;

/** Same pre-parsed inputs, parent quad class and thread for four independently woven bakery/builder pairs. */
public final class CompareBakes {
    private static final ThreadMXBean CLOCK = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final boolean ELEMENTS = Boolean.getBoolean("test.elements");
    private static final String[] MODES = ELEMENTS ? new String[]{"stock", "order", "elements", "combined"}
            : new String[]{"stock", "order", "faces", "both"};
    public static final boolean GENERATED = Boolean.getBoolean("test.generated");
    private static final int COUNT = GENERATED ? 155130 : 471450;

    public record Face(BlockElement part, BlockElementFace face, Direction side, TextureAtlasSprite sprite) {}
    public interface Pass {
        Object[] run(Face[][] models);
        ElementFaces index();
        void resetIndex();
        List<?> output(Object builder) throws IllegalAccessException;
    }

    // Loaded by the same child as the two patched classes. Leave the builders live until measurement ends.
    public static final class Runner implements Pass {
        private final FaceBakery bakery = new FaceBakery();
        private final java.lang.reflect.Field unculled;
        private ElementFaces lookup;
        private final ElementFaces.Bake bake = (p, f, s, d, state) ->
                bakery.bakeQuad(p.from, p.to, f, s, d, state, p.rotation, p.shade);
        public Runner(boolean elements) throws Exception {
            lookup = elements ? Objects.requireNonNull(ElementFaces.bind()) : null;
            if (getClass().getClassLoader() != FaceBakery.class.getClassLoader()
                    || getClass().getClassLoader() != Builder.class.getClassLoader()) throw new AssertionError();
            unculled = Builder.class.getDeclaredField("unculledFaces");
            unculled.setAccessible(true);
        }

        @Override public void resetIndex() {
            if (lookup != null) lookup = Objects.requireNonNull(ElementFaces.bind());
        }

        @Override public ElementFaces index() { return lookup; }

        @Override public Object[] run(Face[][] models) {
            var result = new Object[models.length];
            for (int i = 0; i < models.length; ++i) {
                var builder = new Builder(true, true, true, null, null);
                for (var face : models[i]) {
                    var part = face.part();
                    var q = lookup == null || (GENERATED
                            && !ElementFaces.accepts("everycomp:block/hc/sample", face.sprite()))
                            ? bakery.bakeQuad(part.from, part.to, face.face(), face.sprite(), face.side(),
                                    BlockModelRotation.X0_Y0, part.rotation, part.shade)
                            : lookup.bake(part, face.face(), face.sprite(), face.side(), BlockModelRotation.X0_Y0, bake);
                    builder.addUnculledFace(q);
                }
                result[i] = builder;
            }
            return result;
        }

        @Override public List<?> output(Object builder) throws IllegalAccessException {
            return (List<?>) unculled.get(builder);
        }
    }

    private static Face[][] inputs(String file) throws Exception {
        var result = new ArrayList<Face[]>();
        int files = CheckPool.visitModels(file, (parts, textures) -> {
            var faces = new ArrayList<Face>();
            for (var part : parts) for (var entry : part.faces.entrySet()) {
                var f = entry.getValue();
                faces.add(new Face(part, f, entry.getKey(), CheckPool.resolve(f.texture(), textures)));
            }
            result.add(faces.toArray(Face[]::new));
        });
        System.out.println("models=" + result.size() + " faces=" + result.stream().mapToInt(a -> a.length).sum());
        assert GENERATED ? files == 4018 && result.size() == files : files == 12109 && result.size() == 11903;
        return result.toArray(Face[][]::new);
    }

    private static int check(Pass builder, Face[][] data, Object[] result, BakedQuad[] expected,
                             boolean reference, Object[] first, int earlier) throws Exception {
        var faces = Collections.newSetFromMap(new IdentityHashMap<BakedQuad, Boolean>(earlier + COUNT));
        long digest = 0;
        int i = 0;
        assert result.length == data.length;
        for (int model = 0; model < data.length; model++) {
            var output = builder.output(result[model]);
            assert output.size() == data[model].length;
            for (var o : output) {
                var q = (BakedQuad) o;
                faces.add(q);
                if (reference) {
                    digest = 31 * digest + Arrays.hashCode(q.getVertices());
                    expected[i] = q;
                } else {
                    var orig = expected[i];
                    assert Arrays.equals(orig.getVertices(), q.getVertices()) && orig.getSprite() == q.getSprite();
                    assert orig.getTintIndex() == q.getTintIndex() && orig.getDirection() == q.getDirection();
                    assert orig.isShade() == q.isShade() && orig.hasAmbientOcclusion() == q.hasAmbientOcclusion();
                }
                i++;
            }
        }
        if (reference) System.out.printf("reference=%d digest=%x%n",i,digest);
        assert i == COUNT && (!reference || digest == (GENERATED ? 0x6bf2c15ab8d44c2cL : 0x6d60c50b8cd8ca70L));
        // Count only the additional live identities. Keep the sets outside both timed regions.
        if (first != null) {
            for (var b : first) for (var q : builder.output(b)) faces.add((BakedQuad) q);
        }
        return faces.size() - earlier;
    }

    private record Sample(long ns, long bytes, int faces) {}
    private static Sample[] measure(Pass builder, Face[][] data, BakedQuad[] expected, boolean share) throws Exception {
        builder.resetIndex();
        CheckPool.reset();
        System.gc();
        var samples = new Sample[2];
        Object[] first = null;
        for (int step = 0; step < 2; ++step) {
            long before = CLOCK.getCurrentThreadAllocatedBytes();
            long start = CLOCK.getCurrentThreadCpuTime();
            Object[] result = builder.run(data);
            long ns = CLOCK.getCurrentThreadCpuTime() - start;
            long bytes = CLOCK.getCurrentThreadAllocatedBytes() - before;
            int count = check(builder, data, result, expected, false, first, step == 0 ? 0 : samples[0].faces);
            assert share ? count >= 0 && count < (GENERATED ? COUNT : ELEMENTS ? 190000 : 120000) : count == COUNT : count;
            samples[step] = new Sample(ns, bytes, count);
            if (step == 0) first = result;
        }
        Reference.reachabilityFence(first);
        return samples;
    }

    // Shuffle whole models and the checked reference spans together. A fixed order exposes
    // cache churn when related pieces no longer arrive in contiguous groups.
    private static void shuffled(Pass[] pass, Face[][] data, BakedQuad[] expected, int[][] schedule) throws Exception {
        int[] offsets = new int[data.length];
        var order = new ArrayList<Integer>();
        for (int i = 0, n = 0; i < data.length; i++) {
            order.add(i);
            offsets[i] = n;
            n += data[i].length;
        }
        Collections.shuffle(order, new Random(3709));
        var mixed = new Face[data.length][];
        var reference = new BakedQuad[COUNT];
        int offset = 0;
        for (int i = 0; i < data.length; i++) {
            int id = order.get(i);
            mixed[i] = data[id];
            System.arraycopy(expected, offsets[id], reference, offset, mixed[i].length);
            offset += mixed[i].length;
        }
        for (int round = 0; round < 8; round++) for (int mode : schedule[round & 3]) {
            var runner = pass[mode];
            runner.resetIndex();
            CheckPool.reset();
            System.gc();
            long before = CLOCK.getCurrentThreadAllocatedBytes(), start = CLOCK.getCurrentThreadCpuTime();
            var output = runner.run(mixed);
            long elapsed = CLOCK.getCurrentThreadCpuTime() - start;
            long allocated = CLOCK.getCurrentThreadAllocatedBytes() - before;
            int count = check(runner, mixed, output, reference, false, null, 0);
            assert mode < 2 ? count == COUNT : count < COUNT;
            System.out.printf(Locale.ROOT, "SHUFFLE %d %s cpuMs=%.3f allocMiB=%.3f addedFaces=%d%n",
                    round, MODES[mode], elapsed / 1e6, allocated / 1048576d, count);
        }
    }

    // Separate untimed pass. Charge every occupied slot, including a cleared weak entry,
    // before the retained models can become unreachable. Count only 48-byte faces saved.
    private static void windows(Face[][] models) throws Exception {
        var slotsField = ElementFaces.class.getDeclaredField("slots");
        slotsField.setAccessible(true);
        var loader = new CheckWinding("combined");
        var runner = (Pass) loader.loadClass("CompareBakes$Runner").getConstructor(boolean.class).newInstance(true);
        var slots = (java.util.concurrent.atomic.AtomicReferenceArray<?>) slotsField.get(runner.index());
        CheckPool.reset();
        var live = new IdentityHashMap<BakedQuad, Boolean>();
        int first = 0, faces = 0;
        for (int limit : new int[]{256, 1024, 2048, models.length}) {
            for (var builder : runner.run(Arrays.copyOfRange(models, first, limit))) {
                for (var face : runner.output(builder)) {
                    live.put((BakedQuad) face, true);
                    faces++;
                }
            }
            int occupied = 0;
            for (int i = 0; i < slots.length(); i++) if (slots.get(i) != null) occupied++;
            int bytes = 8 * slots.length() + 272 * occupied;
            if (GENERATED && limit == models.length) {
                assert faces == COUNT && occupied < 2000 && (faces - live.size()) * 48 > bytes;
            }
            System.out.printf("WINDOW models=%d faces=%d avoided=%d occupied=%d chargedBytes=%d savedBytes=%d%n",
                    limit, faces, faces - live.size(), occupied, bytes, (faces - live.size()) * 48 - bytes);
            first = limit;
        }
        Reference.reachabilityFence(live);
    }

    public static void main(String[] args) throws Exception {
        if (!CompareBakes.class.desiredAssertionStatus()) throw new AssertionError();
        if (!CLOCK.isCurrentThreadCpuTimeSupported() || !CLOCK.isThreadCpuTimeEnabled()
                || !CLOCK.isThreadAllocatedMemorySupported() || !CLOCK.isThreadAllocatedMemoryEnabled())
            throw new IllegalStateException("Thread CPU and allocation counters required");
        var data = inputs(args[0]);
        var pass = new Pass[4];
        for (int i = 0; i < 4; ++i) {
            var loader = new CheckWinding(MODES[i]);
            pass[i] = (Pass) loader.loadClass("CompareBakes$Runner").getConstructor(boolean.class).newInstance(ELEMENTS && i >= 2);
        }
        var expected = new BakedQuad[COUNT];
        assert check(pass[0], data, pass[0].run(data), expected, true, null, 0) == COUNT;
        // Each mode occupies each position and follows every other mode in each four-round cycle.
        int[][] order = {{0, 1, 3, 2}, {1, 2, 0, 3}, {2, 3, 1, 0}, {3, 0, 2, 1}};
        var samples = new Sample[4][8][];
        for (int round = -2; round < 8; ++round) {
            for (int mode : order[round & 3]) {
                var pair = measure(pass[mode], data, expected, mode >= 2);
                if (round >= 0) samples[mode][round] = pair;
            }
            System.out.println("verified round " + round);
        }
        for (int step = 0; step < 2; ++step) for (int mode = 0; mode < 4; ++mode) {
            var cpu = new long[8];
            var bytes = new long[8];
            var faces = new int[8];
            int wins = 0;
            for (int i = 0; i < 8; ++i) {
                var sample = samples[mode][i][step];
                cpu[i] = sample.ns;
                bytes[i] = sample.bytes;
                faces[i] = sample.faces;
                if (sample.ns < samples[0][i][step].ns) wins++;
            }
            System.out.println("ns " + MODES[mode] + " " + Arrays.toString(cpu));
            Arrays.sort(cpu);
            Arrays.sort(bytes);
            Arrays.sort(faces);
            System.out.printf(Locale.ROOT,
                    "BAKE %s %s cpuMs=%.3f allocMiB=%.3f addedFaces=%d-%d fasterThanStock=%d/8%n",
                    step == 0 ? "fresh" : "repeat", MODES[mode], (cpu[3] + cpu[4]) / 2e6,
                    (bytes[3] + bytes[4]) / 2097152d, faces[0], faces[7], wins);
        }
        if (ELEMENTS) {
            shuffled(pass, data, expected, order);
            var dispersed = Arrays.asList(data.clone());
            Collections.shuffle(dispersed, new Random(3709));
            windows(dispersed.toArray(Face[][]::new));
        }
    }
}
