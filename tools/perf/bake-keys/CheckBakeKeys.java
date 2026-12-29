import com.cybersicilian.exile_core.client.perf.AppendOnlySet;
import com.cybersicilian.exile_core.client.perf.ModelKeySet;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import com.google.common.collect.Sets;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import static org.objectweb.asm.Opcodes.*;

public final class CheckBakeKeys {
    private static final String TARGET = "org.embeddedt.modernfix.neoforge.dynresources.ModelBakeEventHelper";
    private static final String STOCK = Type.getInternalName(ObjectLinkedOpenHashSet.class);
    private static final String PATCH = Type.getInternalName(ModelKeySet.class);
    private static final String FIELD = "topLevelModelLocations";

    private static void verify(byte[] bytes, String type) throws Exception {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.EXPAND_FRAMES);
        int writes = 0;
        for (var m : node.methods) {
            if (m.name.equals("<init>")) new Analyzer<>(new BasicVerifier()).analyze(node.name, m);
            for (var op : m.instructions) {
                if (op instanceof FieldInsnNode f && f.name.equals(FIELD) && f.getOpcode() == PUTFIELD) {
                    assert f.desc.equals("Ljava/util/Set;");
                    var call = (MethodInsnNode) f.getPrevious();
                    assert call.owner.equals(type) && call.name.equals("<init>") && call.desc.equals("(I)V");
                    var start = op.getPrevious();
                    while (start.getOpcode() != NEW) start = start.getPrevious();
                    assert ((TypeInsnNode) start).desc.equals(type);
                    writes++;
                }
            }
        }
        assert writes == 1;
    }

    private static void weave() throws Exception {
        byte[] original;
        try (var in = ClassLoader.getSystemResourceAsStream(TARGET.replace('.', '/') + ".class")) {
            original = in.readAllBytes();
        }
        verify(original, STOCK);
        LoadingModList.installed = Map.of("modernfix", new ModFileInfo(List.of(
                CheckOptimizationOptions.mod("modernfix", "5.28.0+mc1.21.1"))));
        System.setProperty("exilecraft.compact", "true");
        System.setProperty("exilecraft.experiment.bakeKeys", "true");
        var transformer = OfflineMixin.start("keys.json");
        verify(transformer.transformClassBytes(TARGET, TARGET, original), PATCH);
        var rewrite = CompatMixinPlugin.class.getDeclaredMethod("indexBakeKeys", ClassNode.class);
        rewrite.setAccessible(true);
        for (int test = 0; test < 4; test++) {
            var node = new ClassNode();
            new ClassReader(original).accept(node, 0);
            var field = node.fields.stream().filter(f -> f.name.equals(FIELD)).findFirst().orElseThrow();
            if (test == 0) field.access = ACC_PUBLIC;
            if (test == 1) field.desc = "Ljava/util/List;";
            if (test == 2) node.name += "Changed";
            if (test == 3) for (var m : node.methods) for (var op : m.instructions)
                if (op instanceof MethodInsnNode c && c.owner.equals(STOCK)) c.desc = "(J)V";
            rewrite.invoke(null, node);
            for (var m : node.methods) for (var op : m.instructions) {
                if (op instanceof MethodInsnNode c) assert !c.owner.equals(PATCH);
                if (op instanceof TypeInsnNode t) assert !t.desc.equals(PATCH);
            }
        }
        System.out.println("PASS ModernFix allocation, client marker and incompatible shapes");
    }

    private record Collision(int value) {
        @Override public int hashCode() { return value & 127; }
    }

    private static void mutations() {
        var stock = new ObjectLinkedOpenHashSet<Collision>(1);
        var patch = new AppendOnlySet<Collision>(1);
        var random = new Random(3709);
        for (int i = 0; i < 30000; i++) {
            var key = i % 100 == 0 ? null : new Collision(random.nextInt(16000));
            assert stock.add(key) == patch.add(key);
            assert stock.contains(key) && patch.contains(key);
        }
        assert patch.size() > 8192 && patch.equals(stock) && stock.equals(patch);
        var hashCases = new AppendOnlySet<Integer>(0);
        var reference = new LinkedHashSet<Integer>();
        for (int i = 0; i < 50000; i++) {
            int value = i < 3 ? new int[]{0,Integer.MIN_VALUE,Integer.MAX_VALUE}[i] : random.nextInt();
            assert hashCases.add(value) == reference.add(value);
            assert hashCases.contains(value) && !hashCases.add(value);
            int probe = random.nextInt();
            assert hashCases.contains(probe) == reference.contains(probe);
        }
        assert hashCases.equals(reference) && reference.equals(hashCases);
        var traversal = new ArrayList<Integer>();
        hashCases.forEach(traversal::add);
        assert traversal.equals(new ArrayList<>(reference));
        assert !patch.contains(new Collision(-1)) && !patch.contains("unrelated");
        assert Arrays.equals(stock.toArray(), patch.stream().toArray());
        assert patch.spliterator().hasCharacteristics(Spliterator.ORDERED | Spliterator.DISTINCT);
        var a = stock.iterator();
        var b = patch.iterator();
        while (a.hasNext()) assert a.next() == b.next();
        assert !b.hasNext();
        try { b.next(); throw new AssertionError(); } catch (NoSuchElementException expected) {}
        try { b.remove(); throw new AssertionError(); } catch (UnsupportedOperationException expected) {}
        System.out.println("PASS growth, page boundaries, collisions, duplicates, nulls, identity and encounter order");
    }

    private static void runs() {
        var stock = new LinkedHashSet<Object>();
        var patch = new ModelKeySet<Object>(0);
        var random = new Random(3709);
        // An exact prefix can finish early, diverge, or be extended after colliding buckets.
        for (int g = 0; g < 8; g++) {
            var id = ResourceLocation.parse("fixture:prefix_" + g);
            var grid = List.of("start", "an", "c0", "d", "e", "f");
            for (int i = 0; i < (g == 2 ? 2 : grid.size()); i++) {
                var key = new ModelResourceLocation(id, g == 5 && i == 4 ? "different" : grid.get(i));
                for (String value : grid) {
                    var probe = new ModelResourceLocation(id, value);
                    assert patch.contains(probe) == stock.contains(probe);
                }
                assert patch.add(key) && stock.add(key) && !patch.add(key);
            }
        }
        // Same grids, colliding strings, changing widths, oversized runs and scattered inventory keys.
        for (int group = 0; group < 800; group++) {
            var id = ResourceLocation.parse("fixture:group_" + group);
            int width = group == 0 ? 4200 : group % 7 == 0 ? random.nextInt(130) : 65;
            for (int j = 0; j < width; j++) {
                var key = new ModelResourceLocation(id, j == 0 ? "an" : j == 1 ? "c0" : "slot=" + j);
                assert patch.add(key) && stock.add(key);
                assert !patch.add(new ModelResourceLocation(ResourceLocation.parse(id.toString()), key.variant()));
                assert patch.contains(key);
                if (group == 2 && j == 16) {
                    assert patch.add(null) && stock.add(null);
                    assert patch.add(id) && stock.add(id);
                }
            }
        }
        for (int i = 0; i < 24000; i++) {
            var id = ResourceLocation.parse("fixture:group_" + random.nextInt(800));
            var key = new ModelResourceLocation(id, i % 2 == 0 ? "inventory" : "slot=" + random.nextInt(200));
            assert patch.contains(key) == stock.contains(key);
            assert patch.add(key) == stock.add(key);
        }
        assert patch.equals(stock) && stock.equals(patch);
        var it = patch.iterator();
        for (var item : stock) assert it.next() == item;
        System.out.println("PASS shared layouts, growing runs, interleaved keys, fallback rehash and identity");
    }

    private static long arrays(Object set, Class<?> owner) throws Exception {
        long bytes = 0;
        for (var field : owner.getDeclaredFields()) {
            if (!field.getType().isArray() || java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true);
            Object value = field.get(set);
            if (value == null) continue;
            bytes += Sizes.size(value);
            if (value instanceof Object[][] pages)
                for (Object[] page : pages) if (page != null) bytes += Sizes.size(page);
        }
        return bytes;
    }

    // Count distinct backing arrays and run records, excluding the caller's original model keys.
    private static long storage(Object set) throws Exception {
        if (!(set instanceof ModelKeySet<?>)) return Sizes.size(set) + arrays(set, set.getClass());
        long bytes = Sizes.size(set) + arrays(set, AppendOnlySet.class);
        var field = ModelKeySet.class.getDeclaredField("runs");
        field.setAccessible(true);
        var runs = (Map<?,?>) field.get(set);
        bytes += Sizes.size(runs) + arrays(runs, runs.getClass());
        var tables = Collections.newSetFromMap(new IdentityHashMap<>());
        for (String name : List.of("scratch", "recent")) {
            var holder = ModelKeySet.class.getDeclaredField(name);
            holder.setAccessible(true);
            var cache = (char[][]) holder.get(set);
            bytes += Sizes.size(cache);
            Collections.addAll(tables, cache);
        }
        var table = runs.values().iterator().next().getClass().getDeclaredField("offsets");
        table.setAccessible(true);
        for (var run : runs.values()) {
            bytes += Sizes.size(run);
            tables.add(table.get(run));
        }
        for (var offsets : tables) if (offsets != null) bytes += Sizes.size(offsets);
        return bytes;
    }

    private static ModelResourceLocation[] fixture(boolean generated) throws Exception {
        var keys = new ModelResourceLocation[Integer.parseInt(Files.readString(Path.of(generated ? "generatedCount" : "count")))];
        int i = 0;
        var variants = new HashMap<String,String>();
        var names = new HashMap<String,ResourceLocation>();
        try (var reader = Files.newBufferedReader(Path.of(generated ? "generated" : "variants"))) {
            for (String row; (row = reader.readLine()) != null;) {
                int sep = row.indexOf('\t');
                var block = names.computeIfAbsent(row.substring(0,sep), ResourceLocation::parse);
                var value = variants.computeIfAbsent(row.substring(sep+1), x -> x);
                keys[i++] = new ModelResourceLocation(block,value);
            }
        }
        // Preserve observed count, not an assumption that all models are resident at once in play.
        var grid = new String[64];
        for (int j = 0; j < grid.length; j++) grid[j] = "slot=" + j;
        while (i < keys.length) {
            var block = ResourceLocation.parse("fixture:block_" + i);
            for (String variant : grid) {
                keys[i++] = new ModelResourceLocation(block, variant);
                if (i == keys.length) break;
            }
        }
        return keys;
    }

    // Exercise the actual ModernFix lazy entry iterator. A key scan must never request a bake.
    @SuppressWarnings("unchecked")
    private static void entries(Set<ModelResourceLocation> visible, ModelResourceLocation[] keys) throws Exception {
        var type = Class.forName(TARGET + "$DynamicModelEntrySet");
        var ctor = type.getDeclaredConstructor(Map.class, Set.class);
        ctor.setAccessible(true);
        class Registry extends HashMap<ModelResourceLocation, Object> {
            int reads;
            @Override public Object get(Object key) { reads++; return super.get(key); }
        }
        var registry = new Registry();
        var entries = (Set<Map.Entry<ModelResourceLocation, Object>>)ctor.newInstance(registry, visible);
        int i = 0;
        for (var entry : entries) assert entry.getKey() == keys[i++];
        // Entry iteration covers visible locations. ModernFix reports only the backing registry's size.
        assert registry.reads == 0 && i == visible.size() && entries.size() == 0;
        var first = entries.iterator().next();
        assert first.getValue() == null && registry.reads == 1;
        first.setValue(null);
        assert entries.size() == 1 && registry.size() == 1 && registry.containsKey(keys[0]);
        try { entries.removeAll(entries); throw new AssertionError(); } catch (UnsupportedOperationException expected) {}
    }

    // Define both verified pilot classes together. The loader otherwise sees the same dependencies.
    private static final class Pilot extends ClassLoader {
        private Class<?> loadPrevious(String suffix) throws Exception {
            byte[] bytes = Files.readAllBytes(Path.of("previous" + suffix + ".class"));
            return defineClass(AppendOnlySet.class.getName() + suffix, bytes, 0, bytes.length);
        }
    }

    private static java.lang.reflect.Constructor<?> previous;

    @SuppressWarnings("unchecked")
    private static long measure(ModelResourceLocation[] keys, String mode) throws Exception {
        var timer = ManagementFactory.getThreadMXBean();
        var heap = (com.sun.management.ThreadMXBean) timer;
        long allocated = heap.getCurrentThreadAllocatedBytes();
        long start = timer.getCurrentThreadCpuTime();
        Set<ModelResourceLocation> set = switch (mode) {
            case "stock" -> new ObjectLinkedOpenHashSet<>(keys.length);
            case "pilot" -> (Set<ModelResourceLocation>) previous.newInstance(keys.length);
            case "grouped" -> new ModelKeySet<>(keys.length);
            default -> throw new AssertionError(mode);
        };
        for (var key : keys) if (!set.add(key)) throw new AssertionError(key);
        long added = timer.getCurrentThreadCpuTime();
        allocated = heap.getCurrentThreadAllocatedBytes() - allocated;
        int i = 0;
        for (var key : set) if (keys[i++] != key) throw new AssertionError();
        long iterated = timer.getCurrentThreadCpuTime();
        for (var key : keys) if (!set.contains(key)) throw new AssertionError();
        long found = timer.getCurrentThreadCpuTime();
        assert set.size() == i && i == keys.length;
        var filtered = Sets.filter(set, k -> k.id().getNamespace().equals("everycomp"));
        entries(filtered, keys);
        var visible = Collections.unmodifiableSet(filtered);
        int seen = 0;
        for (var key : visible) assert keys[seen++] == key;
        assert seen > 0 && (seen == keys.length || !visible.contains(keys[seen]));
        var copy = new ModelResourceLocation(keys[0].id(), keys[0].variant());
        assert visible.contains(copy) && !set.add(copy);
        try { visible.remove(copy); throw new AssertionError(); } catch (UnsupportedOperationException expected) {}
        long bytes = storage(set);
        System.out.printf(Locale.ROOT,"%s keys=%d visible=%d bytes=%d allocated=%d addMs=%.2f scanMs=%.2f lookupMs=%.2f%n",
                mode,i,seen,bytes,allocated,(added-start)/1e6,(iterated-added)/1e6,(found-iterated)/1e6);
        return bytes;
    }

    // More distinct resources than the run cap. All later keys are interleaved.
    private static void scattered() throws Exception {
        int n = 135000;
        var set = new ModelKeySet<ModelResourceLocation>(2 * n);
        for (String variant : List.of("first", "last")) {
            for (int i = 0; i < n; i++) {
                var id = ResourceLocation.parse("fixture:scattered_" + i);
                var key = new ModelResourceLocation(id, variant);
                assert !set.contains(key) && set.add(key);
            }
        }
        int seen = 0;
        for (var key : set) {
            assert key.id().getPath().equals("scattered_" + (seen % n));
            assert key.variant().equals(seen++ < n ? "first" : "last");
            assert set.contains(key) && !set.add(key);
        }
        assert seen == 2 * n && set.size() == seen;
        long bytes = storage(set);
        var stock = new ObjectLinkedOpenHashSet<ModelResourceLocation>(seen);
        assert stock.addAll(set) && stock.equals(set);
        long stockBytes = storage(stock);
        assert bytes < stockBytes;
        System.out.println("PASS scattered keys over the ID cap, bytes=" + bytes + " stock=" + stockBytes);
    }

    private static void compare(boolean generated) throws Exception {
        var keys = fixture(generated);
        for (boolean first : new boolean[]{false,true}) {
            System.gc();
            long a = measure(keys, first ? "grouped" : "stock");
            long pilot = 0;
            if (previous != null) {
                System.gc();
                pilot = measure(keys, "pilot");
            }
            System.gc();
            long b = measure(keys, first ? "stock" : "grouped");
            if (pilot > 0) assert (first ? a : b) < pilot;
            long saved = first ? b-a : a-b;
            assert saved > 0;
            System.out.printf(Locale.ROOT,"saved %.2f MiB per event set%n", saved / 1048576.0);
        }
    }

    public static void main(String[] args) throws Exception {
        if (!CheckBakeKeys.class.desiredAssertionStatus()) throw new AssertionError();
        weave();
        mutations();
        runs();
        if (Files.exists(Path.of("generated"))) {
            var loader = new Pilot();
            previous = loader.loadPrevious("").getConstructor(int.class);
            loader.loadPrevious("$1");
        }
        compare(false);
        if (Files.exists(Path.of("generated"))) compare(true);
        scattered();
    }
}
