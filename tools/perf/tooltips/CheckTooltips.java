import com.google.common.collect.Multimap;
import com.mojang.datafixers.util.Pair;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import static org.violetmoon.quark.content.client.resources.AttributeSlot.POTION;

/** Exercise the real merged methods after stripping registry initialization. */
public final class CheckTooltips {
    private static final ThreadMXBean BEAN = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final Runtime JVM = Runtime.getRuntime();
    private static final ItemStack[] STACKS = new ItemStack[393_573];

    private static ItemStack stack(int i) {
        return (i & 1) == 0 ? new ItemStack((Void) null) : new ItemStack(null, 1, null);
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, Object> map(ItemStack item) {
        return item.quark$getCapturedAttributes();
    }

    private static void check(int n, boolean lazy, boolean previous) throws Exception {
        var field = ItemStack.class.getDeclaredField("capturedAttributes");
        field.setAccessible(true);
        var item = stack(n);
        assert (field.get(item) == null) == lazy;
        var a = map(item);
        assert previous ? a.getClass().getSimpleName().equals("DeferredHashMap") : a.getClass() == java.util.HashMap.class;
        assert a == map(item) && a != map(stack(n)) && a.isEmpty();
        var keys = a.keySet();
        var entries = a.entrySet();
        var values = a.values();
        a.put(null, null);
        assert keys.contains(null) && values.contains(null) && a.getOrDefault(null, 3) == null;
        entries.iterator().next().setValue(19);
        assert values.contains(19);
        keys.remove(null);
        assert entries.isEmpty();
        a.computeIfAbsent("b", key -> 7);
        a.merge("b", 1, (l, r) -> 8);
        assert entries.contains(Map.entry("b", 8));
        item.reset();
        assert (field.get(item) == null) == lazy;
        var attribute = new Attribute("armor");
        var first = new AttributeModifier(1);
        var second = new AttributeModifier(2);
        var pair = Pair.of(attribute, first);
        // Capture before any getter. Duplicates collapse and insertion order is retained.
        item.quark$capturePotionAttributes(List.of(pair, pair, Pair.of(attribute, second)));
        var b = map(item);
        assert b != a && keys.equals(Set.of("b")) && b.size() == 1;
        assert b.get(POTION) instanceof Multimap<?, ?>;
        assert List.copyOf(((Multimap<?, ?>) b.get(POTION)).values()).equals(List.of(first, second));
        item.quark$capturePotionAttributes(List.of());
        assert b == map(item) && ((Multimap<?, ?>) b.get(POTION)).isEmpty();
        item.reset();
        assert map(item) != b && map(item).isEmpty() && b.containsKey(POTION);

        var fresh = stack(n);
        try (var pool = Executors.newFixedThreadPool(4)) {
            var start = new CountDownLatch(1);
            var readers = IntStream.range(0, 12).mapToObj(i -> pool.submit(() -> {
                start.await();
                return map(fresh);
            })).toList();
            start.countDown();
            for (var reader : readers) assert reader.get() == map(fresh);
        }
    }

    private static long retained() {
        JVM.gc();
        return JVM.totalMemory() - JVM.freeMemory();
    }

    private static void measure(String mode, String phase, Runnable run) {
        long base = retained();
        long start = BEAN.getCurrentThreadAllocatedBytes();
        run.run();
        long allocated = BEAN.getCurrentThreadAllocatedBytes() - start;
        long live = retained();
        if (phase.equals("reset")) {
            if (mode.equals("stock") || mode.equals("previous")) assert allocated >= STACKS.length * 16L;
            else assert allocated < STACKS.length : "reset allocated " + allocated;
        }
        System.out.printf("%s %s n=%d allocated=%d retainedDelta=%d%n", mode, phase, STACKS.length, allocated, live - base);
    }

    public static void main(String[] args) throws Exception {
        var mode = args[0];
        boolean lazy = mode.equals("compact") || mode.equals("standard");
        for (int n = 0; n < 2; n++) check(n, lazy, mode.equals("previous"));
        for (int i = 0; i < 20000; i++) {
            var item = stack(i);
            assert map(item).isEmpty();
            item.reset();
        }
        System.out.println("PASS " + mode + " both constructors, identity, views, potion, reset and concurrent first read");
        measure(mode, "create", () -> {
            for (int i = 0; i < STACKS.length; i++) STACKS[i] = stack(i);
        });
        measure(mode, "inspect", () -> {
            for (var item : STACKS) assert map(item).isEmpty();
        });
        measure(mode, "reset", () -> {
            for (var item : STACKS) item.reset();
        });
    }
}
