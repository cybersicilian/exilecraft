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
 *
 * <p>While the stack sits in storage (#84) it also carries {@code storedDay} and {@code storedRate}: the day it went in
 * and how fast the room ages food there ({@link Spoilage.Storage}, times a crock's or jar's factor). Its age counts at
 * that rate from then on ({@link #dayAt}), whether or not its chunk is loaded; leaving storage settles it
 * ({@link #settled}) back to a plain batch day. {@link FoodKeeping} marks and settles.
 */
public record FoodStamp(long batchDay, int grade, int cookLevel, float freshDays, float rotDays, boolean rots,
                        long storedDay, float storedRate) {
    /** {@link #storedDay} of a stack outside storage. */
    public static final long NOT_STORED = Long.MIN_VALUE;

    public static final Codec<FoodStamp> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("day").forGetter(FoodStamp::batchDay),
            Codec.INT.optionalFieldOf("grade", 0).forGetter(FoodStamp::grade),
            Codec.INT.optionalFieldOf("cook", 0).forGetter(FoodStamp::cookLevel),
            Codec.FLOAT.optionalFieldOf("fresh", 0f).forGetter(FoodStamp::freshDays),
            Codec.FLOAT.optionalFieldOf("rot", 0f).forGetter(FoodStamp::rotDays),
            Codec.BOOL.optionalFieldOf("rots", true).forGetter(FoodStamp::rots),
            Codec.LONG.optionalFieldOf("stored", NOT_STORED).forGetter(FoodStamp::storedDay),
            Codec.FLOAT.optionalFieldOf("rate", 1f).forGetter(FoodStamp::storedRate)
    ).apply(i, FoodStamp::new));

    public static final StreamCodec<ByteBuf, FoodStamp> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** A stamp outside storage. */
    public FoodStamp(long batchDay, int grade, int cookLevel, float freshDays, float rotDays, boolean rots) {
        this(batchDay, grade, cookLevel, freshDays, rotDays, rots, NOT_STORED, 1f);
    }

    public static FoodStamp of(long day, int grade, int cookLevel, Spoilage.Shelf shelf) {
        return new FoodStamp(day, grade, cookLevel, (float) shelf.freshDays(), (float) shelf.rotDays(), shelf.rots());
    }

    public Spoilage.Shelf shelf() { return new Spoilage.Shelf(freshDays, rotDays, rots); }

    /** Whether the stack is in storage, ageing at {@link #storedRate} since {@link #storedDay}. */
    public boolean stored() { return storedDay != NOT_STORED; }

    /** The batch day it would have on {@code today} if it left storage now: its plain batch day outside storage. */
    public long dayAt(long today) {
        return stored() ? Spoilage.leaveStorage(batchDay, today - storedDay, storedRate) : batchDay;
    }

    public Spoilage.Stage stage(long today) { return Spoilage.stage(dayAt(today), today, shelf()); }

    public FoodStamp withShelf(Spoilage.Shelf s) {
        return new FoodStamp(batchDay, grade, cookLevel, (float) s.freshDays(), (float) s.rotDays(), s.rots(),
                storedDay, storedRate);
    }

    /** This stamp with batch day {@code day}, still in the same storage. */
    public FoodStamp withBatchDay(long day) {
        return new FoodStamp(day, grade, cookLevel, freshDays, rotDays, rots, storedDay, storedRate);
    }

    /** Out of storage on {@code today}: the stored days counted at the storage's rate, then a plain batch day. */
    public FoodStamp settled(long today) {
        return stored() ? new FoodStamp(dayAt(today), grade, cookLevel, freshDays, rotDays, rots) : this;
    }

    /**
     * Kept from {@code today} where food ages at {@code rate}: unchanged when it already is, else settled and (unless
     * the rate is a warm room's 1.0, which needs no mark) stored again at the new rate.
     */
    public FoodStamp keptAt(long today, double rate) {
        boolean warm = Math.abs(rate - 1.0) < 1e-4;
        if (stored() ? Math.abs(storedRate - rate) < 1e-4 : warm) return this;
        FoodStamp s = settled(today);
        return warm ? s : new FoodStamp(s.batchDay, grade, cookLevel, freshDays, rotDays, rots, today, (float) rate);
    }

    /** Two batches stacked on {@code today}: the older settled day, the lower grade and cook level, out of storage. */
    public static FoodStamp merge(FoodStamp a, FoodStamp b, long today) {
        return new FoodStamp(Spoilage.merge(a.dayAt(today), b.dayAt(today)), Math.min(a.grade, b.grade),
                Math.min(a.cookLevel, b.cookLevel), a.freshDays, a.rotDays, a.rots);
    }
}
