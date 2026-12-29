import com.mojang.serialization.Codec;
import com.sun.management.ThreadMXBean;
import io.wispforest.accessories.pond.stack.PatchedDataComponentMapExtension;
import io.wispforest.owo.ext.DerivedComponentMap;
import io.wispforest.owo.mixin.ext.ComponentMapImplAccessor;
import java.lang.management.ManagementFactory;
import java.util.Set;
import net.caffeinemc.mods.lithium.common.util.change_tracking.ChangePublisher;
import net.caffeinemc.mods.lithium.common.util.change_tracking.ChangeSubscriber;
import net.minecraft.core.component.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** No live registry. The merge, copy-on-write, callbacks, and derived maps use installed bytecode. */
public final class CheckComponents {
    private static final ThreadMXBean stats = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static final int COUNT = 494325;
    private static final DataComponentType<Integer> BASE = type(), INPUT = type(), OUTPUT = type();
    private static final DataComponentMap prototype = DataComponentMap.builder().set(BASE, 5).build();
    private static final Item plain = new Item();
    private static ItemStack[] retained;

    private static DataComponentType<Integer> type() {
        return new DataComponentType<>() {
            public Codec<Integer> codec() { return Codec.INT; }
            public StreamCodec<? super RegistryFriendlyByteBuf, Integer> streamCodec() { return null; }
        };
    }

    private static ItemStack stack(Item item) {
        return new ItemStack(item, 1, new PatchedDataComponentMap(prototype));
    }

    private static DerivedComponentMap inner(ItemStack stack) {
        var access = (ComponentMapImplAccessor) stack.getComponents();
        return (DerivedComponentMap) access.owo$getBaseComponents();
    }

    private static final class Dynamic extends Item {
        int calls;
        @Override public void deriveStackComponents(DataComponentMap data, DataComponentPatch.Builder patch) {
            ++calls;
            // The previous derived values must be cleared before the callback.
            assert data.get(OUTPUT) == null && data.get(BASE) == 5;
            int input = data.getOrDefault(INPUT, 0);
            if (input == -1) throw new IllegalArgumentException("test callback");
            if (input != 0) {
                patch.set(OUTPUT, input * 2);
                patch.remove(BASE);
            }
        }
    }

    private static DataComponentPatch input(int value) {
        return DataComponentPatch.builder().set(INPUT, value).build();
    }

    private static void validate(boolean lazy) throws Exception {
        var field = DerivedComponentMap.class.getDeclaredField("delegate");
        field.setAccessible(true);
        var item = new Dynamic();
        var stack = stack(item);
        var wrapper = inner(stack);
        assert item.calls == 1 && (field.get(wrapper) == null) == lazy;
        assert wrapper.keySet() == prototype.keySet() && wrapper.get(BASE) == 5;
        assert wrapper.hashCode() == prototype.hashCode();
        stack.applyComponents(input(8));
        var materialized = field.get(wrapper);
        assert materialized != null && item.calls == 2;
        assert stack.getComponents().get(OUTPUT) == 16 && !stack.getComponents().has(BASE);
        assert stack.getComponents().keySet().equals(Set.of(INPUT, OUTPUT));
        var copy = stack.copy();
        assert item.calls == 3 && inner(copy) != wrapper && inner(copy).equals(wrapper);
        assert field.get(inner(copy)) != materialized && copy.getComponents().get(OUTPUT) == 16;
        copy.applyComponentsAndValidate(input(3));
        assert item.calls == 4 && copy.getComponents().get(OUTPUT) == 6;
        assert stack.getComponents().get(OUTPUT) == 16;
        stack.applyComponents(DataComponentMap.builder().set(INPUT, 4).build());
        assert item.calls == 5 && stack.getComponents().get(OUTPUT) == 8;
        try {
            stack.applyComponents(input(-1));
            throw new AssertionError("callback skipped");
        } catch (IllegalArgumentException e) { assert e.getMessage().equals("test callback"); }
        assert item.calls == 6 && stack.getComponents().get(OUTPUT) == null;
        stack.applyComponents(DataComponentPatch.builder().remove(INPUT).build());
        assert item.calls == 7 && stack.getComponents().get(BASE) == 5 && !stack.getComponents().has(OUTPUT);
        assert field.get(wrapper) == materialized && copy.getComponents().get(OUTPUT) == 6;
        var prepared = new PatchedDataComponentMap(prototype);
        prepared.applyPatch(input(2));
        var ready = new ItemStack(item, 1, prepared);
        assert item.calls == 8 && ready.getComponents().get(OUTPUT) == 4;
        var empty = new ItemStack(plain, 1, new PatchedDataComponentMap(DataComponentMap.EMPTY));
        assert empty.getComponents().isEmpty() && (field.get(inner(empty.copy())) == null) == lazy;
        observers();
        System.out.println("PASS copies, all four derive sites, overrides, resets, removals, exceptions and observers");
    }

