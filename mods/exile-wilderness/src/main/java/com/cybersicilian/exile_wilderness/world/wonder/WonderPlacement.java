package com.cybersicilian.exile_wilderness.world.wonder;

import com.cybersicilian.exile_core.world.gen.ListedPlacement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * Where a part of one of the world's two wonders starts ({@code exile_wilderness:wonder}): the one chunk that holds
 * the wonder's site ({@link WonderSites}) moved by {@code dx}, {@code dz} blocks. A wonder too wide for one start's
 * reach (eight chunks) is several structures, each a part with its own offset (Thanok's forge floor, warrens, hall,
 * galleries and pithead). A world without the site has no start.
 *
 * <pre>{"type": "exile_wilderness:wonder", "wonder": "thanok", "dx": 0, "dz": -120}</pre>
 */
public final class WonderPlacement extends StructurePlacement implements ListedPlacement {
    record Params(String wonder, int dx, int dz) {
        static final MapCodec<Params> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("wonder").forGetter(Params::wonder),
                Codec.INT.optionalFieldOf("dx", 0).forGetter(Params::dx),
                Codec.INT.optionalFieldOf("dz", 0).forGetter(Params::dz)
        ).apply(i, Params::new));
    }

    public static final MapCodec<WonderPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> placementCodec(i)
            .and(Params.CODEC.forGetter(p -> p.params))
            .apply(i, WonderPlacement::new));

    private final Params params;

    @SuppressWarnings("deprecation")
    public WonderPlacement(Vec3i locateOffset, FrequencyReductionMethod method, float frequency, int salt,
                           Optional<ExclusionZone> exclusion, Params params) {
        super(locateOffset, method, frequency, salt, exclusion);
        this.params = params;
    }

    /** The start's chunk in this world, if the wonder has a site. */
    public Optional<ChunkPos> chunk() {
        return WonderSites.site(params.wonder())
                .map(s -> new ChunkPos((s.x() + params.dx()) >> 4, (s.z() + params.dz()) >> 4));
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int cx, int cz) {
        Optional<ChunkPos> at = chunk();
        return at.isPresent() && at.get().x == cx && at.get().z == cz;
    }

    @Override
    public List<ChunkPos> listed(ChunkGeneratorStructureState state) {
        return chunk().map(List::of).orElse(List.of());
    }

    @Override
    public StructurePlacementType<?> type() {
        return Wonders.PLACEMENT.get();
    }
}
