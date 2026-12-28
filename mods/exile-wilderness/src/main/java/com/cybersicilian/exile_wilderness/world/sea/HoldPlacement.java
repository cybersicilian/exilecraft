package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_core.world.gen.ListedPlacement;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/** Exactly one candidate chunk, independent of the order in which chunks are explored. */
public final class HoldPlacement extends StructurePlacement implements ListedPlacement {
    public static final MapCodec<HoldPlacement> CODEC = RecordCodecBuilder.mapCodec(i ->
            placementCodec(i).apply(i, HoldPlacement::new));

    @SuppressWarnings("deprecation")
    public HoldPlacement(Vec3i offset, FrequencyReductionMethod method, float frequency, int salt,
                         Optional<ExclusionZone> exclusion) {
        super(offset, method, frequency, salt, exclusion);
    }

    private Optional<ChunkPos> chunk() {
        return HoldSites.site().map(s -> new ChunkPos(s.x() >> 4, s.z() >> 4));
    }

    @Override protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
        return chunk().filter(c -> c.x == x && c.z == z).isPresent();
    }

    @Override public List<ChunkPos> listed(ChunkGeneratorStructureState state) {
        return chunk().map(List::of).orElse(List.of());
    }

    @Override public StructurePlacementType<?> type() { return HoldRegistration.PLACEMENT.get(); }
}
