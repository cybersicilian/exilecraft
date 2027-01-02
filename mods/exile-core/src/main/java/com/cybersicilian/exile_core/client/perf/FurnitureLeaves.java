package com.cybersicilian.exile_core.client.perf;

import it.unimi.dsi.fastutil.HashCommon;
import java.lang.ref.WeakReference;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.client.renderer.block.model.BlockModelDefinition;
import net.minecraft.client.renderer.block.model.MultiVariant;
import net.minecraft.client.renderer.block.model.Variant;
import net.minecraft.client.renderer.block.model.multipart.MultiPart;
import net.minecraft.client.renderer.block.model.multipart.Selector;
import net.minecraft.resources.ResourceLocation;

/**
 * One definition often repeats the same model under different selectors (wet, occupied,
 * connected, etc.). Store one immutable leaf per exact payload. Never share the mutable
 * selector map, MultiVariant or list. Only immutable text can cross definition boundaries.
 */
public final class FurnitureLeaves {
    public static final boolean ENABLED = Boolean.parseBoolean(System.getProperty("exilecraft.optimize.variantData",
            System.getProperty("exilecraft.experiment.furnitureLeaves", "true")));

    private static final boolean SELECTORS = ENABLED
            && Boolean.parseBoolean(System.getProperty("exilecraft.optimize.variantSelectors", "true"));
    private static final int LIMIT = 8192;
    private static volatile WeakReference<AtomicReferenceArray<String>> recent = new WeakReference<>(null);

    private FurnitureLeaves() {}

    /**
     * Adjacent definitions frequently repeat the entire set of selector strings.
     * Only immutable strings enter this dictionary. The first GC can discard it all.
     * A racing replacement or a hash collision loses a hit, never a condition.
     */
    public static String selector(String key) {
        if (!SELECTORS || key.length() < 4 || key.length() > 256) return key;
        var pool = recent.get();
        if (pool == null) {
            pool = new AtomicReferenceArray<>(LIMIT);
            recent = new WeakReference<>(pool);
        }
        int start = HashCommon.mix(key.hashCode());
        for (int i = 0; i < 3; i++) {
            int slot = (start + i) & (LIMIT - 1);
            String other = pool.get(slot);
            if (other == null) {
                pool.lazySet(slot, key);
                return key;
            }
            if (key.equals(other)) return other;
        }
        pool.lazySet(start & (LIMIT - 1), key);
        return key;
    }

    // A mod adding per-instance state to Variant would invalidate the equality contract below.
    private static final boolean CAN_SHARE = immutableLayout();

    private static boolean immutableLayout() {
        int fields = 0;
        for (var field : Variant.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            if (!Modifier.isFinal(field.getModifiers())) return false;
            fields++;
        }
        return fields == 4;
    }

    public static int share(BlockModelDefinition definition) {
        if (!CAN_SHARE || definition == null || definition.getClass() != BlockModelDefinition.class) return 0;
        var variants = definition.getVariants();
        var part = definition.isMultiPart() ? definition.getMultiPart() : null;
        List<Selector> selectors = part != null && part.getClass() == MultiPart.class ? part.getSelectors() : List.of();
        int length = variants.size() + selectors.size();
        if (length < 2) return 0;
        // Bound scratch even for very large packs. A full probe just misses.
        Variant[] leaves = new Variant[Integer.highestOneBit(Math.min(length, 2048)) * 2];
        int count = 0;
        for (var value : variants.values()) count += share(leaves, value);
        for (var selector : selectors) {
            if (selector != null && selector.getClass() == Selector.class) count += share(leaves, selector.getVariant());
        }
        return count;
    }

    private static int share(Variant[] leaves, MultiVariant value) {
        if (value == null || value.getClass() != MultiVariant.class) return 0;
        int count = 0;
        var list = value.getVariants();
        if (list == null || list.getClass() != ArrayList.class) return 0;
        for (int i = 0; i < list.size(); i++) {
            Variant leaf = list.get(i);
            if (leaf == null || leaf.getClass() != Variant.class) continue;
            ResourceLocation model = leaf.getModelLocation();
            if (model == null || model.getClass() != ResourceLocation.class) continue;
            // Avoid Transformation.hashCode() and keep the parser's rotation identity.
            int hash = model.hashCode() * 31 + System.identityHashCode(leaf.getRotation());
            int start = HashCommon.mix(hash);
            for (int j = 0; j < 4; j++) {
                int slot = (start + j) & (leaves.length - 1);
                Variant other = leaves[slot];
                if (other == null || other == leaf) {
                    leaves[slot] = leaf;
                    break;
                }
                if (other.getRotation() == leaf.getRotation() && other.equals(leaf)) {
                    list.set(i, other);
                    count++;
                    break;
                }
            }
        }
        return count;
    }
}
