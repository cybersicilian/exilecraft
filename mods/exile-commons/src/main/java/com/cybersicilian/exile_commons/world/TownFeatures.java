package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The building features a tier or a link asks for ({@link Tier#features}: mill, smithy, train station, powered workshop;
 * {@link Transport.Kind#feature}: a river's dock), and a pet bed a stray comes to ({@link com.cybersicilian.exile_commons.town.Strays}), each read from a block tag {@code exile_commons:town_features/<feature>}.
 * A town has a feature when one of its blocks stands anywhere on its ground, in a room or not: a station sits on its
 * track and a millstone under its sails (#29). A dock is a mooring at the water (#2936): a rope knot tied on a post or
 * an anchor, standing in the water, beside it, or on a pier deck with water beside the deck ({@link #sited}).
 */
public final class TownFeatures {
    private TownFeatures() {}

    /** Each tier and link feature and the tag of the blocks that make it. */
    public static final Map<String, TagKey<Block>> TAGS = tags();

    private static Map<String, TagKey<Block>> tags() {
        Map<String, TagKey<Block>> tags = new LinkedHashMap<>();
        for (Tier tier : Tier.values()) for (String f : tier.features) tags.computeIfAbsent(f, TownFeatures::tag);
        for (Transport.Kind kind : Transport.Kind.values()) if (kind.feature != null) tags.computeIfAbsent(kind.feature, TownFeatures::tag);
        tags.computeIfAbsent(com.cybersicilian.exile_commons.town.Strays.BED, TownFeatures::tag);   // a pet bed draws a stray (#1181)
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
     * Does this feature's block stand where the feature works? Every feature does anywhere on the ground but a dock
     * and a quay (a cargo hoist, for barges), whose block must be at the water: in it, beside or under it, or one block down beside a pier deck (#2936).
     */
    public static boolean sited(Level level, BlockPos pos, String feature) {
        if (!feature.equals(Transport.Kind.RIVER.feature) && !feature.equals(Transport.Kind.BARGE.feature)) return true;
        if (water(level, pos) || water(level, pos.below())) return true;
        for (Direction side : Direction.Plane.HORIZONTAL)
            if (water(level, pos.relative(side)) || water(level, pos.below().relative(side))) return true;
        return false;
    }

    private static boolean water(Level level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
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
