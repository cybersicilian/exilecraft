package io.github.stainlessstasis.manifold.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * One technology, in MineTorio's JSON format ({@code data/<ns>/technology/<id>.json}; docs/simulation-engine.md,
 * "Research"): a unit costs one of each {@code ingredients} kit ({@code count} of it), the technology costs
 * {@code count} units, and finishing it unlocks {@code unlocks}. MineTorio's {@code bonuses} are read and ignored.
 *
 * @param prerequisites technologies that must be done before this one draws kits
 * @param ingredients   kits one unit costs
 * @param count         units the technology costs
 * @param time          seconds of lab work per unit in MineTorio; the engine's labs keep their own pace, so this is
 *                      the planner's figure
 * @param unlocks       recipe ids (or item ids, every hand recipe making that item) the pack learns world-wide
 * @param order         where it sorts in lists
 */
public record Technology(List<ResourceLocation> prerequisites, List<Kit> ingredients, int count, double time,
                         List<ResourceLocation> unlocks, int order) {
    /** One kit a unit costs. */
    public record Kit(ResourceLocation item, int count) {
        public static final Codec<Kit> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Kit::item),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("count", 1).forGetter(Kit::count)
        ).apply(i, Kit::new));
    }

    public static final Codec<Technology> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.listOf().optionalFieldOf("prerequisites", List.of()).forGetter(Technology::prerequisites),
            Kit.CODEC.listOf().fieldOf("ingredients").forGetter(Technology::ingredients),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("count").forGetter(Technology::count),
            Codec.doubleRange(0, Double.MAX_VALUE).optionalFieldOf("time", 0d).forGetter(Technology::time),
            ResourceLocation.CODEC.listOf().optionalFieldOf("unlocks", List.of()).forGetter(Technology::unlocks),
            Codec.INT.optionalFieldOf("order", 0).forGetter(Technology::order)
    ).apply(i, Technology::new));

    /** How many of {@code kit} one unit costs; 0 when it takes none. */
    public int perUnit(ResourceLocation kit) {
        int n = 0;
        for (Kit k : ingredients) if (k.item().equals(kit)) n += k.count();
        return n;
    }
}
