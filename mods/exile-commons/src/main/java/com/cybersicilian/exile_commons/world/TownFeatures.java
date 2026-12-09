package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The building features a tier or a link asks for ({@link Tier#features}: mill, smithy, train station, powered workshop;
 * {@link Transport.Kind#feature}: a river's dock), each read from a block tag {@code exile_commons:town_features/<feature>}.
 * A town has a feature when one of its blocks stands anywhere on its ground, in a room or not: a station sits on its
 * track and a millstone under its sails (#29).
 */
public final class TownFeatures {
    private TownFeatures() {}

    /** Each tier and link feature and the tag of the blocks that make it. */
    public static final Map<String, TagKey<Block>> TAGS = tags();

    private static Map<String, TagKey<Block>> tags() {
        Map<String, TagKey<Block>> tags = new LinkedHashMap<>();
        for (Tier tier : Tier.values()) for (String f : tier.features) tags.computeIfAbsent(f, TownFeatures::tag);
        for (Transport.Kind kind : Transport.Kind.values()) if (kind.feature != null) tags.computeIfAbsent(kind.feature, TownFeatures::tag);
        return Map.copyOf(tags);
    }

    private static TagKey<Block> tag(String feature) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_commons", "town_features/" + feature));
    }

    /** The feature this block makes, or null. */
    public static String of(BlockState state) {
        for (Map.Entry<String, TagKey<Block>> e : TAGS.entrySet()) if (state.is(e.getValue())) return e.getKey();
        return null;
    }

    /**
     * Sets a town's tier and link features to those {@code found} on its ground; other features (a cavern town's
     * {@code site:} and {@code cavern:} marks) are left alone.
     */
    public static void report(Set<String> features, Set<String> found) {
        features.removeAll(TAGS.keySet());
        features.addAll(found);
    }
}
