import java.lang.management.ManagementFactory;
import java.nio.file.*;
import io.wispforest.accessories.AccessoriesLoaderInternals;
import io.wispforest.accessories_compat.utils.ImmutableDelegatingMap;
import io.wispforest.accessories_compat.utils.MapComparator;
import java.util.*;
import java.util.function.*;
import net.minecraft.resources.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.*;
import za.co.infernos.fairylights.server.fastener.*;
import za.co.infernos.fairylights.server.block.entity.FastenerBlockEntity;

public class ReplayModScans {
    private static final com.sun.management.ThreadMXBean BEAN =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final StringBuilder result = new StringBuilder();

    public static void main(String[] args) throws Exception {
        System.out.println(args[0]);
        slots();
        ordering();
        scopes();
        lights();
        seasons();
        SurveyProbe.check();
        Files.writeString(Path.of(args[0] + ".results"), result);
    }

    private static void measure(String label, int n, Runnable work) {
        for (int i = 0; i < n / 5; i++) work.run();
        long before = BEAN.getCurrentThreadAllocatedBytes();
        long start = BEAN.getCurrentThreadCpuTime();
        for (int i = 0; i < n; i++) work.run();
        long elapsed = BEAN.getCurrentThreadCpuTime() - start;
        long bytes = BEAN.getCurrentThreadAllocatedBytes() - before;
        System.out.printf("%s %,d calls %.1f B/call %.1f CPU ns/call%n", label, n, (double)bytes/n, (double)elapsed/n);
    }

    private static volatile int sink;

    private static void slots() throws Exception {
        var type = Class.forName(CheckModScans.SLOT);
        var slot = (SlotFixture) type.getConstructor().newInstance();
        var check = java.lang.invoke.MethodHandles.lookup().findVirtual(type, "validIndex",
                java.lang.invoke.MethodType.methodType(boolean.class, int.class)).bindTo(slot);
        for (boolean dev : List.of(false, true)) for (String name : new String[]{null, "hat"}) {
            AccessoriesLoaderInternals.dev = dev;
            slot.name = name;
            for (int n : List.of(0, 1, 8, 32)) for (int i : new int[]{-1, 0, n-1, n, Integer.MAX_VALUE}) {
                slot.size = n;
                SlotFixture.message = null;
                boolean valid;
                try { valid = (boolean) check.invokeExact(i); }
                catch (Throwable error) { throw new AssertionError(error); }
                assert valid == (i >= 0 && i < n);
                assert (SlotFixture.message != null) == (!valid && dev);
                if (!valid && dev && name != null) assert SlotFixture.message.contains(name);
                result.append(valid).append(SlotFixture.message);
            }
        }
        AccessoriesLoaderInternals.dev = false;
        measure("valid named slot", 1_000_000, () -> {
            try { sink = (boolean) check.invokeExact(sink & 7) ? 1 : 0; }
            catch (Throwable error) { throw new AssertionError(error); }
        });
    }

    private static void ordering() {
        var slots = new LinkedHashMap<String, Integer>();
        var comparator = new MapComparator<String,Integer>(Comparator.reverseOrder(), Integer::compare,
                Comparator.comparingInt(e -> e.getValue() % 3));
        var view = new ImmutableDelegatingMap<>("test", String.class, Integer.class, slots,
                UnaryOperator.identity(), UnaryOperator.identity(), Function.identity(), Function.identity(), comparator);
        for (int n : List.of(0, 1, 7, 16, 31, 64, 128, 20)) {
            slots.clear();
            for (int i = n; i > 0; i--) slots.put("k" + i, i);
            var values = view.values().iterator();
            if (n > 0) slots.put("added", 0);
            var ordered = slots.entrySet().stream().sorted(comparator.entryComparator()).toList();
            assert new ArrayList<>(view.entrySet()).equals(ordered);
            assert new ArrayList<>(view.keySet()).equals(slots.keySet().stream().sorted(comparator.keyComparator()).toList());
            for (var entry : ordered) {
                assert values.hasNext() && values.hasNext();
                assert entry.getValue().equals(values.next());
            }
            assert !values.hasNext();
            try { values.next(); throw new AssertionError(); }
            catch (NoSuchElementException expected) { }
            result.append(view.keySet()).append(view.values()).append(view.entrySet());
        }
        measure("21 sorted slots", 100_000, () -> {
            int sum = 0;
            for (var value : view.values()) sum = sum * 31 + value;
            sink = sum;
        });
    }

