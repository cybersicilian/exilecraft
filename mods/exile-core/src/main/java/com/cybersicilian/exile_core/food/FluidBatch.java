package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Spoilage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The batch a spoiling food fluid carries (#1051): its batch day, kept as a fraction because poured batches average,
 * plus the lowest grade and cook level poured in. The {@link FoodStamp} of a bowl or bottle, without the shelf: the
 * vessel filled from it takes its own shelf from the food table.
 */
public record FluidBatch(double day, int grade, int cookLevel) {
    public static final Codec<FluidBatch> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("day").forGetter(FluidBatch::day),
            Codec.INT.optionalFieldOf("grade", 0).forGetter(FluidBatch::grade),
            Codec.INT.optionalFieldOf("cook", 0).forGetter(FluidBatch::cookLevel)
    ).apply(i, FluidBatch::new));

    public static final StreamCodec<ByteBuf, FluidBatch> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public static FluidBatch of(FoodStamp stamp) {
        return new FluidBatch(stamp.batchDay(), stamp.grade(), stamp.cookLevel());
    }

    /** Two batches poured together: the volume-weighted day, the lower grade and cook level (as stacking does). */
    public static FluidBatch mix(FluidBatch a, long amountA, FluidBatch b, long amountB) {
        return new FluidBatch(Spoilage.mix(a.day, amountA, b.day, amountB), Math.min(a.grade, b.grade),
                Math.min(a.cookLevel, b.cookLevel));
    }

    /** The stamp a vessel filled from this batch takes, with the vessel's own shelf. */
    public FoodStamp stamp(Spoilage.Shelf shelf) {
        return FoodStamp.of(Spoilage.pouredDay(day), grade, cookLevel, shelf);
    }
}
