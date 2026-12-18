package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_core.world.gen.PaintsBiome;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * One biome everywhere ({@code exile_wilderness:painted}, as vanilla's fixed source) plus the biomes floating islands
 * may paint over themselves: a generator that paints (the Welkin's) calls {@link #paint} once a chunk's biomes are
 * filled, and each island that names a biome gets it over its box, as does any other structure that
 * {@link PaintsBiome} (a sky city's isle, #3589). They have to be declared here as well, or the
 * generator would never run their decoration (it keeps only a source's possible biomes).
 */
public final class PaintedBiomeSource extends BiomeSource {
    public static final MapCodec<PaintedBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.fieldOf("biome").forGetter(s -> s.biome),
            Biome.LIST_CODEC.optionalFieldOf("paints", HolderSet.<Biome>direct()).forGetter(s -> s.paints)
    ).apply(i, PaintedBiomeSource::new));

    /** Blocks of a painted biome round an island's box, so its edges and spill sit inside it. */
    private static final int MARGIN = 4;

    private final Holder<Biome> biome;
    private final HolderSet<Biome> paints;

    public PaintedBiomeSource(Holder<Biome> biome, HolderSet<Biome> paints) {
        this.biome = biome;
        this.paints = paints;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(Stream.of(biome), paints.stream());
    }

    @Override
    public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        return biome;
    }

    /** Paints the islands that reach this chunk with their biomes, where this source declares them. */
    public ChunkAccess paint(ChunkAccess chunk, StructureManager structures, Climate.Sampler sampler) {
        List<StructureStart> starts = structures.startsForStructure(chunk.getPos(),
                s -> s instanceof PaintsBiome painted && painted.paints().isPresent());
        if (starts.isEmpty()) {
            return chunk;
        }
        List<BoundingBox> boxes = new ArrayList<>();
        List<Holder<Biome>> colours = new ArrayList<>();
        for (StructureStart start : starts) {
            // An island a malignance rules wears the malignance's biome in place of its own (Malignance).
            Optional<Holder<Biome>> paint = MalignancePiece.paints(start, paints)
                    .or(((PaintsBiome) start.getStructure())::paints);
            if (paint.isPresent() && paints.contains(paint.get())) {
                boxes.add(start.getBoundingBox().inflatedBy(MARGIN));
                colours.add(paint.get());
            }
        }
        if (!boxes.isEmpty()) {
            fill(chunk, boxes, colours, sampler);
        }
        return chunk;
    }

    /** Each box gets its biome; the rest of the chunk keeps what it has. */
    public static void fill(ChunkAccess chunk, List<BoundingBox> boxes, List<Holder<Biome>> colours,
            Climate.Sampler sampler) {
        chunk.fillBiomesFromNoise((qx, qy, qz, s) -> {
            int x = QuartPos.toBlock(qx) + 2;
            int y = QuartPos.toBlock(qy) + 2;
            int z = QuartPos.toBlock(qz) + 2;
            for (int i = 0; i < boxes.size(); i++) {
                if (boxes.get(i).isInside(x, y, z)) {
                    return colours.get(i);
                }
            }
            // Read from the section: the chunk itself refuses until its biome step is over, and this is still in it.
            return chunk.getSection(chunk.getSectionIndex(y)).getNoiseBiome(qx & 3, qy & 3, qz & 3);
        }, sampler);
    }
}
