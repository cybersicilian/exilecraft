package com.cybersicilian.exile_core.client.perf;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BlockModelDefinition;
import net.minecraft.client.renderer.block.model.MultiVariant;
import net.minecraft.client.renderer.block.model.Variant;
import net.minecraft.resources.ResourceLocation;

/** Fold equal immutable model leaves inside a single parser invocation. No cross-pack cache. */
public final class FurnitureLeaves {
    private static final String WET = "waterlogged=true";

    private FurnitureLeaves() {}

    public static int share(BlockModelDefinition definition) {
        if (definition == null || definition.getClass() != BlockModelDefinition.class || definition.isMultiPart()) return 0;
        var variants = definition.getVariants();
        if (variants.size() < 2) return 0;
        int count = 0;
        for (var entry : variants.entrySet()) {
            String key = entry.getKey();
            int at = key.indexOf(WET);
            if (at < 0 || at > 0 && key.charAt(at - 1) != ',') continue;
            int end = at + WET.length();
            if (end < key.length() && key.charAt(end) != ',') continue;
            List<Variant> wet = single(entry.getValue());
            if (wet == null) continue;
            Variant leaf = wet.getFirst();
            ResourceLocation model = leaf.getModelLocation();
            if (!model.getNamespace().equals("everycomp") || !model.getPath().startsWith("block/hc/")) continue;
            List<Variant> dry = single(variants.get(key.substring(0, end - 4) + "false" + key.substring(end)));
            if (dry == null || dry == wet) continue;
            Variant other = dry.getFirst();
            // Preserve rotation identity as well as weight, UV lock and model path.
            if (other != leaf && other.getRotation() == leaf.getRotation() && leaf.equals(other)) {
                wet.set(0, other);
                count++;
            }
        }
        return count;
    }

    private static List<Variant> single(MultiVariant value) {
        if (value == null || value.getClass() != MultiVariant.class) return null;
        var list = value.getVariants();
        if (list == null || list.getClass() != ArrayList.class || list.size() != 1) return null;
        Variant leaf = list.getFirst();
        return leaf != null && leaf.getClass() == Variant.class && leaf.getWeight() == 1
                && leaf.getModelLocation() != null && leaf.getModelLocation().getClass() == ResourceLocation.class ? list : null;
    }
}
