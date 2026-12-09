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
    /**
     * The same map kept for pollen a farmer brushed onto a crop by hand (Farming's Hand Pollination, {@link CropPerks}):
     * by position, the genome of the chosen father. Registered in {@link ExileGenomics}.
     */
    static Supplier<AttachmentType<PlantedGenes>> pollen;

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
        return get(type.get(), level, pos);
    }

    public static void put(Level level, BlockPos pos, Genome genome) {
        put(type.get(), level, pos, genome);
    }

    public static void remove(Level level, BlockPos pos) {
        remove(type.get(), level, pos);
    }

    /** The pollen brushed onto the crop at {@code pos} by hand, if any. */
    static Optional<Genome> pollenAt(Level level, BlockPos pos) {
        return get(pollen.get(), level, pos);
    }

    static void pollinate(Level level, BlockPos pos, Genome father) {
        put(pollen.get(), level, pos, father);
    }

    static void clearPollen(Level level, BlockPos pos) {
        remove(pollen.get(), level, pos);
    }

    private static Optional<Genome> get(AttachmentType<PlantedGenes> t, Level level, BlockPos pos) {
        LevelChunk c = chunk(level, pos);
        if (!c.hasData(t)) return Optional.empty();
        return Optional.ofNullable(c.getData(t).byPos.get(pos.asLong()));
    }

    private static void put(AttachmentType<PlantedGenes> t, Level level, BlockPos pos, Genome genome) {
        LevelChunk c = chunk(level, pos);
        c.getData(t).byPos.put(pos.asLong(), genome);
        c.setUnsaved(true);
    }

    private static void remove(AttachmentType<PlantedGenes> t, Level level, BlockPos pos) {
        LevelChunk c = chunk(level, pos);
        if (!c.hasData(t)) return;
        if (c.getData(t).byPos.remove(pos.asLong()) != null) c.setUnsaved(true);
    }
}
