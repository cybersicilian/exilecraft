package com.cybersicilian.exile_primal.forge;

import com.cybersicilian.primal.rules.Heat;
import com.cybersicilian.primal.rules.Quality;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * A forged piece's record, kept on the finished part: the metal, its mistakes and grade from the anvil, the smith,
 * and its heat treatment (whether it was quenched hard, and the hottest it reached since, which is its temper
 * colour). Consumers read {@link #quality()}.
 */
public record ForgedData(ResourceLocation metal, int mistakes, String smith, boolean hardens, boolean hardened,
                         float peak, String wanted) {
    public static final Codec<ForgedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("metal").forGetter(ForgedData::metal),
            Codec.INT.fieldOf("mistakes").forGetter(ForgedData::mistakes),
            Codec.STRING.optionalFieldOf("smith", "").forGetter(ForgedData::smith),
            Codec.BOOL.optionalFieldOf("hardens", false).forGetter(ForgedData::hardens),
            Codec.BOOL.optionalFieldOf("hardened", false).forGetter(ForgedData::hardened),
            Codec.FLOAT.optionalFieldOf("peak", 0f).forGetter(ForgedData::peak),
            Codec.STRING.optionalFieldOf("temper", "none").forGetter(ForgedData::wanted)
    ).apply(i, ForgedData::new));
    public static final StreamCodec<ByteBuf, ForgedData> STREAM = ByteBufCodecs.fromCodec(CODEC);

    public Heat.Temper temper() {
        return hardened ? Heat.temper(peak) : Heat.Temper.NONE;
    }

    public Heat.Temper wantedTemper() {
        try {
            return Heat.Temper.valueOf(wanted.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Heat.Temper.NONE;
        }
    }

    public Quality quality() {
        return Quality.treated(Quality.ofMistakes(mistakes), hardens, hardened, temper(), wantedTemper());
    }

    /** Quenched from working heat: hard, with no temper yet. */
    public ForgedData quenched() {
        return new ForgedData(metal, mistakes, smith, hardens, hardens, 0f, wanted);
    }

    /** Reheated to {@code temperature}: the temper colour deepens; past blue the hardness is drawn out. */
    public ForgedData reheated(double temperature) {
        if (!hardened || temperature <= peak) {
            return this;
        }
        if (Heat.temper(temperature) == Heat.Temper.SPOILED) {
            return new ForgedData(metal, mistakes, smith, hardens, false, 0f, wanted);
        }
        return new ForgedData(metal, mistakes, smith, hardens, true, (float) temperature, wanted);
    }
}
