package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Spoilage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The one number a food stack carries (Design tab: Calories and cuisine, food spoils): its batch day, plus the
 * dish's quality grade and its cook's Cooking level. The shelf life rides along so the client can show the stage
 * without the server's food table. Stacking two batches keeps the older day and the lower grade, so a merge costs a
 * little freshness, never a slot.
 */
public record FoodStamp(long batchDay, int grade, int cookLevel, float freshDays, float rotDays, boolean rots) {
    public static final Codec<FoodStamp> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("day").forGetter(FoodStamp::batchDay),
            Codec.INT.optionalFieldOf("grade", 0).forGetter(FoodStamp::grade),
            Codec.INT.optionalFieldOf("cook", 0).forGetter(FoodStamp::cookLevel),
            Codec.FLOAT.optionalFieldOf("fresh", 0f).forGetter(FoodStamp::freshDays),
            Codec.FLOAT.optionalFieldOf("rot", 0f).forGetter(FoodStamp::rotDays),
            Codec.BOOL.optionalFieldOf("rots", true).forGetter(FoodStamp::rots)
    ).apply(i, FoodStamp::new));

    public static final StreamCodec<ByteBuf, FoodStamp> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public static FoodStamp of(long day, int grade, int cookLevel, Spoilage.Shelf shelf) {
        return new FoodStamp(day, grade, cookLevel, (float) shelf.freshDays(), (float) shelf.rotDays(), shelf.rots());
    }

    public Spoilage.Shelf shelf() { return new Spoilage.Shelf(freshDays, rotDays, rots); }

    public Spoilage.Stage stage(long today) { return Spoilage.stage(batchDay, today, shelf()); }

    public FoodStamp withShelf(Spoilage.Shelf s) { return of(batchDay, grade, cookLevel, s); }

    /** Smoke slows future ageing. Preserve the fraction already spent, including on batches that have gone bad. */
    public FoodStamp afterSmoking(Spoilage.Shelf next, long today) {
        if (!rots || rotDays <= 0 || !next.rots() || (float) next.rotDays() <= rotDays || batchDay >= today) return withShelf(next);
        long elapsed = (long) Math.ceil((today - batchDay) * ((double) (float) next.rotDays() / rotDays));
        return of(today - elapsed, grade, cookLevel, next);
    }

    /** Two batches stacked: the older day, the lower grade and cook level. */
    public static FoodStamp merge(FoodStamp a, FoodStamp b) {
        return new FoodStamp(Spoilage.merge(a.batchDay, b.batchDay), Math.min(a.grade, b.grade),
                Math.min(a.cookLevel, b.cookLevel), a.freshDays, a.rotDays, a.rots);
    }
}
