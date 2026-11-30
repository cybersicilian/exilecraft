package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.genome.Genome;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * The genes of the crops planted in one chunk (#54), by block position. A crop block has no block entity, so its
 * genome lives here, attached to and saved with the chunk. An entry outlives its crop only until the position is
 * checked again ({@link CropGenetics#genomeAt} drops one whose block is another species).
 */
public final class PlantedGenes {
    record Entry(long pos, Genome genome) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("pos").forGetter(Entry::pos),
                GenomeCodecs.GENOME.fieldOf("genome").forGetter(Entry::genome)
        ).apply(i, Entry::new));
    }

    static final Codec<PlantedGenes> CODEC = Entry.CODEC.listOf().xmap(PlantedGenes::new, PlantedGenes::entries);

    /** Registered in {@link ExileGenomics}; saved with the chunk, only when it holds an entry. */
    static Supplier<AttachmentType<PlantedGenes>> type;

    private final Map<Long, Genome> byPos = new HashMap<>();

    public PlantedGenes() {}

    private PlantedGenes(List<Entry> entries) {
        for (Entry e : entries) byPos.put(e.pos(), e.genome());
    }

    private List<Entry> entries() {
        List<Entry> out = new ArrayList<>(byPos.size());
        byPos.forEach((p, g) -> out.add(new Entry(p, g)));
        return out;
    }

    boolean isEmpty() {
        return byPos.isEmpty();
    }

    private static LevelChunk chunk(Level level, BlockPos pos) {
        return level.getChunkAt(pos);
    }

    public static Optional<Genome> get(Level level, BlockPos pos) {
        LevelChunk c = chunk(level, pos);
        if (!c.hasData(type.get())) return Optional.empty();
        return Optional.ofNullable(c.getData(type.get()).byPos.get(pos.asLong()));
    }

    public static void put(Level level, BlockPos pos, Genome genome) {
        LevelChunk c = chunk(level, pos);
        c.getData(type.get()).byPos.put(pos.asLong(), genome);
        c.setUnsaved(true);
    }

    public static void remove(Level level, BlockPos pos) {
        LevelChunk c = chunk(level, pos);
        if (!c.hasData(type.get())) return;
        if (c.getData(type.get()).byPos.remove(pos.asLong()) != null) c.setUnsaved(true);
    }
}
