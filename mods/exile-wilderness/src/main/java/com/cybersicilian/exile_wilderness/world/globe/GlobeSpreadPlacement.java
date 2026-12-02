package com.cybersicilian.exile_wilderness.world.globe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * {@code exile_wilderness:globe_spread}: vanilla's {@code random_spread} (the same fields), thinned to stand evenly on
 * the ball (#1617). The spacing grid is laid on the map, so on a sphere's map it puts 1/k candidates per area of ball
 * along the rim; this keeps each candidate chunk with probability k ({@link GlobeDensity#keep}, a pure hash of the
 * seed, the salt and the chunk). {@code "globe"} names the dimension whose sphere it is (the overworld by default).
 *
 * <p>The keep is in {@link #applyAdditionalChunkRestrictions}, which generation, the structure check behind /locate
 * and explorer maps, and our own SpreadFinder all ask; and it is still a random spread, so vanilla's searches walk its
 * grid as before.
 */
public final class GlobeSpreadPlacement extends RandomSpreadStructurePlacement {
    /** The random spread's own fields, and the globe: one map codec, as vanilla's placement codec already takes five. */
    record Spread(int spacing, int separation, RandomSpreadType spreadType, ResourceKey<Level> globe) {
        static final MapCodec<Spread> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(0, 4096).fieldOf("spacing").forGetter(Spread::spacing),
                Codec.intRange(0, 4096).fieldOf("separation").forGetter(Spread::separation),
                RandomSpreadType.CODEC.optionalFieldOf("spread_type", RandomSpreadType.LINEAR).forGetter(Spread::spreadType),
                Level.RESOURCE_KEY_CODEC.optionalFieldOf("globe", Level.OVERWORLD).forGetter(Spread::globe)
        ).apply(i, Spread::new));
    }

    public static final MapCodec<GlobeSpreadPlacement> CODEC = RecordCodecBuilder.<GlobeSpreadPlacement>mapCodec(i -> placementCodec(i)
                    .and(Spread.CODEC.forGetter(p -> p.spread))
                    .apply(i, GlobeSpreadPlacement::new))
            .validate(p -> p.spacing() <= p.separation()
                    ? DataResult.error(() -> "Spacing has to be larger than separation") : DataResult.success(p));

    private final Spread spread;

    @SuppressWarnings("deprecation")
    GlobeSpreadPlacement(Vec3i locateOffset, FrequencyReductionMethod method, float frequency, int salt,
                         Optional<ExclusionZone> exclusion, Spread spread) {
        super(locateOffset, method, frequency, salt, exclusion, spread.spacing(), spread.separation(), spread.spreadType());
        this.spread = spread;
    }

    /** Vanilla's frequency, then the globe's keep: the chunk stays with probability k at its middle. */
    @Override
    public boolean applyAdditionalChunkRestrictions(int x, int z, long seed) {
        return super.applyAdditionalChunkRestrictions(x, z, seed)
                && GlobeDensity.keep(seed, salt(), x, z, Globes.radius(spread.globe()));
    }

    @Override
    public StructurePlacementType<?> type() {
        return Globes.SPREAD.get();
    }
}
