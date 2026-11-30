package com.cybersicilian.exile_wilderness.world.landform;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a player can take from a microbiome besides its blocks (#788, #791): rockhounding specimens in a boulder's top
 * cracks, keyed by the boulder's stone, and critters for a terrarium by a fallen log. Both name plain ids, resolved when
 * the landform is placed, so a row may name another mod's block or mob and is skipped when that mod is absent.
 */
public record LandformFinds(Map<ResourceLocation, List<ResourceLocation>> specimens, float specimenChance) {
    public static final LandformFinds NONE = new LandformFinds(Map.of(), 0);

    public static final MapCodec<LandformFinds> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.unboundedMap(ResourceLocation.CODEC, ResourceLocation.CODEC.listOf()).optionalFieldOf("specimens", Map.of())
                    .forGetter(LandformFinds::specimens),
            Codec.floatRange(0, 1).optionalFieldOf("specimen_chance", 0f).forGetter(LandformFinds::specimenChance)
    ).apply(i, LandformFinds::new));

    /** A specimen of {@code stone}, when this stone has any and the roll finds one. */
    Optional<BlockState> specimen(BlockState stone, RandomSource random) {
        List<ResourceLocation> ids = specimens.get(BuiltInRegistries.BLOCK.getKey(stone.getBlock()));
        if (ids == null || ids.isEmpty() || random.nextFloat() >= specimenChance) {
            return Optional.empty();
        }
        return BuiltInRegistries.BLOCK.getOptional(ids.get(random.nextInt(ids.size()))).map(Block::defaultBlockState);
    }
}
