package com.hbm.ntm.rbmk;

import com.hbm.ntm.rbmk.sim.Rod;
import com.hbm.ntm.rbmk.sim.RodSpec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A used fuel rod's state on its item stack (the data component {@code hbm:rod}): what is left, xenon, core and hull
 * heat. Upstream kept the same four numbers in the stack's NBT ({@code ItemRBMKRod}). A stack without it is fresh.
 */
public record RodData(double yield, double xenon, double core, double hull) {
    public static final Codec<RodData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("yield").forGetter(RodData::yield),
            Codec.DOUBLE.fieldOf("xenon").forGetter(RodData::xenon),
            Codec.DOUBLE.fieldOf("core").forGetter(RodData::core),
            Codec.DOUBLE.fieldOf("hull").forGetter(RodData::hull)).apply(i, RodData::new));

    public static final StreamCodec<ByteBuf, RodData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, RodData::yield, ByteBufCodecs.DOUBLE, RodData::xenon,
            ByteBufCodecs.DOUBLE, RodData::core, ByteBufCodecs.DOUBLE, RodData::hull, RodData::new);

    public static RodData of(Rod rod) { return new RodData(rod.yield, rod.xenon, rod.core, rod.hull); }

    public Rod rod(RodSpec spec) { return new Rod(spec, yield, xenon, core, hull); }
}
