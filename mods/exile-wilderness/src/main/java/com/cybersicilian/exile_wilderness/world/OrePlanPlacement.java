package com.cybersicilian.exile_wilderness.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.OptionalLong;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * Tries a feature where the seed-time ore plan says (#1674, {@link OrePlan}), in place of a rarity filter and an
 * in-square spread: {@code {"type": "exile_wilderness:ore_plan", "ore": "tin", "chance": 12}} gives the chunk's planned
 * spot for that ore, or nothing in the chunks the plan passes over. The spot stands at the incoming height; a heightmap
 * modifier after this one sets it on the ground.
 */
public final class OrePlanPlacement extends PlacementModifier {
    public static final MapCodec<OrePlanPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("ore").forGetter(p -> p.ore),
            Codec.intRange(1, 1 << 20).fieldOf("chance").forGetter(p -> p.chance)
    ).apply(i, OrePlanPlacement::new));

    private final String ore;
    private final int chance;

    public OrePlanPlacement(String ore, int chance) {
        this.ore = ore;
        this.chance = chance;
    }

    public String ore() {
        return ore;
    }

    public int chance() {
        return chance;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos) {
        OptionalLong at = OrePlan.at(context.getLevel().getSeed(), ore, chance, pos.getX() >> 4, pos.getZ() >> 4);
        if (at.isEmpty()) return Stream.empty();
        return Stream.of(new BlockPos((int) (at.getAsLong() >> 32), pos.getY(), (int) at.getAsLong()));
    }

    @Override
    public PlacementModifierType<?> type() {
        return WildFeatures.ORE_PLAN.get();
    }
}
