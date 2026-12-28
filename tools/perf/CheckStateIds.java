import com.cybersicilian.exile_core.client.perf.ClientStateId;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.IdMapper;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import static org.objectweb.asm.Opcodes.*;

/** Exercise the real clearable NeoForge registry and IdMapper. No game or world bootstrap. */
public final class CheckStateIds extends ClassLoader {
    private static final String ROOT = "net.neoforged.neoforge.registries.";
    private static final String MAP = ROOT + "NeoForgeRegistryCallbacks$BlockCallbacks$ClearableObjectIntIdentityMap";
    private static final String STATE = "net.minecraft.world.level.block.state.BlockState";
    private static IMixinTransformer transformer;
    private final boolean optimize;
    private final boolean payload;
    private final MethodHandle make;
    private final Method clear;
    private final IdMapper<Object> registry;

    @SuppressWarnings("unchecked")
    CheckStateIds(boolean optimize, boolean payload) throws Exception {
        this.payload = payload;
        this.optimize = optimize;
        Class<?> type = loadClass(STATE);
        assert ClientStateId.class.isAssignableFrom(type) == optimize;
        make = MethodHandles.publicLookup().findConstructor(type, MethodType.methodType(void.class))
                .asType(MethodType.methodType(Object.class));
        registry = (IdMapper<Object>) loadClass(ROOT + "GameData").getMethod("getBlockStateIDMap").invoke(null);
        assert registry.getClass() == loadClass(MAP);
        clear = registry.getClass().getDeclaredMethod("clear");
        clear.setAccessible(true);
    }

