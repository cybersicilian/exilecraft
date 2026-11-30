package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Spoilage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The batch a spoiling food fluid carries (#1051): its batch day, grade and cook level, kept as fractions because
 * poured batches average all three by volume, plus {@code kept}, the last day a tank settled it for its room's cold
 * ({@link FoodFluids#keep}; {@link #NOT_KEPT} until a tank holds it). The {@link FoodStamp} of a bowl or bottle,
 * without the shelf: the vessel filled from it takes its own shelf from the food table.
 */
public record FluidBatch(double day, double grade, double cookLevel, long kept) {
    public static final long NOT_KEPT = Long.MIN_VALUE;

    public static final Codec<FluidBatch> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("day").forGetter(FluidBatch::day),
            Codec.DOUBLE.optionalFieldOf("grade", 0.0).forGetter(FluidBatch::grade),
            Codec.DOUBLE.optionalFieldOf("cook", 0.0).forGetter(FluidBatch::cookLevel),
            Codec.LONG.optionalFieldOf("kept", NOT_KEPT).forGetter(FluidBatch::kept)
    ).apply(i, FluidBatch::new));

    public static final StreamCodec<ByteBuf, FluidBatch> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public static FluidBatch of(FoodStamp stamp) {
        return new FluidBatch(stamp.batchDay(), stamp.grade(), stamp.cookLevel(), NOT_KEPT);
    }

    /** A batch made on {@code day} by no cook (a machine's soup, an unstamped bowl). */
    public static FluidBatch made(long day) { return new FluidBatch(day, 0, 0, NOT_KEPT); }

    /**
     * Two batches poured together: day, grade and cook level all volume-weighted (Ian, 30 Nov); kept is the later of
     * the two, so the tank's next settle never credits cold twice.
     */
    public static FluidBatch mix(FluidBatch a, long amountA, FluidBatch b, long amountB) {
        return new FluidBatch(Spoilage.mix(a.day, amountA, b.day, amountB),
                Spoilage.mix(a.grade, amountA, b.grade, amountB),
                Spoilage.mix(a.cookLevel, amountA, b.cookLevel, amountB), Math.max(a.kept, b.kept));
    }

    /**
     * This batch settled on {@code today} in a room ageing food at {@code rate}: the days since it was last kept age
     * at that rate ({@link Spoilage#kept}). A batch no tank has kept yet only starts counting.
     */
    public FluidBatch keptTo(long today, double rate) {
        double settled = kept == NOT_KEPT ? day : Spoilage.kept(day, today - kept, rate);
        return new FluidBatch(settled, grade, cookLevel, today);
    }

    /** The stamp a vessel filled from this batch takes, with the vessel's own shelf. */
    public FoodStamp stamp(Spoilage.Shelf shelf) {
        return FoodStamp.of(Spoilage.pouredDay(day), Spoilage.pouredLevel(grade), Spoilage.pouredLevel(cookLevel), shelf);
    }
}
