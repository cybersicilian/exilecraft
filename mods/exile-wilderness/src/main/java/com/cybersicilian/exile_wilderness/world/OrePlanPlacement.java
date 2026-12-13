package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_wilderness.world.globe.Globes;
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
 *
 * <p>Two optional fields let the same plan place a landform the history reads: {@code "reads_as"} is the feature kind
 * the land survey lists it as ({@code ore}, the default; {@code cave}; {@code volcanic}; {@code crater}), and
 * {@code "globe": true} thins it on the ball as {@code exile_wilderness:globe_density} would, from the seed.
 */
public final class OrePlanPlacement extends PlacementModifier {
    public static final MapCodec<OrePlanPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("ore").forGetter(p -> p.ore),
            Codec.intRange(1, 1 << 20).fieldOf("chance").forGetter(p -> p.chance),
            Codec.STRING.optionalFieldOf("reads_as", "ore").forGetter(p -> p.readsAs),
            Codec.BOOL.optionalFieldOf("globe", false).forGetter(p -> p.globe)
    ).apply(i, OrePlanPlacement::new));

    private final String ore;
    private final int chance;
    private final String readsAs;
    private final boolean globe;

    public OrePlanPlacement(String ore, int chance) {
        this(ore, chance, "ore", false);
    }

    public OrePlanPlacement(String ore, int chance, String readsAs, boolean globe) {
        this.ore = ore;
        this.chance = chance;
        this.readsAs = readsAs;
        this.globe = globe;
    }

    public String ore() {
        return ore;
    }

    public int chance() {
        return chance;
    }

    /** The feature kind the land survey lists it as, lower case: ore, cave, volcanic or crater. */
    public String readsAs() {
        return readsAs;
    }

    /** Whether it is thinned on the ball. */
    public boolean globe() {
        return globe;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos) {
        double radius = globe ? Globes.radius(context.getLevel().getLevel().dimension()) : 0;
        OptionalLong at = OrePlan.at(context.getLevel().getSeed(), ore, chance, radius, pos.getX() >> 4, pos.getZ() >> 4);
        if (at.isEmpty()) return Stream.empty();
        return Stream.of(new BlockPos((int) (at.getAsLong() >> 32), pos.getY(), (int) at.getAsLong()));
    }

    @Override
    public PlacementModifierType<?> type() {
        return WildFeatures.ORE_PLAN.get();
    }
}