    @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (!(name.equals(STATE) || name.equals(ROOT + "GameData")
                || name.startsWith(ROOT + "NeoForgeRegistryCallbacks"))) return super.loadClass(name, resolve);
        var existing = findLoadedClass(name);
        if (existing != null) return existing;
        try (var stream = getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
            byte[] bytes = stream.readAllBytes();
            if (optimize && (name.equals(STATE) || name.equals(MAP)))
                bytes = transformer.transformClassBytes(name, name, bytes);
            if (name.equals(STATE)) bytes = fixture(bytes);
            return defineClass(name, bytes, 0, bytes.length);
        } catch (java.io.IOException ex) { throw new ClassNotFoundException(name, ex); }
    }

    // Remove game dependencies after weaving. With a payload int a second
    // int costs a full 8 bytes with standard compressed pointers and 8-byte alignment.
    private byte[] fixture(byte[] bytes) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        node.superName = "java/lang/Object";
        node.signature = null;
        node.interfaces.removeIf(name -> !name.equals(Type.getInternalName(ClientStateId.class)));
        node.methods.removeIf(m -> !m.name.startsWith("exile$"));
        node.fields.removeIf(f -> !f.name.startsWith("exile$"));
        if (payload) node.visitField(ACC_PUBLIC, "payload", "I", null, null);
        var ctor = node.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitVarInsn(ALOAD, 0);
        ctor.visitMethodInsn(INVOKESPECIAL, node.superName, "<init>", "()V", false);
        ctor.visitInsn(RETURN);
        ctor.visitMaxs(1, 1);
        var out = new ClassWriter(0);
        node.accept(out);
        return out.toByteArray();
    }

    private void reset() throws Exception { clear.invoke(registry); }

    private int reverseCapacity() throws Exception {
        var backing = IdMapper.class.getDeclaredField("tToId");
        backing.setAccessible(true);
        var reverse = backing.get(registry);
        var keys = reverse.getClass().getDeclaredField("key");
        keys.setAccessible(true);
        return ((Object[]) keys.get(reverse)).length;
    }

    private static void parity(CheckStateIds stock, CheckStateIds changed) throws Throwable {
        var expected = stock.registry;
        var actual = changed.registry;
        var keys = new Object[64];
        for (int i = 0; i < keys.length; i++) keys[i] = changed.make.invokeExact();
        var random = new Random(3709);
        for (int round = 0; round < 100; round++) {
            stock.reset();
            changed.reset();
            assert expected.size() == actual.size() && actual.size() == 0;
            for (var key : keys) assert actual.getId(key) == -1;
            for (int i = 0; i < 128; i++) {
                Object key = keys[random.nextInt(keys.length)];
                if (i == 100 && round % 3 == 0) key = null;
                if (i == 101 && round % 3 == 1) key = new Object();
                if (i >= 96 && round % 3 == 2) {
                    int slot = random.nextInt(180);
                    expected.addMapping(key, slot);
                    actual.addMapping(key, slot);
                } else {
                    expected.add(key);
                    actual.add(key);
                }
                assert expected.size() == actual.size();
                assert expected.getId(key) == actual.getId(key);
                for (var k : keys) assert expected.getId(k) == actual.getId(k);
                for (int j = -1; j < 185; j++) {
                    assert expected.byId(j) == actual.byId(j);
                    assert expected.contains(j) == actual.contains(j);
                }
            }
            var other = actual.iterator();
            for (var entry : expected) assert other.next() == entry;
            assert !other.hasNext();
        }
        stock.reset();
        changed.reset();
        System.out.println("100 clear/rebuild rounds and 12,800 writes match NeoForge");
    }

    @SuppressWarnings("unchecked")
    private void independentMap() throws Throwable {
        var ctor = registry.getClass().getDeclaredConstructor();
        ctor.setAccessible(true);
        var second = (IdMapper<Object>) ctor.newInstance();
        var first = (Object) make.invokeExact();
        var last = (Object) make.invokeExact();
        registry.add(first);
        registry.add(last);
        second.add(last);
        second.add(first);
        assert second.getId(last) == 0 && second.getId(first) == 1;
        assert registry.getId(last) == 1 && registry.getId(first) == 0;
        reset();
        assert registry.getId(first) == -1 && second.getId(first) == 1;
    }

    private static long retained() {
        System.gc();
        var rt = Runtime.getRuntime();
        return rt.totalMemory() - rt.freeMemory();
    }

    private void measure(int count) throws Throwable {
        var allocations = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        for (int i = 0; i < 256; i++) registry.add((Object) make.invokeExact());
        reset();
        int empty = reverseCapacity();
        long start = retained();
        long before = allocations.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < count; i++) registry.add((Object) make.invokeExact());
        long allocated = allocations.getCurrentThreadAllocatedBytes() - before;
        long delta = retained() - start;
        assert registry.size() == count;
        for (int i = 0; i < count; i++) assert registry.getId(registry.byId(i)) == i;
        int slots = reverseCapacity();
        assert (slots == empty) == optimize;
        System.out.printf(Locale.ROOT, "%s %,d states, %,d reverse slots, %.2f MiB retained, %.2f MiB allocated%n",
                optimize ? "indexed" : "stock", count, slots, delta / 1048576.0, allocated / 1048576.0);
        timeLookups(count);
        reset();
        assert registry.size() == 0;
    }

    // Diagnostic only. Keep the shuffle and its memory out of the registration measurements.
    private void timeLookups(int count) {
        var order = new Object[count];
        for (int i = 0; i < count; i++) order[i] = registry.byId(i);
        Collections.shuffle(Arrays.asList(order), new Random(3709));
        var samples = new long[9];
        for (int k = 0; k < samples.length; k++) {
            long checksum = 0;
            long now = System.nanoTime();
            for (var state : order) checksum += registry.getId(state);
            samples[k] = System.nanoTime() - now;
            assert checksum == (long) count * (count - 1) / 2;
        }
        Arrays.sort(samples);
        System.out.printf(Locale.ROOT, "shuffled median %.2f ns/lookup%n", samples[4] / (double) count);
    }

    public static void main(String[] args) throws Throwable {
        if (!CheckStateIds.class.desiredAssertionStatus()) throw new IllegalStateException("Pass -ea");
        transformer = OfflineMixin.start("ids.json");
        var changed = new CheckStateIds(true, true);
        parity(new CheckStateIds(false, true), changed);
        changed.independentMap();
        // Total across the 18 Dec server census. No claim about the eventual .8 state count.
        for (boolean payload : List.of(true, false)) {
            System.out.println(payload ? "Extra state field grows object" : "Extra state field fits padding");
            for (boolean enabled : List.of(false, true))
                new CheckStateIds(enabled, payload).measure(2_396_560);
        }
    }
}
