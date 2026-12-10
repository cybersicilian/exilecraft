package com.cybersicilian.exile_core.contamination;

import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Supplier;
import com.cybersicilian.exile_core.food.husbandry.abattoir.Abattoir;
import com.cybersicilian.exile_core.world.SaltLicks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The load an animal carries in its body from grazing hot land (#2798): {@code dose} as of {@code at} (ticks on
 * {@link LandContamination#now}, the clock that runs on while nobody plays). Built in {@link LandContamination#graze},
 * cleared lazily off hot land by {@link Contamination#cleared}, and read by {@link HotHarvest} for the meat wherever the
 * animal dies. Clean fodder clears it faster ({@link #feed}, as of {@code fed}, the last feeding) and a newborn takes
 * part of its parents' ({@link #inherit}, #2814). Livestock is any {@link Animal} and any mob in
 * {@code #exile_core:livestock} or {@code #exile_core:grazers}, so modded livestock that is not an {@link Animal} carries
 * one too ({@link #bodied}, #2822). Draft numbers in exile-rules {@code world/Contamination}.
 */
public record GrazeDose(double dose, long at, long fed) {
    public static final GrazeDose NONE = new GrazeDose(0, 0, 0);

    static final Codec<GrazeDose> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("dose").forGetter(GrazeDose::dose),
            Codec.LONG.fieldOf("at").forGetter(GrazeDose::at),
            Codec.LONG.optionalFieldOf("fed", 0L).forGetter(GrazeDose::fed)   // absent in #2798 saves
    ).apply(i, GrazeDose::new));

    static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    /** On livestock ({@link #bodied}): its grazing load, saved with it. */
    public static final Supplier<AttachmentType<GrazeDose>> TYPE = TYPES.register("graze_dose",
            () -> AttachmentType.builder(() -> NONE).serialize(CODEC).build());

    /**
     * Whether {@code e} is livestock that carries a body load (#2822): an {@link Animal}, or a mob the pack tags as
     * livestock or a grazer (the husbandry and salt-lick tags), so mod livestock outside {@link Animal} counts.
     */
    public static boolean bodied(Entity e) {
        return e instanceof Mob && (e instanceof Animal || e.getType().is(Abattoir.LIVESTOCK) || e.getType().is(SaltLicks.GRAZERS));
    }

    /** {@code animal}'s body load at {@code now}, cleared for the time since it last grazed hot land. */
    public static double of(Mob animal, long now) {
        if (!animal.hasData(TYPE)) return 0;
        GrazeDose d = animal.getData(TYPE);
        return Contamination.cleared(d.dose, Math.max(0, now - d.at) / Contamination.TICKS_PER_DAY);
    }

    /**
     * {@code animal} has grazed {@code ticks} on land at {@code level} up to {@code now}: the time before that since it
     * last grazed clears, the time on the land builds toward its load ({@link Contamination#grazed}). A new animal
     * starts clean.
     */
    static void graze(Mob animal, double level, long now, long ticks) {
        GrazeDose d = animal.hasData(TYPE) ? animal.getData(TYPE) : new GrazeDose(0, now - ticks, 0);
        long gap = Math.max(0, now - d.at);
        long on = Math.min(gap, ticks);
        double next = Contamination.grazed(d.dose, (gap - on) / Contamination.TICKS_PER_DAY,
                on / Contamination.TICKS_PER_DAY, level);
        if (next <= 0 && !animal.hasData(TYPE)) return;
        animal.setData(TYPE, new GrazeDose(next, now, d.fed));
    }

    /**
     * {@code animal} has just taken one item of {@code feed} at {@code now} (#2814): clean fodder clears it faster for
     * the time since its last feeding, hot fodder brings it up to the fodder's load ({@link Contamination#fed}). A clean
     * animal fed clean fodder is left without the attachment.
     */
    public static void feed(Mob animal, ItemStack feed, long now) {
        double load = LandContamination.load(feed);
        if (!animal.hasData(TYPE) && load < Contamination.FLOOR) return;
        GrazeDose d = animal.hasData(TYPE) ? animal.getData(TYPE) : NONE;
        double since = d.fed <= 0 ? Double.MAX_VALUE : Math.max(0, now - d.fed) / Contamination.TICKS_PER_DAY;
        animal.setData(TYPE, new GrazeDose(Contamination.fed(of(animal, now), since, load), now, now));
    }

    /** A newborn {@code child} of {@code a} and {@code b} carries part of their loads ({@link Contamination#inherited}, #2814). */
    static void inherit(Mob child, Mob a, Mob b, long now) {
        double load = Contamination.inherited(of(a, now), of(b, now));
        if (load > 0) child.setData(TYPE, new GrazeDose(load, now, 0));
    }

    /** Sets {@code animal}'s load as of {@code at}, never fed (tests). */
    public static void set(Mob animal, double dose, long at) {
        animal.setData(TYPE, new GrazeDose(dose, at, 0));
    }
}