    private static void scopes() throws Exception {
        var type = Class.forName(CheckModScans.FM);
        var ctor = type.getDeclaredConstructor(long.class, LongSupplier.class);
        var resolve = type.getDeclaredMethod("resolve", Object.class, boolean.class, Supplier.class);
        var invalidate = type.getDeclaredMethod("invalidate", Object.class);
        var clear = type.getDeclaredMethod("clear");
        for (var m : List.of(ctor, resolve, invalidate, clear)) m.setAccessible(true);
        long[] now = {5};
        Object cache = ctor.newInstance(10L, (LongSupplier)()->now[0]);
        Object a = new String("same"), b = new String("same");
        int[] count = {0};
        Supplier<Integer> next = () -> ++count[0];
        for (var scope : List.of(a,a,b,a)) for (boolean slider : List.of(false,true))
            result.append(resolve.invoke(cache, scope, slider, next));
        assert count[0] == 4;
        invalidate.invoke(cache, a);
        assert resolve.invoke(cache, a, false, next).equals(5);
        now[0] += 10;
        assert resolve.invoke(cache, a, false, next).equals(6);
        clear.invoke(cache);
        assert resolve.invoke(cache, a, false, next).equals(7);
        var lookup = java.lang.invoke.MethodHandles.lookup().unreflect(resolve).bindTo(cache);
        measure("same menu scope", 1000000, () -> {
            try { assert ((Object)lookup.invokeExact(a, false, (Supplier<?>)next)).equals(7); }
            catch (Throwable e) { throw new AssertionError(e); }
        });
    }

    private static void lights() {
        var chunk = new LevelChunk();
        for (int i = 0; i < 512; i++) chunk.blocks.put(i, new BlockEntity());
        var inside = new FastenerBlockEntity() {};
        Fastener<?> point = () -> new Vec3(1,1,1);
        inside.value = Optional.of(point);
        chunk.blocks.put(7, inside);
        var outside = new FastenerBlockEntity();
        outside.value = Optional.of(() -> new Vec3(3,3,3));
        chunk.blocks.put(8, outside);
        var found = new LinkedHashSet<Fastener<?>>();
        var event = new CollectFastenersEvent(null, new AABB(0,0,0,2,2,2), found);
        measure("512 blocks", 20000, () -> {
            found.clear();
            event.accept(chunk);
            assert found.size() == 1 && found.contains(point);
        });
        var override = new CollectFastenersEvent(null, new AABB(0,0,0,2,2,2), found) {
            int seen;
            @Override public void accept(BlockEntity block) { seen++; }
        };
        override.accept(chunk);
        assert override.seen == 512;
        chunk.blocks.remove(7);
        found.clear();
        event.accept(chunk);
        assert found.isEmpty();
    }

    private static void seasons() {
        var config = new sereneseasons.config.SeasonsConfig();
        var key = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, ResourceLocation.parse("test:world"));
        var other = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, ResourceLocation.parse("test:other"));
        config.whitelistedDimensions = List.of("test:x", "test:world");
        assert !config.isDimensionWhitelisted(other);
        measure("dimension", 200000, () -> { assert config.isDimensionWhitelisted(key); });
        config.whitelistedDimensions = List.of("test:other");
        assert !config.isDimensionWhitelisted(key);
        assert config.isDimensionWhitelisted(other);
    }
}
