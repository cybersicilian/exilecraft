package com.cybersicilian.exile_core.measure;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForgeMod;

/**
 * The pack's kinds of bucket, each an empty item and the item it becomes for every fluid it carries. Every kind
 * measures ({@link Measure}); a kind left out is named in docs/progression/DESIGN-CALLS.md with its reason.
 * <ul>
 *   <li><b>Iron.</b> Vanilla's bucket, and every plain {@link BucketItem} a mod adds for its fluid (Core's brine, the
 *   lava bucket, Create's and Oritech's fluids): the same items NeoForge's own bucket handler covers, plus milk.</li>
 *   <li><b>Wooden.</b> Meadow's wooden bucket (Act 0): water and milk, nothing hot.</li>
 * </ul>
 * Kinds are fixed at start, since item capabilities are registered before data loads; the table is built on first
 * use, after the item registry is frozen.
 */
public final class BucketKinds {
    /** A kind of bucket: its empty item, its filled item for each fluid it carries, and what it holds (mB). */
    public record Kind(String name, Item empty, Map<Fluid, Item> filled, int capacity) {
        /** The item this kind carries {@code fluid} in; null when it can't. */
        @Nullable
        public Item filledWith(Fluid fluid) { return filled.get(source(fluid)); }
    }

    /** Where an item sits in its kind: the kind, and the fluid it holds ({@link Fluids#EMPTY} for the empty item). */
    public record Slot(Kind kind, Fluid fluid) {}

    private static volatile Map<Item, Slot> slots;

    private BucketKinds() {}

    /** The item's place among the bucket kinds; null when it is no measured bucket. */
    @Nullable
    public static Slot slot(Item item) { return table().get(item); }

    /** Every item of every kind, empty and filled. */
    public static Set<Item> items() { return table().keySet(); }

    /**
     * The item reads its fluid through the measuring handler. False when another mod's handler won the item, which
     * would read a part-full one as full: such an item is only ever filled whole.
     */
    public static boolean measures(@Nullable Item item) {
        return item != null && MEASURED.computeIfAbsent(item,
                i -> new ItemStack(i).getCapability(Capabilities.FluidHandler.ITEM) instanceof MeasuredBucket);
    }

    private static final Map<Item, Boolean> MEASURED = new ConcurrentHashMap<>();

    /** The still form of a fluid, which is what buckets and tanks carry. */
    static Fluid source(Fluid fluid) { return fluid instanceof FlowingFluid f ? f.getSource() : fluid; }

    private static Map<Item, Slot> table() {
        Map<Item, Slot> t = slots;
        if (t == null) {
            synchronized (BucketKinds.class) {
                if (slots == null) slots = build();
                t = slots;
            }
        }
        return t;
    }

    private static Map<Item, Slot> build() {
        Map<Item, Slot> t = new IdentityHashMap<>();
        add(t, new Kind("iron", Items.BUCKET, ironFills(), Measure.FULL));
        Kind wooden = wooden();
        if (wooden != null) add(t, wooden);
        return Collections.unmodifiableMap(t);
    }

    private static void add(Map<Item, Slot> t, Kind kind) {
        t.put(kind.empty(), new Slot(kind, Fluids.EMPTY));
        kind.filled().forEach((fluid, item) -> t.putIfAbsent(item, new Slot(kind, fluid)));
    }

    /** Every plain bucket item by its fluid (a fluid's own bucket first), and milk when its fluid is on. */
    private static Map<Fluid, Item> ironFills() {
        Map<Fluid, Item> fills = new LinkedHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item.getClass() != BucketItem.class) continue;
            Fluid fluid = source(((BucketItem) item).content);
            if (fluid == Fluids.EMPTY) continue;
            Item own = fluid.getBucket();
            fills.put(fluid, own.getClass() == BucketItem.class ? own : fills.getOrDefault(fluid, item));
        }
        if (NeoForgeMod.MILK.isBound() && Items.MILK_BUCKET.getClass() == MilkBucketItem.class)
            fills.put(NeoForgeMod.MILK.get(), Items.MILK_BUCKET);
        return Collections.unmodifiableMap(fills);
    }

    /** Meadow's wooden bucket, when Meadow is in: water, and milk when its fluid is on. */
    @Nullable
    private static Kind wooden() {
        Item empty = item("meadow:wooden_bucket"), water = item("meadow:wooden_water_bucket");
        if (empty == null || water == null) return null;
        Map<Fluid, Item> fills = new LinkedHashMap<>();
        fills.put(Fluids.WATER, water);
        Item milk = item("meadow:wooden_milk_bucket");
        if (milk != null && NeoForgeMod.MILK.isBound()) fills.put(NeoForgeMod.MILK.get(), milk);
        return new Kind("wooden", empty, Collections.unmodifiableMap(fills), Measure.FULL);
    }

    @Nullable
    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(null);
    }
}
