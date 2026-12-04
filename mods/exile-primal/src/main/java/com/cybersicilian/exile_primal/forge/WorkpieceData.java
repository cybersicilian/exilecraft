package com.cybersicilian.exile_primal.forge;

import com.cybersicilian.primal.rules.Forge;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Metal half-way through forging: which metal, its cells, strokes, mistakes and cold strain, and the pattern being
 * worked (if one is chosen). Held by an anvil, or by the workpiece item when it is taken off to reheat.
 */
public record WorkpieceData(ResourceLocation metal, long cells, int strokes, int mistakes, int strain,
                            Optional<ResourceLocation> pattern) {
    public static final Codec<WorkpieceData> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("metal").forGetter(WorkpieceData::metal),
            Codec.LONG.fieldOf("cells").forGetter(WorkpieceData::cells),
            Codec.INT.optionalFieldOf("strokes", 0).forGetter(WorkpieceData::strokes),
            Codec.INT.optionalFieldOf("mistakes", 0).forGetter(WorkpieceData::mistakes),
            Codec.INT.optionalFieldOf("strain", 0).forGetter(WorkpieceData::strain),
            ResourceLocation.CODEC.optionalFieldOf("pattern").forGetter(WorkpieceData::pattern)
    ).apply(i, WorkpieceData::new));
    public static final StreamCodec<ByteBuf, WorkpieceData> STREAM = ByteBufCodecs.fromCodec(CODEC);

    public static WorkpieceData of(ResourceLocation metal, Forge.Work work, @Nullable ResourceLocation pattern) {
        return new WorkpieceData(metal, work.cells(), work.strokes(), work.mistakes(), work.strain(),
                Optional.ofNullable(pattern));
    }

    public Forge.Work work() {
        return new Forge.Work(cells, strokes, mistakes, strain);
    }

    public WorkpieceData with(Forge.Work w) {
        return new WorkpieceData(metal, w.cells(), w.strokes(), w.mistakes(), w.strain(), pattern);
    }

    public WorkpieceData with(@Nullable ResourceLocation p) {
        return new WorkpieceData(metal, cells, strokes, mistakes, strain, Optional.ofNullable(p));
    }
}
