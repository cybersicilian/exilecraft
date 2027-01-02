import com.mojang.serialization.Codec;
import com.mojang.serialization.Lifecycle;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Synthetic tradeoff only. Real registry and component map, minimal Item and ItemStack shells.
 * This omits migration, the retained variant dictionary, networking and all rendering costs.
 */
public final class CheckVariantStacks {
    private static final int COUNT = Integer.getInteger("variants", 4000);
    private static final int WIDTH = Integer.getInteger("width", 8);
    private static final int TOTAL = 58809;
    private static final DataComponentType<Integer> VARIANT = type(), BASE = type(), OTHER = type();
    private static final DataComponentMap DEFAULTS = DataComponentMap.builder().set(BASE, 64).build();
    private static final ResourceKey<Registry<Item>> KEY = ResourceKey.createRegistryKey(ResourceLocation.parse("fixture:items"));
    private static final MappedRegistry<Item> registry = new MappedRegistry<>(KEY, Lifecycle.stable());
    private static final Item[] items = new Item[COUNT];
    private static ItemStack[] stacks, templates;
    private static long digest;

    private static DataComponentType<Integer> type() {
        return new DataComponentType<>() {
            public Codec<Integer> codec() { return Codec.INT; }
            public StreamCodec<? super RegistryFriendlyByteBuf, Integer> streamCodec() { return null; }
        };
    }

    private static long used() {
        System.gc();
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static Item entry(String id) {
        Item item = new Item();
        registry.register(ResourceKey.create(KEY, ResourceLocation.parse(id)), item, RegistrationInfo.BUILT_IN);
        return item;
    }

    private static ItemStack create(Item item, int value, boolean patch, boolean extra) {
        var map = new PatchedDataComponentMap(DEFAULTS);
        if (extra) map.set(OTHER, 33);
        if (patch) map.set(VARIANT, value);
        return new ItemStack(item, 1, map);
    }

    private static void fill(int n, boolean patch, boolean extra, boolean copy) {
        stacks = new ItemStack[n];
        for (int i = 0; i < n; i++) {
            int j = i % COUNT;
            stacks[i] = copy ? templates[j].copy() : create(items[j], j % WIDTH, patch, extra);
        }
    }

    private static void verify(boolean patch, boolean extra) {
        for (int i = 0; i < stacks.length; i++) {
            ItemStack stack = stacks[i];
            assert stack.getItem() == items[i % COUNT];
            var map = stack.getComponents();
            assert map.get(BASE) == 64;
            assert (map.get(OTHER) != null) == extra;
            if (patch) assert map.get(VARIANT) == i % WIDTH;
            else assert map.get(VARIANT) == null;
            digest += patch ? map.get(VARIANT) : i % WIDTH;
        }
        var changed = stacks[0].copy();
        ((PatchedDataComponentMap) changed.getComponents()).set(VARIANT, 9);
        assert changed.getComponents().get(VARIANT) == 9 && stacks[0].getComponents().getOrDefault(VARIANT, 0) == 0;
        assert !stacks[0].getComponents().equals(stacks[1].getComponents()) == patch;
        assert (stacks[0].getItem() == stacks[1].getItem()) == patch;
    }

    public static void main(String[] args) {
        if (!CheckVariantStacks.class.desiredAssertionStatus()) throw new AssertionError("require -ea");
        boolean patch = Boolean.parseBoolean(args[0]), extra = Boolean.parseBoolean(args[1]);
        if (WIDTH < 2 || WIDTH > 127 || COUNT <= 0 || COUNT > TOTAL || COUNT % WIDTH != 0)
            throw new IllegalArgumentException("invalid family size");
        System.out.printf("variants=%d width=%d mode=%s other=%s compact=%s%n", COUNT, WIDTH,
                patch ? "data" : "ids", extra, System.getProperty("exilecraft.compact"));
        for (int i = 0; i < TOTAL - COUNT; i++) entry("fixture:unrelated_item_kind_" + i);
        Arrays.fill(items, new Item());
        fill(COUNT, true, false, false);
        fill(COUNT, false, false, false);
        stacks = null;
        used();
        long base = used();
        for (int i = 0; i < COUNT; i++) {
            if (patch && i % WIDTH != 0) items[i] = items[i - 1];
            else items[i] = entry("fixture:material_series_" + i / WIDTH + (patch ? "" : "_finish_" + i % WIDTH));
        }
        assert registry.size() == TOTAL - COUNT + (patch ? COUNT / WIDTH : COUNT);
        long catalog = used();
        System.out.printf("registrySize=%d extraBytes=%d%n", registry.size(), catalog - base);
        for (int multiple : new int[]{1, 4, 8, 16}) {
            fill(COUNT * multiple, patch, extra, false);
            verify(patch, extra);
            long after = used();
            System.out.printf("fresh mul=%d stacks=%d total=%d stackBytes=%d%n",
                    multiple, stacks.length, after - base, after - catalog);
        }
        fill(COUNT, patch, extra, false);
        templates = stacks;
        stacks = null;
        long start = used();
        fill(16 * COUNT, patch, extra, true);
        verify(patch, extra);
        long end = used();
        System.out.printf("copied stacks=%d templates=%d stackBytes=%d digest=%d%n",
                stacks.length, start - catalog, end - start, digest);
    }
}
