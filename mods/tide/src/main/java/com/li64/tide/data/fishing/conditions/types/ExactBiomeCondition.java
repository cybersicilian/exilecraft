package com.li64.tide.data.fishing.conditions.types;

import com.li64.tide.data.fishing.FishingContext;
import com.li64.tide.data.fishing.conditions.FishingCondition;
import com.li64.tide.data.fishing.conditions.FishingConditionType;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.biome.Biome;

/** Match the biome at the hook, without Tide's nearby-biome fallback (#3686). */
public final class ExactBiomeCondition extends FishingCondition {
    public static final MapCodec<ExactBiomeCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.TAG_OR_ELEMENT_ID.listOf().fieldOf("biomes").forGetter(condition -> condition.biomes)
    ).apply(instance, ExactBiomeCondition::new));

    private final List<ExtraCodecs.TagOrElementLocation> biomes;

    public ExactBiomeCondition(List<ExtraCodecs.TagOrElementLocation> biomes) {
        this.biomes = List.copyOf(biomes);
    }

    @Override
    public FishingConditionType<?> type() {
        return FishingConditionType.EXACT_BIOME;
    }

    @Override
    public boolean test(FishingContext context) {
        return biomes.stream().anyMatch(entry -> entry.tag()
                ? context.exactBiome().is(TagKey.<Biome>create(Registries.BIOME, entry.id()))
                : context.exactBiome().is(entry.id()));
    }
}