    private static void replayEdits() {
        var random = new java.util.Random(3709);
        var item = new Dynamic();
        var stacks = new ItemStack[64];
        int[] values = new int[stacks.length];
        for (int i = 0; i < stacks.length; ++i) stacks[i] = stack(item);
        for (int i = 0; i < 32000; ++i) {
            int slot = random.nextInt(stacks.length);
            int value = 1 + random.nextInt(99);
            switch (random.nextInt(4)) {
                case 0 -> {
                    int source = random.nextInt(stacks.length);
                    stacks[slot] = stacks[source].copy();
                    values[slot] = values[source];
                }
                case 1 -> {
                    stacks[slot].applyComponents(DataComponentPatch.builder().remove(INPUT).build());
                    values[slot] = 0;
                }
                case 2 -> {
                    stacks[slot].applyComponentsAndValidate(input(value));
                    values[slot] = value;
                }
                case 3 -> {
                    stacks[slot].applyComponents(DataComponentMap.builder().set(INPUT, value).build());
                    values[slot] = value;
                }
            }
            for (int index : new int[]{slot, random.nextInt(stacks.length)}) {
                var data = stacks[index].getComponents();
                int expected = values[index];
                assert data.getOrDefault(INPUT, 0) == expected;
                assert data.getOrDefault(OUTPUT, 0) == expected * 2;
                assert data.getOrDefault(BASE, 0) == (expected == 0 ? 5 : 0);
                assert data.keySet().equals(expected == 0 ? Set.of(BASE) : Set.of(INPUT, OUTPUT));
            }
        }
        assert item.calls == stacks.length + 32000;
        System.out.println("PASS 32000 seeded edits and copies");
    }

    @SuppressWarnings("unchecked")
    private static void observers() {
        var stack = stack(plain);
        var map = stack.getComponents();
        int[] events = new int[2];
        ((PatchedDataComponentMapExtension) map).accessories$getMutationEvent(stack).source().subscribe((owner, types) -> {
            assert owner == stack && types.equals(java.util.List.of(INPUT));
            events[0]++;
        });
        ((ChangePublisher<PatchedDataComponentMap>) map).lithium$subscribe(new ChangeSubscriber<>() {
            public void lithium$notify(PatchedDataComponentMap source, int data) {
                assert source == map;
                events[1]++;
            }
            public void lithium$forceUnsubscribe(PatchedDataComponentMap source, int data) { throw new AssertionError(); }
        }, 0);
        var outer = (PatchedDataComponentMap) map;
        outer.set(INPUT, 42);
        var snapshot = outer.asPatch();
        outer.remove(INPUT);
        assert events[0] == 2 && events[1] == 2;
        assert map.get(INPUT) == null && snapshot.get(INPUT).orElseThrow() == 42;
    }

    private static long used() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static void fill(int n) {
        retained = new ItemStack[n];
        for (int i = 0; i < n; ++i) retained[i] = stack(plain);
    }

    private static void read() {
        int sum = 0;
        for (var stack : retained) {
            var map = stack.getComponents();
            sum += map.get(BASE) + map.keySet().size() + map.getOrDefault(OUTPUT, 0);
        }
        assert sum == retained.length * 6 : sum;
    }

    public static void main(String[] args) throws Exception {
        if (!CheckComponents.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        validate(args[0].equals("lazy"));
        replayEdits();
        fill(12000);
        read();
        retained = null;
        long start = used();
        long bytes = stats.getCurrentThreadAllocatedBytes(), cpu = stats.getCurrentThreadCpuTime();
        fill(COUNT);
        double allocated = (stats.getCurrentThreadAllocatedBytes() - bytes) / 1048576.;
        double ms = (stats.getCurrentThreadCpuTime() - cpu) / 1e6;
        double cold = (used() - start) / 1048576.;
        for (int i = 0; i < 7; ++i) {
            cpu = stats.getCurrentThreadCpuTime();
            read();
            System.out.printf("read=%.2f ms%n", (stats.getCurrentThreadCpuTime() - cpu) / 1e6);
        }
        System.out.printf("%s compact=%s stacks=%d allocated=%.2f MiB cpu=%.2f ms cold=%.2f MiB after=%.2f MiB%n",
                args[0], Boolean.getBoolean("exilecraft.compact"), COUNT, allocated, ms, cold, (used()-start)/1048576.);
    }
}
